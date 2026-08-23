package com.company.vendingmachine.shared.infrastructure.outbox;

import com.company.vendingmachine.shared.application.outbox.OutboxMessage;
import com.company.vendingmachine.shared.application.outbox.OutboxRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Repository
public class JpaOutboxRepositoryAdapter implements OutboxRepository {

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
    @Transactional
    public List<OutboxMessage> findReadyForPublish(int limit, int maximumRetries) {
        return repository.findReadyForPublish(limit, maximumRetries)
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
