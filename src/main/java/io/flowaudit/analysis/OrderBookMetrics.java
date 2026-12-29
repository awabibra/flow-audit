package io.flowaudit.analysis;

import io.flowaudit.domain.OrderBookLevel;
import io.flowaudit.domain.OrderBookSnapshot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class OrderBookMetrics {

    private OrderBookMetrics() {
    }

    /**
     * Depth imbalance over the top N levels = (bidDepth - askDepth) / (bidDepth + askDepth).
     * Positive means more size waiting on the bid side. Returns 0 if both sides are empty.
     */
    public static BigDecimal depthImbalance(OrderBookSnapshot book, int levels) {
        Objects.requireNonNull(book, "book must not be null");
        if (levels <= 0) {
            throw new IllegalArgumentException("levels must be positive");
        }

        BigDecimal bidDepth = depth(book.bids(), levels);
        BigDecimal askDepth = depth(book.asks(), levels);
        BigDecimal total = bidDepth.add(askDepth);
        if (total.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return bidDepth.subtract(askDepth).divide(total, 4, RoundingMode.HALF_UP);
    }

    /**
     * Computes min, max, and average spread across snapshots that have both a bid and an ask.
     * One-sided snapshots are skipped; returns empty if none have a spread.
     */
    public static Optional<SpreadStats> spreadStats(List<OrderBookSnapshot> snapshots) {
        Objects.requireNonNull(snapshots, "snapshots must not be null");

        int count = 0;
        int crossed = 0;
        BigDecimal min = null;
        BigDecimal max = null;
        BigDecimal sum = BigDecimal.ZERO;

        for (OrderBookSnapshot snapshot : snapshots) {
            Objects.requireNonNull(snapshot, "snapshot must not be null");
            Optional<BigDecimal> maybeSpread = snapshot.spread();
            if (maybeSpread.isEmpty()) {
                continue;
            }

            BigDecimal spread = maybeSpread.get();
            count++;
            if (spread.signum() < 0) {
                crossed++;
            }
            if (min == null || spread.compareTo(min) < 0) {
                min = spread;
            }
            if (max == null || spread.compareTo(max) > 0) {
                max = spread;
            }
            sum = sum.add(spread);
        }

        if (count == 0) {
            return Optional.empty();
        }

        BigDecimal avg = sum.divide(BigDecimal.valueOf(count), 6, RoundingMode.HALF_UP);
        return Optional.of(new SpreadStats(count, crossed, min, max, avg));
    }

    private static BigDecimal depth(List<OrderBookLevel> side, int levels) {
        BigDecimal sum = BigDecimal.ZERO;
        // bids/asks are already sorted best first so just take the first N
        for (int i = 0; i < Math.min(levels, side.size()); i++) {
            sum = sum.add(side.get(i).size());
        }
        return sum;
    }
}
