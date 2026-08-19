package com.company.vendingmachine.shared.domain.model;

import java.util.Objects;

/**
 * Immutable monetary amount expressed in the case study's logical UNIT currency.
 */
public record Money(long amount, Currency currency) implements Comparable<Money> {

    public Money {
        if (amount < 0) {
            throw new IllegalArgumentException("Money amount cannot be negative");
        }
        Objects.requireNonNull(currency, "Currency cannot be null");
    }

    public static Money of(long amount) {
        return new Money(amount, Currency.UNIT);
    }

    public Money add(Money other) {
        requireSameCurrency(other);
        return new Money(Math.addExact(amount, other.amount), currency);
    }

    public Money subtract(Money other) {
        requireSameCurrency(other);
        if (amount < other.amount) {
            throw new IllegalArgumentException("Money subtraction cannot result in a negative amount");
        }
        return new Money(amount - other.amount, currency);
    }

    public boolean isGreaterThanOrEqualTo(Money other) {
        return compareTo(other) >= 0;
    }

    public boolean isPositive() {
        return amount > 0;
    }

    @Override
    public int compareTo(Money other) {
        requireSameCurrency(other);
        return Long.compare(amount, other.amount);
    }

    private void requireSameCurrency(Money other) {
        Objects.requireNonNull(other, "Money cannot be null");
        if (currency != other.currency) {
            throw new IllegalArgumentException("Money currencies must match");
        }
    }

    @Override
    public String toString() {
        return amount + " " + currency;
    }
}
