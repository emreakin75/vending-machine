package com.company.vendingmachine.shared.application.idempotency;

import com.company.vendingmachine.vending.api.request.InsertMoneyRequest;
import com.company.vendingmachine.vending.domain.model.MachineId;
import com.company.vendingmachine.vending.domain.model.TransactionId;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class IdempotencyServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-19T12:00:00Z");
    private final InMemoryRepository repository = new InMemoryRepository();
    private IdempotencyService service;
    private IdempotencyScope scope;

    @BeforeEach
    void setUp() {
        ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
        service = new IdempotencyService(
                repository,
                new RequestHasher(objectMapper),
                objectMapper,
                Clock.fixed(NOW, ZoneOffset.UTC));
        scope = new IdempotencyScope(
                UUID.randomUUID(),
                MachineId.generate(),
                TransactionId.generate(),
                IdempotencyOperation.INSERT_MONEY);
    }

    @Test
    void exactRetryReturnsStoredResponseWithoutRepeatingOperation() {
        AtomicInteger executions = new AtomicInteger();

        IdempotencyResult<TestResponse> first = service.execute(
                scope,
                new InsertMoneyRequest(20),
                200,
                TestResponse.class,
                () -> new TestResponse(executions.incrementAndGet(), 20));
        IdempotencyResult<TestResponse> retry = service.execute(
                scope,
                new InsertMoneyRequest(20),
                200,
                TestResponse.class,
                () -> new TestResponse(executions.incrementAndGet(), 40));

        assertThat(first.body()).isEqualTo(new TestResponse(1, 20));
        assertThat(first.replayed()).isFalse();
        assertThat(retry.body()).isEqualTo(first.body());
        assertThat(retry.replayed()).isTrue();
        assertThat(executions).hasValue(1);
        assertThat(repository.records).hasSize(1);
    }

    @Test
    void sameKeyWithDifferentRequestIsRejected() {
        service.execute(
                scope,
                new InsertMoneyRequest(20),
                200,
                TestResponse.class,
                () -> new TestResponse(1, 20));

        assertThatThrownBy(() -> service.execute(
                scope,
                new InsertMoneyRequest(50),
                200,
                TestResponse.class,
                () -> new TestResponse(2, 50)))
                .isInstanceOf(IdempotencyConflictException.class)
                .hasMessage("Idempotency key was already used with a different request");
    }

    @Test
    void failedOperationDoesNotCreateIdempotencyRecord() {
        assertThatThrownBy(() -> service.execute(
                scope,
                new InsertMoneyRequest(20),
                200,
                TestResponse.class,
                () -> { throw new IllegalStateException("operation failed"); }))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("operation failed");
        assertThat(repository.records).isEmpty();
    }

    private record TestResponse(int execution, int balance) {
    }

    private static final class InMemoryRepository implements IdempotencyRepository {

        private final Map<IdempotencyScope, IdempotencyRecord> records = new HashMap<>();

        @Override
        public Optional<IdempotencyRecord> findByScope(IdempotencyScope scope) {
            return Optional.ofNullable(records.get(scope));
        }

        @Override
        public IdempotencyRecord save(IdempotencyRecord record) {
            records.put(record.scope(), record);
            return record;
        }
    }
}
