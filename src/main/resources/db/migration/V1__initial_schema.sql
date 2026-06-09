-- Enable extensions
CREATE EXTENSION IF NOT EXISTS "pgcrypto";
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Core Tables
CREATE TABLE wallets (
                         id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                         user_id UUID NOT NULL UNIQUE,
                         balance NUMERIC(12, 2) NOT NULL DEFAULT 0.00
                             CHECK (balance >= 0),
                         currency VARCHAR(3) DEFAULT 'NPR',
                         version INTEGER NOT NULL DEFAULT 0, -- Optimistic locking
                         created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                         updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE transactions (
                              id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                              wallet_id UUID NOT NULL REFERENCES wallets(id) ON DELETE CASCADE,
                              idempotency_key UUID UNIQUE NOT NULL,
                              type varchar(20) NOT NULL CHECK (type IN ('TOPUP', 'FARE', 'REFUND', 'ADJUSTMENT')),
                              amount NUMERIC(12, 2) NOT NULL,
                              status VARCHAR(20) NOT NULL CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED', 'REVERSED', 'CANCELLED')),
                              reference_id TEXT, -- Links to trips/topups
                              external_id TEXT, -- Khalti/eSewa transaction ID
                              metadata JSONB DEFAULT '{}'::jsonb,
                              payment_url TEXT, -- For payment gateways
                              created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                              updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Audit Log (Optional but recommended)
CREATE TABLE ledger_entries (
                                id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                transaction_id UUID NOT NULL REFERENCES transactions(id),
                                wallet_id UUID NOT NULL REFERENCES wallets(id),
                                entry_type VARCHAR(10) NOT NULL CHECK (entry_type IN ('CREDIT', 'DEBIT')),
                                amount NUMERIC(12, 2) NOT NULL,
                                balance_snapshot NUMERIC(12, 2) NOT NULL,
                                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- Indexes
CREATE INDEX idx_wallets_user ON wallets(user_id);
CREATE INDEX idx_transactions_wallet ON transactions(wallet_id);
CREATE INDEX idx_transactions_external ON transactions(external_id)
    WHERE external_id IS NOT NULL;
CREATE INDEX idx_transactions_status ON transactions(status)
    WHERE status = 'PENDING';
