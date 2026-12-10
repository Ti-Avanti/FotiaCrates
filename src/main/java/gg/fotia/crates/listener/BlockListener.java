package gg.fotia.crates.listener;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.crate.CrateBlockInteraction;
import gg.fotia.crates.crate.CrateBlockPlacement;
import org.bukkit.Location;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

public final class BlockListener implements Listener {
    private final FotiaCrates plugin;
    private final CrateBlockInteraction interaction;
    private final CrateBlockPlacement placement;

    public BlockListener(FotiaCrates plugin, CrateBlockInteraction interaction, CrateBlockPlacement placement) {
        this.plugin = plugin;
        this.interaction = interaction;
        this.placement = placement;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        if (plugin.getCrateManager().getCrateIdFromItem(event.getItemInHand()) == null
                && !plugin.getKeyManager().isPhysicalKey(event.getItemInHand())) return;
        if (plugin.getCustomBlockSupport().isCustomBlockItem(event.getItemInHand())) return;
        Location location = event.getBlock().getLocation();
        if (!placement.validate(event.getPlayer(), event.getItemInHand(), location)) {
            event.setCancelled(true);
            return;
        }
        if (!event.canBuild()) return;
        var item = event.getItemInHand().clone();
        var placedType = event.getBlock().getType();
        placement.afterPlacement(event.getPlayer(), item, location,
                () -> !event.isCancelled() && event.canBuild()
                        && location.getBlock().getType() == placedType);
    }

    // 空手右击空气也可能被 Bukkit 预先标记为取消。
    @EventHandler(priority = EventPriority.HIGH)
    public void onSkipDraw(PlayerInteractEvent event) {
        if (event.getAction() == org.bukkit.event.block.Action.RIGHT_CLICK_AIR
                && event.getHand() == EquipmentSlot.HAND && event.getPlayer().isSneaking()
                && plugin.getCratePresentationManager().skip(event.getPlayer(), null)) event.setCancelled(true);
    }

    // 自定义方块由其专用事件处理，避免原版事件先取消导致 ItemsAdder 无法派发交互。
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND || event.getClickedBlock() == null) return;
        Location location = event.getClickedBlock().getLocation();
        var placed = plugin.getCrateManager().getLocationAt(location);
        if (placed == null || (placed.getTarget() != null && placed.getTarget().entityId() != null)
                || plugin.getCustomBlockSupport().isCustomBlock(event.getClickedBlock())) return;
        event.setCancelled(true);
        interaction.interact(event.getPlayer(), location, event.getAction());
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplosion(EntityExplodeEvent event) {
        event.blockList().removeIf(block -> interaction.isBlockCrate(block.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onExplosion(BlockExplodeEvent event) {
        event.blockList().removeIf(block -> interaction.isBlockCrate(block.getLocation()));
    }

    @EventHandler(ignoreCancelled = true)
    public void onExtend(BlockPistonExtendEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> interaction.isBlockCrate(block.getLocation()))) event.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onRetract(BlockPistonRetractEvent event) {
        if (event.getBlocks().stream().anyMatch(block -> interaction.isBlockCrate(block.getLocation()))) event.setCancelled(true);
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onBlockBreak(BlockBreakEvent event) {
        if (!interaction.isBlockCrate(event.getBlock().getLocation())) return;
        event.setCancelled(true);
        if (!plugin.getCustomBlockSupport().isCustomBlock(event.getBlock())) {
            plugin.getLanguageManager().send(event.getPlayer(), "crate-break-denied");
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteractAtEntity(PlayerInteractAtEntityEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || !(event.getRightClicked() instanceof ArmorStand stand)
                || stand.isVisible() || !stand.isMarker()) return;
        Location location = stand.getLocation().getBlock().getLocation();
        if (!interaction.isCrate(location)) return;
        event.setCancelled(true);
        interaction.interact(event.getPlayer(), location, Action.RIGHT_CLICK_BLOCK);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)
                || !(event.getEntity() instanceof ArmorStand stand)
                || stand.isVisible() || !stand.isMarker()) return;
        Location location = stand.getLocation().getBlock().getLocation();
        if (!interaction.isCrate(location)) return;
        event.setCancelled(true);
        interaction.interact(player, location, Action.LEFT_CLICK_BLOCK);
    }
}
