# ADR-0001: Use a Modular Monolith

## Context

The product, vending, and shared reliability concerns need clear boundaries, but the case is small and purchase consistency spans inventory, cash, transaction, purchase, and events.

## Decision

Build one deployable Spring Boot application organized by domain module and clean/hexagonal layers. Keep repository and device concerns behind ports. Do not introduce microservices.

## Consequences

Local transactions and deployment stay simple while module ownership remains explicit. Modules may be extracted later, but the application currently scales and releases as one unit. Distributed failure modes and service-specific scaling are intentionally deferred.
