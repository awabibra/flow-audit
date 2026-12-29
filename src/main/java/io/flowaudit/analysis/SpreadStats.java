package io.flowaudit.analysis;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Summary of bid-ask spreads across a sequence of order book snapshots.
 */
public record SpreadStats(
        int sampleCount,
        int crossedCount,
        BigDecimal minSpread,
        BigDecimal maxSpread,
        BigDecimal averageSpread
) {

    public SpreadStats {
        if (sampleCount <= 0) {
            throw new IllegalArgumentException("sampleCount must be positive");
        }
        if (crossedCount < 0 || crossedCount > sampleCount) {
            throw new IllegalArgumentException("crossedCount must be between 0 and sampleCount");
        }
        Objects.requireNonNull(minSpread, "minSpread must not be null");
        Objects.requireNonNull(maxSpread, "maxSpread must not be null");
        Objects.requireNonNull(averageSpread, "averageSpread must not be null");
    }
}
