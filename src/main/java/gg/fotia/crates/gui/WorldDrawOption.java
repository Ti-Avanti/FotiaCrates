package gg.fotia.crates.gui;

import gg.fotia.crates.crate.Crate;

import java.util.function.Function;

/** 菜单只能更改这里明确列出的配置项。 */
public enum WorldDrawOption {
    PUBLIC("animation.world.public", c -> c.getWorldDraw().shared()),
    EXCLUSIVE("animation.world.exclusive", c -> c.getWorldDraw().exclusive()),
    FOLLOW_VIEWER("animation.world.follow-viewer", c -> c.getWorldDraw().followViewer()),
    SHOW_PLAYER_NAME("animation.world.show-player-name", c -> c.getWorldDraw().showName()),
    SKIP_ENABLED("animation.world.skip.enabled", c -> c.getWorldDraw().skip()),
    VIEW_DISTANCE("animation.world.view-distance", c -> c.getWorldDraw().range(), 4, 4, 96),
    DISPLAY_SPACING("animation.world.display-spacing", c -> c.getWorldDraw().spacing(), 0.5, 2, 12),
    HOVER_LORE("animation.world.result.hover-lore", c -> c.getWorldDraw().result().hoverLore()),
    RESULT_DURATION("animation.world.result-duration", c -> c.getWorldDraw().resultSeconds(), 0.5, 0.5, 30),
    POINTER_ENABLED("animation.world.scroll.pointer-animation.enabled", c -> c.getWorldDraw().markers().pointer().enabled()),
    POINTER_PULSE_DISTANCE("animation.world.scroll.pointer-animation.pulse-distance", c -> c.getWorldDraw().markers().pointer().pulseDistance(), 0.02, 0, 0.3),
    POINTER_LOCK_DISTANCE("animation.world.scroll.pointer-animation.lock-distance", c -> c.getWorldDraw().markers().pointer().lockDistance(), 0.02, 0, 0.32),
    POINTER_LOCK_SCALE("animation.world.scroll.pointer-animation.lock-scale", c -> c.getWorldDraw().markers().pointer().lockScale(), 0.1, 1, 2),
    POINTER_RARITY_COLOR("animation.world.scroll.pointer-animation.rarity-color", c -> c.getWorldDraw().markers().pointer().rarityColor()),
    POINTER_BURST("animation.world.scroll.pointer-animation.burst", c -> c.getWorldDraw().markers().pointer().burst()),
    RING_SHOW_RING("animation.world.carousel.show-ring", c -> c.getWorldDraw().carousel().ring()),
    RING_ENABLED("animation.world.carousel.ring-animation.enabled", c -> c.getWorldDraw().markers().ring().enabled()),
    RING_ROTATE("animation.world.carousel.ring-animation.rotate", c -> c.getWorldDraw().markers().ring().rotate()),
    RING_ROTATION_SPEED("animation.world.carousel.ring-animation.rotation-speed", c -> c.getWorldDraw().markers().ring().speed(), 0.1, 0.1, 3),
    RING_FLOWING_LIGHT("animation.world.carousel.ring-animation.flowing-light", c -> c.getWorldDraw().markers().ring().light()),
    RING_PULSE_SCALE("animation.world.carousel.ring-animation.pulse-scale", c -> c.getWorldDraw().markers().ring().pulseScale(), 0.01, 0, 0.25),
    RING_LOCK_SCALE("animation.world.carousel.ring-animation.lock-scale", c -> c.getWorldDraw().markers().ring().lockScale(), 0.05, 0.65, 1),
    RING_BURST_SCALE("animation.world.carousel.ring-animation.burst-scale", c -> c.getWorldDraw().markers().ring().burstScale(), 0.1, 1, 2.5),
    RING_RARITY_COLOR("animation.world.carousel.ring-animation.rarity-color", c -> c.getWorldDraw().markers().ring().rarityColor()),
    ENABLED("multi-open.enabled", c -> c.isMultiOpenEnabled()),
    MAX("multi-open.max", c -> c.getMultiOpenMax(), 1, 1, Integer.MAX_VALUE),
    ANIMATION_ENABLED("multi-open.animation.enabled", c -> c.isMultiOpenAnimationEnabled()),
    ANIMATION_ITEMS_PER_PAGE("multi-open.animation.items-per-page", c -> c.getWorldDraw().batch().size(), 1, 1, 6),
    ANIMATION_REVEAL_INTERVAL("multi-open.animation.reveal-interval", c -> c.getWorldDraw().batch().interval(), 0.1, 0, 3),
    ANIMATION_MERGE_DUPLICATES("multi-open.animation.merge-duplicates", c -> c.getWorldDraw().batch().merge()),
    ANIMATION_HIGHLIGHT_BEST("multi-open.animation.highlight-best", c -> c.getWorldDraw().batch().highlight()),
    ANIMATION_HIGHLIGHT_DURATION("multi-open.animation.highlight-duration", c -> c.getWorldDraw().batch().seconds(), 0.5, 0.5, 30);

    private final String path;
    private final Function<Crate, Object> getter;
    private final double step, min, max;

    WorldDrawOption(String path, Function<Crate, Object> getter) {
        this(path, getter, 0, 0, 0);
    }

    WorldDrawOption(String path, Function<Crate, Object> getter, double step, double min, double max) {
        this.path = path;
        this.getter = getter;
        this.step = step;
        this.min = min;
        this.max = max;
    }

    public String path() { return path; }
    public Object value(Crate crate) { return getter.apply(crate); }
    public String key() { return name().toLowerCase(java.util.Locale.ROOT); }

    public Object change(Crate crate, boolean decrease, int limit) {
        Object value = value(crate);
        if (value instanceof Boolean flag) return !flag;
        double target = ((Number) value).doubleValue() + (decrease ? -step : step);
        double bounded = Math.max(min, Math.min(this == MAX ? limit : max, target));
        if (value instanceof Integer) return (int) bounded;
        return Math.round(bounded * 1000) / 1000.0;
    }
}
