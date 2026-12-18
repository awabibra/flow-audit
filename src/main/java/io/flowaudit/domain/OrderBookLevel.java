package io.flowaudit.domain;

import java.math.BigDecimal;
import java.util.Objects;

public record OrderBookLevel(Price price, BigDecimal size) {

    public OrderBookLevel {
        Objects.requireNonNull(price, "price must not be null");
        Objects.requireNonNull(size, "size must not be null");
        if (size.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("size must be positive, got " + size.toPlainString());
        }
    }
}
