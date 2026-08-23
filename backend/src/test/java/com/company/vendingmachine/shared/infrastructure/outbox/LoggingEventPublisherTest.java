package com.company.vendingmachine.shared.infrastructure.outbox;

import com.company.vendingmachine.shared.application.outbox.OutboxMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class LoggingEventPublisherTest {

    @Test
    void logsEventMetadataAndPayload(CapturedOutput output) {
        UUID eventId = UUID.randomUUID();
        OutboxMessage message = OutboxMessage.pending(
                eventId,
                "machine-1",
                "MoneyAccepted",
                "{\"denomination\":20}",
                Instant.parse("2026-08-19T12:00:00Z"));

        new LoggingEventPublisher().publish(message);

        assertThat(output)
                .contains("domain_event_published")
                .contains("eventId=" + eventId)
                .contains("eventType=MoneyAccepted")
                .contains("aggregateId=machine-1")
                .contains("payload={\"denomination\":20}");
    }
}
