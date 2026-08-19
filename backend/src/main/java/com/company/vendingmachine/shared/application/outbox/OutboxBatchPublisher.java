package com.company.vendingmachine.shared.application.outbox;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public final class OutboxBatchPublisher {

    private final OutboxRepository repository;
    private final EventPublisher publisher;

    public OutboxBatchPublisher(OutboxRepository repository, EventPublisher publisher) {
        this.repository = Objects.requireNonNull(repository, "Outbox repository cannot be null");
        this.publisher = Objects.requireNonNull(publisher, "Event publisher cannot be null");
    }

    public OutboxBatchResult publishNextBatch(int limit, int maximumRetries, Instant publishedAt) {
        if (limit <= 0) {
            throw new IllegalArgumentException("Batch limit must be positive");
        }
        Objects.requireNonNull(publishedAt, "Publication time cannot be null");
        List<OutboxMessage> messages = repository.findReadyForPublish(limit, maximumRetries);
        int published = 0;
        int failed = 0;

        for (OutboxMessage message : messages) {
            try {
                publisher.publish(message);
                message.markPublished(publishedAt);
                published++;
            } catch (RuntimeException exception) {
                message.markFailed(safeMessage(exception));
                failed++;
            }
            repository.save(message);
        }
        return new OutboxBatchResult(messages.size(), published, failed);
    }

    private String safeMessage(RuntimeException exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}
