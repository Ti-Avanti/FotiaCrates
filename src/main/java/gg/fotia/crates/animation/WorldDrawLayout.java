package gg.fotia.crates.animation;

import org.bukkit.Location;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 多人按加入顺序在各自的观看平面居中排列。固定朝向模式沿用首位玩家的方向。 */
final class WorldDrawLayout {
    private record Group(WorldDrawFacing initial, double spacing, List<WorldDrawScene> scenes) {
        void arrange() {
            for (int i = 0; i < scenes.size(); i++) {
                int columns = Math.min(3, scenes.size() - i / 3 * 3);
                scenes.get(i).moveTo((i % 3 - (columns - 1) * .5) * spacing, i / 3 * 4.3);
            }
        }
    }

    private final Map<Location, Group> groups = new HashMap<>();

    WorldDrawFacing join(Location block, WorldDrawScene scene, WorldDrawFacing initial, double spacing) {
        Group group = groups.computeIfAbsent(block, k -> new Group(initial, spacing, new ArrayList<>()));
        group.scenes().add(scene);
        group.arrange();
        return group.initial();
    }

    void leave(Location block, WorldDrawScene scene) {
        Group group = groups.get(block);
        if (group == null || !group.scenes().remove(scene)) return;
        if (group.scenes().isEmpty()) groups.remove(block);
        else group.arrange();
    }
}
