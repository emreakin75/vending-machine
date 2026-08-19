package com.company.vendingmachine.vending.api.request;

import jakarta.validation.constraints.Positive;

public record InsertMoneyRequest(@Positive int denomination) {
}
