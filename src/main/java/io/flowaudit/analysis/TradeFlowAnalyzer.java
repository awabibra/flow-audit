package io.flowaudit.analysis;

import io.flowaudit.domain.Outcome;
import io.flowaudit.domain.Side;
import io.flowaudit.domain.Trade;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

public final class TradeFlowAnalyzer {

    private TradeFlowAnalyzer() {
    }

    /**
     * Summarizes a list of trades. Side is treated as the side of the aggressor
     * (the one who crossed the spread), so BUY = buying pressure.
     */
    public static TradeFlowSummary analyze(List<Trade> trades) {
        Objects.requireNonNull(trades, "trades must not be null");

        int count = 0;
        BigDecimal buyVolume = BigDecimal.ZERO;
        BigDecimal sellVolume = BigDecimal.ZERO;
        BigDecimal buyNotional = BigDecimal.ZERO;
        BigDecimal sellNotional = BigDecimal.ZERO;

        for (Trade trade : trades) {
            count++;
            if (trade.side() == Side.BUY) {
                buyVolume = buyVolume.add(trade.size());
                buyNotional = buyNotional.add(trade.notional());
            } else {
                sellVolume = sellVolume.add(trade.size());
                sellNotional = sellNotional.add(trade.notional());
            }
        }
        return new TradeFlowSummary(count, buyVolume, sellVolume, buyNotional, sellNotional);
    }

    /** Same as analyze() but only looks at one outcome (YES or NO). */
    public static TradeFlowSummary analyze(List<Trade> trades, Outcome outcome) {
        Objects.requireNonNull(trades, "trades must not be null");
        Objects.requireNonNull(outcome, "outcome must not be null");
        return analyze(trades.stream().filter(t -> t.outcome() == outcome).toList());
    }

    /**
     * Splits trades into fixed size time windows (e.g. 5 minutes) and summarizes each one.
     * Window start is rounded down to a multiple of the window length since the epoch.
     * Empty windows are not included.
     */
    public static Map<Instant, TradeFlowSummary> analyzeByWindow(List<Trade> trades, Duration window) {
        Objects.requireNonNull(trades, "trades must not be null");
        Objects.requireNonNull(window, "window must not be null");
        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("window must be positive");
        }

        long windowMillis = window.toMillis();
        if (windowMillis <= 0) {
            throw new IllegalArgumentException("window must be at least 1 millisecond");
        }

        // TreeMap so the windows come out in time order
        Map<Instant, List<Trade>> buckets = new TreeMap<>();
        for (Trade trade : trades) {
            long millis = trade.timestamp().toEpochMilli();
            long start = Math.floorDiv(millis, windowMillis) * windowMillis;
            buckets.computeIfAbsent(Instant.ofEpochMilli(start), k -> new java.util.ArrayList<>()).add(trade);
        }

        Map<Instant, TradeFlowSummary> result = new TreeMap<>();
        for (Map.Entry<Instant, List<Trade>> entry : buckets.entrySet()) {
            result.put(entry.getKey(), analyze(entry.getValue()));
        }
        return result;
    }
}
