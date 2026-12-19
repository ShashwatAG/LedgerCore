
CREATE TABLE idempotency_records (

idempotency_key VARCHAR(255) PRIMARY KEY,

request_hash VARCHAR(64) NOT NULL,

status VARCHAR(20) NOT NULL
CHECK (status IN ('PROCESSING', 'COMPLETED')),

transaction_id BIGINT
REFERENCES transactions(id),

from_account_id BIGINT
 REFERENCES accounts(id),

to_account_id BIGINT
REFERENCES accounts(id),

amount_paise BIGINT,

sender_balance_after BIGINT,

receiver_balance_after BIGINT,

created_at TIMESTAMPTZ NOT NULL
DEFAULT CURRENT_TIMESTAMP,

expires_at TIMESTAMPTZ
);
