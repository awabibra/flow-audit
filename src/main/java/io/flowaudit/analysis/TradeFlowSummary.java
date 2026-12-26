package io.flowaudit.analysis;

import io.flowaudit.domain.Price;

import java.math.BigDecimal;
import java.util.Objects;
import java.util.Optional;

/**
 * Aggregated buy/sell stats for a group of trades.
 * Volumes are in contracts (shares), notionals are price * size.
 */
public record TradeFlowSummary(
        int tradeCount,
        BigDecimal buyVolume,
        BigDecimal sellVolume,
        BigDecimal buyNotional,
        BigDecimal sellNotional
) {

    public static final TradeFlowSummary EMPTY = new TradeFlowSummary(
            0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);

    public TradeFlowSummary {
        Objects.requireNonNull(buyVolume, "buyVolume must not be null");
        Objects.requireNonNull(sellVolume, "sellVolume must not be null");
        Objects.requireNonNull(buyNotional, "buyNotional must not be null");
        Objects.requireNonNull(sellNotional, "sellNotional must not be null");
        if (tradeCount < 0) {
            throw new IllegalArgumentException("tradeCount must not be negative");
        }
    }

    public BigDecimal totalVolume() {
        return buyVolume.add(sellVolume);
    }

    public BigDecimal totalNotional() {
        return buyNotional.add(sellNotional);
    }

    /** buy volume minus sell volume (positive = more buying) */
    public BigDecimal netVolume() {
        return buyVolume.subtract(sellVolume);
    }

    /**
     * Order flow imbalance = (buy - sell) / (buy + sell), always between -1 and 1.
     * Returns 0 if nothing traded so we don't divide by zero.
     */
    public BigDecimal imbalance() {
        BigDecimal total = totalVolume();
        if (total.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return netVolume().divide(total, 4, java.math.RoundingMode.HALF_UP);
    }

    /** Volume weighted average price = total notional / total volume. */
    public Optional<Price> vwap() {
        BigDecimal total = totalVolume();
        if (total.signum() == 0) {
            return Optional.empty();
        }
        return Optional.of(new Price(totalNotional().divide(total, 6, java.math.RoundingMode.HALF_UP)));
    }
}
