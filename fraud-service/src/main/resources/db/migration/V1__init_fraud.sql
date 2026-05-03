-- ─────────────────────────────────────────────
--  Fraud Cases
-- ─────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS fraud_case (
    id                 BIGSERIAL      PRIMARY KEY,
    transaction_id     VARCHAR(100)   NOT NULL UNIQUE,
    sender_id          VARCHAR(100)   NOT NULL,
    receiver_id        VARCHAR(100),
    amount             NUMERIC(19,4)  NOT NULL,
    risk_score         NUMERIC(5,2)   NOT NULL,
    status             VARCHAR(20)    NOT NULL,     -- CONFIRMED | CLEARED
    rules_fired        TEXT,                         -- comma-separated rule names
    ml_features        TEXT,                         -- JSON snapshot of features used
    decision_reason    VARCHAR(500),
    created_at         TIMESTAMP      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_fc_sender     ON fraud_case(sender_id);
CREATE INDEX idx_fc_status     ON fraud_case(status);
CREATE INDEX idx_fc_created    ON fraud_case(created_at);
CREATE INDEX idx_fc_txn        ON fraud_case(transaction_id);

-- ─────────────────────────────────────────────
--  Transaction velocity window (rolling cache)
--  Tracks per-user tx counts for velocity rule
-- ─────────────────────────────────────────────
CREATE TABLE IF NOT EXISTS velocity_record (
    id             BIGSERIAL     PRIMARY KEY,
    user_id        VARCHAR(100)  NOT NULL,
    transaction_id VARCHAR(100)  NOT NULL,
    amount         NUMERIC(19,4) NOT NULL,
    created_at     TIMESTAMP     NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_vr_user_time ON velocity_record(user_id, created_at);
