package com.company.vendingmachine.shared.application.outbox;

import com.company.vendingmachine.shared.domain.event.EventMetadata;
import com.company.vendingmachine.vending.domain.event.TransactionStarted;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OutboxWriterTest {

    @Test
    void mapsAndPersistsDomainEventAsPendingOutboxMessage() {
        InMemoryOutboxRepository repository = new InMemoryOutboxRepository();
        OutboxWriter writer = new OutboxWriter(repository, event -> "{\"type\":\"" + event.eventType() + "\"}");
        UUID eventId = UUID.fromString("4fed4004-4dba-490b-91f9-f1266bf23d52");
        MachineId machineId = MachineId.of("c6263085-9ac5-4d90-a4a7-287f8ebbcaa3");
        Instant occurredAt = Instant.parse("2026-08-19T12:00:00Z");
        TransactionStarted event = new TransactionStarted(
                new EventMetadata(eventId, machineId, occurredAt),
                TransactionId.generate());

        List<OutboxMessage> messages = writer.write(List.of(event));

        assertThat(messages).singleElement().satisfies(message -> {
            assertThat(message.id()).isEqualTo(eventId);
            assertThat(message.aggregateId()).isEqualTo(machineId.toString());
            assertThat(message.eventType()).isEqualTo("TransactionStarted");
            assertThat(message.payload()).isEqualTo("{\"type\":\"TransactionStarted\"}");
            assertThat(message.status()).isEqualTo(OutboxStatus.PENDING);
            assertThat(message.createdAt()).isEqualTo(occurredAt);
        });
        assertThat(repository.all()).containsExactlyElementsOf(messages);
    }
}
