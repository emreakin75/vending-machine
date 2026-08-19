package com.company.vendingmachine.vending.api.response;

import com.company.vendingmachine.product.api.response.ProductResponse;
import com.company.vendingmachine.vending.application.AvailableProduct;

public record AvailableProductResponse(
        String slotCode,
        int quantity,
        boolean available,
        ProductResponse product) {

    public static AvailableProductResponse from(AvailableProduct availableProduct) {
        return new AvailableProductResponse(
                availableProduct.slotCode().value(),
                availableProduct.quantity(),
                availableProduct.quantity() > 0 && availableProduct.product().isActive(),
                ProductResponse.from(availableProduct.product()));
    }
}
