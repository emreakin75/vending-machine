package com.company.vendingmachine.vending.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Technical identity of a slot within a vending machine.
 */
public record SlotId(UUID value) {

    public SlotId {
        Objects.requireNonNull(value, "Slot id cannot be null");
    }

    public static SlotId generate() {
        return new SlotId(UUID.randomUUID());
    }

    public static SlotId of(String value) {
        Objects.requireNonNull(value, "Slot id cannot be null");
        return new SlotId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
