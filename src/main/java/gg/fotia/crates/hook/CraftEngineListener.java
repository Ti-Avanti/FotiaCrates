package gg.fotia.crates.hook;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.crate.CraftEngineTarget;
import gg.fotia.crates.crate.CrateBlockInteraction;
import gg.fotia.crates.crate.CrateBlockPlacement;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockBreakEvent;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockInteractEvent;
import net.momirealms.craftengine.bukkit.api.event.CustomBlockPlaceEvent;
import net.momirealms.craftengine.bukkit.api.event.FurnitureBreakEvent;
import net.momirealms.craftengine.bukkit.api.event.FurnitureHitEvent;
import net.momirealms.craftengine.bukkit.api.event.FurnitureInteractEvent;
import net.momirealms.craftengine.bukkit.api.event.FurniturePlaceEvent;
import net.momirealms.craftengine.core.entity.player.InteractionHand;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.world.ChunkUnloadEvent;

public final class CraftEngineListener implements Listener {
    private final FotiaCrates plugin;
    private final CrateBlockInteraction interaction;
    private final CrateBlockPlacement placement;

    public CraftEngineListener(FotiaCrates plugin, CrateBlockInteraction interaction, CrateBlockPlacement placement) {
        this.plugin = plugin;
        this.interaction = interaction;
        this.placement = placement;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void placeBlock(CustomBlockPlaceEvent event) {
        place(event, event.getPlayer(), event.hand(), event.bukkitBlock().getLocation(),
                new CraftEngineTarget(event.customBlock().id().toString(), null));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void placeFurniture(FurniturePlaceEvent event) {
        var hit = CraftEngineBlockSupport.furniture(event.furniture());
        place(event, event.getPlayer(), event.hand(), hit.location(), hit.identity());
    }

    private void place(Cancellable event, Player player, InteractionHand hand, Location location, CraftEngineTarget target) {
        var inventory = player.getInventory();
        var item = hand == InteractionHand.MAIN_HAND ? inventory.getItemInMainHand() : inventory.getItemInOffHand();
        if (!placement.validate(player, item, location, target)) {
            event.setCancelled(true);
            return;
        }
        placement.afterPlacement(player, item, location, target,
                () -> !event.isCancelled() && plugin.getCraftEngine().matches(location, target));
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void interactBlock(CustomBlockInteractEvent event) {
        Location location = event.bukkitBlock().getLocation();
        if (!interaction.isBlockCrate(location)) return;
        event.setCancelled(true);
        if (event.hand() != InteractionHand.MAIN_HAND) return;
        Action action = event.action() == CustomBlockInteractEvent.Action.LEFT_CLICK
                ? Action.LEFT_CLICK_BLOCK : Action.RIGHT_CLICK_BLOCK;
        interaction.interact(event.getPlayer(), location, action);
    }

    private boolean bound(CraftEngineAccess.Target hit) {
        var placed = plugin.getCrateManager().getLocationAt(hit.location());
        return placed != null && hit.identity().equals(placed.getTarget());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void interactFurniture(FurnitureInteractEvent event) {
        var hit = CraftEngineBlockSupport.furniture(event.furniture());
        if (!bound(hit)) return;
        event.setCancelled(true);
        if (event.hand() == InteractionHand.MAIN_HAND) {
            interaction.interact(event.getPlayer(), hit.location(), Action.RIGHT_CLICK_BLOCK);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void hitFurniture(FurnitureHitEvent event) {
        var hit = CraftEngineBlockSupport.furniture(event.furniture());
        if (!bound(hit)) return;
        event.setCancelled(true);
        interaction.interact(event.getPlayer(), hit.location(), Action.LEFT_CLICK_BLOCK);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void breakBlock(CustomBlockBreakEvent event) {
        if (!interaction.isBlockCrate(event.bukkitBlock().getLocation())) return;
        event.setCancelled(true);
        plugin.getLanguageManager().send(event.getPlayer(), "crate-break-denied");
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void breakFurniture(FurnitureBreakEvent event) {
        if (!bound(CraftEngineBlockSupport.furniture(event.furniture()))) return;
        event.setCancelled(true);
        plugin.getLanguageManager().send(event.getPlayer(), "crate-break-denied");
    }

    @EventHandler
    public void unload(ChunkUnloadEvent event) {
        var chunk = event.getChunk();
        for (var placed : plugin.getCrateManager().getCrateLocationsInChunk(
                chunk.getWorld().getName(), chunk.getX(), chunk.getZ())) {
            if (placed.getTarget() != null) plugin.getCraftEngine().close(placed.toLocation(chunk.getWorld()));
        }
    }
}
