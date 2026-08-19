package com.company.vendingmachine.vending.api.response;

import com.company.vendingmachine.vending.domain.model.VendingTransaction;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TransactionResponse(
        UUID id,
        String status,
        MoneyResponse balance,
        List<Integer> insertedMoney,
        Instant startedAt,
        Instant completedAt,
        Instant refundedAt,
        Instant expiredAt) {

    public static TransactionResponse from(VendingTransaction transaction) {
        return new TransactionResponse(
                transaction.id().value(),
                transaction.status().name(),
                MoneyResponse.from(transaction.balance()),
                transaction.insertedMoney().stream().map(denomination -> denomination.value()).toList(),
                transaction.startedAt(),
                transaction.completedAt(),
                transaction.refundedAt(),
                transaction.expiredAt());
    }
}
