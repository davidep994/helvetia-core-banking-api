CREATE TABLE audit_logs (
                            id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                            actor_customer_id BIGINT NOT NULL REFERENCES customers (id),
                            action            VARCHAR(50) NOT NULL,
                            target            VARCHAR(100) NOT NULL,
                            details           VARCHAR(255),
                            created_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_logs_created_at ON audit_logs (created_at DESC);