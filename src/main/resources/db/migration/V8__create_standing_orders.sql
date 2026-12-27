CREATE TABLE standing_orders (
                                 id                     BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                 source_account_id      BIGINT NOT NULL REFERENCES accounts (id),
                                 destination_account_id BIGINT NOT NULL REFERENCES accounts (id),
                                 amount                 NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
                                 description            VARCHAR(140),
                                 day_of_month           INTEGER NOT NULL CHECK (day_of_month BETWEEN 1 AND 28),
                                 status                 VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                                     CHECK (status IN ('ACTIVE', 'CANCELLED')),
                                 next_execution_date    DATE NOT NULL,
                                 last_executed_at       TIMESTAMPTZ,
                                 last_failure_reason    VARCHAR(255),
                                 created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
                                 CHECK (source_account_id <> destination_account_id)
);

CREATE INDEX idx_standing_orders_due
    ON standing_orders (status, next_execution_date);