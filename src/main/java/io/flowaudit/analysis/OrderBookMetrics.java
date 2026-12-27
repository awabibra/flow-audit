package io.flowaudit.analysis;

import io.flowaudit.domain.OrderBookLevel;
import io.flowaudit.domain.OrderBookSnapshot;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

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

    private static BigDecimal depth(List<OrderBookLevel> side, int levels) {
        BigDecimal sum = BigDecimal.ZERO;
        // bids/asks are already sorted best first so just take the first N
        for (int i = 0; i < Math.min(levels, side.size()); i++) {
            sum = sum.add(side.get(i).size());
        }
        return sum;
    }
}
