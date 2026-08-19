package com.company.vendingmachine.vending.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

public record RefillSlotRequest(@Schema(example = "10") @Positive int amount) {
}
