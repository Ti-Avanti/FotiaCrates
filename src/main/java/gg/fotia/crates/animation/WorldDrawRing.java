package gg.fotia.crates.animation;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Color;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** 两道相隔半圈的流光。缓存渐变色文字，只在色阶变化时更新文字。 */
final class WorldDrawRing {
    private static final int SEGMENTS = 16;
    private static final int LEVELS = 9;
    private final TextDisplay[] dashes = new TextDisplay[SEGMENTS];
    private final Component[] palette = new Component[LEVELS];
    private final Component[] current = new Component[SEGMENTS];
    private final Component locked;
    private final boolean flowing;
    private final float radius;
    private final WorldDrawPlane plane;

    WorldDrawRing(WorldDrawScene scene, WorldDrawSettings settings, Color prize) {
        plane = scene.plane();
        var config = settings.markers().ring();
        radius = (float) (.68 * settings.scale());
        flowing = config.enabled() && config.light();
        TextColor base = color(settings.carousel().color(), 0xffffff);
        TextColor light = color(config.lightColor(), 0xffd45a);
        for (int i = 0; i < LEVELS; i++) {
            palette[i] = dash(TextColor.lerp(i / (float) (LEVELS - 1), base, light));
        }
        locked = config.rarityColor() ? dash(TextColor.color(prize.asRGB())) : palette[0];
        for (int i = 0; i < SEGMENTS; i++) dashes[i] = scene.marker(palette[0], false, true);
    }

    private static TextColor color(String hex, int fallback) {
        TextColor value = TextColor.fromHexString(hex);
        return value == null ? TextColor.color(fallback) : value;
    }

    private static Component dash(TextColor color) {
        return Component.text("■", color).decoration(TextDecoration.ITALIC, false);
    }

    void draw(WorldMarkerMotion.Ring frame, boolean stopped, byte opacity, int duration) {
        for (int i = 0; i < SEGMENTS; i++) {
            double base = i * Math.PI * 2 / SEGMENTS;
            double angle = base + frame.angle();
            double trail = (base - frame.lightAngle()) / Math.PI;
            trail -= Math.floor(trail);
            double light = flowing && !stopped ? Math.pow(Math.max(0, 1 - trail * 1.65), 1.15) : 0;
            Component color = stopped ? locked : palette[(int) Math.round(light * (LEVELS - 1))];
            TextDisplay dash = dashes[i];
            if (current[i] != color) {
                current[i] = color;
                dash.text(color);
            }
            if (dash.getInterpolationDuration() != duration) dash.setInterpolationDuration(duration);
            if (opacity != (byte) 255) dash.setTextOpacity(opacity);
            float r = (float) (radius * frame.radius());
            float width = r * (stopped ? 1.95f : (float) (1.48 + .83 * light));
            float height = width * (stopped ? .33f : (float) (.23 + .2 * light));
            var rotation = new Quaternionf().rotateZ((float) (angle + Math.PI / 2));
            Vector3f offset = rotation.transform(new Vector3f(0, -.13f * height, 0));
            offset.add((float) Math.cos(angle) * r, (float) Math.sin(angle) * r, -.04f);
            plane.text(dash, new Transformation(offset, rotation, new Vector3f(width, height, 1), new Quaternionf()));
        }
    }
}
