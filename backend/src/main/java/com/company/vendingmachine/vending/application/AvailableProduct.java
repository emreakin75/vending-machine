package com.company.vendingmachine.vending.application;

import com.company.vendingmachine.product.domain.model.Product;
import com.company.vendingmachine.vending.domain.model.SlotCode;

import java.util.Objects;

public record AvailableProduct(SlotCode slotCode, int quantity, Product product) {

    public AvailableProduct {
        Objects.requireNonNull(slotCode, "Slot code cannot be null");
        if (quantity < 0) {
            throw new IllegalArgumentException("Quantity cannot be negative");
        }
        Objects.requireNonNull(product, "Product cannot be null");
    }
}
