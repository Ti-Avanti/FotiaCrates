package gg.fotia.crates.animation;

import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Map;

/** 物品、标记、标题和分页均使用同一原点。只在本地坐标中移动，避免世界坐标传送覆盖各客户端朝向。 */
final class WorldDrawPlane {
    private final Map<TextDisplay, Transformation> labels = new HashMap<>();
    private double x, y, fromX, fromY, targetX, targetY;
    private int moveTick = 8;

    double x() { return x; }
    double y() { return y; }

    void moveTo(double nextX, double nextY) {
        fromX = x;
        fromY = y;
        targetX = nextX;
        targetY = nextY;
        moveTick = 0;
    }

    void settle() {
        x = targetX;
        y = targetY;
        moveTick = 8;
    }

    void advance() {
        if (moveTick >= 8) return;
        double t = WorldDrawMotion.ease(++moveTick / 8.0);
        x = fromX + (targetX - fromX) * t;
        y = fromY + (targetY - fromY) * t;
        labels.forEach(this::apply);
    }

    void forget(Display display) {
        if (display instanceof TextDisplay text) labels.remove(text);
    }

    void text(TextDisplay display, Transformation local) {
        labels.put(display, local);
        apply(display, local);
    }

    private void apply(TextDisplay display, Transformation local) {
        Vector3f translation = new Vector3f(local.getTranslation()).add((float) x, (float) y, 0);
        display.setTransformation(new Transformation(translation, local.getLeftRotation(),
                local.getScale(), local.getRightRotation()));
        display.setInterpolationDelay(0);
    }

    void item(ItemDisplay display, double localX, double localY, double depth, double size, double yaw, boolean snap) {
        int duration = snap ? 0 : 1;
        if (display.getInterpolationDuration() != duration) display.setInterpolationDuration(duration);
        display.setTransformation(new Transformation(
                new Vector3f((float) (x + localX), (float) (y + localY), (float) -depth),
                new Quaternionf().rotateY((float) yaw), new Vector3f((float) Math.max(.001, size)), new Quaternionf()));
        display.setInterpolationDelay(0);
    }
}
