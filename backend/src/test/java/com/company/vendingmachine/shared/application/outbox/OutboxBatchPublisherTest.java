package com.company.vendingmachine.shared.application.outbox;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxBatchPublisherTest {

    private static final Instant CREATED_AT = Instant.parse("2026-08-19T12:00:00Z");
    private static final Instant PUBLISHED_AT = Instant.parse("2026-08-19T12:01:00Z");

    @Test
    void publishesPendingMessageAndMarksItPublished() {
        InMemoryOutboxRepository repository = repositoryWith(message());
        List<UUID> publishedIds = new ArrayList<>();
        OutboxBatchPublisher batchPublisher = new OutboxBatchPublisher(
                repository, message -> publishedIds.add(message.id()));

        OutboxBatchResult result = batchPublisher.publishNextBatch(10, 3, PUBLISHED_AT);

        OutboxMessage stored = repository.all().getFirst();
        assertThat(result).isEqualTo(new OutboxBatchResult(1, 1, 0));
        assertThat(publishedIds).containsExactly(stored.id());
        assertThat(stored.status()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(stored.publishedAt()).isEqualTo(PUBLISHED_AT);
        assertThat(stored.retryCount()).isZero();
    }

    @Test
    void failedPublicationRemainsEligibleUntilRetryLimit() {
        InMemoryOutboxRepository repository = repositoryWith(message());
        OutboxBatchPublisher failingPublisher = new OutboxBatchPublisher(
                repository, message -> { throw new IllegalStateException("broker unavailable"); });

        OutboxBatchResult first = failingPublisher.publishNextBatch(10, 2, PUBLISHED_AT);
        OutboxBatchResult second = failingPublisher.publishNextBatch(10, 2, PUBLISHED_AT.plusSeconds(1));
        OutboxBatchResult exhausted = failingPublisher.publishNextBatch(10, 2, PUBLISHED_AT.plusSeconds(2));

        OutboxMessage stored = repository.all().getFirst();
        assertThat(first).isEqualTo(new OutboxBatchResult(1, 0, 1));
        assertThat(second).isEqualTo(new OutboxBatchResult(1, 0, 1));
        assertThat(exhausted).isEqualTo(new OutboxBatchResult(0, 0, 0));
        assertThat(stored.status()).isEqualTo(OutboxStatus.FAILED);
        assertThat(stored.retryCount()).isEqualTo(2);
        assertThat(stored.lastError()).isEqualTo("broker unavailable");
    }

    private InMemoryOutboxRepository repositoryWith(OutboxMessage message) {
        InMemoryOutboxRepository repository = new InMemoryOutboxRepository();
        repository.save(message);
        return repository;
    }

    private OutboxMessage message() {
        return OutboxMessage.pending(
                UUID.randomUUID(), "machine-id", "TestEvent", "{}", CREATED_AT);
    }
}
