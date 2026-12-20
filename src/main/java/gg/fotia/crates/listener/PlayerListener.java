package gg.fotia.crates.listener;

import gg.fotia.crates.FotiaCrates;
import io.papermc.paper.event.player.PlayerTrackEntityEvent;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

public class PlayerListener implements Listener {

    private final FotiaCrates plugin;

    public PlayerListener(FotiaCrates plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTrackDisplay(PlayerTrackEntityEvent event) {
        if (event.getEntity() instanceof Display) {
            plugin.getAnimationManager().rotations().onTrack(event.getPlayer(), event.getEntity().getEntityId());
        }
    }

    @EventHandler
    public void onPlayerJoin(PlayerJoinEvent event) {
        plugin.getKeyDistributionManager().registerPlayer(event.getPlayer());
        plugin.getAsyncPlayerDataManager().loadPlayer(event.getPlayer().getUniqueId());
        // 延迟检查待领取奖励，避免登录时消息被淹没
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            plugin.getPendingRewardManager().onPlayerJoin(event.getPlayer());
        }, 40L); // 2秒后检查
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(org.bukkit.event.player.PlayerTeleportEvent event) {
        Player player = event.getPlayer();
        if (plugin.getAnimationManager().getAnimation(player) instanceof gg.fotia.crates.animation.WorldDrawAnimation) {
            plugin.getAnimationManager().cancelAnimation(player);
        }
        plugin.getCratePresentationManager().models().cancelPersonal(player.getUniqueId());
        plugin.getCratePresentationManager().cancelWorldDraw(player.getUniqueId());
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        plugin.getAnimationManager().cancelAnimation(event.getPlayer());
        plugin.getCratePresentationManager().models().cancelPersonal(event.getPlayer().getUniqueId());
        plugin.getCratePresentationManager().cancel(event.getPlayer().getUniqueId());
        plugin.getGuiManager().cancelInputSession(event.getPlayer());
        plugin.getOpenSessionManager().clearInteraction(event.getPlayer().getUniqueId());
        plugin.getAsyncPlayerDataManager().flushAndUnload(event.getPlayer().getUniqueId());
    }
}
