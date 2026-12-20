package gg.fotia.crates.modelengine;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.crate.Crate;
import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/** 资源索引按代发布。热重载时继续使用上一份完整快照。 */
public final class ModelTrackLibrary {
    private final FotiaCrates plugin;
    private final AtomicLong generation = new AtomicLong();
    private volatile Map<String, Map<String, BlockbenchAudio.Clip>> clips = Map.of();
    private final Object writes = new Object();

    public ModelTrackLibrary(FotiaCrates plugin) { this.plugin = plugin; }

    public void reload() {
        long version = generation.incrementAndGet();
        var root = plugin.getDataFolder().toPath();
        var config = plugin.getConfigManager().getConfig();
        boolean enabled = config.getBoolean("model-sounds.enabled", true);
        boolean export = config.getBoolean("model-sounds.export-pack", true);
        if (!enabled) { clips = Map.of(); return; }
        List<Path> folders = new ArrayList<>();
        folders.add(root.resolve("models"));
        var bm = plugin.getServer().getPluginManager().getPlugin("BetterModel");
        if (bm != null) folders.add(bm.getDataFolder().toPath().resolve("models"));
        var log = plugin.getLogger();
        plugin.getServer().getScheduler().runTaskAsynchronously(plugin, () -> {
            synchronized (writes) {
                if (version != generation.get()) return;
                try {
                    var builder = new BlockbenchAudio(log::warning);
                    var loaded = builder.load(folders);
                    if (version != generation.get()) return;
                    if (export) builder.export(root.resolve("model-sounds.zip"));
                    if (version == generation.get()) clips = loaded;
                    log.info("Indexed " + loaded.size() + " Blockbench models for crate sounds.");
                } catch (IOException | RuntimeException error) {
                    log.warning("Could not refresh model sounds: " + error.getMessage());
                }
            }
        });
    }

    public void invalidate() { generation.incrementAndGet(); }
    public Set<String> models() { return clips.keySet(); }
    public Set<String> animations(String model) { return entries(model).keySet(); }

    private Map<String, BlockbenchAudio.Clip> entries(String id) {
        if (id == null || id.isBlank()) return Map.of();
        String name = id.toLowerCase(Locale.ROOT);
        return clips.getOrDefault(name, clips.getOrDefault(name.substring(name.lastIndexOf(':') + 1), Map.of()));
    }

    private String soundSource(Crate crate) {
        if (!crate.modelEffects().soundModel().isBlank()) return crate.modelEffects().soundModel();
        if (crate.isBetterModelEnabled()) return crate.getModelEngineId();
        return crate.getCraftEngine().id();
    }

    public List<ModelEffects.Cue> track(Crate crate, boolean closing) {
        var clip = entries(soundSource(crate)).get(name(crate, closing));
        return clip == null ? List.of() : clip.sounds();
    }

    public String name(Crate crate, boolean closing) {
        if (!closing) return crate.getModelEngineOpenAnimation();
        String explicit = crate.modelEffects().closeName();
        if (crate.modelEffects().closeMode() != ModelEffects.CloseMode.AUTO) return explicit;
        var names = animations(crate.isBetterModelEnabled() ? crate.getModelEngineId() : soundSource(crate));
        if (names.isEmpty() && crate.isBetterModelEnabled())
            names = plugin.getModelEngineManager().betterModelEntries(crate.getModelEngineId());
        if (names.contains(explicit)) return explicit;
        for (String guess : List.of("close", "closing", "shut")) if (names.contains(guess)) return guess;
        return explicit;
    }

    public int duration(Crate crate, boolean closing) {
        int ticks = closing ? crate.modelEffects().closeDuration() : crate.getModelEngineOpenDelay();
        if (ticks < 0) {
            var clip = entries(crate.getModelEngineId()).get(name(crate, closing));
            if (clip != null) ticks = clip.ticks();
            else if (crate.isBetterModelEnabled())
                ticks = plugin.getModelEngineManager().betterModelTicks(crate.getModelEngineId(), name(crate, closing));
            if (ticks <= 0) ticks = closing ? 16 : 20;
        }
        return scale(ticks, closing ? crate.modelEffects().closeSpeed() : crate.modelEffects().openSpeed());
    }

    static int scale(int ticks, float speed) {
        return ticks == 0 ? 0 : Math.max(1, Math.round(ticks / speed));
    }
}
