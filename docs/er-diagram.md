# Entity-Relationship (ER) Diagram

## Database Schema Relationships

```mermaid
erDiagram
    CUSTOMERS ||--o{ ACCOUNTS : "owns"
    ACCOUNTS ||--o{ TRANSACTIONS : "source (account_id)"
    ACCOUNTS ||--o{ TRANSACTIONS : "target (target_account_id)"
    ACCOUNTS ||--o{ FAILED_TRANSACTIONS : "associated with"

    CUSTOMERS {
        BIGSERIAL id PK
        VARCHAR(32) customer_code UK
        VARCHAR(120) full_name
        VARCHAR(150) email UK
        VARCHAR(20) phone
        VARCHAR(255) address
        VARCHAR(20) status
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    ACCOUNTS {
        BIGSERIAL id PK
        BIGINT customer_id FK
        VARCHAR(120) account_holder_name
        VARCHAR(18) account_number UK
        VARCHAR(20) account_type
        NUMERIC(19_2) balance "CHECK >= 0"
        VARCHAR(20) status "ACTIVE|INACTIVE|FROZEN|CLOSED"
        BIGINT version
        TIMESTAMP created_at
        TIMESTAMP updated_at
    }

    TRANSACTIONS {
        BIGSERIAL id PK
        VARCHAR(64) transaction_id UK "Idempotency Key"
        BIGINT account_id FK
        BIGINT target_account_id FK
        VARCHAR(18) account_number
        VARCHAR(18) target_account_number
        VARCHAR(20) transaction_type "DEPOSIT|WITHDRAWAL|TRANSFER"
        NUMERIC(19_2) amount "CHECK > 0 unless REJECTED"
        VARCHAR(20) status "SUCCESS|FAILED|REJECTED"
        VARCHAR(500) failure_reason
        NUMERIC(19_2) balance_before
        NUMERIC(19_2) balance_after
        VARCHAR(100) thread_name
        BIGINT duration_ms
        TIMESTAMP transaction_date
    }

    TRANSACTION_AUDIT {
        BIGSERIAL id PK
        VARCHAR(64) transaction_id
        VARCHAR(18) account_number
        VARCHAR(18) target_account_number
        VARCHAR(30) operation
        VARCHAR(20) status
        NUMERIC(19_2) amount
        VARCHAR(100) thread_name
        BIGINT duration_ms
        VARCHAR(50) error_category
        VARCHAR(500) message
        TIMESTAMP created_at
    }

    FAILED_TRANSACTIONS {
        BIGSERIAL id PK
        VARCHAR(64) transaction_id
        BIGINT account_id FK
        VARCHAR(18) account_number
        VARCHAR(18) target_account_number
        VARCHAR(20) transaction_type
        NUMERIC(19_2) amount
        VARCHAR(20) status "FAILED|REJECTED"
        VARCHAR(50) error_category
        VARCHAR(500) failure_reason
        VARCHAR(100) thread_name
        TIMESTAMP failed_at
    }
```

## Key Constraints & Indexes

| Table | Primary Key | Unique Constraints | Check Constraints | Key Indexes |
| :--- | :--- | :--- | :--- | :--- |
| `customers` | `id` | `customer_code`, `email` | `status IN ('ACTIVE', 'INACTIVE')` | `idx_customers_code`, `idx_customers_email` |
| `accounts` | `id` | `account_number` | `balance >= 0.00`, `account_type`, `status`, `account_number ~ '^[0-9]{6,18}$'` | `idx_accounts_number`, `idx_accounts_customer`, `idx_accounts_status` |
| `transactions` | `id` | `transaction_id` | `transaction_type`, `status`, `status = 'REJECTED' OR amount > 0.00` | `idx_transactions_txn_id`, `idx_transactions_account_date`, `idx_transactions_target_account`, `idx_transactions_status`, `idx_transactions_type_date`, `idx_transactions_account_id` |
| `transaction_audit` | `id` | — | — | `idx_audit_txn_id`, `idx_audit_account_number`, `idx_audit_created_at` |
| `failed_transactions` | `id` | — | `status IN ('FAILED', 'REJECTED')` | `idx_failed_txn_id`, `idx_failed_reason`, `idx_failed_category`, `idx_failed_at` |
