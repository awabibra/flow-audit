package io.flowaudit.analysis;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record AnomalyFlag(
        AnomalyType type,
        Instant timestamp,
        String detail,
        BigDecimal observedValue,
        BigDecimal threshold
) {

    public AnomalyFlag {
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        Objects.requireNonNull(detail, "detail must not be null");
        if (detail.isBlank()) {
            throw new IllegalArgumentException("detail must not be blank");
        }
        Objects.requireNonNull(observedValue, "observedValue must not be null");
        Objects.requireNonNull(threshold, "threshold must not be null");
    }
}
