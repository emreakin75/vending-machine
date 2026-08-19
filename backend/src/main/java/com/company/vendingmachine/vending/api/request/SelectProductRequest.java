package com.company.vendingmachine.vending.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record SelectProductRequest(@Schema(example = "A1") @NotBlank String slotCode) {
}
