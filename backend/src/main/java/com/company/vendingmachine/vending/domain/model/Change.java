package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Exact denomination combination returned to a customer.
 */
public final class Change {

    private final Map<Denomination, Integer> quantities;
    private final Money total;

    private Change(Map<Denomination, Integer> quantities) {
        Objects.requireNonNull(quantities, "Change quantities cannot be null");
        EnumMap<Denomination, Integer> validated = new EnumMap<>(Denomination.class);
        long totalAmount = 0;
        for (Denomination denomination : Denomination.values()) {
            int quantity = quantities.getOrDefault(denomination, 0);
            if (quantity < 0) {
                throw new IllegalArgumentException("Change quantity cannot be negative");
            }
            if (quantity > 0) {
                validated.put(denomination, quantity);
                totalAmount = Math.addExact(
                        totalAmount,
                        Math.multiplyExact((long) denomination.value(), quantity));
            }
        }
        this.quantities = Map.copyOf(validated);
        this.total = Money.of(totalAmount);
    }

    public static Change of(Map<Denomination, Integer> quantities) {
        return new Change(quantities);
    }

    public static Change none() {
        return new Change(Map.of());
    }

    public int quantity(Denomination denomination) {
        Objects.requireNonNull(denomination, "Denomination cannot be null");
        return quantities.getOrDefault(denomination, 0);
    }

    public Map<Denomination, Integer> quantities() {
        return quantities;
    }

    public List<Denomination> denominations() {
        List<Denomination> result = new ArrayList<>();
        quantities.forEach((denomination, quantity) -> {
            for (int index = 0; index < quantity; index++) {
                result.add(denomination);
            }
        });
        return List.copyOf(result);
    }

    public Money total() {
        return total;
    }

    public boolean isEmpty() {
        return quantities.isEmpty();
    }
}
