package gg.fotia.crates.animation;

import gg.fotia.crates.util.MessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 所有标记复用原有展示实体。以相机朝向为平面，侧面观看时指针也始终指向中央。 */
final class WorldDrawMarkers {
    private final WorldDrawScene scene;
    private final WorldDrawSettings settings;
    private final WorldDrawMotion time;
    private final WorldMarkerMotion motion;
    private final Color prize;
    private final int pulses;
    private final boolean carousel;
    private final TextDisplay[] arrows = new TextDisplay[2];
    private WorldDrawRing ring;
    private boolean finished;
    private int lastPulse;

    WorldDrawMarkers(WorldDrawScene scene, WorldDrawSettings settings, WorldDrawMotion time,
                     boolean carousel, Color prize, String rarity) {
        this.scene = scene;
        this.settings = settings;
        this.time = time;
        this.carousel = carousel;
        this.prize = prize;
        pulses = settings.markers().pulsesFor(rarity);
        motion = new WorldMarkerMotion(time, pulses);
        if (carousel) {
            if (!settings.carousel().ring()) {
                finished = true;
                return;
            }
            ring = new WorldDrawRing(scene, settings, prize);
        } else {
            String[] symbols = {settings.scroll().left(), settings.scroll().right()};
            for (int i = 0; i < symbols.length; i++) {
                if (!symbols[i].isBlank()) arrows[i] = scene.marker(MessageUtil.parse(symbols[i]), true, false);
            }
        }
        draw(0);
    }

    void tick(int tick, boolean crossed) {
        if (finished || !enabled()) return;
        // 匀速和减速阶段由客户端插值补间，减少多人同时开箱时的圆环同步量。
        if (carousel && tick >= time.start() && tick < time.stop() && (tick & 1) != 0) return;
        if (crossed) motion.beat(tick);
        int phase = (tick - time.stop()) * pulses / (time.reveal() - time.stop());
        if (phase > lastPulse && phase < pulses && settings.result().sparks()) {
            lastPulse = phase;
            scene.sparks(0, 0, settings.scale(), prize, 8);
        }
        draw(tick);
    }

    void reveal(int age) {
        if (finished) return;
        if (!enabled() || (!carousel && !settings.markers().pointer().burst()) || age >= WorldMarkerMotion.FADE_TICKS) {
            scene.removeMarkers();
            finished = true;
            return;
        }
        draw(time.reveal() + age);
    }

    private boolean enabled() {
        return carousel ? settings.markers().ring().enabled() : settings.markers().pointer().enabled();
    }

    private void draw(int tick) {
        double fade = WorldMarkerMotion.fade(tick - time.reveal());
        // 原版对极低的文字透明度有特殊处理，在阈值前移除。
        byte opacity = (byte) Math.round(255 - 226 * fade);
        if (carousel) {
            var config = settings.markers().ring();
            ring.draw(motion.ring(tick, config), tick >= time.stop(), opacity,
                    tick >= time.start() && tick < time.stop() ? 2 : 1);
            return;
        }
        var config = settings.markers().pointer();
        var frame = motion.pointer(tick, config);
        float size = (float) (1.45 * settings.scale() * frame.size());
        for (int i = 0; i < arrows.length; i++) {
            TextDisplay arrow = arrows[i];
            if (arrow == null) continue;
            if (tick == time.stop() && config.rarityColor()) {
                arrow.text(tint(arrow.text(), TextColor.color(prize.asRGB())));
            }
            float x = (float) ((i == 0 ? -1 : 1) * settings.scale() * frame.distance());
            scene.plane().text(arrow, new Transformation(new Vector3f(x, -.12f * size, .04f),
                    new Quaternionf(), new Vector3f(size, size, 1), new Quaternionf()));
            if (fade > 0) arrow.setTextOpacity(opacity);
        }
    }

    private static Component tint(Component text, TextColor color) {
        return text.color(color).children(text.children().stream().map(child -> tint(child, color)).toList());
    }
}
