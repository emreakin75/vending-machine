package com.company.vendingmachine.vending.infrastructure.money;

import com.company.vendingmachine.vending.domain.model.Denomination;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SupportedDenominationMoneyValidatorTest {

    private final SupportedDenominationMoneyValidator validator = new SupportedDenominationMoneyValidator();

    @ParameterizedTest
    @EnumSource(Denomination.class)
    void acceptsSupportedDenominations(Denomination denomination) {
        assertThat(validator.validate(denomination.value())).isEqualTo(denomination);
    }

    @ParameterizedTest
    @ValueSource(ints = {-5, 0, 13, 27, 30, 200})
    void rejectsUnsupportedValues(int value) {
        assertThatThrownBy(() -> validator.validate(value))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Unsupported denomination: " + value);
    }
}
