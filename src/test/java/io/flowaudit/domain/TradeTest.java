package io.flowaudit.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TradeTest {

    private static final Instant NOW = Instant.parse("2026-12-18T00:00:00Z");

    @Test
    void computesNotional() {
        Trade trade = new Trade("t-1", "mkt-1", Outcome.YES, Side.BUY, Price.of("0.625"), new BigDecimal("12"), NOW);

        assertEquals(0, new BigDecimal("7.5").compareTo(trade.notional()));
    }

    @Test
    void rejectsInvalidFields() {
        assertThrows(IllegalArgumentException.class,
                () -> new Trade("", "mkt-1", Outcome.YES, Side.BUY, Price.of("0.5"), BigDecimal.ONE, NOW));
        assertThrows(IllegalArgumentException.class,
                () -> new Trade("t-1", " ", Outcome.YES, Side.BUY, Price.of("0.5"), BigDecimal.ONE, NOW));
        assertThrows(NullPointerException.class,
                () -> new Trade("t-1", "mkt-1", null, Side.BUY, Price.of("0.5"), BigDecimal.ONE, NOW));
        assertThrows(NullPointerException.class,
                () -> new Trade("t-1", "mkt-1", Outcome.YES, null, Price.of("0.5"), BigDecimal.ONE, NOW));
        assertThrows(NullPointerException.class,
                () -> new Trade("t-1", "mkt-1", Outcome.YES, Side.BUY, null, BigDecimal.ONE, NOW));
        assertThrows(NullPointerException.class,
                () -> new Trade("t-1", "mkt-1", Outcome.YES, Side.BUY, Price.of("0.5"), null, NOW));
        assertThrows(IllegalArgumentException.class,
                () -> new Trade("t-1", "mkt-1", Outcome.YES, Side.BUY, Price.of("0.5"), BigDecimal.ZERO, NOW));
        assertThrows(IllegalArgumentException.class,
                () -> new Trade("t-1", "mkt-1", Outcome.YES, Side.BUY, Price.of("0.5"), new BigDecimal("-5"), NOW));
        assertThrows(NullPointerException.class,
                () -> new Trade("t-1", "mkt-1", Outcome.YES, Side.BUY, Price.of("0.5"), BigDecimal.ONE, null));
    }
}
