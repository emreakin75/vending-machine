# ADR-0002: Use PostgreSQL

## Context

Sales require atomic updates across machine state, stock, cash, transactions, purchase history, idempotency records, and outbox events. Concurrency must work across application replicas.

## Decision

Use PostgreSQL as the system of record, JPA for persistence adapters, and Liquibase for repeatable schema and seed migrations.

## Consequences

ACID transactions, unique constraints, and optimistic locking provide strong consistency. Local development needs a database, addressed by Docker Compose and Testcontainers. Horizontal database scaling is not solved in this case.
