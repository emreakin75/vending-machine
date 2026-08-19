package com.company.vendingmachine.shared.application.outbox;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public final class OutboxMessage {

    private final UUID id;
    private final String aggregateId;
    private final String eventType;
    private final String payload;
    private final Instant createdAt;
    private OutboxStatus status;
    private Instant publishedAt;
    private int retryCount;
    private String lastError;

    private OutboxMessage(
            UUID id,
            String aggregateId,
            String eventType,
            String payload,
            Instant createdAt) {
        this.id = Objects.requireNonNull(id, "Outbox id cannot be null");
        this.aggregateId = requireText(aggregateId, "Aggregate id cannot be blank");
        this.eventType = requireText(eventType, "Event type cannot be blank");
        this.payload = requireText(payload, "Event payload cannot be blank");
        this.createdAt = Objects.requireNonNull(createdAt, "Outbox creation time cannot be null");
        this.status = OutboxStatus.PENDING;
    }

    public static OutboxMessage pending(
            UUID id,
            String aggregateId,
            String eventType,
            String payload,
            Instant createdAt) {
        return new OutboxMessage(id, aggregateId, eventType, payload, createdAt);
    }

    public static OutboxMessage restore(
            UUID id,
            String aggregateId,
            String eventType,
            String payload,
            Instant createdAt,
            OutboxStatus status,
            Instant publishedAt,
            int retryCount,
            String lastError) {
        OutboxMessage message = new OutboxMessage(id, aggregateId, eventType, payload, createdAt);
        message.status = Objects.requireNonNull(status, "Outbox status cannot be null");
        message.publishedAt = publishedAt;
        if (retryCount < 0) {
            throw new IllegalArgumentException("Retry count cannot be negative");
        }
        message.retryCount = retryCount;
        message.lastError = lastError;
        return message;
    }

    public void markPublished(Instant publicationTime) {
        publishedAt = Objects.requireNonNull(publicationTime, "Publication time cannot be null");
        status = OutboxStatus.PUBLISHED;
        lastError = null;
    }

    public void markFailed(String error) {
        status = OutboxStatus.FAILED;
        retryCount = Math.incrementExact(retryCount);
        lastError = requireText(error, "Publication error cannot be blank");
    }

    public boolean isPublishable(int maximumRetries) {
        if (maximumRetries <= 0) {
            throw new IllegalArgumentException("Maximum retries must be positive");
        }
        return status != OutboxStatus.PUBLISHED && retryCount < maximumRetries;
    }

    public UUID id() {
        return id;
    }

    public String aggregateId() {
        return aggregateId;
    }

    public String eventType() {
        return eventType;
    }

    public String payload() {
        return payload;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public OutboxStatus status() {
        return status;
    }

    public Instant publishedAt() {
        return publishedAt;
    }

    public int retryCount() {
        return retryCount;
    }

    public String lastError() {
        return lastError;
    }

    private static String requireText(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(message);
        }
        return value;
    }
}
