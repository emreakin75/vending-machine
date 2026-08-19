package com.company.vendingmachine.vending.domain.service;

import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.model.CashInventory;
import com.company.vendingmachine.vending.domain.model.Change;
import com.company.vendingmachine.vending.domain.model.Denomination;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class BoundedChangeCalculatorTest {

    private final BoundedChangeCalculator calculator = new BoundedChangeCalculator();

    @Test
    void exactPaymentNeedsNoChange() {
        Optional<Change> result = calculator.calculate(Money.of(0), CashInventory.empty());

        assertThat(result).isPresent();
        assertThat(result.orElseThrow().isEmpty()).isTrue();
    }

    @Test
    void calculatesSimpleChange() {
        CashInventory inventory = CashInventory.from(Map.of(
                Denomination.FIFTY, 1,
                Denomination.TEN, 1,
                Denomination.FIVE, 1));

        Change change = calculator.calculate(Money.of(65), inventory).orElseThrow();

        assertThat(change.quantity(Denomination.FIFTY)).isEqualTo(1);
        assertThat(change.quantity(Denomination.TEN)).isEqualTo(1);
        assertThat(change.quantity(Denomination.FIVE)).isEqualTo(1);
        assertThat(change.total()).isEqualTo(Money.of(65));
    }

    @Test
    void findsAlternativeWhenGreedyChoiceWouldFail() {
        CashInventory inventory = CashInventory.from(Map.of(
                Denomination.FIFTY, 1,
                Denomination.TWENTY, 3,
                Denomination.FIVE, 1));

        Change change = calculator.calculate(Money.of(65), inventory).orElseThrow();

        assertThat(change.quantity(Denomination.FIFTY)).isZero();
        assertThat(change.quantity(Denomination.TWENTY)).isEqualTo(3);
        assertThat(change.quantity(Denomination.FIVE)).isEqualTo(1);
    }

    @Test
    void respectsBoundedInventoryCounts() {
        CashInventory inventory = CashInventory.from(Map.of(Denomination.TWENTY, 2));

        assertThat(calculator.calculate(Money.of(60), inventory)).isEmpty();
    }

    @Test
    void returnsEmptyWhenExactChangeIsImpossible() {
        CashInventory inventory = CashInventory.from(Map.of(
                Denomination.TWENTY, 3,
                Denomination.TEN, 1));

        assertThat(calculator.calculate(Money.of(65), inventory)).isEmpty();
    }

    @Test
    void calculationDoesNotMutateInventory() {
        CashInventory inventory = CashInventory.from(Map.of(Denomination.TWENTY, 3));

        calculator.calculate(Money.of(40), inventory);

        assertThat(inventory.quantity(Denomination.TWENTY)).isEqualTo(3);
    }
}
