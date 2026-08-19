# ADR-0003: Use a Transactional Outbox

## Context

Domain events must not be lost after business state commits, and an event must not escape for a purchase that later rolls back. Direct broker publication cannot share the PostgreSQL transaction.

## Decision

Persist domain events to an outbox table in the same transaction as aggregate and purchase changes. Publish pending records through an adapter with bounded retry state. Assume at-least-once delivery and require idempotent consumers.

## Consequences

Business facts and integration intent are atomic. Publication is eventually consistent and requires polling/operations. Kafka or RabbitMQ is not added now; either can be introduced behind the publisher port later. Exactly-once delivery is not claimed.
