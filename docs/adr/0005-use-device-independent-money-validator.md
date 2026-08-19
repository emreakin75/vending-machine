# ADR-0005: Use a Device-Independent Money Validator

## Context

The central backend can validate configured denomination values but cannot physically authenticate coins or banknotes. Hardware protocols vary by validator and machine model.

## Decision

Expose `MoneyValidator` as a domain-facing port. Use `SupportedDenominationMoneyValidator` for the simulation and reserve a hardware/edge adapter for real devices.

## Consequences

Business rules remain testable and independent of vendor protocols. The case does not pretend to provide counterfeit detection. A real deployment must define an authenticated edge command/result protocol and implement the appropriate hardware adapter.
