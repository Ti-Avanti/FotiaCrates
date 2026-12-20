package gg.fotia.crates.reward;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RewardAutoDisplayNameResolverTest {

    @Test
    void preservesTranslatableItemNameComponentsForClientRendering() {
        Component itemName = Component.translatable("item.default.drill")
                .color(NamedTextColor.WHITE)
                .decoration(TextDecoration.ITALIC, false);

        String configuredName = RewardAutoDisplayNameResolver.toConfigName(itemName, Material.PAPER);

        assertEquals(itemName, MiniMessage.miniMessage().deserialize(configuredName));
    }

    @Test
    void vanillaNamesStayTranslatedAndUprightWhenCopiedToCustomNames() {
        assertUpright("item.minecraft.diamond", Material.DIAMOND);
        assertUpright("block.minecraft.cobblestone", Material.COBBLESTONE);
    }

    private static void assertUpright(String key, Material material) {
        Component original = Component.translatable(key);
        String saved = RewardAutoDisplayNameResolver.toConfigName(original, material);
        assertEquals(original.decoration(TextDecoration.ITALIC, false), MiniMessage.miniMessage().deserialize(saved));
    }

    @Test
    void preservesExplicitItalicsOnTranslatedNames() {
        Component named = Component.translatable("item.minecraft.diamond")
                .color(NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, true);
        String saved = RewardAutoDisplayNameResolver.toConfigName(named, Material.DIAMOND);
        assertEquals(named, MiniMessage.miniMessage().deserialize(saved));
    }

    @Test
    void onlyEnablesItemNameLookupOnSupportedMinecraftVersions() {
        assertEquals(false, RewardAutoDisplayNameResolver.supportsItemName("1.20.4"));
        assertEquals(true, RewardAutoDisplayNameResolver.supportsItemName("1.20.5"));
        assertEquals(true, RewardAutoDisplayNameResolver.supportsItemName("1.21.11"));
    }
}
