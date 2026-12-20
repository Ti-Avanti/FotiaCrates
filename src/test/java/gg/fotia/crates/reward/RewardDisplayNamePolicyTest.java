package gg.fotia.crates.reward;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RewardDisplayNamePolicyTest {

    @Test
    void repairsOldIconNamesWithoutChangingExplicitOrCustomStyles() {
        Component vanilla = Component.translatable("item.minecraft.diamond");
        Component italic = vanilla.decoration(TextDecoration.ITALIC, true);
        Component upright = vanilla.decoration(TextDecoration.ITALIC, false);
        Component custom = Component.translatable("item.custom.gem");
        assertEquals(upright, RewardDisplayNamePolicy.forIcon(vanilla));
        assertEquals(upright, RewardDisplayNamePolicy.forIcon(upright));
        assertEquals(italic, RewardDisplayNamePolicy.forIcon(italic));
        assertEquals(custom, RewardDisplayNamePolicy.forIcon(custom));
        assertNull(RewardDisplayNamePolicy.forIcon(null));
    }

    @Test
    void keepsItemNameWhileAutomaticSyncIsEnabled() {
        assertNull(RewardDisplayNamePolicy.manualOverride("<!i><gold>666金币", true));
    }

    @Test
    void appliesEditedNameAfterAutomaticSyncIsDisabled() {
        assertEquals("<!i><gold>666金币",
                RewardDisplayNamePolicy.manualOverride("<!i><gold>666金币", false));
    }
}
