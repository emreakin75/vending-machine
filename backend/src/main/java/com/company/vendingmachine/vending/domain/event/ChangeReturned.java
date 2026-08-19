package com.company.vendingmachine.vending.domain.event;

import com.company.vendingmachine.shared.domain.event.DomainEvent;
import com.company.vendingmachine.shared.domain.event.EventMetadata;
import com.company.vendingmachine.vending.domain.model.Change;
import com.company.vendingmachine.vending.domain.model.TransactionId;

public record ChangeReturned(
        EventMetadata metadata,
        TransactionId transactionId,
        Change change) implements DomainEvent {
}
