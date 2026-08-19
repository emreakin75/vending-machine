package com.company.vendingmachine.vending.application;

import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import com.company.vendingmachine.vending.domain.model.VendingMachine;
import com.company.vendingmachine.vending.domain.service.MoneyValidator;

import java.time.Instant;
import java.util.Objects;

/**
 * Validates an inserted value before allowing it into transaction escrow.
 */
public final class MoneyInsertionService {

    private final MoneyValidator moneyValidator;

    public MoneyInsertionService(MoneyValidator moneyValidator) {
        this.moneyValidator = Objects.requireNonNull(moneyValidator, "Money validator cannot be null");
    }

    public Money insert(VendingMachine machine, TransactionId transactionId, int value, Instant acceptedAt) {
        Objects.requireNonNull(machine, "Vending machine cannot be null");
        Denomination denomination = moneyValidator.validate(value);
        return machine.insertMoney(transactionId, denomination, acceptedAt);
    }
}
