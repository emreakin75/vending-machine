package com.company.vendingmachine.vending.api.request;

import jakarta.validation.constraints.Positive;

public record RefillCashRequest(@Positive int denomination, @Positive int amount) {
}
