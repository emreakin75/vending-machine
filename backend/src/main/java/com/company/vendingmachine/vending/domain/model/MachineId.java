package com.company.vendingmachine.vending.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Technical identity of a vending machine aggregate.
 */
public record MachineId(UUID value) {

    public MachineId {
        Objects.requireNonNull(value, "Machine id cannot be null");
    }

    public static MachineId generate() {
        return new MachineId(UUID.randomUUID());
    }

    public static MachineId of(String value) {
        Objects.requireNonNull(value, "Machine id cannot be null");
        return new MachineId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
