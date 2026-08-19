package com.company.vendingmachine.vending.domain.event;

import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.domain.event.DomainEvent;
import com.company.vendingmachine.shared.domain.event.EventMetadata;
import com.company.vendingmachine.vending.domain.model.SlotCode;
import com.company.vendingmachine.vending.domain.model.TransactionId;

public record ProductDispensed(
        EventMetadata metadata,
        TransactionId transactionId,
        ProductId productId,
        SlotCode slotCode,
        int remainingStock) implements DomainEvent {
}
