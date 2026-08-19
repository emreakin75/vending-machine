package com.company.vendingmachine.vending.domain.service;

import com.company.vendingmachine.shared.domain.model.Money;
import com.company.vendingmachine.vending.domain.model.CashInventory;
import com.company.vendingmachine.vending.domain.model.Change;

import java.util.Optional;

public interface ChangeCalculator {

    Optional<Change> calculate(Money requiredChange, CashInventory availableCash);
}
