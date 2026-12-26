# ADR-0001: Modular monolith instead of microservices

Date: 2026-12-26
Status: Accepted

## Context

Helvetia is a fictional core banking API built as a portfolio project.
Its hardest problems are transactional: a transfer must debit one account,
credit another and write both ledger entries atomically, and a retried
request must never move money twice.

## Decision

Build one Spring Boot application, organised by feature packages
(`customer`, `account`, `transfer`, `ledger`, `auth`, `fx`, `fraud`)
instead of technical layers. One PostgreSQL database, schema managed
by Flyway migrations. No microservices, no message broker.

## Why

- Atomicity is simple and provable inside one database transaction.
  Splitting accounts and transfers across services would turn a local
  transaction into a distributed one, for no benefit at this scale.
- A modular monolith keeps the option open: feature packages with clear
  boundaries can be extracted into services later, if load ever demands it.
- Operational simplicity matters: one deployable, one CI pipeline,
  tests that run the real thing against a real PostgreSQL.

## Consequences

- The whole application scales as one unit. Acceptable for a demo;
  the module boundaries are where a future split would happen.
- Discipline is required: modules talk through services, never by
  reaching into each other's tables.