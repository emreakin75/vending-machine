package com.company.vendingmachine.shared.application.outbox;

import java.util.List;

public interface OutboxRepository {

    void saveAll(List<OutboxMessage> messages);

    List<OutboxMessage> findReadyForPublish(int limit, int maximumRetries);

    List<OutboxMessage> findAll();

    void save(OutboxMessage message);
}
