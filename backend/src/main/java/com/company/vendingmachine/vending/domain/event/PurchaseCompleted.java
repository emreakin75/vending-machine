package com.company.vendingmachine.vending.domain.event;

import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.domain.event.DomainEvent;
import com.company.vendingmachine.shared.domain.event.EventMetadata;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.model.Change;
import com.company.vendingmachine.vending.domain.model.TransactionId;

public record PurchaseCompleted(
        EventMetadata metadata,
        TransactionId transactionId,
        ProductId productId,
        String productName,
        Money unitPrice,
        Change change) implements DomainEvent {
}
