package com.company.vendingmachine.product.domain.model;

import java.util.Objects;
import java.util.UUID;

/**
 * Strongly typed identity for a product.
 */
public record ProductId(UUID value) {

    public ProductId {
        Objects.requireNonNull(value, "Product id cannot be null");
    }

    public static ProductId generate() {
        return new ProductId(UUID.randomUUID());
    }

    public static ProductId of(String value) {
        Objects.requireNonNull(value, "Product id cannot be null");
        return new ProductId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
