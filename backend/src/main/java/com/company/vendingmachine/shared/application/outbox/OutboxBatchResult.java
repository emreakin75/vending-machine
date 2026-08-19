package com.company.vendingmachine.shared.application.outbox;

public record OutboxBatchResult(int attempted, int published, int failed) {
}
