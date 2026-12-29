package io.flowaudit.analysis;

import io.flowaudit.domain.OrderBookLevel;
import io.flowaudit.domain.OrderBookSnapshot;
import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Price;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OrderBookMetricsTest {

    private static OrderBookLevel level(String price, String size) {
        return new OrderBookLevel(Price.of(price), new BigDecimal(size));
    }

    private static OrderBookSnapshot book(List<OrderBookLevel> bids, List<OrderBookLevel> asks) {
        return new OrderBookSnapshot("mkt-1", Outcome.YES, bids, asks, Instant.parse("2026-12-20T10:00:00Z"));
    }

    @Test
    void depthImbalanceTopLevelOnly() {
        // 75 bid vs 25 ask -> (75 - 25) / 100 = 0.5
        OrderBookSnapshot b = book(
                List.of(level("0.48", "75"), level("0.47", "500")),
                List.of(level("0.52", "25"), level("0.53", "10")));

        assertEquals(0, new BigDecimal("0.5").compareTo(OrderBookMetrics.depthImbalance(b, 1)));
    }

    @Test
    void depthImbalanceUsesMoreLevels() {
        // 2 levels: bids 75 + 25 = 100, asks 25 + 75 = 100 -> 0
        OrderBookSnapshot b = book(
                List.of(level("0.48", "75"), level("0.47", "25")),
                List.of(level("0.52", "25"), level("0.53", "75")));

        assertEquals(0, OrderBookMetrics.depthImbalance(b, 2).signum());
    }

    @Test
    void emptyBookIsZeroAndOneSidedIsExtreme() {
        assertEquals(0, OrderBookMetrics.depthImbalance(book(List.of(), List.of()), 5).signum());

        OrderBookSnapshot bidsOnly = book(List.of(level("0.40", "10")), List.of());
        assertEquals(0, BigDecimal.ONE.compareTo(OrderBookMetrics.depthImbalance(bidsOnly, 5)));
    }

    @Test
    void spreadStatsComputesMinMaxAvgAndSkipsOneSidedBooks() {
        // spreads: 0.02, 0.06, 0.04 -> avg = 0.04; one-sided book should be ignored
        List<OrderBookSnapshot> snapshots = List.of(
                book(List.of(level("0.49", "10")), List.of(level("0.51", "10"))),
                book(List.of(level("0.47", "10")), List.of(level("0.53", "10"))),
                book(List.of(level("0.48", "10")), List.of()),
                book(List.of(level("0.48", "10")), List.of(level("0.52", "10")))
        );

        SpreadStats stats = OrderBookMetrics.spreadStats(snapshots).orElseThrow();

        assertEquals(3, stats.sampleCount());
        assertEquals(0, stats.crossedCount());
        assertEquals(0, new BigDecimal("0.02").compareTo(stats.minSpread()));
        assertEquals(0, new BigDecimal("0.06").compareTo(stats.maxSpread()));
        assertEquals(0, new BigDecimal("0.04").compareTo(stats.averageSpread()));
    }

    @Test
    void spreadStatsCountsCrossedBooks() {
        List<OrderBookSnapshot> snapshots = List.of(
                book(List.of(level("0.52", "10")), List.of(level("0.50", "10"))), // -0.02
                book(List.of(level("0.48", "10")), List.of(level("0.52", "10")))  //  0.04
        );

        SpreadStats stats = OrderBookMetrics.spreadStats(snapshots).orElseThrow();

        assertEquals(2, stats.sampleCount());
        assertEquals(1, stats.crossedCount());
        assertEquals(0, new BigDecimal("-0.02").compareTo(stats.minSpread()));
        assertEquals(0, new BigDecimal("0.04").compareTo(stats.maxSpread()));
        assertEquals(0, new BigDecimal("0.01").compareTo(stats.averageSpread()));
    }

    @Test
    void spreadStatsEmptyWhenNoUsableSnapshots() {
        assertTrue(OrderBookMetrics.spreadStats(List.of()).isEmpty());
        assertTrue(OrderBookMetrics.spreadStats(List.of(book(List.of(level("0.40", "5")), List.of()))).isEmpty());
    }

    @Test
    void rejectsBadArguments() {
        assertThrows(NullPointerException.class, () -> OrderBookMetrics.depthImbalance(null, 1));
        assertThrows(IllegalArgumentException.class,
                () -> OrderBookMetrics.depthImbalance(book(List.of(), List.of()), 0));
        assertThrows(NullPointerException.class, () -> OrderBookMetrics.spreadStats(null));
    }
}
