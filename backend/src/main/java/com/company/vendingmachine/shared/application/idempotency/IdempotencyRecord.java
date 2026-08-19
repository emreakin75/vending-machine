package com.company.vendingmachine.shared.application.idempotency;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record IdempotencyRecord(
        UUID id,
        IdempotencyScope scope,
        String requestHash,
        int responseStatus,
        String responseBody,
        Instant createdAt) {

    public IdempotencyRecord {
        Objects.requireNonNull(id, "Idempotency record id cannot be null");
        Objects.requireNonNull(scope, "Idempotency scope cannot be null");
        if (requestHash == null || requestHash.length() != 64) {
            throw new IllegalArgumentException("Request hash must be a SHA-256 hex value");
        }
        if (responseStatus < 100 || responseStatus > 599) {
            throw new IllegalArgumentException("Response status is invalid");
        }
        if (responseBody == null || responseBody.isBlank()) {
            throw new IllegalArgumentException("Response body cannot be blank");
        }
        Objects.requireNonNull(createdAt, "Idempotency creation time cannot be null");
    }
}
