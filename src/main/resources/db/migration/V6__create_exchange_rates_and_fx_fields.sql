CREATE TABLE exchange_rates (
                                id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                                base_currency  VARCHAR(3) NOT NULL CHECK (base_currency IN ('CHF', 'EUR')),
                                quote_currency VARCHAR(3) NOT NULL CHECK (quote_currency IN ('CHF', 'EUR')),
                                rate           NUMERIC(19, 8) NOT NULL CHECK (rate > 0),
                                updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
                                UNIQUE (base_currency, quote_currency),
                                CHECK (base_currency <> quote_currency)
);

-- Fictional demo rates, maintained by admins through the API.
INSERT INTO exchange_rates (base_currency, quote_currency, rate)
VALUES ('CHF', 'EUR', 0.94000000),
       ('EUR', 'CHF', 1.06380000);

ALTER TABLE transfers
    ADD COLUMN converted_amount NUMERIC(19, 2),
    ADD COLUMN exchange_rate    NUMERIC(19, 8),
    ADD COLUMN fee_amount       NUMERIC(19, 2);

ALTER TABLE transfers DROP CONSTRAINT transfers_type_check;
ALTER TABLE transfers ADD CONSTRAINT transfers_type_check
    CHECK (type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER', 'FX_TRANSFER'));

ALTER TABLE transfers DROP CONSTRAINT transfers_check;
ALTER TABLE transfers ADD CONSTRAINT transfers_shape_check CHECK (
    (type = 'DEPOSIT' AND source_account_id IS NULL AND destination_account_id IS NOT NULL)
        OR (type = 'WITHDRAWAL' AND source_account_id IS NOT NULL AND destination_account_id IS NULL)
        OR (type IN ('TRANSFER', 'FX_TRANSFER')
        AND source_account_id IS NOT NULL AND destination_account_id IS NOT NULL
        AND source_account_id <> destination_account_id)
    );