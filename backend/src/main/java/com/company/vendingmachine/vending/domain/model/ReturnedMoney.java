package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;

import java.util.List;
import java.util.Objects;

public record ReturnedMoney(List<Denomination> denominations, Money total) {

    public ReturnedMoney {
        Objects.requireNonNull(denominations, "Returned denominations cannot be null");
        denominations = List.copyOf(denominations);
        Money calculatedTotal = denominations.stream()
                .map(Denomination::asMoney)
                .reduce(Money.of(0), Money::add);
        Objects.requireNonNull(total, "Returned total cannot be null");
        if (!calculatedTotal.equals(total)) {
            throw new IllegalArgumentException("Returned money total does not match denominations");
        }
    }

    public static ReturnedMoney of(List<Denomination> denominations) {
        Objects.requireNonNull(denominations, "Returned denominations cannot be null");
        Money total = denominations.stream()
                .map(Denomination::asMoney)
                .reduce(Money.of(0), Money::add);
        return new ReturnedMoney(denominations, total);
    }
}
