package gg.fotia.crates.hook;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.crate.CraftEngineSettings;
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks;
import net.momirealms.craftengine.core.block.ImmutableBlockState;
import net.momirealms.craftengine.core.block.property.Property;
import org.bukkit.Location;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** 同一位置再次开启时延长展示，关盖前重新读取方块，保留朝向等其他属性。 */
final class CraftEngineLids {
    private record OpenLid(String id, CraftEngineSettings settings, BukkitTask task) {}

    private final FotiaCrates plugin;
    private final Map<Location, OpenLid> active = new HashMap<>();
    private final Set<String> warned = new HashSet<>();

    CraftEngineLids(FotiaCrates plugin) { this.plugin = plugin; }

    void open(Location location, String id, CraftEngineSettings settings, boolean hold) {
        if (!set(location, id, settings, true)) return;
        var task = hold ? null : plugin.getServer().getScheduler().runTaskLater(plugin, () -> close(location), settings.ticks());
        var previous = active.put(location, new OpenLid(id, settings, task));
        if (previous != null && previous.task() != null) previous.task().cancel();
    }

    void restore(Location location, String id, CraftEngineSettings settings) {
        if (!active.containsKey(location)) set(location, id, settings, false);
    }

    void close(Location location) {
        OpenLid lid = active.remove(location);
        if (lid == null) return;
        if (lid.task() != null) lid.task().cancel();
        set(location, lid.id(), lid.settings(), false);
    }

    void closeAll() {
        List.copyOf(active.keySet()).forEach(this::close);
        warned.clear();
    }

    private boolean set(Location location, String id, CraftEngineSettings settings, boolean open) {
        if (!location.getWorld().isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) return false;
        try {
            var block = location.getBlock();
            var state = CraftEngineBlocks.getCustomBlockState(block);
            if (state == null || state.isEmpty() || !state.owner().value().id().toString().equals(id)) return false;
            Property<?> property = state.owner().value().getProperty(settings.property());
            var next = change(state, property, settings, open);
            if (next != state) block.setBlockData(CraftEngineBlocks.getBukkitBlockData(next), false);
            return true;
        } catch (RuntimeException | LinkageError error) {
            if (warned.add(id)) plugin.getLogger().warning("Invalid block.open-state for " + id + ": " + error.getMessage());
            return false;
        }
    }

    private static <T extends Comparable<T>> ImmutableBlockState change(ImmutableBlockState state, Property<T> property,
                                                                       CraftEngineSettings settings, boolean open) {
        if (property == null) throw new IllegalArgumentException("Unknown property " + settings.property());
        T up = property.optional(settings.open()).orElseThrow(() -> new IllegalArgumentException(settings.open()));
        T down = property.optional(settings.closed()).orElseThrow(() -> new IllegalArgumentException(settings.closed()));
        return state.with(property, open ? up : down);
    }
}
