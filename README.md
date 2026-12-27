# Helvetia Core Banking API

[![CI](https://github.com/davidep994/helvetia-core-banking-api/actions/workflows/ci.yml/badge.svg)](https://github.com/davidep994/helvetia-core-banking-api/actions/workflows/ci.yml)

## Live demo

- **Web app:** https://helvetia-digital-banking.onrender.com

The API is deployed and publicly reachable:

- **API:** https://helvetia-core-banking-api.onrender.com
- **Swagger UI:** https://helvetia-core-banking-api.onrender.com/swagger-ui.html
- **Health:** https://helvetia-core-banking-api.onrender.com/actuator/health

Demo accounts (fictional data, seeded automatically):

| Role | Email | Password |
|---|---|---|
| Admin | `admin@helvetia.example` | `admin-demo-2026` |
| Customer | `anna.muster@example.ch` | `anna-demo-2026` |
| Customer | `lukas.frei@example.ch` | `lukas-demo-2026` |

Log in to get a JWT, then send it as `Authorization: Bearer <token>`:

```bash
curl -X POST https://helvetia-core-banking-api.onrender.com/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"anna.muster@example.ch","password":"anna-demo-2026"}'
```

> Note: the demo runs on a free tier and sleeps after ~15 minutes of
> inactivity, so the first request can take about a minute.

A fictional Swiss digital bank built as a portfolio project: CHF and EUR accounts
with Swiss IBANs, atomic and idempotent transfers, and an immutable double-entry
ledger — the way real core banking systems keep money correct.

> **Disclaimer:** Helvetia Bank is fictional. This is a demo project: no real money,
> no real payments, IBANs are generated for demonstration only.

## Why this project

Banks do not hire for themes, they hire for correctness. This project focuses on
the problems financial software actually has to solve:

- **Money is never a `double`** — amounts are `BigDecimal` with scale 2 and an explicit currency
- **Transfers are atomic** — debit, credit and both ledger entries succeed together or not at all
- **Retries are safe** — an idempotency key makes a double click harmless
- **History is immutable** — the ledger is append-only; corrections are reversals, never edits
- **Customers touch only their own accounts** — JWT authentication with role-based access

## Tech stack

- Java 21, Spring Boot, Spring Web, Spring Data JPA, Spring Security
- PostgreSQL with Flyway migrations
- JUnit 5, Mockito, integration and concurrency tests against real PostgreSQL
- Docker and Docker Compose
- GitHub Actions CI
- Angular frontend with JWT session handling

## Roadmap

- [x] Phase 0 — Foundations: repository, CI, Docker, Flyway
- [x] Phase 1 — Customers and accounts with Swiss IBAN (mod-97 check digits)
- [x] Phase 2 — Deposits, withdrawals, atomic transfers, double-entry ledger
- [x] Phase 3 — Idempotency and concurrency (parallel-transfer test)
- [x] Phase 4 — JWT security, CUSTOMER/ADMIN roles, ownership checks
- [x] Phase 5 — Online demo with seeded demo customers
- [x] Phase 6 — FX conversion, interest, standing orders, fraud rules
- [x] Phase 7 — Angular frontend
- [ ] Phase 8 — Architecture diagram, design decisions (ADRs), integration tests

## Design decisions

Key decisions are documented in `docs/adr/` as the project grows, starting with
why this is a modular monolith and not microservices.

## Author

Davide Pinna — Zürich, Switzerland.
Java developer in the making, hospitality professional by background.