# ADR-0005: Banking features on the same ledger

## Status
Accepted (2026-12-27)

## Context
Phase 6 adds FX conversion, savings interest, standing orders, fraud rules
and CSV statements. Each feature moves money, so each one must respect the
invariants from ADR-0002 and ADR-0003: atomicity, idempotency, immutable
ledger, ownership.

## Decisions
- **FX conversion** is a transfer type of its own. The rate and the 0.5% fee
  are stored on the transfer; the fee is a separate ledger debit, so the
  customer sees exactly what the conversion cost. Rates are maintained by
  admins and every change is audit-logged.
- **Savings interest** runs monthly (scheduled job, Europe/Zurich) with an
  idempotency key per account and period, so a re-run can never double-pay.
  Rates live in configuration, not code.
- **Standing orders** execute daily for everything due, through the same
  transfer path as manual payments, with an idempotency key per order and
  execution date. Failures keep the order active, record the reason, and
  retry the next day.
- **Fraud rules** block single amounts at or above a configurable threshold
  (manual review) and velocity bursts (too many outgoing movements in a
  window). Flags are written to the audit log in a separate transaction so
  they survive the rollback of the blocked movement.
- **CSV statements** are generated from the ledger in chronological order,
  with proper field escaping.

## Consequences
- Every feature reuses the same locking, daily-limit and ledger machinery;
  there is exactly one code path that moves money.
- Scheduled jobs are idempotent by construction, which matters on a free
  tier where instances sleep and restart.
- Fraud thresholds are deliberately simple and configurable; a real bank
  would add risk scoring, but the audit trail is already in place.