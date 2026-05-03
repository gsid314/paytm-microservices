-- ─────────────────────────────────────────────
--  Chart of Accounts
-- ─────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS chart_of_accounts (
    account_code   VARCHAR(10)    PRIMARY KEY,
    account_name   VARCHAR(100)   NOT NULL,
    account_type   VARCHAR(20)    NOT NULL,   -- ASSET, LIABILITY, EQUITY, REVENUE, EXPENSE
    normal_balance VARCHAR(10)    NOT NULL,   -- DEBIT or CREDIT
    description    VARCHAR(255),
    created_at     TIMESTAMP      NOT NULL DEFAULT NOW()
);

-- ─────────────────────────────────────────────
--  Journal Entry header (one per business event)
-- ─────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS journal_entry (
    id          BIGSERIAL      PRIMARY KEY,
    reference   VARCHAR(100)   NOT NULL UNIQUE,   -- e.g. TXN-uuid, TOPUP-uuid
    description VARCHAR(255)   NOT NULL,
    status      VARCHAR(20)    NOT NULL DEFAULT 'POSTED',  -- POSTED | VOIDED
    created_at  TIMESTAMP      NOT NULL DEFAULT NOW()
);

-- ─────────────────────────────────────────────
--  Journal Lines (always balanced: ΣDebit = ΣCredit)
-- ─────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS journal_line (
    id               BIGSERIAL      PRIMARY KEY,
    journal_entry_id BIGINT         NOT NULL REFERENCES journal_entry(id),
    account_code     VARCHAR(10)    NOT NULL REFERENCES chart_of_accounts(account_code),
    debit_amount     NUMERIC(19,4)  NOT NULL DEFAULT 0,
    credit_amount    NUMERIC(19,4)  NOT NULL DEFAULT 0,
    memo             VARCHAR(255),
    created_at       TIMESTAMP      NOT NULL DEFAULT NOW(),
    CONSTRAINT one_side_only CHECK (
        (debit_amount > 0 AND credit_amount = 0) OR
        (credit_amount > 0 AND debit_amount = 0)
    )
);

-- Indexes for fast account statement queries
CREATE INDEX idx_jl_account ON journal_line(account_code);
CREATE INDEX idx_je_reference ON journal_entry(reference);
CREATE INDEX idx_je_created ON journal_entry(created_at);

-- ─────────────────────────────────────────────
--  Seed: Chart of Accounts
-- ─────────────────────────────────────────────
INSERT INTO chart_of_accounts (account_code, account_name, account_type, normal_balance, description) VALUES
-- Assets
('1001', 'Cash / Float Account',          'ASSET',     'DEBIT',  'Pooled float representing total user funds held'),
('1002', 'Fees Receivable',               'ASSET',     'DEBIT',  'Transaction fees earned but not yet settled'),

-- Liabilities
('2001', 'User Wallet Payable',           'LIABILITY', 'CREDIT', 'Amount owed to all users — sum equals wallet balances'),
('2002', 'Pending Settlement',            'LIABILITY', 'CREDIT', 'Funds in transit, not yet cleared'),

-- Equity
('3001', 'Retained Earnings',             'EQUITY',   'CREDIT', 'Accumulated platform surplus'),

-- Revenue
('4001', 'Transaction Fee Revenue',       'REVENUE',  'CREDIT', 'Income from transfer fees charged to users'),
('4002', 'Topup Fee Revenue',             'REVENUE',  'CREDIT', 'Income from wallet topup processing fees'),

-- Expenses
('5001', 'Payment Gateway Expense',       'EXPENSE',  'DEBIT',  'Cost charged by payment gateway per topup'),
('5002', 'Fraud Loss Expense',            'EXPENSE',  'DEBIT',  'Write-offs due to confirmed fraud transactions')

ON CONFLICT (account_code) DO NOTHING;
