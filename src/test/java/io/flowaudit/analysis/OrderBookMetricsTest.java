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
    void rejectsBadArguments() {
        assertThrows(NullPointerException.class, () -> OrderBookMetrics.depthImbalance(null, 1));
        assertThrows(IllegalArgumentException.class,
                () -> OrderBookMetrics.depthImbalance(book(List.of(), List.of()), 0));
    }
}
