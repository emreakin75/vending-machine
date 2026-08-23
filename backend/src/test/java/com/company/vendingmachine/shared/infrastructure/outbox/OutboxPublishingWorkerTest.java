package com.company.vendingmachine.shared.infrastructure.outbox;

import com.company.vendingmachine.shared.application.outbox.OutboxBatchPublisher;
import com.company.vendingmachine.shared.application.outbox.OutboxBatchResult;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OutboxPublishingWorkerTest {

    private static final Instant NOW = Instant.parse("2026-08-19T12:00:00Z");

    @Test
    void publishesConfiguredBatchUsingCurrentClockTime() {
        OutboxBatchPublisher publisher = mock(OutboxBatchPublisher.class);
        when(publisher.publishNextBatch(25, 4, NOW))
                .thenReturn(new OutboxBatchResult(2, 2, 0));
        OutboxPublishingWorker worker = new OutboxPublishingWorker(
                publisher, Clock.fixed(NOW, ZoneOffset.UTC), 25, 4);

        worker.publishPendingEvents();

        verify(publisher).publishNextBatch(25, 4, NOW);
    }

    @Test
    void rejectsInvalidConfiguration() {
        OutboxBatchPublisher publisher = mock(OutboxBatchPublisher.class);
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

        assertThatThrownBy(() -> new OutboxPublishingWorker(publisher, clock, 0, 4))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Outbox batch size must be positive");
        assertThatThrownBy(() -> new OutboxPublishingWorker(publisher, clock, 25, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Outbox maximum retries must be positive");
    }
}
