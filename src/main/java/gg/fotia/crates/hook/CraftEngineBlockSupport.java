package gg.fotia.crates.hook;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.crate.CraftEngineSettings;
import gg.fotia.crates.crate.CraftEngineTarget;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.bukkit.api.CraftEngineFurniture;
import net.momirealms.craftengine.bukkit.api.CraftEngineItems;
import net.momirealms.craftengine.bukkit.entity.furniture.BukkitFurniture;
import net.momirealms.craftengine.bukkit.plugin.BukkitCraftEngine;
import net.momirealms.craftengine.core.item.ItemDefinition;
import net.momirealms.craftengine.core.item.behavior.BlockItem;
import net.momirealms.craftengine.core.item.behavior.FurnitureItem;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public final class CraftEngineBlockSupport implements CraftEngineAccess {
    private final FotiaCrates plugin;
    private final CraftEngineLids lids;

    public CraftEngineBlockSupport(FotiaCrates plugin) {
        this.plugin = plugin;
        this.lids = new CraftEngineLids(plugin);
    }

    @Override
    public boolean isReady() {
        return plugin.getServer().getPluginManager().isPluginEnabled("CraftEngine")
                && !BukkitCraftEngine.instance().isReloading();
    }

    private ItemIds identify(ItemDefinition item) {
        if (item == null || item.behavior() == null) return null;
        BlockItem block = item.behavior().getFirst(BlockItem.class);
        if (block != null && CraftEngineBlocks.byId(block.block()) != null) {
            return new ItemIds(block.block().toString(), item.id().toString());
        }
        FurnitureItem furniture = item.behavior().getFirst(FurnitureItem.class);
        if (furniture != null && CraftEngineFurniture.byId(furniture.furniture()) != null) {
            return new ItemIds(furniture.furniture().toString(), item.id().toString());
        }
        return null;
    }

    @Override
    public boolean isCustomItem(ItemStack item) {
        return item != null && !item.getType().isAir() && isReady() && CraftEngineItems.byItemStack(item) != null;
    }

    @Override
    public ItemIds identify(ItemStack item) {
        if (item == null || item.getType().isAir() || !isReady()) return null;
        return identify(CraftEngineItems.byItemStack(item));
    }

    @Override
    public ItemStack build(CraftEngineSettings settings) {
        if (!isReady()) return null;
        var definition = CraftEngineItems.byId(settings.itemId());
        ItemIds ids = identify(definition);
        if (ids == null || (!settings.id().isEmpty() && !settings.id().equals(ids.id()))) return null;
        return definition.buildBukkitItem();
    }

    @Override
    public boolean isCustomBlockItem(ItemStack item) { return identify(item) != null; }

    @Override
    public boolean isCustomBlock(Block block) {
        return isReady() && CraftEngineBlocks.isCustomBlock(block);
    }

    @Override
    public CraftEngineTarget blockAt(Location location) {
        if (!isReady()) return null;
        var state = CraftEngineBlocks.getCustomBlockState(location.getBlock());
        if (state == null || state.isEmpty()) return null;
        return new CraftEngineTarget(state.owner().value().id().toString(), null);
    }

    static Target furniture(BukkitFurniture furniture) {
        var entity = furniture.bukkitEntity();
        return new Target(entity.getLocation().getBlock().getLocation(),
                new CraftEngineTarget(furniture.config.id().toString(), entity.getUniqueId()));
    }

    @Override
    public Target furnitureInSight(Player player) {
        if (!isReady()) return null;
        BukkitFurniture hit = CraftEngineFurniture.rayTrace(player, 5);
        return hit == null ? null : furniture(hit);
    }

    @Override
    public boolean matches(Location location, CraftEngineTarget target) {
        if (!isReady()) return false;
        if (target.entityId() == null) return target.equals(blockAt(location));
        var entity = location.getWorld().getEntity(target.entityId());
        if (entity == null || !entity.isValid()) return false;
        BukkitFurniture loaded = CraftEngineFurniture.getLoadedFurnitureByMetaEntity(entity);
        if (loaded == null) return false;
        Target actual = furniture(loaded);
        return actual.identity().equals(target) && actual.location().equals(location.getBlock().getLocation());
    }

    @Override
    public void open(Location location, CraftEngineSettings settings) {
        open(location, settings, false);
    }

    @Override
    public void openUntilClosed(Location location, CraftEngineSettings settings) {
        open(location, settings, true);
    }

    private void open(Location location, CraftEngineSettings settings, boolean hold) {
        if (settings.property().isEmpty()) return;
        var placed = plugin.getCrateManager().getLocationAt(location);
        if (placed != null && placed.getTarget() != null && placed.getTarget().entityId() == null
                && plugin.getCrateManager().matchesPlacedCrate(location, placed)) {
            lids.open(blockPosition(location), placed.getTarget().id(), settings, hold);
        }
    }

    @Override
    public void restore(Location location, CraftEngineTarget target, CraftEngineSettings settings) {
        if (target.entityId() == null && !settings.property().isEmpty() && settings.accepts(target) && isReady()) {
            lids.restore(blockPosition(location), target.id(), settings);
        }
    }

    @Override
    public void close(Location location) { lids.close(blockPosition(location)); }

    private static Location blockPosition(Location location) {
        return new Location(location.getWorld(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    @Override
    public void closeAll() { lids.closeAll(); }
}
