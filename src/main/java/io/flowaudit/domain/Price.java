package io.flowaudit.domain;

import java.math.BigDecimal;
import java.util.Objects;

public record Price(BigDecimal value) implements Comparable<Price> {

    public static final Price ZERO = new Price(BigDecimal.ZERO);
    public static final Price ONE = new Price(BigDecimal.ONE);

    public Price {
        Objects.requireNonNull(value, "price must not be null");
        if (value.compareTo(BigDecimal.ZERO) < 0 || value.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("price must be between 0 and 1, got " + value.toPlainString());
        }
        value = value.stripTrailingZeros();
    }

    public static Price of(String value) {
        Objects.requireNonNull(value, "price must not be null");
        return new Price(new BigDecimal(value));
    }

    public Price complement() {
        return new Price(BigDecimal.ONE.subtract(value));
    }

    @Override
    public int compareTo(Price other) {
        Objects.requireNonNull(other, "other price must not be null");
        return this.value.compareTo(other.value);
    }

    @Override
    public String toString() {
        return value.toPlainString();
    }
}
