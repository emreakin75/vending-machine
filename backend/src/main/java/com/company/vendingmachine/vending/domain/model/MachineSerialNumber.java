package com.company.vendingmachine.vending.domain.model;

import java.util.Locale;

/**
 * Human-facing identifier printed on a vending machine, such as VM-001.
 */
public record MachineSerialNumber(String value) {

    public MachineSerialNumber {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Machine serial number cannot be blank");
        }
        value = value.trim().toUpperCase(Locale.ROOT);
    }

    public static MachineSerialNumber of(String value) {
        return new MachineSerialNumber(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
