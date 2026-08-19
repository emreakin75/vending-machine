package com.company.vendingmachine.vending.domain.event;

import com.company.vendingmachine.shared.domain.event.DomainEvent;
import com.company.vendingmachine.shared.domain.event.EventMetadata;
import com.company.vendingmachine.vending.domain.model.ReturnedMoney;
import com.company.vendingmachine.vending.domain.model.TransactionId;

public record TransactionExpired(
        EventMetadata metadata,
        TransactionId transactionId,
        ReturnedMoney returnedMoney) implements DomainEvent {
}
