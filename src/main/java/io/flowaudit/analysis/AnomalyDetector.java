package io.flowaudit.analysis;

import io.flowaudit.domain.Trade;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class AnomalyDetector {

    private AnomalyDetector() {
    }

    /**
     * Flags trades whose size is strictly greater than multiplier * median(trade sizes).
     * Needs at least 2 trades to have a baseline.
     */
    public static List<AnomalyFlag> detectLargeTrades(List<Trade> trades, BigDecimal multiplier) {
        List<Trade> copy = List.copyOf(Objects.requireNonNull(trades, "trades must not be null"));
        requirePositive(multiplier, "multiplier");

        if (copy.size() < 2) {
            return List.of();
        }

        // using median instead of mean so one huge trade doesn't skew the baseline
        List<BigDecimal> sizes = copy.stream().map(Trade::size).toList();
        BigDecimal baseline = median(sizes);
        BigDecimal threshold = baseline.multiply(multiplier);

        List<AnomalyFlag> flags = new ArrayList<>();
        for (Trade trade : copy) {
            if (trade.size().compareTo(threshold) > 0) {
                String detail = "trade " + trade.id()
                        + " size " + trade.size().toPlainString()
                        + " > " + multiplier.toPlainString() + "x median (" + baseline.toPlainString() + ")";
                flags.add(new AnomalyFlag(
                        AnomalyType.LARGE_TRADE,
                        trade.timestamp(),
                        detail,
                        trade.size(),
                        threshold));
            }
        }
        flags.sort(Comparator.comparing(AnomalyFlag::timestamp));
        return List.copyOf(flags);
    }

    /**
     * Groups trades into fixed time windows and flags any window whose total volume
     * exceeds multiplier * median(window volumes).
     */
    public static List<AnomalyFlag> detectVolumeSpikes(List<Trade> trades, Duration window, BigDecimal multiplier) {
        Objects.requireNonNull(trades, "trades must not be null");
        Objects.requireNonNull(window, "window must not be null");
        requirePositive(multiplier, "multiplier");

        Map<Instant, TradeFlowSummary> buckets = TradeFlowAnalyzer.analyzeByWindow(trades, window);
        if (buckets.size() < 2) {
            return List.of();
        }

        List<BigDecimal> volumes = buckets.values().stream()
                .map(TradeFlowSummary::totalVolume)
                .toList();
        BigDecimal baseline = median(volumes);
        BigDecimal threshold = baseline.multiply(multiplier);

        List<AnomalyFlag> flags = new ArrayList<>();
        for (Map.Entry<Instant, TradeFlowSummary> entry : buckets.entrySet()) {
            BigDecimal volume = entry.getValue().totalVolume();
            if (volume.compareTo(threshold) > 0) {
                String detail = "window volume " + volume.toPlainString()
                        + " > " + multiplier.toPlainString() + "x median (" + baseline.toPlainString() + ")";
                flags.add(new AnomalyFlag(
                        AnomalyType.VOLUME_SPIKE,
                        entry.getKey(),
                        detail,
                        volume,
                        threshold));
            }
        }
        return List.copyOf(flags);
    }

    private static BigDecimal median(List<BigDecimal> values) {
        List<BigDecimal> sorted = values.stream().sorted().toList();
        int mid = sorted.size() / 2;
        if (sorted.size() % 2 == 1) {
            return sorted.get(mid);
        }
        return sorted.get(mid - 1).add(sorted.get(mid)).divide(BigDecimal.TWO);
    }

    private static void requirePositive(BigDecimal value, String name) {
        Objects.requireNonNull(value, name + " must not be null");
        if (value.signum() <= 0) {
            throw new IllegalArgumentException(name + " must be positive");
        }
    }
}
