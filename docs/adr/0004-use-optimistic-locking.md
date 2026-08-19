# ADR-0004: Use Optimistic Locking

## Context

Two requests or backend replicas can attempt to buy the final item or update the same cash inventory concurrently. JVM locks do not protect a multi-instance deployment.

## Decision

Version the `VendingMachine` persistence record with JPA `@Version`. Translate a lost update into a stable `409 CONCURRENT_MODIFICATION` API response.

## Consequences

Only one writer can commit from a shared version, preserving aggregate invariants without long database locks. Under contention a caller must reload and retry deliberately. This case favors typical low-contention vending workloads over pessimistic serialization.
