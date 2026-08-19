package com.company.vendingmachine.shared.application.idempotency;

import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.TransactionId;

import java.util.Objects;
import java.util.UUID;

public record IdempotencyScope(
        UUID key,
        MachineId machineId,
        TransactionId transactionId,
        IdempotencyOperation operation) {

    public IdempotencyScope {
        Objects.requireNonNull(key, "Idempotency key cannot be null");
        Objects.requireNonNull(machineId, "Machine id cannot be null");
        Objects.requireNonNull(operation, "Idempotency operation cannot be null");
    }
}
