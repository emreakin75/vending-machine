package com.company.vendingmachine.vending.infrastructure;

import com.company.vendingmachine.shared.application.outbox.EventSerializer;
import com.company.vendingmachine.shared.application.outbox.EventPublisher;
import com.company.vendingmachine.shared.application.idempotency.RequestHasher;
import com.company.vendingmachine.shared.application.outbox.OutboxBatchPublisher;
import com.company.vendingmachine.shared.application.outbox.OutboxRepository;
import com.company.vendingmachine.shared.application.outbox.OutboxWriter;
import com.company.vendingmachine.shared.infrastructure.outbox.JacksonEventSerializer;
import com.company.vendingmachine.vending.application.MoneyInsertionService;
import com.company.vendingmachine.vending.domain.service.BoundedChangeCalculator;
import com.company.vendingmachine.vending.domain.service.ChangeCalculator;
import com.company.vendingmachine.vending.domain.service.MoneyValidator;
import com.company.vendingmachine.vending.domain.service.TransactionExpirationPolicy;
import com.company.vendingmachine.vending.infrastructure.money.SupportedDenominationMoneyValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.Duration;

@Configuration(proxyBeanMethods = false)
public class VendingApplicationConfiguration {

    @Bean
    MoneyValidator moneyValidator() {
        return new SupportedDenominationMoneyValidator();
    }

    @Bean
    MoneyInsertionService moneyInsertionService(MoneyValidator moneyValidator) {
        return new MoneyInsertionService(moneyValidator);
    }

    @Bean
    ChangeCalculator changeCalculator() {
        return new BoundedChangeCalculator();
    }

    @Bean
    TransactionExpirationPolicy transactionExpirationPolicy(
            @Value("${vending.transaction.timeout-minutes:5}") long timeoutMinutes) {
        return new TransactionExpirationPolicy(Duration.ofMinutes(timeoutMinutes));
    }

    @Bean
    EventSerializer eventSerializer(ObjectMapper objectMapper) {
        return new JacksonEventSerializer(objectMapper);
    }

    @Bean
    OutboxWriter outboxWriter(OutboxRepository repository, EventSerializer serializer) {
        return new OutboxWriter(repository, serializer);
    }

    @Bean
    OutboxBatchPublisher outboxBatchPublisher(
            OutboxRepository repository,
            EventPublisher eventPublisher) {
        return new OutboxBatchPublisher(repository, eventPublisher);
    }

    @Bean
    Clock vendingClock() {
        return Clock.systemUTC();
    }

    @Bean
    RequestHasher requestHasher(ObjectMapper objectMapper) {
        return new RequestHasher(objectMapper);
    }
}
