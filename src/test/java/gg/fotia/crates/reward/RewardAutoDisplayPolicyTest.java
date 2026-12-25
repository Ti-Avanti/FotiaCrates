package gg.fotia.crates.reward;

import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RewardAutoDisplayPolicyTest {

    @Test
    void respectsGlobalAndManualOverrideFlags() {
        assertTrue(RewardAutoDisplayPolicy.shouldApply(true, true, true, true));
        assertFalse(RewardAutoDisplayPolicy.shouldApply(false, true, true, true));
        assertFalse(RewardAutoDisplayPolicy.shouldApply(true, false, true, true));
        assertFalse(RewardAutoDisplayPolicy.shouldApply(true, true, true, false));
        assertTrue(RewardAutoDisplayPolicy.shouldApply(true, true, false, false));
    }

    @Test
    void restoresOldAutoIconCountWithoutChangingStoredIconOrPrize() {
        YamlConfiguration reward = new YamlConfiguration();
        ItemStack icon = new ItemStack(Material.DIAMOND);
        ItemStack prize = new ItemStack(Material.DIAMOND, 32);
        reward.set("display", icon);
        reward.set("display-auto.icon", true);

        ItemStack display = RewardAutoDisplayPolicy.restoreIconAmount(reward, icon, prize);
        assertEquals(32, display.getAmount());
        display.setAmount(2);
        assertEquals(1, icon.getAmount());
        assertEquals(32, prize.getAmount());
    }

    @Test
    void preservesManualIconsAndOnlyRepairsMatchingSerializedStacks() {
        YamlConfiguration reward = new YamlConfiguration();
        ItemStack icon = new ItemStack(Material.DIAMOND);
        ItemStack prize = new ItemStack(Material.DIAMOND, 32);
        reward.set("display", icon);
        assertSame(icon, RewardAutoDisplayPolicy.restoreIconAmount(reward, icon, prize));
        reward.set("display-auto.icon", false);
        assertSame(icon, RewardAutoDisplayPolicy.restoreIconAmount(reward, icon, prize));
        reward.set("display-auto.icon", true);
        assertSame(icon, RewardAutoDisplayPolicy.restoreIconAmount(reward, icon, null));
        assertSame(icon, RewardAutoDisplayPolicy.restoreIconAmount(reward, icon, new ItemStack(Material.EMERALD, 7)));
        reward.createSection("display").set("material", "DIAMOND");
        assertSame(icon, RewardAutoDisplayPolicy.restoreIconAmount(reward, icon, prize));
    }

    @Test
    void formatsMaterialFallbackName() {
        assertEquals("Diamond Sword", RewardAutoDisplayPolicy.fallbackName(Material.DIAMOND_SWORD));
        assertEquals("Glowstone Dust", RewardAutoDisplayPolicy.fallbackName(Material.GLOWSTONE_DUST));
    }
}
