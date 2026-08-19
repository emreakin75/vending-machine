package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CashInventoryTest {

    @Test
    void tracksCountsAndDerivedTotal() {
        CashInventory inventory = CashInventory.from(Map.of(
                Denomination.FIVE, 2,
                Denomination.TWENTY, 3));

        assertThat(inventory.quantity(Denomination.FIVE)).isEqualTo(2);
        assertThat(inventory.quantity(Denomination.TEN)).isZero();
        assertThat(inventory.quantity(Denomination.TWENTY)).isEqualTo(3);
        assertThat(inventory.total()).isEqualTo(Money.of(70));
    }

    @Test
    void rejectsNegativeQuantity() {
        assertThatThrownBy(() -> CashInventory.from(Map.of(Denomination.FIVE, -1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Cash quantity cannot be negative");
    }

    @Test
    void refillsPositiveQuantity() {
        CashInventory inventory = CashInventory.empty();

        inventory.refill(Denomination.TEN, 3);

        assertThat(inventory.quantity(Denomination.TEN)).isEqualTo(3);
    }

    @Test
    void depositsDenominationsAtomically() {
        CashInventory inventory = CashInventory.from(Map.of(Denomination.TWENTY, 1));

        inventory.deposit(List.of(Denomination.TWENTY, Denomination.FIVE));

        assertThat(inventory.quantity(Denomination.TWENTY)).isEqualTo(2);
        assertThat(inventory.quantity(Denomination.FIVE)).isEqualTo(1);
    }

    @Test
    void withdrawsExactChange() {
        CashInventory inventory = CashInventory.from(Map.of(
                Denomination.TWENTY, 3,
                Denomination.FIVE, 1));
        Change change = Change.of(Map.of(Denomination.TWENTY, 2, Denomination.FIVE, 1));

        inventory.withdraw(change);

        assertThat(inventory.quantity(Denomination.TWENTY)).isEqualTo(1);
        assertThat(inventory.quantity(Denomination.FIVE)).isZero();
    }

    @Test
    void failedWithdrawalDoesNotPartiallyMutateInventory() {
        CashInventory inventory = CashInventory.from(Map.of(
                Denomination.TWENTY, 1,
                Denomination.FIVE, 1));
        Change change = Change.of(Map.of(Denomination.TWENTY, 2, Denomination.FIVE, 1));

        assertThatThrownBy(() -> inventory.withdraw(change))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Insufficient cash for denomination: 20");
        assertThat(inventory.quantity(Denomination.TWENTY)).isEqualTo(1);
        assertThat(inventory.quantity(Denomination.FIVE)).isEqualTo(1);
    }

    @Test
    void copyWithAdditionalMoneyDoesNotMutateOriginal() {
        CashInventory inventory = CashInventory.from(Map.of(Denomination.FIVE, 1));

        CashInventory copy = inventory.copyWith(List.of(Denomination.TWENTY));

        assertThat(copy.quantity(Denomination.TWENTY)).isEqualTo(1);
        assertThat(inventory.quantity(Denomination.TWENTY)).isZero();
    }
}
