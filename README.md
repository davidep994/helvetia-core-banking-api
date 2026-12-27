# Helvetia Core Banking API

[![CI](https://github.com/davidep994/helvetia-core-banking-api/actions/workflows/ci.yml/badge.svg)](https://github.com/davidep994/helvetia-core-banking-api/actions/workflows/ci.yml)

## Live demo

- **Web app:** https://helvetia.davidepinna.dev

The API is deployed and publicly reachable:

- **API:** https://api.davidepinna.dev
- **Swagger UI:** https://api.davidepinna.dev/swagger-ui.html
- **Health:** https://api.davidepinna.dev/actuator/health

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

## Screenshots
![Helvetia login](docs/images/login.png)
![Helvetia dashboard](docs/images/dashboard.png)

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

## Architecture

```mermaid
flowchart LR
    Browser["Browser"] --> Frontend["Angular frontend<br/>helvetia.davidepinna.dev"]
    Frontend -->|"HTTPS + JWT"| API["Spring Boot API<br/>api.davidepinna.dev"]

    subgraph Backend["Modular monolith"]
        Auth["auth<br/>JWT, roles, ownership"]
        Customers["customer"]
        Accounts["account<br/>IBAN, interest"]
        Transfers["transfer<br/>atomic movements"]
        Ledger["ledger<br/>immutable double-entry"]
        FX["fx<br/>rates and conversion"]
        Standing["standingorder"]
        Fraud["fraud<br/>rules and audit flags"]
        Admin["admin<br/>freeze, audit log"]
    end

    API --> Auth
    API --> Customers
    API --> Accounts
    API --> Transfers
    API --> FX
    API --> Standing
    Transfers --> Ledger
    Transfers --> Fraud
    Standing --> Transfers
    FX --> Transfers
    Admin --> Accounts

    Backend --> DB[("PostgreSQL<br/>Flyway migrations")]
    CI["GitHub Actions CI"] --> Tests["31 tests<br/>unit, integration, concurrency"]
    Tests --> DB
```

The backend is a modular monolith: one deployable application, one PostgreSQL
database, and clear module boundaries. That keeps transfers atomic with local
database transactions while avoiding the operational cost of microservices for
a project of this size.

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

## Design decisions

Key decisions are documented as Architecture Decision Records in `docs/adr/`:

- [ADR-0001 — Modular monolith](docs/adr/0001-modular-monolith.md)
- [ADR-0002 — Double-entry ledger](docs/adr/0002-double-entry-ledger.md)
- [ADR-0003 — Idempotency and locking](docs/adr/0003-idempotency-and-locking.md)
- [ADR-0004 — JWT security and ownership](docs/adr/0004-jwt-security-and-ownership.md)
- [ADR-0005 — Banking features](docs/adr/0005-banking-features.md)

## What I learned

- Correctness in financial software comes from invariants, not from careful
  clicking: balances cannot go negative, ledger entries cannot be edited, and
  every transfer is atomic.
- Idempotency is a user-experience feature. A double click, a retry, or a
  network timeout must never move money twice.
- Concurrency bugs do not appear in demos; they appear under parallel load.
  The parallel-transfer test proves that twenty simultaneous transfers cannot
  overdraw an account.
- Security is more than login. Ownership checks decide whose money can move,
  and admin powers must be audited.
- A deployed demo changes the value of a project. Recruiters and engineers can
  open the web app, log in, move fictional money, and read the API docs without
  installing anything.

## Author

Davide Pinna — Zürich, Switzerland.
Java developer in the making, hospitality professional by background.

Website: https://davidepinna.dev