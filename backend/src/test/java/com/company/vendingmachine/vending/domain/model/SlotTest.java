package com.company.vendingmachine.vending.domain.model;

import com.company.vendingmachine.product.domain.model.ProductId;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SlotTest {

    private static final SlotId SLOT_ID = SlotId.of("fb062155-2e29-4f7c-8b5b-2891cb429afb");
    private static final ProductId PRODUCT_ID = ProductId.of("c01d9a21-7f03-44bd-a20a-7900ce10c244");
    private static final SlotCode SLOT_CODE = SlotCode.of("A1");

    @Test
    void reportsAvailabilityFromQuantity() {
        assertThat(new Slot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 1).isAvailable()).isTrue();
        assertThat(new Slot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 0).isAvailable()).isFalse();
    }

    @Test
    void rejectsNegativeInitialQuantity() {
        assertThatThrownBy(() -> new Slot(SLOT_ID, SLOT_CODE, PRODUCT_ID, -1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Slot quantity cannot be negative");
    }

    @Test
    void refillsWithPositiveAmount() {
        Slot slot = new Slot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 2);

        slot.refill(3);

        assertThat(slot.quantity()).isEqualTo(5);
    }

    @Test
    void rejectsNonPositiveRefillWithoutChangingStock() {
        Slot slot = new Slot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 2);

        assertThatThrownBy(() -> slot.refill(0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Refill amount must be positive");
        assertThat(slot.quantity()).isEqualTo(2);
    }

    @Test
    void rejectsRefillOverflowWithoutChangingStock() {
        Slot slot = new Slot(SLOT_ID, SLOT_CODE, PRODUCT_ID, Integer.MAX_VALUE);

        assertThatThrownBy(() -> slot.refill(1)).isInstanceOf(ArithmeticException.class);
        assertThat(slot.quantity()).isEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void decreasesAvailableStockExactlyOnce() {
        Slot slot = new Slot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 2);

        slot.decreaseStock();

        assertThat(slot.quantity()).isEqualTo(1);
    }

    @Test
    void neverDecreasesStockBelowZero() {
        Slot slot = new Slot(SLOT_ID, SLOT_CODE, PRODUCT_ID, 0);

        assertThatThrownBy(slot::decreaseStock)
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("Slot is out of stock: A1");
        assertThat(slot.quantity()).isZero();
    }
}
