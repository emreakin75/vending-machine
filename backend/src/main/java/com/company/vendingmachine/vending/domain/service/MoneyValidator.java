package com.company.vendingmachine.vending.domain.service;

import com.company.vendingmachine.vending.domain.model.Denomination;

/**
 * Port for validating the value and authenticity of inserted physical money.
 */
public interface MoneyValidator {

    Denomination validate(int value);
}
