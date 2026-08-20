package com.company.vendingmachine.vending.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AssignSlotProductRequest(
        @Schema(description = "Catalog product to place in the slot") @NotNull UUID productId,
        @Schema(example = "10", description = "Stock that belongs to the assigned product")
        @Min(0) int quantity) {
}
