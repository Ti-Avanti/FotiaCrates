package gg.fotia.crates.modelengine;

import com.google.gson.*;
import gg.fotia.crates.modelengine.ModelEffects.Cue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** 只在资源加载的工作线程中读取，声音文件不进入插件 JAR。 */
final class BlockbenchAudio {
    record Clip(int ticks, List<Cue> sounds) {}
    private final Map<String, byte[]> audio = new TreeMap<>();
    private final Consumer<String> warning;
    private long bytes;

    BlockbenchAudio(Consumer<String> warning) { this.warning = warning; }

    Map<String, Map<String, Clip>> load(List<Path> folders) throws IOException {
        Map<String, Map<String, Clip>> tracks = new TreeMap<>();
        for (Path folder : folders) {
            if (!Files.isDirectory(folder)) continue;
            try (var files = Files.walk(folder, 12)) {
                for (Path path : files.filter(f -> f.getFileName().toString().endsWith(".bbmodel"))
                        .filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS)).sorted().toList()) {
                    try {
                        String name = path.getFileName().toString().replaceFirst("\\.bbmodel$", "").toLowerCase(Locale.ROOT);
                        if (tracks.containsKey(name)) {
                            warning.accept("Duplicate sound model " + name + ", skipped " + path);
                            continue;
                        }
                        tracks.put(name, read(path, name));
                    } catch (RuntimeException | IOException error) {
                        warning.accept("Invalid model sound track in " + path.getFileName() + ": " + error.getMessage());
                    }
                }
            }
        }
        return Map.copyOf(tracks);
    }

    private Map<String, Clip> read(Path path, String name) throws IOException {
        if (Files.size(path) > 64 * 1024 * 1024) throw new IOException("Model exceeds 64 MiB");
        JsonObject model;
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            model = JsonParser.parseReader(reader).getAsJsonObject();
        }
        Map<String, Clip> clips = new TreeMap<>();
        Path root = path.toRealPath().getParent();
        for (var value : array(model, "animations")) {
            JsonObject animation = value.getAsJsonObject();
            String id = string(animation, "name");
            if (id.isBlank()) continue;
            List<Cue> cues = new ArrayList<>();
            var animators = animation.getAsJsonObject("animators");
            if (animators != null) for (var entry : animators.entrySet()) {
                var track = entry.getValue().getAsJsonObject();
                if (!"effects".equals(entry.getKey()) && !"effect".equals(string(track, "type"))) continue;
                for (var key : array(track, "keyframes")) {
                    var frame = key.getAsJsonObject();
                    if (!"sound".equals(string(frame, "channel"))) continue;
                    for (var data : array(frame, "data_points")) {
                        if (cues.size() >= 64) break;
                        try {
                            JsonObject point = data.getAsJsonObject();
                            String sound = resolve(root, name, point);
                            cues.add(new Cue(sound, ModelEffects.limit(number(point, "volume", 1), 0, 16),
                                    ModelEffects.limit(number(point, "pitch", 1), .05, 2), ticks(frame, "time")));
                        } catch (IOException | RuntimeException error) {
                            warning.accept("Skipped sound " + name + "/" + id + ": " + error.getMessage());
                        }
                    }
                }
            }
            cues.sort(Comparator.comparingInt(Cue::delay));
            clips.put(id, new Clip(ticks(animation, "length"), List.copyOf(cues)));
        }
        return Map.copyOf(clips);
    }

    private String resolve(Path root, String model, JsonObject point) throws IOException {
        String file = string(point, "file").replace('\\', '/');
        String event = string(point, "effect").strip().toLowerCase(Locale.ROOT);
        if (file.isBlank()) {
            if (!event.contains(":")) throw new IOException("No sound file or namespaced event");
            return checked(event);
        }
        if (file.startsWith("/") || file.contains(":") || !file.toLowerCase(Locale.ROOT).endsWith(".ogg"))
            throw new IOException("Expected a relative .ogg file");
        Path path = root.resolve(file).normalize();
        if (!path.startsWith(root) || !Files.isRegularFile(path) || !path.toRealPath().startsWith(root))
            throw new IOException("Missing or unsafe relative sound file " + file);
        if (event.isBlank()) event = path.getFileName().toString().replaceFirst("(?i)\\.ogg$", "").toLowerCase(Locale.ROOT);
        event = checked(event.contains(":") ? event : "fotiacrates:" + model + "." + event);
        if (Files.size(path) > 16 * 1024 * 1024 || bytes > 128L * 1024 * 1024) throw new IOException("Sound size limit exceeded");
        byte[] data = Files.readAllBytes(path);
        if (data.length < 4 || data[0]!='O' || data[1]!='g' || data[2]!='g' || data[3]!='S')
            throw new IOException("Bad OGG header");
        byte[] old = audio.putIfAbsent(event, data);
        if (old == null) bytes += data.length;
        else if (!Arrays.equals(old, data)) throw new IOException("Conflicting files for " + event);
        return event;
    }

    private static String checked(String name) throws IOException {
        if (!name.matches("[a-z0-9_-][a-z0-9_.-]*:[a-z0-9_-][a-z0-9_./-]*")
                || name.contains("..") || name.contains("//")) throw new IOException("Invalid sound event " + name);
        return name;
    }

    void export(Path file) throws IOException {
        if (audio.isEmpty() && !Files.exists(file)) return;
        Path temp = Files.createTempFile(file.getParent(), "model-sounds-", ".part");
        try {
            try (var out = new ZipOutputStream(Files.newOutputStream(temp), StandardCharsets.UTF_8)) {
                var events = new TreeMap<String, JsonObject>();
                for (var e : audio.entrySet()) {
                    String[] id = e.getKey().split(":", 2);
                    String asset = "fotiacrates/" + id[1];
                    put(out, "assets/" + id[0] + "/sounds/" + asset + ".ogg", e.getValue());
                    var names = new JsonArray();
                    names.add(id[0] + ":" + asset);
                    var def = new JsonObject();
                    def.add("sounds", names);
                    events.computeIfAbsent(id[0], k -> new JsonObject()).add(id[1], def);
                }
                for (var e : events.entrySet())
                    put(out, "assets/" + e.getKey() + "/sounds.json", e.getValue().toString().getBytes(StandardCharsets.UTF_8));
                put(out, "pack.mcmeta", "{\"pack\":{\"pack_format\":32,\"description\":\"FotiaCrates model sounds\"}}".getBytes(StandardCharsets.UTF_8));
            }
            try { Files.move(temp, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING); }
            catch (AtomicMoveNotSupportedException ignored) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
    }

    private static void put(ZipOutputStream zip, String name, byte[] bytes) throws IOException {
        var entry = new ZipEntry(name);
        entry.setTime(0);
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }

    private static JsonArray array(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonArray() ? object.getAsJsonArray(key) : new JsonArray();
    }
    private static String string(JsonObject object, String key) {
        return object.has(key) && object.get(key).isJsonPrimitive() ? object.get(key).getAsString() : "";
    }
    private static double number(JsonObject object, String key, double fallback) {
        return object.has(key) ? object.get(key).getAsDouble() : fallback;
    }
    private static int ticks(JsonObject object, String key) {
        return (int) Math.round(ModelEffects.limit(number(object, key, 0) * 20, 0, 1200));
    }
}
