package gg.fotia.crates.crate;

import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class WorldDrawReservationTest {
    @Test
    void parallelDrawsReleaseIndividuallyAndRespectModeChanges() {
        var sessions = new OpenSessionManager();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID(), world = UUID.randomUUID();
        assertTrue(sessions.reserve(a, world, 1, 2, 3, false));
        assertTrue(sessions.reserve(b, world, 1, 2, 3, false));
        sessions.finish(a);
        sessions.finish(a);
        assertFalse(sessions.reserve(c, world, 1, 2, 3, true));
        sessions.finish(b);
        assertTrue(sessions.reserve(c, world, 1, 2, 3, true));
        assertFalse(sessions.reserve(a, world, 1, 2, 3, false));
        assertTrue(sessions.reserve(a, world, 2, 2, 3, true));
    }

    @Test
    void sameBlockIsExclusiveUntilSettlementAndOtherWorldIsIndependent() {
        var sessions = new OpenSessionManager();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), world = UUID.randomUUID();
        assertTrue(sessions.reserve(a, world, 1, 2, 3));
        assertFalse(sessions.reserve(b, world, 1, 2, 3));
        sessions.finish(b);
        assertFalse(sessions.reserve(b, world, 1, 2, 3));
        assertTrue(sessions.reserve(b, UUID.randomUUID(), 1, 2, 3));
        sessions.clear(b);
        sessions.finish(a);
        assertTrue(sessions.reserve(b, world, 1, 2, 3));
        sessions.clear();
        assertTrue(sessions.reserve(a, world, 1, 2, 3));
    }
}
