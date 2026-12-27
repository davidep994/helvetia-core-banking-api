ALTER TABLE transfers DROP CONSTRAINT transfers_type_check;
ALTER TABLE transfers ADD CONSTRAINT transfers_type_check
    CHECK (type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER', 'FX_TRANSFER', 'INTEREST'));

ALTER TABLE transfers DROP CONSTRAINT transfers_shape_check;
ALTER TABLE transfers ADD CONSTRAINT transfers_shape_check CHECK (
    (type IN ('DEPOSIT', 'INTEREST')
        AND source_account_id IS NULL AND destination_account_id IS NOT NULL)
        OR (type = 'WITHDRAWAL' AND source_account_id IS NOT NULL AND destination_account_id IS NULL)
        OR (type IN ('TRANSFER', 'FX_TRANSFER')
        AND source_account_id IS NOT NULL AND destination_account_id IS NOT NULL
        AND source_account_id <> destination_account_id)
    );