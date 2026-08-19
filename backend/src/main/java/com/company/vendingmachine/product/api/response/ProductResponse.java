package com.company.vendingmachine.product.api.response;

import com.company.vendingmachine.product.domain.model.Product;
import com.company.vendingmachine.vending.api.response.MoneyResponse;

import java.util.UUID;

public record ProductResponse(UUID id, String name, MoneyResponse price, boolean active) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(
                product.id().value(),
                product.name(),
                MoneyResponse.from(product.price()),
                product.isActive());
    }
}
