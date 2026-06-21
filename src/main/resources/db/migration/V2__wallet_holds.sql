-- Add locked_balance to wallets: tracks sum of active holds (available = balance - locked_balance)
ALTER TABLE wallets
    ADD COLUMN locked_balance NUMERIC(12, 2) NOT NULL DEFAULT 0.00
        CHECK (locked_balance >= 0);

-- Hold records: one per passenger lock-funds request
CREATE TABLE wallet_holds (
    hold_id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         UUID NOT NULL,
    wallet_id       UUID NOT NULL REFERENCES wallets(id) ON DELETE CASCADE,
    locked_amount   NUMERIC(12, 2) NOT NULL CHECK (locked_amount > 0),
    settled_amount  NUMERIC(12, 2) NOT NULL DEFAULT 0.00 CHECK (settled_amount >= 0),
    status          VARCHAR(16) NOT NULL DEFAULT 'ACTIVE'
                        CHECK (status IN ('ACTIVE', 'SETTLED', 'EXPIRED', 'OWED')),
    expires_at      TIMESTAMPTZ NOT NULL,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    settled_at      TIMESTAMPTZ,
    CONSTRAINT settled_lte_locked CHECK (settled_amount <= locked_amount)
);

CREATE INDEX idx_holds_user        ON wallet_holds(user_id);
CREATE INDEX idx_holds_status      ON wallet_holds(status) WHERE status = 'ACTIVE';
CREATE INDEX idx_holds_expires     ON wallet_holds(expires_at) WHERE status = 'ACTIVE';
