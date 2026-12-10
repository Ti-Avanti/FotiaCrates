package gg.fotia.crates.hook;

import gg.fotia.crates.crate.CraftEngineSettings;
import gg.fotia.crates.crate.CraftEngineTarget;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/** 未安装 CraftEngine 的服务器只加载这个接口。 */
public interface CraftEngineAccess extends CustomBlockSupport {
    CraftEngineAccess NONE = new CraftEngineAccess() {};

    record ItemIds(String id, String itemId) {}
    record Target(Location location, CraftEngineTarget identity) {}

    default boolean isCustomItem(ItemStack item) { return false; }
    default ItemIds identify(ItemStack item) { return null; }
    default ItemStack build(CraftEngineSettings settings) { return null; }
    default CraftEngineTarget blockAt(Location location) { return null; }
    default Target furnitureInSight(Player player) { return null; }
    default Target inSight(Player player) {
        Target furniture = furnitureInSight(player);
        if (furniture != null) return furniture;
        var block = player.getTargetBlockExact(5);
        if (block == null || block.getType().isAir()) return null;
        return new Target(block.getLocation(), blockAt(block.getLocation()));
    }

    default boolean matches(Location location, CraftEngineTarget target) { return false; }
    default void open(Location location, CraftEngineSettings settings) {}
    default void openUntilClosed(Location location, CraftEngineSettings settings) {}
    default void restore(Location location, CraftEngineTarget target, CraftEngineSettings settings) {}
    default void close(Location location) {}
    default void closeAll() {}
}
