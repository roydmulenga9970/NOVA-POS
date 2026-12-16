-- D1: Sale idempotency.
-- Historical sales retain NULL keys and hashes.
-- Each business can use the same UUID independently.

ALTER TABLE sales
    ADD COLUMN idempotency_key UUID,
    ADD COLUMN request_hash VARCHAR(64);

ALTER TABLE sales
    ADD CONSTRAINT ck_sales_idempotency_pair
    CHECK (
        (idempotency_key IS NULL AND request_hash IS NULL)
        OR
        (idempotency_key IS NOT NULL AND request_hash IS NOT NULL)
    );

CREATE UNIQUE INDEX ux_sales_business_idempotency_key
    ON sales (business_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;
