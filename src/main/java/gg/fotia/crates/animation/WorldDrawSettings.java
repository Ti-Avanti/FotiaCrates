package gg.fotia.crates.animation;

import org.bukkit.configuration.ConfigurationSection;

import java.util.Locale;

public record WorldDrawSettings(boolean shared, boolean exclusive, boolean followViewer, boolean skip, boolean showName,
                                String nameFormat, double spacing, Batch batch, int range, double height, double resultSeconds,
                                double speed, double scale, Carousel carousel, Scroll scroll, WorldMarkerSettings markers, Result result,
                                Effect intro, Effect spin, Effect lock, Effect reveal, Effect pop, Effect best) {
    public record Batch(int size, double interval, boolean merge, boolean highlight, double seconds,
                        String pageFormat, String countFormat, String bestFormat) {
        static Batch read(ConfigurationSection root) {
            var b = root.getConfigurationSection("multi-open.animation");
            if (b == null) b = new org.bukkit.configuration.MemoryConfiguration();
            return new Batch(integer(b, "items-per-page", 5, 1, 6), number(b, "reveal-interval", .3, 0, 3),
                    b.getBoolean("merge-duplicates", false), b.getBoolean("highlight-best", true),
                    number(b, "highlight-duration", 3, .5, 30),
                    b.getString("page-format", "<!i><gray>第 {page}/{pages} 页"),
                    b.getString("count-format", "<!i><gold> ×{count}"),
                    b.getString("highlight-format", "<!i><gold>✦ 本次最稀有 ✦"));
        }
    }

    public record Carousel(int count, double radius, boolean ring, String color) {}
    public record Scroll(int visible, boolean down, String left, String right) {}
    public record Result(double scale, boolean glow, boolean name, boolean chance, boolean sparks, boolean hoverLore,
                         String nameFormat, String chanceFormat) {}
    public record Effect(String sound, float volume, float pitch, String particle, int count, double spread) {}

    public static final WorldDrawSettings DEFAULT = read(new org.bukkit.configuration.MemoryConfiguration());

    public static WorldDrawSettings read(ConfigurationSection config) {
        var s = config.getConfigurationSection("animation.world");
        if (s == null) s = new org.bukkit.configuration.MemoryConfiguration();
        String direction = s.getString("scroll.direction", "DOWN").trim().toUpperCase(Locale.ROOT);
        if (!direction.equals("DOWN") && !direction.equals("UP")) {
            throw new IllegalArgumentException("animation.world.scroll.direction must be UP or DOWN");
        }
        boolean shared = s.getBoolean("public", true);
        // 旧版私人宝箱允许并发。首次在编辑器切换公开时会保存独占选项。
        return new WorldDrawSettings(shared, s.getBoolean("exclusive", shared), s.getBoolean("follow-viewer", true),
                s.getBoolean("skip.enabled", true),
                s.getBoolean("show-player-name", true), s.getString("player-name-format", "<!i><gold>{player} 正在抽奖"),
                number(s, "display-spacing", 4, 2, 12), Batch.read(config), integer(s, "view-distance", 32, 4, 96),
                number(s, "height", 2.1, 0.5, 12), number(s, "result-duration", 5, 0.5, 30),
                number(s, "speed", 1, 0.2, 3), number(s, "scale", 1, 0.25, 3),
                new Carousel(integer(s, "carousel.item-count", 10, 4, 20), number(s, "carousel.radius", 1.6, 0.6, 4),
                        s.getBoolean("carousel.show-ring", true), s.getString("carousel.ring-color", "#FFFFFF")),
                new Scroll(integer(s, "scroll.visible-items", 3, 2, 7), direction.equals("DOWN"),
                        s.getString("scroll.left-arrow", "<!i><gold>▶"), s.getString("scroll.right-arrow", "<!i><gold>◀")),
                WorldMarkerSettings.read(s),
                new Result(number(s, "result.scale", 1.55, 0.3, 4), s.getBoolean("result.glow", true),
                        s.getBoolean("result.show-name", true), s.getBoolean("result.show-chance", true), s.getBoolean("result.rarity-sparks", true),
                        s.getBoolean("result.hover-lore", true), s.getString("result.name-format", "<!i>{reward}"),
                        s.getString("result.chance-format", "<!i><yellow>{chance}")),
                effect(s, "intro", "block.beacon.activate", 1.4, "END_ROD", 12, 0.32),
                effect(s, "spin", "block.note_block.hat", 1.45, "", 0, 0.08),
                effect(s, "lock", "block.amethyst_block.chime", 1.2, "END_ROD", 6, 0.24),
                effect(s, "reveal", "entity.player.levelup", 1.1, "FIREWORK", 26, 0.42),
                effect(s, "pop", "block.note_block.bell", 1.25, "", 0, .1),
                effect(s, "best", "ui.toast.challenge_complete", 1.4, "FIREWORK", 35, .5));
    }

    private static Effect effect(ConfigurationSection s, String stage, String sound, double pitch,
                                 String particle, int count, double spread) {
        String p = "effects." + stage + ".";
        return new Effect(s.getString(p + "sound", sound).trim(), (float) number(s, p + "volume", .65, 0, 2),
                (float) number(s, p + "pitch", pitch, .5, 2), s.getString(p + "particle", particle).trim(),
                integer(s, p + "count", count, 0, 100), number(s, p + "spread", spread, 0, 3));
    }

    static double number(ConfigurationSection s, String key, double fallback, double min, double max) {
        double v = s.getDouble(key, fallback);
        return Double.isFinite(v) ? Math.max(min, Math.min(max, v)) : fallback;
    }

    private static int integer(ConfigurationSection s, String key, int fallback, int min, int max) {
        return Math.max(min, Math.min(max, s.getInt(key, fallback)));
    }
}
