package com.company.vendingmachine.shared.infrastructure.idempotency;

import com.company.vendingmachine.shared.application.idempotency.IdempotencyOperation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface SpringDataIdempotencyRepository extends JpaRepository<IdempotencyJpaEntity, UUID> {

    Optional<IdempotencyJpaEntity> findByIdempotencyKeyAndMachineIdAndTransactionIdAndOperation(
            UUID idempotencyKey,
            UUID machineId,
            UUID transactionId,
            IdempotencyOperation operation);
}
