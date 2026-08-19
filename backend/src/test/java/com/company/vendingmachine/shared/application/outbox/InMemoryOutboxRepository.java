package com.company.vendingmachine.shared.application.outbox;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class InMemoryOutboxRepository implements OutboxRepository {

    private final Map<java.util.UUID, OutboxMessage> messages = new LinkedHashMap<>();

    @Override
    public void saveAll(List<OutboxMessage> messages) {
        messages.forEach(this::save);
    }

    @Override
    public List<OutboxMessage> findReadyForPublish(int limit, int maximumRetries) {
        return messages.values().stream()
                .filter(message -> message.isPublishable(maximumRetries))
                .limit(limit)
                .toList();
    }

    @Override
    public List<OutboxMessage> findAll() {
        return all();
    }

    @Override
    public void save(OutboxMessage message) {
        messages.putIfAbsent(message.id(), message);
    }

    List<OutboxMessage> all() {
        return new ArrayList<>(messages.values());
    }
}
