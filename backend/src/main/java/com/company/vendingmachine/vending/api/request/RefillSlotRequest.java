package com.company.vendingmachine.vending.api.request;

import jakarta.validation.constraints.Positive;

public record RefillSlotRequest(@Positive int amount) {
}
