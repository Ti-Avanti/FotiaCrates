package gg.fotia.crates.crate;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CraftEngineSettingsTest {
    @Test
    void ordinaryCratesStillAcceptExistingTargets() {
        var settings = CraftEngineSettings.read(new YamlConfiguration());
        assertFalse(settings.configured());
        assertTrue(settings.accepts(null));
        assertTrue(settings.accepts(new CraftEngineTarget("test:block", null)));
    }

    @Test
    void staticBlockNeedsOnlyItsId() {
        var config = new YamlConfiguration();
        config.set("block.craftengine-id", "test:block");
        var settings = CraftEngineSettings.read(config);
        assertEquals("test:block", settings.itemId());
        assertTrue(settings.property().isEmpty());
        assertTrue(settings.accepts(new CraftEngineTarget("test:block", null)));
        assertFalse(settings.accepts(new CraftEngineTarget("test:other", null)));
        assertFalse(settings.accepts(null));
    }

    @Test
    void lidAndPlacementItemAreIndependent() {
        var config = new YamlConfiguration();
        config.set("block.craftengine-id", "test:block");
        config.set("block.item.craftengine-id", "test:placer");
        config.set("block.open-state.property", "stage");
        config.set("block.open-state.open", 2);
        config.set("block.open-state.closed", 0);
        config.set("block.open-state.ticks", -1);
        assertEquals(new CraftEngineSettings("test:block", "test:placer", "stage", "2", "0", 1),
                CraftEngineSettings.read(config));
        config.set("block.craftengine-id", "bad id");
        assertThrows(IllegalArgumentException.class, () -> CraftEngineSettings.read(config));
    }
}
