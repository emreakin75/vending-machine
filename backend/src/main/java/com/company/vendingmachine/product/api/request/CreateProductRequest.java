package com.company.vendingmachine.product.api.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public record CreateProductRequest(@NotBlank String name, @Positive long price) {
}
