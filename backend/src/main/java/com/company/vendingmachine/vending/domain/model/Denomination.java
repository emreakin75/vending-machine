package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;

import java.util.Arrays;

public enum Denomination {
    FIVE(5),
    TEN(10),
    TWENTY(20),
    FIFTY(50),
    ONE_HUNDRED(100);

    private final int value;

    Denomination(int value) {
        this.value = value;
    }

    public int value() {
        return value;
    }

    public Money asMoney() {
        return Money.of(value);
    }

    public static Denomination fromValue(int value) {
        return Arrays.stream(values())
                .filter(denomination -> denomination.value == value)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unsupported denomination: " + value));
    }
}
