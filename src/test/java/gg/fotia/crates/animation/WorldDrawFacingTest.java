package gg.fotia.crates.animation;

import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WorldDrawFacingTest {
    @Test
    void eachSideSeesTheSameLeftToRightOrderAndDepth() {
        double[][] eyes = {{0, 0, -1}, {1, 0, 0}, {0, 0, 1}, {-1, 0, 0}};
        for (double[] eye : eyes) {
            var face = WorldDrawFacing.towards(eye[0], eye[1], eye[2], 0);
            Vector right = face.offset(1, 0, 0);
            Vector up = face.offset(0, 1, 0);
            Vector depth = face.offset(0, 0, 1);
            assertEquals(eye[2], right.getX(), 1e-6);
            assertEquals(-eye[0], right.getZ(), 1e-6);
            assertEquals(1, up.getY(), 1e-6);
            assertEquals(-eye[0], depth.getX(), 1e-6);
            assertEquals(-eye[2], depth.getZ(), 1e-6);
        }
    }

    @Test
    void lookingAroundWithoutMovingDoesNotRotateThePrizes() {
        assertEquals(WorldDrawFacing.towards(4, 1, 3, 0), WorldDrawFacing.towards(4, 1, 3, 150));
        var face = WorldDrawFacing.towards(4, 3, -7, 0);
        Vector normal = face.offset(0, 0, -1);
        assertTrue(normal.dot(new Vector(4, 3, -7).normalize()) > .999);
        assertEquals(5, face.offset(3, 4, 0).length(), 1e-6);
        assertEquals(0, face.offset(1, 0, 0).dot(face.offset(0, 1, 0)), 1e-6);
    }

    @Test
    void directlyAboveUsesEyeYawAndKeepsThePlaneFacingUp() {
        var face = WorldDrawFacing.towards(0, 5, 0, 90);
        assertEquals(270, face.yaw());
        assertEquals(-90, face.pitch());
        assertEquals(1, face.offset(0, 0, -1).getY(), 1e-6);
    }

    @Test
    void hoverLoreDefaultsOnAndCanBeDisabledPerCrate() {
        var config = new YamlConfiguration();
        assertTrue(WorldDrawSettings.read(config).result().hoverLore());
        config.set("animation.world.result.hover-lore", false);
        assertFalse(WorldDrawSettings.read(config).result().hoverLore());
    }

    @Test
    void aimUsesTheVisiblePrizeFromEitherSideAndRejectsMisses() {
        for (double side : new double[]{-1, 1}) {
            var facing = WorldDrawFacing.towards(0, 1, side * 4, 0);
            var eye = new Vector(0, 1, side * 4);
            var prize = facing.offset(1.3, .65, 0).subtract(eye);
            var ray = prize.clone().normalize();
            assertEquals(prize.length() - .35, WorldDrawHover.hitDistance(prize, ray, .35), 1e-6);
            assertEquals(Double.POSITIVE_INFINITY, WorldDrawHover.hitDistance(
                    facing.offset(0, .65, 0).subtract(eye), ray, .35));
            assertEquals(Double.POSITIVE_INFINITY, WorldDrawHover.hitDistance(prize, ray.multiply(-1), .35));
        }
    }

    @Test
    void oldCratesFollowByDefaultAndFixedModeIsIndependentOfVisibility() {
        var config = new YamlConfiguration();
        assertTrue(WorldDrawSettings.read(config).followViewer());
        config.set("animation.world.follow-viewer", false);
        assertFalse(WorldDrawSettings.read(config).followViewer());
        config.set("animation.world.public", false);
        assertFalse(WorldDrawSettings.read(config).followViewer());
    }
}
