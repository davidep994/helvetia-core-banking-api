# ADR-0003: Idempotency keys and pessimistic locking

- Status: Accepted
- Date: 2026-12-27

## Context

Money movements must survive client retries and concurrent requests.
A retried transfer must not move money twice, and parallel transfers
must never overdraw an account or lose balance updates.

## Decision

- Every money-moving POST requires an `Idempotency-Key` header.
- The key is stored on the transfer row, protected by a partial unique
  index. Same key and same payload replays the original result with
  HTTP 200 and `Idempotency-Replayed: true`; same key with a different
  payload is rejected with `IDEMPOTENCY_KEY_REUSED`.
- Concurrent requests with the same key are serialized with a
  PostgreSQL advisory lock (`pg_advisory_xact_lock`), so the second
  request waits and then replays the first result.
- Accounts are loaded with `SELECT ... FOR UPDATE` (pessimistic write
  lock) inside the movement transaction. Transfers lock both accounts
  in IBAN order, whichever direction the money flows, which makes
  deadlocks impossible by construction.
- A reconciliation endpoint compares the cached balance with the sum
  of the immutable ledger and reports any difference.

## Consequences

- Clients must generate and reuse a key per intended movement; this is
  the same contract real payment APIs expose.
- Pessimistic locking serializes movements on the same account. That is
  the correct trade-off for a bank: correctness first, and contention
  only exists where the money actually is.
- A concurrency integration test proves 20 parallel transfers of
  CHF 100 against a CHF 1,000 balance yield exactly 10 successes,
  10 `INSUFFICIENT_FUNDS` rejections, and a ledger that matches the
  final balance.