CREATE TABLE customers (
                           id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                           first_name    VARCHAR(80)  NOT NULL,
                           last_name     VARCHAR(80)  NOT NULL,
                           email         VARCHAR(255) NOT NULL UNIQUE,
                           password_hash VARCHAR(255) NOT NULL,
                           role          VARCHAR(20)  NOT NULL DEFAULT 'CUSTOMER'
                               CHECK (role IN ('CUSTOMER', 'ADMIN')),
                           status        VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                               CHECK (status IN ('ACTIVE', 'BLOCKED')),
                           created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
                           updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE accounts (
                          id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
                          customer_id  BIGINT       NOT NULL REFERENCES customers (id),
                          iban         VARCHAR(34)  NOT NULL UNIQUE,
                          currency     CHAR(3)      NOT NULL CHECK (currency IN ('CHF', 'EUR')),
                          type         VARCHAR(20)  NOT NULL CHECK (type IN ('CURRENT', 'SAVINGS')),
                          status       VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE'
                              CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
                          balance      NUMERIC(19,2) NOT NULL DEFAULT 0 CHECK (balance >= 0),
                          daily_limit  NUMERIC(19,2) NOT NULL DEFAULT 10000 CHECK (daily_limit > 0),
                          version      BIGINT       NOT NULL DEFAULT 0,
                          opened_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
                          closed_at    TIMESTAMPTZ
);

CREATE INDEX idx_accounts_customer_id ON accounts (customer_id);