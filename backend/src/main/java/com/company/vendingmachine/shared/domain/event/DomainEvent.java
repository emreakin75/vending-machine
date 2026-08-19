package com.company.vendingmachine.shared.domain.event;

import com.company.vendingmachine.vending.domain.model.MachineId;

import java.time.Instant;
import java.util.UUID;

public interface DomainEvent {

    EventMetadata metadata();

    default UUID eventId() {
        return metadata().eventId();
    }

    default MachineId aggregateId() {
        return metadata().aggregateId();
    }

    default Instant occurredAt() {
        return metadata().occurredAt();
    }

    default String eventType() {
        return getClass().getSimpleName();
    }
}
