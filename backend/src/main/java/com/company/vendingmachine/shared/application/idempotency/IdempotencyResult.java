package com.company.vendingmachine.shared.application.idempotency;

public record IdempotencyResult<T>(T body, int responseStatus, boolean replayed) {
}
