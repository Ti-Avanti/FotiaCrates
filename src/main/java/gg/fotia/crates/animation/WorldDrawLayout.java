package gg.fotia.crates.animation;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Map;

/** 多人按加入顺序在各自的观看平面居中排列。固定朝向模式沿用首位玩家的方向。 */
final class WorldDrawLayout {
    private static final class Group {
        private final WorldDrawFacing initial;
        private final double spacing;
        private final List<WorldDrawScene> scenes = new ArrayList<>();
        private final Set<Player> viewers = new HashSet<>();
        private int lastTick;
        private int lastRange;
        private Location lastCenter;

        Group(WorldDrawFacing initial, double spacing) {
            this.initial = initial;
            this.spacing = spacing;
        }

        // 同一宝箱同时抽奖时共享附近玩家查询。结果只在主线程的 refresh 中读取。
        Set<Player> nearby(Location center, int range) {
            int tick = Bukkit.getCurrentTick();
            if (lastCenter != null && lastRange == range && lastCenter.distanceSquared(center) == 0
                    && tick - lastTick < 5) return viewers;
            lastCenter = center;
            lastRange = range;
            lastTick = tick;
            viewers.clear();
            for (Player p : center.getWorld().getNearbyPlayers(center, range)) {
                if (p.getLocation().distanceSquared(center) <= (double) range * range) viewers.add(p);
            }
            return viewers;
        }

        void arrange() {
            for (int i = 0; i < scenes.size(); i++) {
                int columns = Math.min(3, scenes.size() - i / 3 * 3);
                scenes.get(i).moveTo((i % 3 - (columns - 1) * .5) * spacing, i / 3 * 4.3);
            }
        }
    }

    private final Map<Location, Group> groups = new HashMap<>();

    WorldDrawFacing join(Location block, WorldDrawScene scene, WorldDrawFacing initial, double spacing) {
        Group group = groups.computeIfAbsent(block, k -> new Group(initial, spacing));
        group.scenes.add(scene);
        group.lastCenter = null;
        group.arrange();
        return group.initial;
    }

    Set<Player> nearby(Location block, Location center, int range) {
        Group group = groups.get(block);
        return group == null ? Set.of() : group.nearby(center, range);
    }

    void leave(Location block, WorldDrawScene scene) {
        Group group = groups.get(block);
        if (group == null || !group.scenes.remove(scene)) return;
        if (group.scenes.isEmpty()) groups.remove(block);
        else group.arrange();
    }
}
