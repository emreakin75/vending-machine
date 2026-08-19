package com.company.vendingmachine.shared.domain.event;

import com.company.vendingmachine.vending.domain.model.MachineId;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public record EventMetadata(UUID eventId, MachineId aggregateId, Instant occurredAt) {

    public EventMetadata {
        Objects.requireNonNull(eventId, "Event id cannot be null");
        Objects.requireNonNull(aggregateId, "Aggregate id cannot be null");
        Objects.requireNonNull(occurredAt, "Event occurrence time cannot be null");
    }

    public static EventMetadata create(MachineId aggregateId, Instant occurredAt) {
        return new EventMetadata(UUID.randomUUID(), aggregateId, occurredAt);
    }
}
