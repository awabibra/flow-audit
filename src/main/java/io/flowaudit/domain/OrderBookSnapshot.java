package io.flowaudit.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record OrderBookSnapshot(
        String marketId,
        Outcome outcome,
        List<OrderBookLevel> bids,
        List<OrderBookLevel> asks,
        Instant timestamp
) {

    public OrderBookSnapshot {
        Objects.requireNonNull(marketId, "marketId must not be null");
        if (marketId.isBlank()) {
            throw new IllegalArgumentException("marketId must not be blank");
        }
        Objects.requireNonNull(outcome, "outcome must not be null");
        Objects.requireNonNull(bids, "bids must not be null");
        Objects.requireNonNull(asks, "asks must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");

        bids = List.copyOf(bids);
        asks = List.copyOf(asks);

        for (int i = 1; i < bids.size(); i++) {
            if (bids.get(i).price().compareTo(bids.get(i - 1).price()) >= 0) {
                throw new IllegalArgumentException("bids must be strictly descending by price");
            }
        }
        for (int i = 1; i < asks.size(); i++) {
            if (asks.get(i).price().compareTo(asks.get(i - 1).price()) <= 0) {
                throw new IllegalArgumentException("asks must be strictly ascending by price");
            }
        }
    }

    public Optional<OrderBookLevel> bestBid() {
        return bids.isEmpty() ? Optional.empty() : Optional.of(bids.getFirst());
    }

    public Optional<OrderBookLevel> bestAsk() {
        return asks.isEmpty() ? Optional.empty() : Optional.of(asks.getFirst());
    }

    public Optional<BigDecimal> spread() {
        if (bids.isEmpty() || asks.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(asks.getFirst().price().value().subtract(bids.getFirst().price().value()));
    }

    public Optional<Price> midpoint() {
        if (bids.isEmpty() || asks.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal sum = bids.getFirst().price().value().add(asks.getFirst().price().value());
        return Optional.of(new Price(sum.divide(BigDecimal.TWO)));
    }
}
