package com.company.vendingmachine.vending.domain.event;

import com.company.vendingmachine.product.domain.model.ProductId;
import com.company.vendingmachine.shared.domain.event.DomainEvent;
import com.company.vendingmachine.shared.domain.event.EventMetadata;
import com.company.vendingmachine.vending.domain.model.SlotCode;

public record StockDepleted(
        EventMetadata metadata,
        ProductId productId,
        SlotCode slotCode) implements DomainEvent {
}
