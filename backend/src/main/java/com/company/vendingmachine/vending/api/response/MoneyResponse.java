package com.company.vendingmachine.vending.api.response;

import com.company.vendingmachine.shared.domain.model.Money;

public record MoneyResponse(long amount, String currency) {

    public static MoneyResponse from(Money money) {
        return new MoneyResponse(money.amount(), money.currency().name());
    }
}
