package gg.fotia.crates.animation;

import gg.fotia.crates.util.MessageUtil;
import org.bukkit.Color;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;

import java.util.List;

/** 两种轨迹共享中心指针、减速节奏和事先确定的第零项。 */
final class WorldDrawReel {
    private final WorldDrawScene scene;
    private final WorldDrawSettings settings;
    private final WorldDrawMotion time;
    private final List<WorldDrawPrize> pool;
    private final boolean carousel;
    private final ItemDisplay[] items;
    private final int[] indices;
    private final WorldDrawMarkers markers;
    private TextDisplay label;
    private int previous = Integer.MIN_VALUE;
    private int lastSound = -10;

    WorldDrawReel(WorldDrawScene scene, WorldDrawSettings settings, WorldDrawMotion time,
                  List<WorldDrawPrize> pool, boolean carousel, String rarity) {
        this.scene = scene;
        this.settings = settings;
        this.time = time;
        this.pool = pool;
        this.carousel = carousel;
        markers = new WorldDrawMarkers(scene, settings, time, carousel, pool.get(0).color(), rarity);
        items = new ItemDisplay[carousel ? settings.carousel().count() : settings.scroll().visible() + 2];
        indices = new int[items.length];
        java.util.Arrays.fill(indices, Integer.MIN_VALUE);
    }

    void reveal(int age) { markers.reveal(age); }

    void tick(int tick) {
        double remaining = time.remaining(tick);
        double rise = WorldDrawMotion.ease(tick / (double) time.start());
        double fade = WorldDrawMotion.clamp((tick - time.stop()) / (double) (time.reveal() - time.stop()));
        int focus = WorldDrawMotion.nearest(remaining);
        boolean crossed = time.crossesCenter(tick);
        markers.tick(tick, crossed);
        if (crossed && tick - lastSound >= 2) {
            scene.effect(settings.spin(), 0, Color.WHITE);
            lastSound = tick;
        }
        if (tick == time.stop()) scene.effect(settings.lock(), 0, pool.get(0).color());
        if (carousel) {
            int front = Math.floorMod(focus, items.length);
            for (int i = 0; i < items.length; i++) {
                double angle = (remaining - i) * Math.PI * 2 / items.length;
                double depth = (1 - Math.cos(angle)) * .5;
                double size = .13 + .87 * Math.pow(1 - depth, 2.5);
                draw(i, i, settings.carousel().radius() * Math.sin(angle) * rise,
                        depth * .36, depth * 1.4, size, i == front, rise, fade, tick);
            }
            if (tick > time.stop() * .56 && settings.result().name()) {
                String name = prize(front).name();
                if (label == null) label = scene.text(name, 0, settings.scale() * .78, 0, 1.1);
                else if (focus != previous) label.text(MessageUtil.parse(name));
            }
        } else {
            double limit = settings.scroll().visible() / 2.0;
            for (int j = 0; j < items.length; j++) {
                int index = focus + j - items.length / 2;
                double offset = remaining - index;
                double edge = Math.abs(offset) / limit;
                double size = Math.pow(Math.max(0, 1 - edge * edge), 1.45) * .88;
                draw(Math.floorMod(index, items.length), index, 0,
                        (settings.scroll().down() ? offset : -offset) * .74 * settings.scale(),
                        Math.min(1, edge) * .18, size, index == focus, rise, fade, tick);
            }
        }
        previous = focus;
    }

    private WorldDrawPrize prize(int i) { return pool.get(Math.floorMod(i, pool.size())); }

    private void draw(int slot, int index, double x, double y, double z, double size,
                      boolean center, double rise, double fade, int tick) {
        WorldDrawPrize prize = prize(index);
        ItemDisplay item = items[slot];
        if (item == null) items[slot] = item = scene.item(prize.icon());
        boolean recycled = indices[slot] != index;
        if (recycled && indices[slot] != Integer.MIN_VALUE) item.setItemStack(prize.icon());
        indices[slot] = index;
        double scale = settings.scale() * size * rise * (center ? 1 : 1 - fade);
        scene.plane().item(item, x, y * rise - (1 - rise) * .88, z, scale, 0, recycled);
        WorldDrawScene.glow(item, center && tick > time.stop() * .56 && settings.result().glow() ? prize.color() : null);
    }
}
