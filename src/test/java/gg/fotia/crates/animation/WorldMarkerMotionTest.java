package gg.fotia.crates.animation;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorldMarkerMotionTest {
    private final WorldDrawMotion time = WorldDrawMotion.plan(6, 5, 1, false);
    private final WorldMarkerSettings defaults = WorldDrawSettings.DEFAULT.markers();

    @Test
    void arrowsEnterBounceLockAndLeaveWithinTheExistingResultPage() {
        var motion = new WorldMarkerMotion(time, 1);
        var p = defaults.pointer();
        double resting = motion.pointer(20, p).distance();
        assertTrue(motion.pointer(0, p).distance() > resting);
        motion.beat(21);
        assertEquals(resting - .12, motion.pointer(21, p).distance(), 1e-6);
        assertEquals(resting, motion.pointer(26, p).distance(), 1e-6);
        var locked = motion.pointer(time.reveal(), p);
        assertEquals(resting - .22, locked.distance(), 1e-6);
        assertEquals(1.4, locked.size(), 1e-6);
        assertTrue(motion.pointer(time.reveal() + 6, p).distance() > resting);
        assertTrue(WorldMarkerMotion.FADE_TICKS <= WorldDrawMotion.plan(3, .5, 1, true).pageTicks());
    }

    @Test
    void slowPrizesPulseAtTheCenterRatherThanHalfwayBetweenSlots() {
        int beats = 0;
        for (int tick = 0; tick <= time.reveal(); tick++) {
            if (!time.crossesCenter(tick)) continue;
            beats++;
            double item = Math.rint(time.remaining(tick));
            double distance = Math.abs(time.remaining(tick) - item);
            assertTrue(distance <= Math.abs(time.remaining(tick - 1) - item));
            assertTrue(distance <= Math.abs(time.remaining(tick + 1) - item));
        }
        assertEquals(time.steps() - 1, beats);
    }

    @Test
    void ringSlowsWithTheReelAndBurstsAfterLock() {
        var motion = new WorldMarkerMotion(time, 2);
        var r = defaults.ring();
        double fast = motion.ring(20, r).angle() - motion.ring(21, r).angle();
        double slow = motion.ring(time.stop() - 2, r).angle() - motion.ring(time.stop() - 1, r).angle();
        assertTrue(fast > slow && slow > 0);
        assertEquals(motion.ring(time.stop(), r).angle(), motion.ring(time.reveal(), r).angle(), 1e-6);
        assertEquals(.85, motion.ring(time.reveal(), r).radius(), 1e-6);
        assertEquals(1.7, motion.ring(time.reveal() + 10, r).radius(), 1e-6);
    }

    @Test
    void staticModesAndCustomRarityOverrideDefaults() {
        var config = new YamlConfiguration();
        config.set("animation.world.scroll.pointer-animation.enabled", false);
        config.set("animation.world.carousel.ring-animation.enabled", false);
        config.set("animation.world.rarity-pulses.custom", 8);
        var settings = WorldDrawSettings.read(config).markers();
        assertEquals(3, settings.pulsesFor("CUSTOM"));
        assertEquals(1, settings.pulsesFor("common"));
        var motion = new WorldMarkerMotion(time, 3);
        assertEquals(motion.pointer(0, settings.pointer()), motion.pointer(time.stop(), settings.pointer()));
        assertEquals(motion.ring(0, settings.ring()), motion.ring(time.stop(), settings.ring()));
    }

    @Test
    void rotationLightAndTintCanBeSwitchedIndependently() {
        var config = new YamlConfiguration();
        config.set("animation.world.carousel.ring-animation.rotate", false);
        config.set("animation.world.carousel.ring-animation.rarity-color", false);
        config.set("animation.world.scroll.pointer-animation.lock-scale", 99);
        var settings = WorldDrawSettings.read(config).markers();
        assertEquals(2, settings.pointer().lockScale());
        assertTrue(settings.ring().light());
        assertFalse(settings.ring().rarityColor());
        var frame = new WorldMarkerMotion(time, 1).ring(30, settings.ring());
        assertEquals(0, frame.angle());
        assertNotEquals(0, frame.lightAngle());
    }
}
