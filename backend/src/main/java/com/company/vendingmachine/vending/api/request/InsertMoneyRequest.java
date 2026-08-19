package com.company.vendingmachine.vending.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

public record InsertMoneyRequest(
        @Schema(example = "20", allowableValues = {"5", "10", "20", "50", "100"})
        @Positive int denomination) {
}
