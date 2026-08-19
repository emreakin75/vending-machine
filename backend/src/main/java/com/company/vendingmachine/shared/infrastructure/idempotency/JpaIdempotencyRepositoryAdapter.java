package com.company.vendingmachine.shared.infrastructure.idempotency;

import com.company.vendingmachine.shared.application.idempotency.IdempotencyRecord;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyRepository;
import com.company.vendingmachine.shared.application.idempotency.IdempotencyScope;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class JpaIdempotencyRepositoryAdapter implements IdempotencyRepository {

    private final SpringDataIdempotencyRepository repository;

    public JpaIdempotencyRepositoryAdapter(SpringDataIdempotencyRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<IdempotencyRecord> findByScope(IdempotencyScope scope) {
        return repository.findByIdempotencyKeyAndMachineIdAndTransactionIdAndOperation(
                        scope.key(),
                        scope.machineId().value(),
                        scope.transactionId() == null ? null : scope.transactionId().value(),
                        scope.operation())
                .map(IdempotencyJpaEntity::toDomain);
    }

    @Override
    public IdempotencyRecord save(IdempotencyRecord record) {
        return repository.save(IdempotencyJpaEntity.from(record)).toDomain();
    }
}
