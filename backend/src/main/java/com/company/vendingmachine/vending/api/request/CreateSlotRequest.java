package com.company.vendingmachine.vending.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record CreateSlotRequest(
        @Schema(example = "C1")
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9-]{1,20}")
        String code,
        @Schema(description = "Optional product to place in the new slot")
        UUID productId,
        @Schema(example = "10") @Min(0) int quantity) {
}
