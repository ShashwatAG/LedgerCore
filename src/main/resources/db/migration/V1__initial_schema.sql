
-- ==========================================
-- LEDGERCORE
-- V1: Initial Database Schema
-- ==========================================

-- 1. ACCOUNTS TABLE

CREATE TABLE accounts (
                          id BIGSERIAL PRIMARY KEY,

                          owner_id BIGINT NOT NULL,

                          currency VARCHAR(3) NOT NULL
                              CHECK (currency ~ '^[A-Z]{3}$'),

    cached_balance BIGINT NOT NULL DEFAULT 0,

    version BIGINT NOT NULL DEFAULT 0,

    created_at TIMESTAMPTZ NOT NULL
        DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_account_owner_currency
        UNIQUE (owner_id, currency)
);

CREATE INDEX idx_accounts_owner
    ON accounts(owner_id);


-- 2. TRANSACTIONS TABLE

CREATE TABLE transactions (
                              id BIGSERIAL PRIMARY KEY,

                              idempotency_key VARCHAR(255) UNIQUE,

                              type VARCHAR(30) NOT NULL,

                              status VARCHAR(30) NOT NULL,

                              request_hash VARCHAR(64),

                              created_at TIMESTAMPTZ NOT NULL
                                  DEFAULT CURRENT_TIMESTAMP
);


-- 3. LEDGER ENTRIES TABLE

CREATE TABLE ledger_entries (
                                id BIGSERIAL PRIMARY KEY,

                                transaction_id BIGINT NOT NULL
                                    REFERENCES transactions(id),

                                account_id BIGINT NOT NULL
                                    REFERENCES accounts(id),

                                direction VARCHAR(10) NOT NULL
                                    CHECK (direction IN ('DEBIT', 'CREDIT')),

                                amount BIGINT NOT NULL
                                    CHECK (amount > 0),

                                created_at TIMESTAMPTZ NOT NULL
                                    DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_entries_account
    ON ledger_entries(account_id);

CREATE INDEX idx_entries_transaction
    ON ledger_entries(transaction_id);


-- 4. CREATE SYSTEM FUNDING ACCOUNT

INSERT INTO accounts (
    id,
    owner_id,
    currency,
    cached_balance,
    version
)
VALUES (
           1,
           0,
           'INR',
           0,
           0
       );

-- Synchronize the account ID sequence.

SELECT setval(
               pg_get_serial_sequence('accounts', 'id'),
               (SELECT MAX(id) FROM accounts)
       );
