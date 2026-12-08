package gg.fotia.crates.crate;

import org.bukkit.configuration.MemoryConfiguration;
import org.junit.jupiter.api.Test;

import static gg.fotia.crates.crate.CrateOpenPrices.Currency.POINTS;
import static org.junit.jupiter.api.Assertions.*;

class CratePaymentOrderTest {
    private final MemoryConfiguration config = new MemoryConfiguration();

    @Test
    void legacyCratesSpendCurrencyFirstEvenWhenTheBatchEndsEarly() {
        config.set("open-cost.points", 3);
        var price = CrateOpenPrices.read(config).get(POINTS);
        var quote = new CratePayment.Quote(price, 1, 2, 0, null);

        assertFalse(price.keyFirst());
        assertTrue(price.keyFallback());
        assertEquals(1, quote.paidDrawsFor(1));
        assertEquals(1, quote.paidDrawsFor(3));
    }

    @Test
    void keyFirstSpendsConfirmedKeysBeforeCurrencyOnPartialBatches() {
        config.set("open-cost.points", 3);
        config.set("open-cost.key-first", true);
        config.set("open-cost.key-fallback", false);
        var price = CrateOpenPrices.read(config).get(POINTS);
        var quote = new CratePayment.Quote(price, 2, 1, 0, null);

        assertTrue(price.acceptsKeys());
        assertEquals(0, quote.paidDrawsFor(1));
        assertEquals(1, quote.paidDrawsFor(2));
        assertEquals(2, quote.paidDrawsFor(3));
    }

    @Test
    void invalidKeyFirstValueIsReportedAgainstItsConfigPath() {
        config.set("open-cost.points", 3);
        config.set("open-cost.key-first", "sometimes");
        var error = assertThrows(IllegalArgumentException.class, () -> CrateOpenPrices.read(config));
        assertTrue(error.getMessage().contains("open-cost.key-first"));
    }
}
