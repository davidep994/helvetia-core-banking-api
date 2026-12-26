CREATE TABLE transfers (
                           id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                           reference              VARCHAR(36)  NOT NULL UNIQUE,
                           type                   VARCHAR(20)  NOT NULL
                               CHECK (type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER')),
                           status                 VARCHAR(20)  NOT NULL DEFAULT 'COMPLETED'
                               CHECK (status IN ('COMPLETED', 'REVERSED')),
                           source_account_id      BIGINT REFERENCES accounts (id),
                           destination_account_id BIGINT REFERENCES accounts (id),
                           amount                 NUMERIC(19,2) NOT NULL CHECK (amount > 0),
                           currency               VARCHAR(3)   NOT NULL CHECK (currency IN ('CHF', 'EUR')),
                           description            VARCHAR(140),
                           created_at             TIMESTAMPTZ  NOT NULL DEFAULT now(),
                           CHECK (
                               (type = 'DEPOSIT'    AND source_account_id IS NULL     AND destination_account_id IS NOT NULL) OR
                               (type = 'WITHDRAWAL' AND source_account_id IS NOT NULL AND destination_account_id IS NULL) OR
                               (type = 'TRANSFER'   AND source_account_id IS NOT NULL AND destination_account_id IS NOT NULL
                                   AND source_account_id <> destination_account_id)
                               )
);

CREATE TABLE ledger_entries (
                                id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                account_id    BIGINT        NOT NULL REFERENCES accounts (id),
                                transfer_id   BIGINT        NOT NULL REFERENCES transfers (id),
                                direction     VARCHAR(10)   NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
                                amount        NUMERIC(19,2) NOT NULL CHECK (amount <> 0),
                                balance_after NUMERIC(19,2) NOT NULL CHECK (balance_after >= 0),
                                created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
                                CHECK (
                                    (direction = 'CREDIT' AND amount > 0) OR
                                    (direction = 'DEBIT'  AND amount < 0)
                                    )
);

CREATE INDEX idx_ledger_entries_account_id ON ledger_entries (account_id, created_at DESC);
CREATE INDEX idx_transfers_source_account_id ON transfers (source_account_id, created_at DESC);
CREATE INDEX idx_transfers_destination_account_id ON transfers (destination_account_id, created_at DESC);

CREATE OR REPLACE FUNCTION forbid_ledger_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'ledger_entries are immutable';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_ledger_entries_immutable
    BEFORE UPDATE OR DELETE ON ledger_entries
    FOR EACH ROW EXECUTE FUNCTION forbid_ledger_mutation();