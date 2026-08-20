package com.company.vendingmachine.vending.api.response;

import com.company.vendingmachine.vending.domain.model.Slot;

import java.util.UUID;

public record SlotResponse(UUID id, String code, UUID productId, int quantity, boolean available) {

    public static SlotResponse from(Slot slot) {
        return new SlotResponse(
                slot.id().value(),
                slot.code().value(),
                slot.productId() == null ? null : slot.productId().value(),
                slot.quantity(),
                slot.isAvailable());
    }
}
