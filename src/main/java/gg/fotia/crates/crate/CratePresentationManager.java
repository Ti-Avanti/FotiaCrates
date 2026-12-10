package gg.fotia.crates.crate;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.particle.ParticleStage;
import gg.fotia.crates.reward.Reward;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Owns both the model delay and GUI animation completion, including disconnects. */
public final class CratePresentationManager {
    private final FotiaCrates plugin;
    private final Map<UUID, Presentation> active = new HashMap<>();
    private final Map<Location, Integer> publicDraws = new HashMap<>();

    public CratePresentationManager(FotiaCrates plugin) {
        this.plugin = plugin;
    }

    public void play(UUID playerId, Crate crate, List<Reward> rewards, Location location,
                     boolean placedCrate, boolean animate, Runnable completion) {
        cancel(playerId);
        Presentation presentation = new Presentation(playerId, crate, location, completion);
        active.put(playerId, presentation);
        Player player = plugin.getServer().getPlayer(playerId);
        if (!plugin.isEnabled() || player == null || !player.isOnline()) {
            presentation.finish();
            return;
        }
        try {
            if (!crate.isWorldDraw()) plugin.getParticleManager().playStage(ParticleStage.OPEN, player, crate, location);
            if (placedCrate && location != null && crate.isWorldDraw() && !crate.getWorldDraw().shared()) {
                presentation.privateView = true;
                plugin.getHologramManager().hideForDraw(playerId, location);
                presentation.startAnimation(rewards, animate);
                return;
            }
            if (placedCrate && location != null) {
                if (crate.isWorldDraw()) {
                    presentation.sharedBlock = location.toBlockLocation();
                    if (publicDraws.merge(presentation.sharedBlock, 1, Integer::sum) > 1) {
                        presentation.startAnimation(rewards, animate);
                        return;
                    }
                    plugin.getCraftEngine().openUntilClosed(location, crate.getCraftEngine());
                    setLid(location, true);
                } else {
                    plugin.getCraftEngine().open(location, crate.getCraftEngine());
                }
                presentation.hidden = true;
                plugin.getHologramManager().hideHologram(location);
                if (crate.isModelEnabled() && plugin.getModelEngineManager().ensureCrateModel(crate, location)) {
                    plugin.getModelEngineManager().playOpenAnimation(crate, location, player);
                    presentation.delay = plugin.getServer().getScheduler().runTaskLater(plugin,
                            () -> presentation.startAnimation(rewards, animate), crate.getModelEngineOpenDelay());
                    return;
                }
            }
            presentation.startAnimation(rewards, animate);
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Crate presentation failed: " + exception.getMessage());
            presentation.finish();
        }
    }

    private void setLid(Location location, boolean open) {
        if (!location.isChunkLoaded()) return;
        var placed = plugin.getCrateManager().getLocationAt(location);
        if (placed == null || placed.getTarget() != null) return;
        if (location.getBlock().getState() instanceof org.bukkit.block.Lidded lid) {
            if (open) lid.open();
            else lid.close();
        }
    }

    public boolean skip(Player player, Location clicked) {
        Presentation current = active.get(player.getUniqueId());
        if (current == null || !current.crate.isWorldDraw() || !current.crate.getWorldDraw().skip()) return false;
        if (clicked != null && (current.location == null || !clicked.toBlockLocation().equals(current.location.toBlockLocation()))) return false;
        plugin.getAnimationManager().cancelAnimation(player);
        current.finish();
        return true;
    }

    public void cancel(UUID playerId) {
        Presentation presentation = active.get(playerId);
        if (presentation != null) presentation.finish();
    }

    public void cancelWorldDraw(UUID playerId) {
        Presentation presentation = active.get(playerId);
        if (presentation != null && presentation.crate.isWorldDraw()) presentation.finish();
    }

    public void cancelWorldDraws() {
        List.copyOf(active.keySet()).forEach(this::cancelWorldDraw);
    }

    public void cancelAll() {
        List.copyOf(active.values()).forEach(Presentation::finish);
    }

    private final class Presentation {
        private final UUID playerId;
        private final Crate crate;
        private final Location location;
        private final Runnable completion;
        private BukkitTask delay;
        private boolean privateView;
        private Location sharedBlock;
        private boolean hidden;
        private boolean completed;

        private Presentation(UUID playerId, Crate crate, Location location, Runnable completion) {
            this.playerId = playerId;
            this.crate = crate;
            this.location = location;
            this.completion = completion;
        }

        private void startAnimation(List<Reward> rewards, boolean animate) {
            if (completed) return;
            Player player = plugin.getServer().getPlayer(playerId);
            try {
                if (!animate || player == null || !player.isOnline()
                        || !plugin.getAnimationManager().playAnimation(player, crate, rewards, location, this::finish)) {
                    finish();
                }
            } catch (RuntimeException | LinkageError exception) {
                plugin.getLogger().warning("Crate animation failed: " + exception.getMessage());
                finish();
            }
        }

        private void finish() {
            if (completed) return;
            completed = true;
            if (delay != null) delay.cancel();
            active.remove(playerId, this);
            try {
                if (privateView) plugin.getHologramManager().restoreAfterDraw(playerId, location, crate.getId());
                if (sharedBlock != null) {
                    Integer remaining = publicDraws.computeIfPresent(sharedBlock, (key, count) -> count > 1 ? count - 1 : null);
                    if (remaining != null) return;
                    plugin.getCraftEngine().close(location);
                    setLid(location, false);
                }
                if (hidden || sharedBlock != null) {
                    plugin.getHologramManager().showHologram(location, crate.getId());
                    if (plugin.isEnabled() && crate.isModelEnabled() && plugin.getCrateManager().isLocationSet(location)) {
                        plugin.getModelEngineManager().playIdleAnimation(crate, location);
                    }
                }
            } catch (RuntimeException exception) {
                plugin.getLogger().warning("Could not restore crate presentation: " + exception.getMessage());
            } finally {
                completion.run();
            }
        }
    }
}
