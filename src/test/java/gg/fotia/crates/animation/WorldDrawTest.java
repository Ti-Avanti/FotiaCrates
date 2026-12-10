package gg.fotia.crates.animation;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WorldDrawTest {
    @Test
    void visibilityAndConcurrencyAreIndependentAndOldPrivateCratesStayConcurrent() {
        var config = new YamlConfiguration();
        assertTrue(WorldDrawSettings.read(config).exclusive());
        config.set("animation.world.public", false);
        assertFalse(WorldDrawSettings.read(config).exclusive());
        for (boolean shared : new boolean[]{true, false}) {
            for (boolean exclusive : new boolean[]{true, false}) {
                config.set("animation.world.public", shared);
                config.set("animation.world.exclusive", exclusive);
                var settings = WorldDrawSettings.read(config);
                assertEquals(shared, settings.shared());
                assertEquals(exclusive, settings.exclusive());
            }
        }
    }

    @Test
    void pagesPreservePrizesAndHighlightTheFirstHighestRankOnce() {
        var a = new WorldDrawPrize("a", 0, null, "", "", null, null);
        var b = new WorldDrawPrize("b", 3, null, "", "", null, null);
        var c = new WorldDrawPrize("c", 3, null, "", "", null, null);
        var prizes = List.of(a, b, c, a, a, b, b, a, a, a);
        var config = new YamlConfiguration();
        var pages = new WorldDrawPages(prizes, WorldDrawSettings.read(config).batch(), 100);
        assertEquals(5, pages.page(1).size());
        assertEquals(260, pages.duration);
        assertEquals(6, pages.interval(5));
        assertEquals(b, pages.page(2).get(0).prize());
        config.set("multi-open.animation.merge-duplicates", true);
        var merged = new WorldDrawPages(prizes, WorldDrawSettings.read(config).batch(), 10);
        assertEquals(3, merged.entries.size());
        assertEquals(6, merged.entries.get(0).count());
        assertEquals(3, merged.best.count());
        assertEquals(1, merged.interval(5));
        assertEquals(10, new WorldDrawPages(List.of(a), WorldDrawSettings.DEFAULT.batch(), 10).duration);
    }

    @Test
    void bothReelsDecelerateAndStopOnTheCommittedPrize() {
        for (boolean carousel : new boolean[]{true, false}) {
            var plan = WorldDrawMotion.plan(carousel ? 10 : 6, 2, 1, carousel);
            assertEquals(plan.steps(), plan.remaining(0), 1e-9);
            double previousSpeed = Double.POSITIVE_INFINITY;
            for (int tick = plan.start(); tick < plan.stop(); tick++) {
                double speed = plan.remaining(tick) - plan.remaining(tick + 1);
                assertTrue(speed >= 0 && speed <= previousSpeed + 1e-9);
                previousSpeed = speed;
            }
            assertEquals(0, plan.remaining(plan.stop()), 1e-9);
            assertEquals(0, WorldDrawMotion.nearest(plan.remaining(plan.reveal())));
            assertEquals(40, plan.pageTicks());
        }
    }

    @Test
    void batchesPreserveOrderDuplicatesAndEveryPage() {
        var prizes = List.of("a", "b", "a", "d", "e", "f", "g", "h", "i", "j");
        for (var type : List.of(AnimationType.WORLD_CAROUSEL, AnimationType.WORLD_SCROLL)) {
            assertEquals(prizes, AnimationRewardBatchPolicy.forType(type, prizes));
            assertEquals(type, AnimationEditorAction.selectedType("select_" + type.name()).orElseThrow());
        }
        var plan = WorldDrawMotion.plan(6, 2, 1, false);
        int pages = WorldDrawMotion.pageCount(prizes.size(), 5);
        assertEquals(2, pages);
        assertEquals(0, plan.page(plan.reveal(), pages));
        assertEquals(1, plan.page(plan.reveal() + plan.pageTicks(), pages));
    }

    @Test
    void resultDurationAppliesToEveryPageWithoutChangingTheSpin() {
        var config = new YamlConfiguration();
        double seconds = WorldDrawSettings.read(config).resultSeconds();
        assertEquals(5.0, seconds);
        var plan = WorldDrawMotion.plan(6, seconds, 1, false);
        assertEquals(80, plan.reveal());
        assertEquals(100, plan.pageTicks());
        assertEquals(180, plan.end(1));
        assertEquals(280, plan.end(2));
        assertEquals(0, plan.page(179, 2));
        assertEquals(1, plan.page(180, 2));

        config.set("animation.world.result-duration", 7.5);
        var longer = WorldDrawMotion.plan(6, WorldDrawSettings.read(config).resultSeconds(), 1, false);
        assertEquals(150, longer.pageTicks());
        assertEquals(plan.stop(), longer.stop());
        assertEquals(plan.reveal(), longer.reveal());
        assertEquals(plan.steps(), longer.steps());
    }

    @Test
    void configurableVisibilityDirectionAndLimits() {
        var config = new YamlConfiguration();
        config.set("animation.world.public", false);
        config.set("animation.world.scroll.direction", "up");
        config.set("animation.world.carousel.item-count", 999);
        config.set("animation.world.result.rarity-sparks", false);
        var settings = WorldDrawSettings.read(config);
        assertFalse(settings.shared());
        assertFalse(settings.scroll().down());
        assertEquals(20, settings.carousel().count());
        assertFalse(settings.result().sparks());
        config.set("animation.world.scroll.direction", "sideways");
        assertThrows(IllegalArgumentException.class, () -> WorldDrawSettings.read(config));
    }
}
