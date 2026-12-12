package gg.fotia.crates.animation;

import gg.fotia.crates.FotiaCrates;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 物品共享，说明仅向瞄准它的观看者发送。提示不加入场景的公共实体列表。 */
final class WorldDrawHover {
    private static final class Target {
        final ItemDisplay item;
        final WorldPrizeLore lore;
        Transformation pose;
        private WorldPrizeLore.Panel normal, narrow;

        Target(ItemDisplay item, WorldPrizeLore lore) {
            this.item = item;
            this.lore = lore;
        }

        // 只有实际瞄准奖品时才计算文字尺寸和换行，窄版同样按需生成。
        WorldPrizeLore.Panel panel(boolean multiple, double room) {
            if (normal == null) normal = lore.panel(multiple, 200);
            if (room >= 2 * normal.halfWidth()) return normal;
            if (narrow == null) narrow = lore.panel(multiple, 76);
            return narrow;
        }
    }
    private record Visible(TextDisplay display, WorldPrizeLore.Panel panel, double offset, double scale) {}
    private final FotiaCrates plugin;
    private final Location center;
    private final WorldDrawAudience audience;
    private final List<Target> targets = new ArrayList<>();
    private final Map<Player, Visible> visible = new HashMap<>();
    private boolean hasLore, multiple;

    WorldDrawHover(FotiaCrates plugin, Location center, WorldDrawAudience audience) {
        this.plugin = plugin;
        this.center = center;
        this.audience = audience;
    }

    void track(ItemDisplay item, WorldPrizeLore lore, boolean multiple) {
        // 无说明的物品也参与命中，避免误选后方奖品。
        this.multiple = multiple;
        targets.add(new Target(item, lore));
        hasLore |= lore != null;
    }

    void update() {
        if (!hasLore) return;
        visible.entrySet().removeIf(entry -> {
            if (audience.facing(entry.getKey().getUniqueId()) != null) return false;
            entry.getValue().display().remove();
            return true;
        });
        // 每件物品只读取一次当前变换，包含并发移位、浮动和揭晓缩放。
        for (Target target : targets) target.pose = target.item.getTransformation();
        audience.forEach((viewer, facing) -> {
            if (!viewer.isOnline() || viewer.getWorld() != center.getWorld() || facing == null) {
                hide(viewer);
                return;
            }
            Location eye = viewer.getEyeLocation();
            Vector ray = eye.getDirection();
            double yaw = Math.toRadians(eye.getYaw());
            Vector right = new Vector(-Math.cos(yaw), 0, -Math.sin(yaw));
            Vector origin = center.toVector().subtract(eye.toVector());
            double nearest = Double.POSITIVE_INFINITY, edge = Double.NEGATIVE_INFINITY;
            Target hit = null;
            Vector anchor = null;
            for (Target target : targets) {
                var pose = target.pose;
                var p = pose.getTranslation();
                Vector point = facing.offset(p.x, p.y, -p.z);
                double radius = Math.max(.17, pose.getScale().x * .46);
                point.add(origin);
                // 发光轮廓即使被文字遮住也会绘制。按透视投影留出最右侧奖品的空间。
                double forward = point.dot(ray);
                if (forward > 0) {
                    edge = Math.max(edge, (right.dot(point) + radius * 1.12) / Math.max(.1, forward - radius * .25));
                }
                double distance = hitDistance(point, ray, radius);
                if (distance < nearest) {
                    nearest = distance;
                    hit = target;
                    anchor = point;
                }
            }
            if (hit == null || hit.lore == null || center.getWorld().rayTraceBlocks(
                    eye, ray, nearest, FluidCollisionMode.NEVER, true) != null) {
                hide(viewer);
                return;
            }
            // 客户端不发送视场角。按常用视野估算剩余宽度，空间紧张时优先换行。
            double forward = anchor.dot(ray);
            double left = edge * forward + .10;
            double room = Math.max(.5, forward * 1.06 - left);
            var panel = hit.panel(multiple, room);
            double fit = Math.max(.68, Math.min(1, room / Math.max(.01, 2 * panel.halfWidth())));
            double depth = multiple ? .75 : 1;
            double offset = left - right.dot(anchor);
            show(viewer, panel, eye.clone().add(anchor.multiply(depth)), offset * depth, fit * depth);
        });
    }

    /** 展示实体没有可用的交互碰撞箱，按客户端显示位置取射线最先命中的奖品。 */
    static double hitDistance(Vector delta, Vector unitRay, double radius) {
        double forward = delta.dot(unitRay);
        if (forward <= 0) return Double.POSITIVE_INFINITY;
        double remaining = radius * radius - (delta.lengthSquared() - forward * forward);
        return remaining < 0 ? Double.POSITIVE_INFINITY : Math.max(0, forward - Math.sqrt(remaining));
    }

    private void show(Player viewer, WorldPrizeLore.Panel panel, Location at, double offset, double scale) {
        Visible previous = visible.get(viewer);
        if (previous == null || !previous.display().isValid()) {
            TextDisplay display = at.getWorld().spawn(at, TextDisplay.class, d -> {
                d.setPersistent(false);
                d.setVisibleByDefault(false);
                d.setBillboard(Display.Billboard.CENTER);
                d.setBrightness(new Display.Brightness(15, 15));
                d.setAlignment(TextDisplay.TextAlignment.LEFT);
                d.setBackgroundColor(Color.fromARGB(225, 16, 10, 24));
                d.setShadowed(true);
                d.setTeleportDuration(2);
                d.addScoreboardTag("fotiacrates_draw");
                d.addScoreboardTag("fotiacrates_draw_lore");
                position(d, panel, offset, scale);
            });
            visible.put(viewer, new Visible(display, panel, offset, scale));
            viewer.showEntity(plugin, display);
            return;
        }
        TextDisplay display = previous.display();
        if (display.getLocation().distanceSquared(at) > .0016) display.teleport(at);
        if (previous.panel() != panel || Math.abs(previous.offset() - offset) > .04
                || Math.abs(previous.scale() - scale) > .03) {
            position(display, panel, offset, scale);
            visible.put(viewer, new Visible(display, panel, offset, scale));
        }
    }

    private void position(TextDisplay display, WorldPrizeLore.Panel panel, double offset, double scale) {
        if (display.getLineWidth() != panel.lineWidth()) display.setLineWidth(panel.lineWidth());
        if (!panel.text().equals(display.text())) display.text(panel.text());
        display.setTransformation(new Transformation(
                new Vector3f((float) (offset + panel.halfWidth() * scale),
                        (float) ((multiple ? -.25 : -1) * panel.halfHeight() * scale), 0),
                new Quaternionf(), new Vector3f((float) (panel.scale() * scale)), new Quaternionf()));
    }

    private void hide(Player viewer) {
        Visible old = visible.remove(viewer);
        if (old != null) old.display().remove();
    }

    void clear() {
        visible.values().forEach(v -> v.display().remove());
        visible.clear();
        targets.clear();
        hasLore = false;
    }
}
