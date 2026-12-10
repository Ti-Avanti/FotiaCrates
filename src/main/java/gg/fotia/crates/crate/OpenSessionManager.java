package gg.fotia.crates.crate;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class OpenSessionManager {

    private record Position(UUID world, int x, int y, int z) {}
    private final Map<UUID, Position> reserved = new HashMap<>();
    private record Occupancy(boolean exclusive, int count) {}
    private final Map<Position, Occupancy> occupied = new HashMap<>();
    private final Set<UUID> activePlayers = new HashSet<>();
    private final Map<UUID, Long> lastInteractions = new HashMap<>();

    public boolean tryBegin(UUID playerId) {
        return activePlayers.add(playerId);
    }

    // 在预扣钥匙、提交异步支付之前占用位置，失败和发奖都走同一个释放入口。
    public boolean reserve(UUID playerId, UUID world, int x, int y, int z) {
        return reserve(playerId, world, x, y, z, true);
    }

    public boolean reserve(UUID playerId, UUID world, int x, int y, int z, boolean exclusive) {
        Position position = new Position(world, x, y, z);
        Occupancy current = occupied.get(position);
        if (reserved.containsKey(playerId) || (current != null && (exclusive || current.exclusive()))) return false;
        occupied.put(position, new Occupancy(exclusive, current == null ? 1 : current.count() + 1));
        reserved.put(playerId, position);
        return true;
    }

    public void finish(UUID playerId) {
        Position position = reserved.remove(playerId);
        if (position != null) occupied.computeIfPresent(position, (key, value) ->
                value.count() == 1 ? null : new Occupancy(value.exclusive(), value.count() - 1));
        activePlayers.remove(playerId);
    }

    public boolean isActive(UUID playerId) {
        return activePlayers.contains(playerId);
    }

    public boolean tryInteract(UUID playerId, long now, long cooldownMillis) {
        Long previous = lastInteractions.get(playerId);
        if (previous != null && now - previous < cooldownMillis) {
            return false;
        }
        lastInteractions.put(playerId, now);
        return true;
    }

    public void clear(UUID playerId) {
        finish(playerId);
        lastInteractions.remove(playerId);
    }

    public void clearInteraction(UUID playerId) {
        lastInteractions.remove(playerId);
    }

    public void clear() {
        reserved.clear();
        occupied.clear();
        activePlayers.clear();
        lastInteractions.clear();
    }
}
