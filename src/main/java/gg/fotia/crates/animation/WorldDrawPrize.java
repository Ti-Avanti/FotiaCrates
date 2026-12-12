package gg.fotia.crates.animation;

import gg.fotia.crates.FotiaCrates;
import gg.fotia.crates.crate.Crate;
import gg.fotia.crates.reward.Reward;
import gg.fotia.crates.reward.RewardProbability;
import gg.fotia.crates.util.MessageUtil;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

record WorldDrawPrize(String id, int rank, ItemStack icon, String name, String chance, Color color, WorldPrizeLore lore) {
    static WorldDrawPrize of(FotiaCrates plugin, Crate crate, Reward reward, boolean winner) {
        var result = crate.getWorldDraw().result();
        ItemStack item = reward.getDisplayItem();
        if (item == null || item.getType().isAir()) item = new ItemStack(Material.CHEST);
        String rarity = plugin.getConfigManager().getRarityColor(reward.getRarity());
        if (rarity == null) rarity = "<gold>";
        if (rarity.matches("#[0-9a-fA-F]{6}|[a-zA-Z_]+")) rarity = "<" + rarity + ">";
        TextColor tint = color(MessageUtil.parse(rarity + "x"));
        Color glow = Color.fromRGB(tint == null ? 0xffba36 : tint.value());
        String name = result.name() ? result.nameFormat().replace("{rarity_color}", rarity)
                .replace("{reward}", reward.getDisplayName() == null || reward.getDisplayName().isBlank() ? reward.getId() : reward.getDisplayName()) : "";
        String chance = result.chance() && crate.isShowChance() ? result.chanceFormat().replace("{chance}",
                RewardProbability.format(RewardProbability.percentage(reward, crate.getTotalRewardWeight()))) : "";
        WorldPrizeLore lore = winner && result.hoverLore() ? WorldPrizeLore.read(reward, item, name) : null;
        return new WorldDrawPrize(reward.getId(), plugin.getConfigManager().getRarityIndex(reward.getRarity()),
                item, name, chance, glow, lore);
    }

    private static TextColor color(Component component) {
        if (component.color() != null) return component.color();
        for (Component child : component.children()) {
            TextColor found = color(child);
            if (found != null) return found;
        }
        return null;
    }

    String label(String count) {
        String title = name + count;
        return title.isEmpty() || chance.isEmpty() ? title + chance : title + "\n" + chance;
    }
}
