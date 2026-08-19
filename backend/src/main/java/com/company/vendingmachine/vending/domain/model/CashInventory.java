package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Denomination-level cash owned by one vending machine.
 */
public final class CashInventory {

    private final EnumMap<Denomination, Integer> quantities;

    private CashInventory(Map<Denomination, Integer> quantities) {
        Objects.requireNonNull(quantities, "Cash quantities cannot be null");
        this.quantities = new EnumMap<>(Denomination.class);
        for (Denomination denomination : Denomination.values()) {
            int quantity = quantities.getOrDefault(denomination, 0);
            if (quantity < 0) {
                throw new IllegalArgumentException("Cash quantity cannot be negative");
            }
            this.quantities.put(denomination, quantity);
        }
    }

    public static CashInventory empty() {
        return new CashInventory(Map.of());
    }

    public static CashInventory from(Map<Denomination, Integer> quantities) {
        return new CashInventory(quantities);
    }

    void refill(Denomination denomination, int amount) {
        Objects.requireNonNull(denomination, "Denomination cannot be null");
        if (amount <= 0) {
            throw new IllegalArgumentException("Cash refill amount must be positive");
        }
        quantities.put(denomination, Math.addExact(quantity(denomination), amount));
    }

    void deposit(Collection<Denomination> denominations) {
        Objects.requireNonNull(denominations, "Deposited denominations cannot be null");
        EnumMap<Denomination, Integer> updated = new EnumMap<>(quantities);
        for (Denomination denomination : denominations) {
            Objects.requireNonNull(denomination, "Deposited denomination cannot be null");
            updated.put(denomination, Math.addExact(updated.get(denomination), 1));
        }
        quantities.putAll(updated);
    }

    void withdraw(Change change) {
        Objects.requireNonNull(change, "Change cannot be null");
        for (Denomination denomination : Denomination.values()) {
            if (change.quantity(denomination) > quantity(denomination)) {
                throw new IllegalStateException("Insufficient cash for denomination: " + denomination.value());
            }
        }
        for (Denomination denomination : Denomination.values()) {
            quantities.put(denomination, quantity(denomination) - change.quantity(denomination));
        }
    }

    CashInventory copyWith(Collection<Denomination> additionalDenominations) {
        CashInventory copy = new CashInventory(quantities);
        copy.deposit(additionalDenominations);
        return copy;
    }

    public int quantity(Denomination denomination) {
        Objects.requireNonNull(denomination, "Denomination cannot be null");
        return quantities.get(denomination);
    }

    public Map<Denomination, Integer> quantities() {
        return Map.copyOf(quantities);
    }

    public Money total() {
        long amount = 0;
        for (Denomination denomination : Denomination.values()) {
            amount = Math.addExact(
                    amount,
                    Math.multiplyExact((long) denomination.value(), quantity(denomination)));
        }
        return Money.of(amount);
    }
}
