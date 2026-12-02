# Architecture Diagram — Multi-Threaded Banking Transaction Processing System

## System Component Architecture

```mermaid
flowchart TB
    Client["REST Client / Simulator CLI"] --> Controllers
    subgraph Controllers["REST API & Runner Layer"]
        CustCtrl["CustomerController (/api/customers)"]
        AccCtrl["AccountController (/api/accounts)"]
        TxnCtrl["TransactionController (/api/transactions)"]
        RepCtrl["ReportingController (/api/reports)"]
        SimCtrl["SimulatorController (/api/simulator) & BenchmarkRunner"]
    end

    Controllers --> BoundedExec["ConcurrentTransactionProcessor (ExecutorService / Callable / Future)"]
    SimCtrl --> SimSvc["TransactionSimulatorService (50,000+ Txn Generator)"]
    SimSvc --> BoundedExec

    BoundedExec --> AccountSvc["AccountService (Non-Transactional Orchestrator)"]
    CustCtrl --> CustSvc["CustomerService"]
    AccCtrl --> AccountSvc
    TxnCtrl --> AccountSvc
    RepCtrl --> RepSvc["ReportingService (JdbcTemplate Native SQL)"]

    subgraph CoreACID["Transactional Core & Audit"]
        AccountSvc --> TxnExec["TransactionExecutionService (@Transactional + PESSIMISTIC_WRITE)"]
        AccountSvc -. "On Rollback / Rejection" .-> AuditSvc["TransactionAuditService (REQUIRES_NEW)"]
        TxnExec --> AuditSvc
        AccountSvc --> StructLog["StructuredTransactionLogger (SLF4J MDC + Logback)"]
    end

    TxnExec --> Repos["Spring Data JPA Repositories"]
    AuditSvc --> Repos
    CustSvc --> Repos
    RepSvc --> Hikari["HikariCP Connection Pool (max=25, min=5)"]
    Repos --> Hikari
    Hikari --> PG[("PostgreSQL 17 (banking_db)\n5 Tables + Indexes + Constraints")]
    StructLog --> LogFiles["logs/banking-transactions.log & logs/banking-app.log"]
```

## Transaction Processing Sequence (Atomic Transfer with Pessimistic Locking)

```mermaid
sequenceDiagram
    autonumber
    participant C as Worker Thread / Client
    participant AS as AccountService
    participant TE as TransactionExecutionService (@Transactional)
    participant DB as PostgreSQL (banking_db)
    participant AU as TransactionAuditService (REQUIRES_NEW)
    participant SL as StructuredTransactionLogger

    C->>AS: transferMoney(txnId, fromAcc, toAcc, amount)
    AS->>SL: logStarted(DEBUG, MDC)
    AS->>TE: executeTransfer(...)
    TE->>DB: SELECT existsByTransactionId(txnId)
    alt Duplicate txnId found
        TE-->>AS: throw DuplicateTransactionException
        AS->>AU: recordDuplicateAttempt (REQUIRES_NEW)
        AS->>SL: logRejected(WARN, DUPLICATE_TRANSACTION)
        AS-->>C: HTTP 409 Conflict
    else Unique txnId
        Note over TE,DB: Canonical Lock Ordering: min(from, to) then max(from, to)
        TE->>DB: SELECT ... FROM accounts WHERE account_number = first FOR UPDATE
        TE->>DB: SELECT ... FROM accounts WHERE account_number = second FOR UPDATE
        alt Inactive account or insufficient balance
            TE-->>AS: throw AccountInactiveException / InsufficientBalanceException
            Note over TE,DB: Spring rolls back transaction & releases row locks + Hikari connection
            AS->>AU: recordFailureOutcome (REQUIRES_NEW -> transactions + failed_transactions + transaction_audit)
            AS->>SL: logRejected/logFailed
            AS-->>C: HTTP 400 Bad Request
        else Valid & Active
            TE->>DB: UPDATE accounts SET balance = balance - amount (from)
            TE->>DB: UPDATE accounts SET balance = balance + amount (to)
            TE->>DB: INSERT INTO transactions (status=SUCCESS)
            TE->>DB: INSERT INTO transaction_audit (status=SUCCESS)
            DB-->>TE: COMMIT (locks released)
            TE-->>AS: TransactionResponse (SUCCESS)
            AS->>SL: logSuccess(INFO, MDC)
            AS-->>C: HTTP 200 OK (returned only AFTER DB commit)
        end
    end
```

## Plain-Text ASCII Overview

```text
+-------------------------------------------------------------------------+
|                   Input Layer: REST APIs / 50k Simulator                |
+------------------------------------+------------------------------------+
                                     |
                                     v
+-------------------------------------------------------------------------+
|    Bounded Concurrency Layer: ThreadPoolExecutor (1 / 5 / 10 / 20)      |
|                  Callable<Outcome> & Future<Outcome>                    |
+------------------------------------+------------------------------------+
                                     |
                                     v
+-------------------------------------------------------------------------+
|   Orchestration & Observability: AccountService                         |
|   - StructuredTransactionLogger (SLF4J MDC -> Console + Rolling Logs)   |
|   - Post-Rollback Failure Recorder (TransactionAuditService)            |
+-------------------+-----------------------------------+-----------------+
                    |                                   |
                    v (ACID Path)                       v (On Exception)
+---------------------------------------+   +-----------------------------+
| TransactionExecutionService           |   | TransactionAuditService     |
| - @Transactional                      |   | - Propagation.REQUIRES_NEW  |
| - Idempotency pre-check + UNIQUE key  |   | - Saves FAILED / REJECTED   |
| - PESSIMISTIC_WRITE (FOR UPDATE)      |   |   in transactions,          |
| - Canonical lock ordering (Deadlock=0)|   |   failed_transactions,      |
+-------------------+-------------------+   |   transaction_audit         |
                    |                       +--------------+--------------+
                    +------------------+-------------------+
                                       |
                                       v
+-------------------------------------------------------------------------+
|          Data Access: Spring Data JPA + JdbcTemplate + HikariCP         |
+------------------------------------+------------------------------------+
                                     |
                                     v
+-------------------------------------------------------------------------+
| PostgreSQL 17: customers | accounts | transactions | audit | failed_txn |
+-------------------------------------------------------------------------+
```
