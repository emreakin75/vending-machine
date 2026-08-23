# Reliability, Consistency, and Failure Handling

## Atomic purchase boundary

```mermaid
flowchart TB
    Begin[BEGIN] --> Load[Load machine + version]
    Load --> Decide[Run aggregate rules]
    Decide --> Machine[Update machine, slot, cash, transaction]
    Machine --> Purchase[Insert purchase snapshot]
    Purchase --> Events[Insert outbox events]
    Events --> Commit[COMMIT]
    Decide -. domain error .-> Rollback[ROLLBACK]
    Machine -. optimistic conflict .-> Rollback
    Purchase -. storage error .-> Rollback
    Events -. storage error .-> Rollback
```

The database never exposes a purchase without its corresponding inventory/cash update and durable event. It also never exposes an event for a rolled-back purchase.

## Transactional outbox

Outbox records move through `PENDING`, `PUBLISHED`, or `FAILED`. A scheduled batch worker claims ready events with PostgreSQL `FOR UPDATE SKIP LOCKED`, publishes them through the current structured logging adapter, then records the result. Delivery is treated as at-least-once: a crash after dispatch but before marking published may cause a replay, so future external consumers must be idempotent. The design does not claim exactly-once delivery.

No Kafka or RabbitMQ is needed for this case. A future broker publisher can replace `LoggingEventPublisher` behind the existing `EventPublisher` boundary without moving domain behavior or changing the atomic write path.

## Command idempotency

```mermaid
sequenceDiagram
    participant Client
    participant Service
    participant DB
    Client->>Service: command + Idempotency-Key K
    Service->>DB: find scope(K, machine, tx, operation)
    alt first request
        Service->>Service: hash canonical request
        Service->>DB: domain mutation + response record
        Service-->>Client: response, replayed=false
    else same key and same hash
        DB-->>Service: stored status + JSON
        Service-->>Client: stored response, replayed=true
    else same key and different hash
        Service-->>Client: 409 IDEMPOTENCY_KEY_REUSED
    end
```

The unique database key is scoped by key, machine, transaction, and operation. The stored request hash prevents accidental key reuse. The response is committed atomically with the mutation, so a failed command does not poison later retries.

## Concurrent updates

`vending_machine.version` is mapped with JPA `@Version`. Competing writers may read the same state, but only the first matching-version update commits. The loser is translated to `409 CONCURRENT_MODIFICATION`; the client may reload and decide whether retrying still makes business sense.

This protects last-item stock and cash invariants across threads and application replicas. A database integration test forces two transactions to read the same version and verifies one success, one conflict, and one stock decrement.

## Failure matrix

| Failure | Observable result | Preserved property |
|---|---|---|
| Unsupported denomination | `400 INVALID_DENOMINATION` | Escrow unchanged |
| Insufficient balance | `409 INSUFFICIENT_BALANCE` | Stock/cash/escrow unchanged |
| Empty slot | `409 PRODUCT_OUT_OF_STOCK` | Money remains refundable |
| No exact change | `409 CHANGE_NOT_AVAILABLE` | No product or cash mutation |
| Duplicate command retry | Stored response replayed | Mutation occurs once |
| Idempotency key/body mismatch | `409 IDEMPOTENCY_KEY_REUSED` | Original record remains authoritative |
| Concurrent last-item sale | One `409 CONCURRENT_MODIFICATION` | Exactly one product sold |
| Outbox handler failure | Event remains retryable/failed | Business commit is not lost |

## Test evidence

- Pure domain tests exercise money arithmetic, denomination validation, bounded change, state transitions, refund, expiration, and failure atomicity.
- Application tests verify repository and outbox orchestration.
- MockMvc tests verify contracts and `ProblemDetail` mappings.
- Testcontainers tests run Liquibase and persistence/idempotency/concurrency scenarios against real PostgreSQL.
- Docker Compose health and route checks verify the assembled deployment.
