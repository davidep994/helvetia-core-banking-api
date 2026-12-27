ALTER TABLE transfers
    ADD COLUMN idempotency_key VARCHAR(100);

CREATE UNIQUE INDEX idx_transfers_idempotency_key
    ON transfers (idempotency_key)
    WHERE idempotency_key IS NOT NULL;