package com.company.vendingmachine.vending.domain.service;

import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.model.CashInventory;
import com.company.vendingmachine.vending.domain.model.Change;
import com.company.vendingmachine.vending.domain.model.Denomination;

import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Bounded backtracking search that respects the available count of each denomination.
 */
public final class BoundedChangeCalculator implements ChangeCalculator {

    private static final Denomination[] DESCENDING_DENOMINATIONS =
            Arrays.stream(Denomination.values())
                    .sorted(Comparator.comparingInt(Denomination::value).reversed())
                    .toArray(Denomination[]::new);

    @Override
    public Optional<Change> calculate(Money requiredChange, CashInventory availableCash) {
        Objects.requireNonNull(requiredChange, "Required change cannot be null");
        Objects.requireNonNull(availableCash, "Available cash cannot be null");
        if (requiredChange.amount() == 0) {
            return Optional.of(Change.none());
        }

        EnumMap<Denomination, Integer> selection = new EnumMap<>(Denomination.class);
        boolean found = search(0, requiredChange.amount(), availableCash, selection);
        return found ? Optional.of(Change.of(selection)) : Optional.empty();
    }

    private boolean search(
            int denominationIndex,
            long remaining,
            CashInventory availableCash,
            Map<Denomination, Integer> selection) {
        if (remaining == 0) {
            return true;
        }
        if (denominationIndex == DESCENDING_DENOMINATIONS.length) {
            return false;
        }

        Denomination denomination = DESCENDING_DENOMINATIONS[denominationIndex];
        int maximumUsable = (int) Math.min(
                availableCash.quantity(denomination),
                remaining / denomination.value());

        for (int quantity = maximumUsable; quantity >= 0; quantity--) {
            if (quantity == 0) {
                selection.remove(denomination);
            } else {
                selection.put(denomination, quantity);
            }
            long nextRemaining = remaining - ((long) quantity * denomination.value());
            if (search(denominationIndex + 1, nextRemaining, availableCash, selection)) {
                return true;
            }
        }
        selection.remove(denomination);
        return false;
    }
}
