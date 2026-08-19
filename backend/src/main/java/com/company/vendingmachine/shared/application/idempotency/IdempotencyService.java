package com.company.vendingmachine.shared.application.idempotency;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class IdempotencyService {

    private final IdempotencyRepository repository;
    private final RequestHasher requestHasher;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    public IdempotencyService(
            IdempotencyRepository repository,
            RequestHasher requestHasher,
            ObjectMapper objectMapper,
            Clock clock) {
        this.repository = repository;
        this.requestHasher = requestHasher;
        this.objectMapper = objectMapper;
        this.clock = clock;
    }

    @Transactional
    public <T> IdempotencyResult<T> execute(
            IdempotencyScope scope,
            Object logicalRequest,
            int responseStatus,
            Class<T> responseType,
            Supplier<T> operation) {
        Objects.requireNonNull(scope, "Idempotency scope cannot be null");
        Objects.requireNonNull(responseType, "Response type cannot be null");
        Objects.requireNonNull(operation, "Idempotent operation cannot be null");
        String requestHash = requestHasher.hash(logicalRequest);

        return repository.findByScope(scope)
                .map(existing -> replay(existing, requestHash, responseType))
                .orElseGet(() -> executeAndStore(
                        scope, requestHash, responseStatus, responseType, operation));
    }

    private <T> IdempotencyResult<T> replay(
            IdempotencyRecord existing,
            String requestHash,
            Class<T> responseType) {
        if (!existing.requestHash().equals(requestHash)) {
            throw new IdempotencyConflictException(
                    "Idempotency key was already used with a different request");
        }
        try {
            T body = objectMapper.readValue(existing.responseBody(), responseType);
            return new IdempotencyResult<>(body, existing.responseStatus(), true);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored idempotency response could not be read", exception);
        }
    }

    private <T> IdempotencyResult<T> executeAndStore(
            IdempotencyScope scope,
            String requestHash,
            int responseStatus,
            Class<T> responseType,
            Supplier<T> operation) {
        T body = responseType.cast(operation.get());
        try {
            String responseBody = objectMapper.writeValueAsString(body);
            repository.save(new IdempotencyRecord(
                    UUID.randomUUID(),
                    scope,
                    requestHash,
                    responseStatus,
                    responseBody,
                    clock.instant()));
            return new IdempotencyResult<>(body, responseStatus, false);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Idempotency response could not be serialized", exception);
        }
    }
}
