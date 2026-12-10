package gg.fotia.crates.animation;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.crate.Crate;
import gg.fotia.crates.reward.Reward;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.logging.Level;

public final class WorldDrawAnimation implements BatchAnimation {
    private final FotiaCrates plugin;
    private final boolean preview;
    private final AnimationType previewType;
    private WorldDrawScene scene;
    private WorldDrawMotion time;
    private WorldDrawReel reel;
    private WorldDrawResults results;
    private int tick;
    private Runnable completion;
    private BukkitTask task;

    public WorldDrawAnimation(FotiaCrates plugin, boolean preview) {
        this(plugin, preview, null);
    }

    WorldDrawAnimation(FotiaCrates plugin, boolean preview, AnimationType previewType) {
        this.plugin = plugin;
        this.preview = preview;
        this.previewType = previewType;
    }

    @Override
    public void startBatch(Player player, Crate crate, List<Reward> rewards, Location location, Runnable done) {
        completion = done;
        var settings = crate.getWorldDraw();
        boolean carousel = (previewType == null ? crate.getAnimationType() : previewType) == AnimationType.WORLD_CAROUSEL;
        time = WorldDrawMotion.plan(crate.getAnimationDuration(), settings.resultSeconds(), settings.speed(), carousel);
        var cache = new IdentityHashMap<Reward, WorldDrawPrize>();
        var prizes = rewards.stream().map(reward -> cache.computeIfAbsent(reward,
                r -> WorldDrawPrize.of(plugin, crate, r, true))).toList();
        var choices = new ArrayList<>(crate.getAvailableRewardsFor(player));
        choices.removeIf(r -> r.getId().equals(rewards.get(0).getId()));
        Collections.shuffle(choices);
        var pool = new ArrayList<WorldDrawPrize>();
        pool.add(prizes.get(0));
        int limit = carousel ? settings.carousel().count() : Math.min(48, time.steps() + 2);
        choices.stream().limit(limit - 1).map(reward -> cache.computeIfAbsent(reward,
                r -> WorldDrawPrize.of(plugin, crate, r, false))).forEach(pool::add);
        scene = new WorldDrawScene(plugin, player, location, settings, preview);
        scene.heading("");
        reel = new WorldDrawReel(scene, settings, time, pool, carousel, rewards.get(0).getRarity());
        results = new WorldDrawResults(scene, settings, prizes, time.pageTicks());
        scene.effect(settings.intro(), -.65, Color.ORANGE);
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::advance, 1L, 1L);
    }

    private void advance() {
        try {
            if (!scene.valid() || tick >= time.reveal() + results.duration()) {
                finish();
                return;
            }
            scene.advance(tick);
            if (tick < time.reveal()) reel.tick(tick);
            else {
                reel.reveal(tick - time.reveal());
                results.tick(tick - time.reveal());
            }
            tick++;
        } catch (RuntimeException | LinkageError ex) {
            plugin.getLogger().log(Level.WARNING, "World draw interrupted", ex);
            finish();
        }
    }

    private void finish() {
        Runnable done = completion;
        cancel();
        if (done != null) done.run();
    }

    @Override
    public void cancel() {
        completion = null;
        if (task != null) task.cancel();
        if (scene != null) scene.dispose();
    }

    @Override
    public boolean isRunning() { return completion != null; }
}
