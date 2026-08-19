package com.company.vendingmachine.vending.domain.event;

import com.company.vendingmachine.shared.domain.event.DomainEvent;
import com.company.vendingmachine.shared.domain.event.EventMetadata;
import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.TransactionId;

public record MoneyAccepted(
        EventMetadata metadata,
        TransactionId transactionId,
        Denomination denomination,
        Money balance) implements DomainEvent {
}
