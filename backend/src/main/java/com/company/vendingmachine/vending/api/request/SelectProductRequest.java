package com.company.vendingmachine.vending.api.request;

import jakarta.validation.constraints.NotBlank;

public record SelectProductRequest(@NotBlank String slotCode) {
}
