package gg.fotia.crates.animation;

import org.bukkit.Location;
import org.bukkit.util.Vector;

/** 与固定朝向展示实体使用相同的局部坐标。角度按实体旋转包的精度取整。 */
record WorldDrawFacing(int yawStep, int pitchStep) {
    private static final float STEP = 360f / 256;

    static WorldDrawFacing towards(Location center, Location eye) {
        return towards(eye.getX() - center.getX(), eye.getY() - center.getY(),
                eye.getZ() - center.getZ(), eye.getYaw());
    }

    static WorldDrawFacing towards(double dx, double dy, double dz, float eyeYaw) {
        double horizontal = Math.hypot(dx, dz);
        // 正上方或正下方没有稳定的水平方向，使用观看者的左右方向。
        double yaw = horizontal < .05 ? eyeYaw + 180 : Math.toDegrees(Math.atan2(-dx, dz));
        double pitch = -Math.toDegrees(Math.atan2(dy, horizontal));
        return new WorldDrawFacing(Math.floorMod((int) Math.round(yaw / STEP), 256),
                (int) Math.round(pitch / STEP));
    }

    float yaw() { return yawStep * STEP; }
    float pitch() { return pitchStep * STEP; }

    /** 正深度表示远离观看者。声音和粒子也沿展示平面定位。 */
    Vector offset(double x, double y, double depth) {
        double yaw = Math.toRadians(yaw()), pitch = Math.toRadians(pitch());
        double sin = Math.sin(yaw), cos = Math.cos(yaw);
        double vertical = y * Math.cos(pitch) + depth * Math.sin(pitch);
        double forward = y * Math.sin(pitch) - depth * Math.cos(pitch);
        return new Vector(cos * x - sin * forward, vertical, sin * x + cos * forward);
    }
}
