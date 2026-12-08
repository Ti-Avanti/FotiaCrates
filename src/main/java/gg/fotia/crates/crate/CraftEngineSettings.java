package gg.fotia.crates.crate;

import org.bukkit.configuration.ConfigurationSection;

import java.util.regex.Pattern;

/** 方块或家具的注册 ID 与放置物品的 ID 可以不同。 */
public record CraftEngineSettings(String id, String itemId, String property, String open, String closed, int ticks) {
    private static final Pattern ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
    public static final CraftEngineSettings NONE = new CraftEngineSettings("", "", "", "true", "false", 20);

    public static CraftEngineSettings read(ConfigurationSection config) {
        String id = config.getString("block.craftengine-id", "").trim();
        String itemId = config.getString("block.item.craftengine-id", "").trim();
        if (itemId.isEmpty()) itemId = id;
        if (!id.isEmpty() && !ID.matcher(id).matches()) {
            throw new IllegalArgumentException("Invalid block.craftengine-id: " + id);
        }
        if (!itemId.isEmpty() && !ID.matcher(itemId).matches()) {
            throw new IllegalArgumentException("Invalid block.item.craftengine-id: " + itemId);
        }
        String path = "block.open-state.";
        return new CraftEngineSettings(id, itemId, config.getString(path + "property", "").trim(),
                config.getString(path + "open", "true"), config.getString(path + "closed", "false"),
                Math.max(1, config.getInt(path + "ticks", 20)));
    }

    public boolean accepts(CraftEngineTarget target) {
        return !configured() || (target != null && (id.isEmpty() || id.equals(target.id())));
    }

    public boolean configured() { return !itemId.isEmpty(); }
}
