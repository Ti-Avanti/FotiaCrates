package gg.fotia.crates.reward;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

import java.util.Locale;

public final class RewardAutoDisplayPolicy {

    private RewardAutoDisplayPolicy() {
    }

    public static boolean shouldApply(boolean enabled, boolean fieldEnabled, boolean onlyWhenNotCustomized, boolean rewardAutoFlag) {
        if (!enabled || !fieldEnabled) {
            return false;
        }
        return !onlyWhenNotCustomized || rewardAutoFlag;
    }

    // 旧编辑器将自动图标数量固定为 1。仅修正显示副本，保留手动图标和原始奖励。
    public static ItemStack restoreIconAmount(ConfigurationSection section, ItemStack icon, ItemStack firstItem) {
        if (icon == null || icon.getAmount() != 1 || firstItem == null || firstItem.getAmount() <= 1
                || icon.getType() != firstItem.getType() || !section.getBoolean("display-auto.icon", false)
                || !section.isItemStack("display")) {
            return icon;
        }
        ItemStack corrected = icon.clone();
        corrected.setAmount(firstItem.getAmount());
        return corrected;
    }

    public static String fallbackName(Material material) {
        if (material == null) {
            return "";
        }
        String[] words = material.name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder result = new StringBuilder();
        for (String word : words) {
            if (word.isEmpty()) {
                continue;
            }
            if (!result.isEmpty()) {
                result.append(' ');
            }
            result.append(Character.toUpperCase(word.charAt(0)))
                    .append(word.substring(1));
        }
        return result.toString();
    }
}
