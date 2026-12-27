# ADR-0004: JWT security, roles and ownership checks

- Status: Accepted
- Date: 2026-12-27

## Context

Until now the API trusted anyone who knew an IBAN. A bank API must
authenticate callers, authorize by role, and guarantee that customers
can only see and move their own money.

## Decision

- Stateless JWT authentication with Spring Security OAuth2 Resource
  Server. Tokens are HS256-signed, expire after 60 minutes, carry the
  customer id as subject and the role as a claim. The signing secret
  comes from the `JWT_SECRET` environment variable.
- Passwords are BCrypt-hashed from the first customer onward. Login
  returns the same `INVALID_CREDENTIALS` error for unknown email and
  wrong password, so registered emails cannot be enumerated.
- Public endpoints: registration and login only. Deposits and
  `/api/admin/**` require the ADMIN role; everything else under
  `/api/**` requires a valid token.
- Ownership is enforced in the service layer, not just the URL rules:
  customers read only their own profile, accounts, statements and
  transfers, and can withdraw or transfer only from their own
  accounts. Even admins cannot move a customer's money.
- Admin freeze/unfreeze actions write an audit log row with actor,
  action, target and timestamp in the same transaction.
- 401 and 403 responses use the same stable error format as the rest
  of the API.

## Consequences

- Clients must log in and send `Authorization: Bearer <token>` on
  every request; role changes take effect at the next login because
  the role lives inside the token.
- The first admin is promoted directly in the database, like a DBA
  bootstrap; public registration can never create an admin.
- Security is covered by end-to-end tests: unauthenticated requests
  get 401, wrong passwords get 401, other customers' accounts get
  403, and customers cannot deposit.