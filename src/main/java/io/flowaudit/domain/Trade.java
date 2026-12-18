package io.flowaudit.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record Trade(
        String id,
        String marketId,
        Outcome outcome,
        Side side,
        Price price,
        BigDecimal size,
        Instant timestamp
) {

    public Trade {
        Objects.requireNonNull(id, "id must not be null");
        if (id.isBlank()) {
            throw new IllegalArgumentException("id must not be blank");
        }
        Objects.requireNonNull(marketId, "marketId must not be null");
        if (marketId.isBlank()) {
            throw new IllegalArgumentException("marketId must not be blank");
        }
        Objects.requireNonNull(outcome, "outcome must not be null");
        Objects.requireNonNull(side, "side must not be null");
        Objects.requireNonNull(price, "price must not be null");
        Objects.requireNonNull(size, "size must not be null");
        if (size.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("size must be positive, got " + size.toPlainString());
        }
        Objects.requireNonNull(timestamp, "timestamp must not be null");
    }

    public BigDecimal notional() {
        return price.value().multiply(size);
    }
}
