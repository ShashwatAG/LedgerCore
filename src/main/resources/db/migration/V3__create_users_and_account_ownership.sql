-- ==========================================
-- LEDGERCORE
-- V3: Users and Account Ownership
-- ==========================================

-- 1. USERS TABLE

CREATE TABLE users (
                       id BIGSERIAL PRIMARY KEY,

                       email VARCHAR(255) NOT NULL,

                       password_hash VARCHAR(255) NOT NULL,

                       enabled BOOLEAN NOT NULL DEFAULT TRUE,

                       created_at TIMESTAMPTZ NOT NULL
                                                DEFAULT CURRENT_TIMESTAMP
);

-- Ensure email addresses are unique regardless of case.
CREATE UNIQUE INDEX uq_users_email_lower
    ON users (LOWER(email));


-- 2. LINK ACCOUNTS TO REGISTERED USERS

-- Nullable to preserve existing accounts and
-- the system funding account.
ALTER TABLE accounts
    ADD COLUMN user_id BIGINT;

ALTER TABLE accounts
    ADD CONSTRAINT fk_accounts_user
        FOREIGN KEY (user_id)
            REFERENCES users(id)
            ON DELETE RESTRICT;


-- 3. UPDATE ACCOUNT UNIQUENESS

-- The old constraint used arbitrary owner IDs.
ALTER TABLE accounts
DROP CONSTRAINT uq_account_owner_currency;

-- Each registered user can have one account
-- per currency.
ALTER TABLE accounts
    ADD CONSTRAINT uq_account_user_currency
        UNIQUE (user_id, currency);