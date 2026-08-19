package com.company.vendingmachine.shared.infrastructure.outbox;

import com.company.vendingmachine.shared.application.outbox.OutboxMessage;
import com.company.vendingmachine.shared.application.outbox.OutboxRepository;
import com.company.vendingmachine.shared.application.outbox.OutboxStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public class JpaOutboxRepositoryAdapter implements OutboxRepository {

    private static final List<OutboxStatus> READY_STATUSES =
            List.of(OutboxStatus.PENDING, OutboxStatus.FAILED);

    private final SpringDataOutboxRepository repository;

    public JpaOutboxRepositoryAdapter(SpringDataOutboxRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional
    public void saveAll(List<OutboxMessage> messages) {
        repository.saveAll(messages.stream().map(OutboxJpaEntity::from).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<OutboxMessage> findReadyForPublish(int limit, int maximumRetries) {
        return repository.findByStatusInAndRetryCountLessThanOrderByCreatedAtAsc(
                        READY_STATUSES, maximumRetries, PageRequest.of(0, limit))
                .stream()
                .map(OutboxJpaEntity::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<OutboxMessage> findAll() {
        return repository.findAll().stream().map(OutboxJpaEntity::toDomain).toList();
    }

    @Override
    @Transactional
    public void save(OutboxMessage message) {
        repository.save(OutboxJpaEntity.from(message));
    }
}
