-- One financial account per org OR per independent operator
CREATE TABLE operator_accounts (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    org_id        UUID UNIQUE,
    owner_user_id UUID UNIQUE,
    created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT one_account_owner CHECK (
        (org_id IS NOT NULL AND owner_user_id IS NULL) OR
        (org_id IS NULL AND owner_user_id IS NOT NULL)
    )
);

-- Immutable double-entry platform ledger
-- Every fare creates 3 rows atomically (same tx_ref):
--   DEBIT  PASSENGER  userId       full fare
--   CREDIT OPERATOR   orgId/userId fare × (1 - commission)
--   CREDIT PLATFORM   null         fare × commission
CREATE TABLE platform_ledger (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tx_ref       UUID NOT NULL,
    account_type VARCHAR(20) NOT NULL CHECK (account_type IN ('PASSENGER','OPERATOR','PLATFORM')),
    account_id   UUID,
    entry_type   VARCHAR(10) NOT NULL CHECK (entry_type IN ('DEBIT','CREDIT')),
    amount       NUMERIC(12,2) NOT NULL CHECK (amount > 0),
    event_type   VARCHAR(30) NOT NULL CHECK (event_type IN ('FARE','TOPUP','SETTLEMENT','REFUND','COMMISSION')),
    trip_id      UUID,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_platform_ledger_tx     ON platform_ledger(tx_ref);
CREATE INDEX idx_platform_ledger_acct   ON platform_ledger(account_id) WHERE account_id IS NOT NULL;
CREATE INDEX idx_platform_ledger_type   ON platform_ledger(account_type, entry_type);
CREATE INDEX idx_platform_ledger_date   ON platform_ledger(created_at);
