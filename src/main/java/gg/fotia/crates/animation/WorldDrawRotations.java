package gg.fotia.crates.animation;

import com.github.retrooper.packetevents.PacketEvents;
import com.github.retrooper.packetevents.event.PacketListenerAbstract;
import com.github.retrooper.packetevents.event.PacketListenerPriority;
import com.github.retrooper.packetevents.event.PacketSendEvent;
import com.github.retrooper.packetevents.protocol.packettype.PacketType.Play.Server;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityPositionSync;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerEntityTeleport;
import com.github.retrooper.packetevents.wrapper.play.server.WrapperPlayServerSpawnEntity;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 原版会定期校正静止实体的位置和朝向。只替换本插件展示实体的角度，保留位置及运动数据。 */
public final class WorldDrawRotations extends PacketListenerAbstract {
    private final Map<Integer, WorldDrawAudience> scenes = new ConcurrentHashMap<>();

    WorldDrawRotations() { super(PacketListenerPriority.HIGH); }

    void register() {
        PacketEvents.getAPI().getEventManager().registerListener(this);
    }

    void close() {
        PacketEvents.getAPI().getEventManager().unregisterListener(this);
        scenes.clear();
    }

    void track(int id, WorldDrawAudience audience) { scenes.put(id, audience); }
    void forget(int id) { scenes.remove(id); }

    public void onTrack(Player player, int entityId) {
        var scene = scenes.get(entityId);
        if (scene != null) scene.syncAfterSpawn(player, entityId);
    }

    private WorldDrawFacing facing(int id, UUID viewer) {
        var scene = scenes.get(id);
        return scene == null || viewer == null ? null : scene.facing(viewer);
    }

    // 网络线程仅访问按 UUID 保存的角度快照，不读取玩家或世界状态。
    @Override
    public void onPacketSend(PacketSendEvent event) {
        if (scenes.isEmpty() || event.isCancelled()) return;
        var type = event.getPacketType();
        if (type == Server.ENTITY_POSITION_SYNC) {
            var packet = new WrapperPlayServerEntityPositionSync(event);
            var angle = facing(packet.getId(), event.getUser().getUUID());
            if (angle == null) return;
            // setValues 同时更新旧版位置数据和 26.3 单独编码的旋转字段。
            var values = packet.getValues();
            values.setYaw(angle.yaw());
            values.setPitch(angle.pitch());
            packet.setValues(values);
        } else if (type == Server.ENTITY_TELEPORT) {
            var packet = new WrapperPlayServerEntityTeleport(event);
            var angle = facing(packet.getEntityId(), event.getUser().getUUID());
            if (angle == null) return;
            packet.setYaw(angle.yaw());
            packet.setPitch(angle.pitch());
        } else if (type == Server.SPAWN_ENTITY) {
            var packet = new WrapperPlayServerSpawnEntity(event);
            var angle = facing(packet.getEntityId(), event.getUser().getUUID());
            if (angle == null) return;
            packet.setYaw(angle.yaw());
            packet.setPitch(angle.pitch());
        } else return;
        event.markForReEncode(true);
    }
}
