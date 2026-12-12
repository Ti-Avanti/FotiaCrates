package gg.fotia.crates.animation;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityRotation;
import gg.fotia.crates.FotiaCrates;
import org.bukkit.Location;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/** 每场只创建一组实体。仅在初次跟踪或观看角度改变时向对应玩家同步。 */
final class WorldDrawAudience {
    private final FotiaCrates plugin;
    private final Location center;
    private final WorldDrawFacing initial;
    private final boolean follow;
    private final Player owner;
    private final double detailRangeSquared;
    private final Set<Display> details = new HashSet<>();
    private final Set<Player> reduced = new HashSet<>();
    private final WorldDrawRotations rotations;
    private final Set<Player> viewers = new HashSet<>();
    private final Map<UUID, WorldDrawFacing> angles = new ConcurrentHashMap<>();
    private final Map<Player, Set<Integer>> pending = new HashMap<>();

    WorldDrawAudience(FotiaCrates plugin, Location center, WorldDrawFacing initial, boolean follow, Player owner) {
        this.plugin = plugin;
        this.center = center;
        this.initial = initial;
        this.follow = follow;
        this.owner = owner;
        int range = plugin.getConfigManager().getWorldDrawDetailDistance();
        detailRangeSquared = (double) range * range;
        rotations = plugin.getAnimationManager().rotations();
    }

    void refresh(Set<Player> nearby, Collection<Display> displays) {
        viewers.removeIf(player -> {
            if (nearby.contains(player) && player.isOnline() && player.getWorld() == center.getWorld()) return false;
            reduced.remove(player);
            angles.remove(player.getUniqueId());
            pending.remove(player);
            if (player.isOnline()) displays.forEach(d -> player.hideEntity(plugin, d));
            return true;
        });
        for (Player player : nearby) {
            if (!player.isOnline() || player.getWorld() != center.getWorld()) continue;
            boolean far = detailRangeSquared > 0 && !player.equals(owner)
                    && player.getLocation().distanceSquared(center) > detailRangeSquared;
            boolean changed = far ? reduced.add(player) : reduced.remove(player);
            if (!viewers.add(player)) {
                if (changed) {
                    for (Display detail : details) {
                        if (far) player.hideEntity(plugin, detail);
                        else show(player, detail);
                    }
                }
                continue;
            }
            angles.put(player.getUniqueId(), follow ? WorldDrawFacing.towards(center, player.getEyeLocation()) : initial);
            for (Display display : displays) show(player, display);
        }
    }

    WorldDrawFacing facing(UUID viewer) { return angles.get(viewer); }

    void syncAfterSpawn(Player player, int id) {
        if (follow && viewers.contains(player)) pending.computeIfAbsent(player, p -> new HashSet<>()).add(id);
    }

    void update(Collection<Display> displays) {
        if (!follow) return;
        for (Player player : viewers) {
            if (!player.isOnline() || player.getWorld() != center.getWorld()) continue;
            var current = WorldDrawFacing.towards(center, player.getEyeLocation());
            boolean changed = !current.equals(facing(player.getUniqueId()));
            var added = pending.remove(player);
            if (!changed && added == null) continue;
            if (changed) angles.put(player.getUniqueId(), current);
            for (Display display : displays) {
                if (reduced.contains(player) && details.contains(display)) continue;
                if (changed || added.contains(display.getEntityId())) rotate(player, display, current);
            }
        }
    }

    void show(Display display, boolean detail) {
        if (detail) details.add(display);
        if (follow) rotations.track(display.getEntityId(), this);
        viewers.forEach(player -> show(player, display));
    }

    private void show(Player player, Display display) {
        if (reduced.contains(player) && details.contains(display)) return;
        player.showEntity(plugin, display);
        // 有些服务端在本刻末才建立跟踪，不能只依赖 showEntity 后立即发送的旋转。
        syncAfterSpawn(player, display.getEntityId());
        var angle = facing(player.getUniqueId());
        if (follow && !initial.equals(angle)) rotate(player, display, angle);
    }

    private static void rotate(Player player, Display display, WorldDrawFacing angle) {
        PacketEvents.getAPI().getPlayerManager().sendPacket(player,
                new WrapperPlayServerEntityRotation(display.getEntityId(), angle.yaw(), angle.pitch(), false));
    }

    void remove(Display display) {
        details.remove(display);
        if (follow) rotations.forget(display.getEntityId());
        display.remove();
    }

    void forEach(BiConsumer<Player, WorldDrawFacing> action) {
        for (Player player : viewers) action.accept(player, facing(player.getUniqueId()));
    }
}
