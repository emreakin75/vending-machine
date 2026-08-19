package com.company.vendingmachine.shared.application.outbox;

import com.company.vendingmachine.shared.domain.event.DomainEvent;

import java.util.List;
import java.util.Objects;

public final class OutboxWriter {

    private final OutboxRepository repository;
    private final EventSerializer serializer;

    public OutboxWriter(OutboxRepository repository, EventSerializer serializer) {
        this.repository = Objects.requireNonNull(repository, "Outbox repository cannot be null");
        this.serializer = Objects.requireNonNull(serializer, "Event serializer cannot be null");
    }

    public List<OutboxMessage> write(List<DomainEvent> events) {
        Objects.requireNonNull(events, "Domain events cannot be null");
        List<OutboxMessage> messages = events.stream()
                .map(this::toMessage)
                .toList();
        repository.saveAll(messages);
        return messages;
    }

    private OutboxMessage toMessage(DomainEvent event) {
        Objects.requireNonNull(event, "Domain event cannot be null");
        return OutboxMessage.pending(
                event.eventId(),
                event.aggregateId().toString(),
                event.eventType(),
                serializer.serialize(event),
                event.occurredAt());
    }
}
