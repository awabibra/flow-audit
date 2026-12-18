package io.flowaudit.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MarketTest {

    @Test
    void createsValidMarket() {
        Market market = new Market("mkt-1", "polymarket", "Will it rain tomorrow?", MarketStatus.OPEN);

        assertEquals("mkt-1", market.id());
        assertEquals(MarketStatus.OPEN, market.status());
    }

    @Test
    void rejectsInvalidFields() {
        assertThrows(NullPointerException.class, () -> new Market(null, "venue", "q?", MarketStatus.OPEN));
        assertThrows(IllegalArgumentException.class, () -> new Market("  ", "venue", "q?", MarketStatus.OPEN));
        assertThrows(IllegalArgumentException.class, () -> new Market("mkt-1", "", "q?", MarketStatus.OPEN));
        assertThrows(IllegalArgumentException.class, () -> new Market("mkt-1", "venue", " ", MarketStatus.OPEN));
        assertThrows(NullPointerException.class, () -> new Market("mkt-1", "venue", "q?", null));
    }
}
