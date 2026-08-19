package com.company.vendingmachine.product.domain.model;

import com.company.vendingmachine.shared.domain.model.Money;

import java.util.Objects;

/**
 * Product entity. Machine-specific stock is deliberately not part of this model.
 */
public final class Product {

    private final ProductId id;
    private String name;
    private Money price;
    private boolean active;

    public Product(ProductId id, String name, Money price, boolean active) {
        this.id = Objects.requireNonNull(id, "Product id cannot be null");
        this.name = validatedName(name);
        this.price = validatedPrice(price);
        this.active = active;
    }

    public static Product create(ProductId id, String name, Money price) {
        return new Product(id, name, price, true);
    }

    public void rename(String newName) {
        name = validatedName(newName);
    }

    public void changePrice(Money newPrice) {
        price = validatedPrice(newPrice);
    }

    public void activate() {
        active = true;
    }

    public void deactivate() {
        active = false;
    }

    public ProductId id() {
        return id;
    }

    public String name() {
        return name;
    }

    public Money price() {
        return price;
    }

    public boolean isActive() {
        return active;
    }

    private static String validatedName(String name) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Product name cannot be blank");
        }
        return name.trim();
    }

    private static Money validatedPrice(Money price) {
        Objects.requireNonNull(price, "Product price cannot be null");
        if (!price.isPositive()) {
            throw new IllegalArgumentException("Product price must be positive");
        }
        return price;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Product product)) {
            return false;
        }
        return id.equals(product.id);
    }

    @Override
    public int hashCode() {
        return id.hashCode();
    }
}
