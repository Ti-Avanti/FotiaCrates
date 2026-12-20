package gg.fotia.crates.modelengine;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.crate.Crate;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

/** 一个公开箱位只维护一条开合时间线。私人抽奖和编辑预览只向本人播放。 */
public final class ModelPlayback {
    private final FotiaCrates plugin;
    private final ModelTrackLibrary tracks;
    private final Map<Location, Show> placed = new HashMap<>();
    private final Map<UUID, Show> previews = new HashMap<>();
    private final Set<Show> personal = new HashSet<>();

    public ModelPlayback(FotiaCrates plugin) {
        this.plugin = plugin;
        tracks = new ModelTrackLibrary(plugin);
        tracks.reload();
    }

    public ModelTrackLibrary tracks() { return tracks; }

    public boolean closing(Location location) {
        Show show = placed.get(location.toBlockLocation());
        return show != null && show.closing && !show.settled;
    }

    public Show begin(Crate crate, Location location, Player player, boolean privateView) {
        Location block = location.toBlockLocation();
        Show show = new Show(crate, block, privateView ? player : null);
        cancelPersonal(player.getUniqueId());
        if (privateView) {
            personal.add(show);
        }
        else {
            Show previous = placed.put(block, show);
            if (previous != null) previous.dispose();
        }
        try {
            if (crate.isBetterModelEnabled() || (!privateView && crate.isModelEnabled())) {
                var engine = plugin.getModelEngineManager();
                if (engine.ensureCrateModel(crate, block)) {
                    if (crate.isBetterModelEnabled()) {
                        show.actor = privateView ? engine.privateActor(crate, block, player, tracks)
                                : engine.actor(crate, block, null, tracks);
                        if (show.play(false)) show.delay = tracks.duration(crate, false);
                    } else {
                        engine.playOpenAnimation(crate, block, player);
                        show.legacy = true;
                        show.delay = crate.getModelEngineOpenDelay() < 0 ? 20 : crate.getModelEngineOpenDelay();
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) { warn(e); }
        show.sounds(false);
        return show;
    }

    public void finish(Location location) {
        Show show = placed.get(location.toBlockLocation());
        if (show != null) show.finish();
    }

    public void cancelPersonal(UUID id) {
        cancelPreview(id);
        for (Show show : List.copyOf(personal)) if (show.recipient.getUniqueId().equals(id)) show.dispose();
    }

    public void cancelPreview(UUID id) {
        Show previous = previews.remove(id);
        if (previous != null) previous.dispose();
    }

    /** animation=true 时使用仅当前玩家可见的临时模型，不改动已放置的宝箱。 */
    public boolean preview(Player player, Crate crate, boolean animation, boolean closing) {
        UUID id = player.getUniqueId();
        cancelPreview(id);
        Location origin = player.getLocation();
        origin.setPitch(0);
        if (animation) {
            origin.add(origin.getDirection().multiply(3.5));
            origin.setYaw(origin.getYaw() + 180);
        }
        Show show = new Show(crate, origin, player);
        previews.put(id, show);
        try {
            if (animation) {
                show.actor = plugin.getModelEngineManager().actor(crate, origin, player, tracks);
                if (show.actor == null || !show.play(false)) {
                    show.dispose();
                    return false;
                }
                if (!closing) show.sounds(false);
                show.later(tracks.duration(crate, false) + 16, show::finish);
            } else {
                int last = show.sounds(closing);
                if (last < 0) {
                    show.dispose();
                    return false;
                }
                show.later(last + 20, show::dispose);
            }
            return true;
        } catch (RuntimeException | LinkageError error) {
            warn(error);
            show.dispose();
            return false;
        }
    }

    public void reset() {
        List.copyOf(placed.values()).forEach(Show::dispose);
        List.copyOf(previews.values()).forEach(Show::dispose);
        List.copyOf(personal).forEach(Show::dispose);
        tracks.invalidate();
    }

    private void warn(Throwable error) {
        plugin.getLogger().warning("Crate model playback failed: " + error);
    }

    public final class Show {
        private final Crate crate;
        private final Location location;
        private final Player recipient;
        private final List<BukkitTask> tasks = new ArrayList<>();
        private ModelActor actor;
        private int delay;
        private boolean legacy;
        private boolean closing;
        private boolean settled;
        private boolean ended;

        private Show(Crate crate, Location location, Player recipient) {
            this.crate = crate;
            this.location = location;
            this.recipient = recipient;
        }

        public int delay() { return delay; }

        private boolean play(boolean close) {
            if (actor == null) return false;
            var fx = crate.modelEffects();
            return actor.play(tracks.name(crate, close), close ? fx.closeSpeed() : fx.openSpeed(), close || fx.hold());
        }

        private int sounds(boolean close) {
            var fx = crate.modelEffects();
            var stage = close ? fx.close() : fx.open();
            int last = -1;
            for (var cue : stage.select(tracks.track(crate, close))) {
                if (cue.volume() <= 0) continue;
                int ticks = ModelTrackLibrary.scale(cue.delay(), close ? fx.closeSpeed() : fx.openSpeed());
                last = Math.max(last, ticks);
                later(ticks, () -> {
                    Location center = location.clone().add(.5, .5, .5);
                    if (recipient != null) {
                        recipient.playSound(center, cue.sound(), cue.volume(), cue.pitch());
                        return;
                    }
                    int range = stage.range();
                    for (Player player : center.getWorld().getNearbyPlayers(center, range)) {
                        if (center.distanceSquared(player.getLocation()) <= range * range)
                            player.playSound(center, cue.sound(), cue.volume(), cue.pitch());
                    }
                });
            }
            return last;
        }

        private void later(int ticks, Runnable action) {
            Runnable guarded = () -> {
                if (ended) return;
                if (!location.isChunkLoaded() || (recipient != null &&
                        (!recipient.isOnline() || recipient.getWorld() != location.getWorld()))) {
                    dispose();
                    return;
                }
                try { action.run(); }
                catch (RuntimeException | LinkageError error) { warn(error); }
            };
            if (ticks <= 0) guarded.run();
            else if (!ended) tasks.add(plugin.getServer().getScheduler().runTaskLater(plugin, guarded, ticks));
        }

        public void finish() {
            if (ended || closing) return;
            closing = true;
            cancelTasks();
            if (!plugin.isEnabled() || !location.isChunkLoaded()) {
                dispose();
                return;
            }
            int duration = 0;
            try {
                if (actor != null && crate.modelEffects().closeMode() != ModelEffects.CloseMode.DISABLED) {
                    boolean played = play(true);
                    if (played || crate.modelEffects().closeMode() == ModelEffects.CloseMode.AUTO)
                        duration = tracks.duration(crate, true);
                }
                if (legacy && plugin.getCrateManager().isLocationSet(location))
                    plugin.getModelEngineManager().playIdleAnimation(crate, location);
            } catch (RuntimeException | LinkageError error) { warn(error); }
            int lastSound = sounds(true);
            later(duration, this::settle);
            later(Math.max(lastSound, duration), this::dispose);
        }

        private void settle() {
            if (settled) return;
            settled = true;
            if (actor != null) {
                try { actor.close(); }
                catch (RuntimeException | LinkageError error) { warn(error); }
            }
        }

        private void cancelTasks() {
            tasks.forEach(BukkitTask::cancel);
            tasks.clear();
        }

        private void dispose() {
            if (ended) return;
            ended = true;
            cancelTasks();
            settle();
            if (recipient == null) placed.remove(location, this);
            else {
                personal.remove(this);
                previews.remove(recipient.getUniqueId(), this);
            }
        }
    }
}
