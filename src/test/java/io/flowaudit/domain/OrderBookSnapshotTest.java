package io.flowaudit.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderBookSnapshotTest {

    private static final Instant NOW = Instant.parse("2026-12-18T00:00:00Z");

    @Test
    void computesTopOfBookSpreadAndMidpoint() {
        OrderBookSnapshot snapshot = new OrderBookSnapshot(
                "mkt-1",
                Outcome.YES,
                List.of(level("0.48", "100"), level("0.45", "50")),
                List.of(level("0.52", "80"), level("0.55", "40")),
                NOW
        );

        assertEquals(Optional.of(level("0.48", "100")), snapshot.bestBid());
        assertEquals(Optional.of(level("0.52", "80")), snapshot.bestAsk());
        assertEquals(0, new BigDecimal("0.04").compareTo(snapshot.spread().orElseThrow()));
        assertEquals(Optional.of(Price.of("0.5")), snapshot.midpoint());
    }

    @Test
    void handlesEmptySidesAndCrossedBooks() {
        OrderBookSnapshot oneSided = new OrderBookSnapshot("mkt-1", Outcome.YES, List.of(level("0.4", "10")), List.of(), NOW);
        assertTrue(oneSided.bestAsk().isEmpty());
        assertTrue(oneSided.spread().isEmpty());
        assertTrue(oneSided.midpoint().isEmpty());

        OrderBookSnapshot crossed = new OrderBookSnapshot(
                "mkt-1", Outcome.NO, List.of(level("0.55", "10")), List.of(level("0.50", "10")), NOW);
        assertEquals(0, new BigDecimal("-0.05").compareTo(crossed.spread().orElseThrow()));
    }

    @Test
    void copiesInputListsDefensively() {
        List<OrderBookLevel> bids = new ArrayList<>();
        bids.add(level("0.40", "25"));

        OrderBookSnapshot snapshot = new OrderBookSnapshot("mkt-1", Outcome.YES, bids, List.of(), NOW);
        bids.clear();

        assertEquals(1, snapshot.bids().size());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.bids().add(level("0.30", "10")));
    }

    @Test
    void rejectsUnsortedOrDuplicateLevelsAndInvalidLevelSizes() {
        assertThrows(IllegalArgumentException.class, () -> new OrderBookSnapshot(
                "mkt-1", Outcome.YES, List.of(level("0.40", "10"), level("0.45", "10")), List.of(), NOW));
        assertThrows(IllegalArgumentException.class, () -> new OrderBookSnapshot(
                "mkt-1", Outcome.YES, List.of(level("0.40", "10"), level("0.40", "20")), List.of(), NOW));
        assertThrows(IllegalArgumentException.class, () -> new OrderBookSnapshot(
                "mkt-1", Outcome.YES, List.of(), List.of(level("0.60", "10"), level("0.55", "10")), NOW));
        assertThrows(IllegalArgumentException.class, () -> new OrderBookSnapshot(
                "mkt-1", Outcome.YES, List.of(), List.of(level("0.60", "10"), level("0.60", "20")), NOW));
        assertThrows(IllegalArgumentException.class, () -> level("0.50", "0"));
        assertThrows(IllegalArgumentException.class, () -> level("0.50", "-1"));
    }

    private static OrderBookLevel level(String price, String size) {
        return new OrderBookLevel(Price.of(price), new BigDecimal(size));
    }
}
