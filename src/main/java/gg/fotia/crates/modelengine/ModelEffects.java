package gg.fotia.crates.modelengine;

import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/** 与滚动、中奖提示音分开保存的开合配置。时间单位为原速下的游戏刻。 */
public record ModelEffects(CloseMode closeMode, String closeName, int closeDuration, boolean hold,
                           float openSpeed, float closeSpeed, Stage open, Stage close,
                           String soundModel, boolean attachToCraftEngine, String spin, String win) {
    public enum CloseMode { AUTO, CUSTOM, DISABLED }
    public enum Mode { AUTO, MODEL, CUSTOM, BOTH, NONE }
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");

    public record Cue(String sound, float volume, float pitch, int delay) {
        public Map<String, Object> serialize() {
            return Map.of("sound", sound, "volume", volume, "pitch", pitch, "delay", delay);
        }
    }

    public record Stage(Mode mode, int range, List<Cue> effects) {
        public Stage { effects = List.copyOf(effects); }

        public List<Cue> select(List<Cue> nativeTrack) {
            return switch (mode) {
                case AUTO -> nativeTrack.isEmpty() ? effects : nativeTrack;
                case NONE -> List.of();
                case CUSTOM -> effects;
                case MODEL -> nativeTrack;
                case BOTH -> {
                    var combined = new ArrayList<>(nativeTrack);
                    combined.addAll(effects);
                    yield combined;
                }
            };
        }
    }

    public static ModelEffects read(ConfigurationSection root) {
        String path = "block.model.";
        return new ModelEffects(parse(CloseMode.class, root.getString(path + "close-mode"), CloseMode.AUTO),
                root.getString(path + "close-animation", "close").strip(),
                Math.max(-1, Math.min(1200, root.getInt(path + "close-duration", -1))),
                root.getBoolean(path + "hold-open", root.getString("block.open-state.property", "").isBlank()
                        || root.getBoolean(path + "enabled", false)),
                limit(root.getDouble(path + "open-speed", 1), .1, 5),
                limit(root.getDouble(path + "close-speed", 1), .1, 5),
                stage(root, path + "sounds.open."), stage(root, path + "sounds.close."),
                root.getString(path + "sounds.model-id", "").strip(), root.getBoolean(path + "attach-to-craftengine", false),
                soundId(root.getString("sounds.spin.sound", "minecraft:block.note_block.pling")),
                soundId(root.getString("sounds.win.sound", "minecraft:entity.player.levelup")));
    }

    public static String soundId(String input) {
        if (input == null || input.isBlank()) return "";
        String id = input.strip();
        if (!id.contains(":") && !id.contains(".")) {
            try { return Sound.valueOf(id.toUpperCase(Locale.ROOT)).getKey().toString(); }
            catch (IllegalArgumentException ignored) { return ""; }
        }
        if (!id.contains(":")) id = "minecraft:" + id;
        return ID.matcher(id).matches() && !id.contains("..") ? id : "";
    }

    private static Stage stage(ConfigurationSection root, String path) {
        List<Cue> effects = new ArrayList<>();
        for (var row : root.getMapList(path + "effects")) {
            if (effects.size() >= 64) break;
            String sound = soundId(String.valueOf(row.get("sound")));
            if (sound.isEmpty()) continue;
            effects.add(new Cue(sound, limit(number(row.get("volume"), 1), 0, 16),
                    limit(number(row.get("pitch"), 1), .05, 2), (int) limit(number(row.get("delay"), 0), 0, 1200)));
        }
        return new Stage(parse(Mode.class, root.getString(path + "mode"), Mode.AUTO),
                Math.max(1, Math.min(256, root.getInt(path + "range", 24))), effects);
    }

    private static double number(Object value, double fallback) {
        if (value == null) return fallback;
        try { return Double.parseDouble(value.toString()); }
        catch (NumberFormatException invalid) { return fallback; }
    }

    static float limit(double value, double min, double max) {
        return Double.isFinite(value) ? (float) Math.max(min, Math.min(max, value)) : 1;
    }

    private static <T extends Enum<T>> T parse(Class<T> type, String value, T fallback) {
        if (value == null) return fallback;
        try { return Enum.valueOf(type, value.strip().toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException ignored) { return fallback; }
    }
}
