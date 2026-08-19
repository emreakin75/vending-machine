package com.company.vendingmachine.shared.application.idempotency;

import java.util.Optional;

public interface IdempotencyRepository {

    Optional<IdempotencyRecord> findByScope(IdempotencyScope scope);

    IdempotencyRecord save(IdempotencyRecord record);
}
