-- ============================================================================
-- Multi-Threaded Banking Transaction Processing System
-- PostgreSQL Database DDL (Schema, Constraints, and Indexes)
-- ============================================================================

DROP TABLE IF EXISTS failed_transactions CASCADE;
DROP TABLE IF EXISTS transaction_audit CASCADE;
DROP TABLE IF EXISTS transactions CASCADE;
DROP TABLE IF EXISTS accounts CASCADE;
DROP TABLE IF EXISTS customers CASCADE;

-- 1. CUSTOMER Table
CREATE TABLE customers (
    id              BIGSERIAL PRIMARY KEY,
    customer_code   VARCHAR(32)  NOT NULL UNIQUE,
    full_name       VARCHAR(120) NOT NULL,
    email           VARCHAR(150) NOT NULL UNIQUE,
    phone           VARCHAR(20)  NOT NULL,
    address         VARCHAR(255),
    status          VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_customer_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_customers_code  ON customers (customer_code);
CREATE INDEX idx_customers_email ON customers (email);

-- 2. ACCOUNT Table
CREATE TABLE accounts (
    id                  BIGSERIAL PRIMARY KEY,
    customer_id         BIGINT         NOT NULL REFERENCES customers(id) ON DELETE RESTRICT,
    account_holder_name VARCHAR(120)   NOT NULL,
    account_number      VARCHAR(18)    NOT NULL UNIQUE,
    account_type        VARCHAR(20)    NOT NULL DEFAULT 'SAVINGS',
    balance             NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    status              VARCHAR(20)    NOT NULL DEFAULT 'ACTIVE',
    version             BIGINT         NOT NULL DEFAULT 0,
    created_at          TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_account_balance_non_negative CHECK (balance >= 0.00),
    CONSTRAINT chk_account_type   CHECK (account_type IN ('SAVINGS', 'CURRENT')),
    CONSTRAINT chk_account_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'FROZEN', 'CLOSED')),
    CONSTRAINT chk_account_number_digits CHECK (account_number ~ '^[0-9]{6,18}$')
);

CREATE INDEX idx_accounts_number   ON accounts (account_number);
CREATE INDEX idx_accounts_customer ON accounts (customer_id);
CREATE INDEX idx_accounts_status   ON accounts (status);

-- 3. TRANSACTION Table
CREATE TABLE transactions (
    id                    BIGSERIAL PRIMARY KEY,
    transaction_id        VARCHAR(64)    NOT NULL UNIQUE,
    account_id            BIGINT         REFERENCES accounts(id) ON DELETE SET NULL,
    target_account_id     BIGINT         REFERENCES accounts(id) ON DELETE SET NULL,
    account_number        VARCHAR(18)    NOT NULL,
    target_account_number VARCHAR(18),
    transaction_type      VARCHAR(20)    NOT NULL,
    amount                NUMERIC(19, 2) NOT NULL,
    status                VARCHAR(20)    NOT NULL,
    failure_reason        VARCHAR(500),
    balance_before        NUMERIC(19, 2),
    balance_after         NUMERIC(19, 2),
    thread_name           VARCHAR(100),
    duration_ms           BIGINT,
    transaction_date      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_transaction_type   CHECK (transaction_type IN ('DEPOSIT', 'WITHDRAWAL', 'TRANSFER')),
    CONSTRAINT chk_transaction_status CHECK (status IN ('SUCCESS', 'FAILED', 'REJECTED')),
    CONSTRAINT chk_transaction_amount CHECK (status = 'REJECTED' OR amount > 0.00)
);

CREATE INDEX idx_transactions_txn_id         ON transactions (transaction_id);
CREATE INDEX idx_transactions_account_date   ON transactions (account_number, transaction_date DESC);
CREATE INDEX idx_transactions_target_account ON transactions (target_account_number);
CREATE INDEX idx_transactions_status         ON transactions (status);
CREATE INDEX idx_transactions_type_date      ON transactions (transaction_type, transaction_date);
CREATE INDEX idx_transactions_account_id     ON transactions (account_id);

-- 4. TRANSACTION_AUDIT Table
CREATE TABLE transaction_audit (
    id                    BIGSERIAL PRIMARY KEY,
    transaction_id        VARCHAR(64)  NOT NULL,
    account_number        VARCHAR(18),
    target_account_number VARCHAR(18),
    operation             VARCHAR(30)  NOT NULL,
    status                VARCHAR(20)  NOT NULL,
    amount                NUMERIC(19, 2),
    thread_name           VARCHAR(100) NOT NULL,
    duration_ms           BIGINT       NOT NULL DEFAULT 0,
    error_category        VARCHAR(50)  NOT NULL DEFAULT 'NONE',
    message               VARCHAR(500),
    created_at            TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_audit_txn_id         ON transaction_audit (transaction_id);
CREATE INDEX idx_audit_account_number ON transaction_audit (account_number);
CREATE INDEX idx_audit_created_at     ON transaction_audit (created_at DESC);

-- 5. FAILED_TRANSACTION Table
CREATE TABLE failed_transactions (
    id                    BIGSERIAL PRIMARY KEY,
    transaction_id        VARCHAR(64)  NOT NULL,
    account_id            BIGINT       REFERENCES accounts(id) ON DELETE SET NULL,
    account_number        VARCHAR(18),
    target_account_number VARCHAR(18),
    transaction_type      VARCHAR(20)  NOT NULL,
    amount                NUMERIC(19, 2),
    status                VARCHAR(20)  NOT NULL,
    error_category        VARCHAR(50)  NOT NULL,
    failure_reason        VARCHAR(500) NOT NULL,
    thread_name           VARCHAR(100),
    failed_at             TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_failed_txn_status CHECK (status IN ('FAILED', 'REJECTED'))
);

CREATE INDEX idx_failed_txn_id   ON failed_transactions (transaction_id);
CREATE INDEX idx_failed_reason   ON failed_transactions (failure_reason);
CREATE INDEX idx_failed_category ON failed_transactions (error_category);
CREATE INDEX idx_failed_at       ON failed_transactions (failed_at DESC);
