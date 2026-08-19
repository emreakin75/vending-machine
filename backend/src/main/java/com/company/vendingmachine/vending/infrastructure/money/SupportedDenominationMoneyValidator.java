package com.company.vendingmachine.vending.infrastructure.money;

import com.company.vendingmachine.vending.domain.model.Denomination;
import com.company.vendingmachine.vending.domain.service.MoneyValidator;

/**
 * Device-independent validator that treats supported denominations as authentic.
 */
public final class SupportedDenominationMoneyValidator implements MoneyValidator {

    @Override
    public Denomination validate(int value) {
        return Denomination.fromValue(value);
    }
}
