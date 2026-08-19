package com.company.vendingmachine.product.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record CreateProductRequest(
        @Schema(example = "Sparkling Water") @NotBlank String name,
        @Schema(example = "30", description = "Price in logical currency units") @Positive long price) {
}
