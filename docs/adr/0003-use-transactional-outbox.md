# ADR-0003: Use a Transactional Outbox

## Context

Domain events must not be lost after business state commits, and an event must not escape for a purchase that later rolls back. Direct broker publication cannot share the PostgreSQL transaction.

## Decision

Persist domain events to an outbox table in the same transaction as aggregate and purchase changes. A scheduled worker claims pending records with PostgreSQL `FOR UPDATE SKIP LOCKED` and publishes them through an adapter with bounded retry state. The current adapter emits structured application logs. Assume at-least-once delivery and require future external consumers to be idempotent.

## Consequences

Business facts and integration intent are atomic. Successful logging delivery marks an event `PUBLISHED`; failures remain retryable as `FAILED`. Kafka or RabbitMQ is not added now; either can replace the logging adapter behind the publisher port later. Exactly-once delivery is not claimed.
