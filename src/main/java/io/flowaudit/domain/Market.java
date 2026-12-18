package io.flowaudit.domain;

import java.util.Objects;

public record Market(
        String id,
        String venue,
        String question,
        MarketStatus status
) {

    public Market {
        requireNonBlank(id, "id");
        requireNonBlank(venue, "venue");
        requireNonBlank(question, "question");
        Objects.requireNonNull(status, "status must not be null");
    }

    private static void requireNonBlank(String value, String field) {
        Objects.requireNonNull(value, field + " must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
    }
}
