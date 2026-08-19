package com.company.vendingmachine.shared.domain.model;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MoneyTest {

    @Test
    void createsAmountInLogicalUnitCurrency() {
        Money money = Money.of(25);

        assertThat(money.amount()).isEqualTo(25);
        assertThat(money.currency()).isEqualTo(Currency.UNIT);
        assertThat(money).hasToString("25 UNIT");
    }

    @Test
    void allowsZeroAmount() {
        assertThat(Money.of(0).amount()).isZero();
    }

    @Test
    void rejectsNegativeAmount() {
        assertThatThrownBy(() -> Money.of(-1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Money amount cannot be negative");
    }

    @Test
    void addsAmountsWithoutMutatingOperands() {
        Money first = Money.of(20);
        Money second = Money.of(15);

        Money result = first.add(second);

        assertThat(result).isEqualTo(Money.of(35));
        assertThat(first).isEqualTo(Money.of(20));
        assertThat(second).isEqualTo(Money.of(15));
    }

    @Test
    void rejectsAdditionOverflow() {
        assertThatThrownBy(() -> Money.of(Long.MAX_VALUE).add(Money.of(1)))
                .isInstanceOf(ArithmeticException.class);
    }

    @Test
    void subtractsAvailableAmount() {
        assertThat(Money.of(40).subtract(Money.of(15))).isEqualTo(Money.of(25));
    }

    @Test
    void rejectsSubtractionThatWouldBecomeNegative() {
        assertThatThrownBy(() -> Money.of(10).subtract(Money.of(20)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Money subtraction cannot result in a negative amount");
    }

    @Test
    void comparesAmounts() {
        assertThat(Money.of(40).isGreaterThanOrEqualTo(Money.of(35))).isTrue();
        assertThat(Money.of(35).isGreaterThanOrEqualTo(Money.of(35))).isTrue();
        assertThat(Money.of(30).isGreaterThanOrEqualTo(Money.of(35))).isFalse();
    }
}
