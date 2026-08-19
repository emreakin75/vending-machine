package com.company.vendingmachine.vending.api.response;

import com.company.vendingmachine.shared.application.outbox.OutboxMessage;

import java.time.Instant;
import java.util.UUID;

public record OutboxResponse(
        UUID id,
        String aggregateId,
        String eventType,
        String status,
        Instant createdAt,
        Instant publishedAt,
        int retryCount,
        String lastError) {

    public static OutboxResponse from(OutboxMessage message) {
        return new OutboxResponse(
                message.id(),
                message.aggregateId(),
                message.eventType(),
                message.status().name(),
                message.createdAt(),
                message.publishedAt(),
                message.retryCount(),
                message.lastError());
    }
}
