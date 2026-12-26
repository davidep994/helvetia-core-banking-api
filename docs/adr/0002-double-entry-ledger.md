# ADR-0002: Immutable double-entry ledger

Status: Accepted (2026-12-26)

## Context

A bank balance must always be explainable. Storing only a mutable
`balance` column makes it impossible to answer "how did we get this
number?", to audit movements, or to correct mistakes without
rewriting history.

## Decision

Every movement is recorded as a `Transfer` plus one or two
`LedgerEntry` rows, written in the same database transaction as the
balance update:

- A transfer between two Helvetia accounts writes two entries,
  a negative DEBIT on the source and a positive CREDIT on the
  destination, whose signed amounts sum to zero.
- Deposits and withdrawals cross the boundary of the bank, so they
  write a single entry against the outside world.
- Each entry stores the signed amount and the account balance
  immediately after the movement (`balance_after`).
- Ledger rows are immutable: a PostgreSQL trigger rejects UPDATE
  and DELETE. Mistakes are corrected with reversal entries, never
  by editing history.
- The cached `accounts.balance` must always equal the sum of the
  account's ledger entries; a reconciliation check will verify this.

## Consequences

- Statements and audits are a simple query over the ledger.
- Money is never created or destroyed inside the bank: internal
  transfers always net to zero.
- The ledger grows forever; archival is out of scope for this
  portfolio project.