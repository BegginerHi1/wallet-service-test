CREATE TABLE IF NOT EXISTS wallet_schema.wallets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    balance DECIMAL(19,2) NOT NULL,
    CONSTRAINT check_balance_positive CHECK (balance >= 0)
);