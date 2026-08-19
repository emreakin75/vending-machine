package com.company.vendingmachine.vending.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

public record RefillCashRequest(
        @Schema(example = "10", allowableValues = {"5", "10", "20", "50", "100"})
        @Positive int denomination,
        @Schema(example = "20") @Positive int amount) {
}
