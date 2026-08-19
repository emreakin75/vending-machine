package com.company.vendingmachine.vending.domain.model;

import java.util.Locale;

/**
 * Human-facing slot selector, such as A1.
 */
public record SlotCode(String value) {

    public SlotCode {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Slot code cannot be blank");
        }
        value = value.trim().toUpperCase(Locale.ROOT);
    }

    public static SlotCode of(String value) {
        return new SlotCode(value);
    }

    @Override
    public String toString() {
        return value;
    }
}
