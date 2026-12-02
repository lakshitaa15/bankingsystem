# Design Note: Concurrency, Locking, Transactions, Idempotency & Indexing

## 1. Concurrency & Locking Strategy

### Chosen Approach: Pessimistic Write Locking (`SELECT ... FOR UPDATE`)
In `AccountRepository.findByAccountNumberForUpdate(String accountNumber)`, account rows are loaded using JPA `@Lock(LockModeType.PESSIMISTIC_WRITE)` with a 5-second lock timeout hint. PostgreSQL translates this into `SELECT ... FROM accounts WHERE account_number = ? FOR UPDATE`.

### Comparison of Alternatives

| Criterion | Pessimistic Locking (`FOR UPDATE`) — **Chosen** | Optimistic Locking (`@Version`) | Atomic SQL (`UPDATE ... WHERE balance >= ?`) |
| :--- | :--- | :--- | :--- |
| **Lost Updates** | Prevented by database row-level exclusive lock until `COMMIT`/`ROLLBACK`. | Prevented via version mismatch exception + retry loop. | Prevented by single-statement update lock. |
| **Negative Balances** | Checked against the locked, latest committed balance + enforced by DB `CHECK (balance >= 0)`. | Checked on read, validated on commit, requires retry on conflict. | Enforced by `WHERE balance >= amount`. |
| **High-Contention Behavior** | Threads queue cleanly in PostgreSQL lock manager; zero retry storms. | High abort/retry rate (`OptimisticLockException`) when 20 threads hit hot accounts. | Good for single-row deposit/withdraw; awkward for multi-step audit (`balance_before`/`balance_after`) & ordered multi-account transfers. |
| **Audit Accuracy** | Captures exact linearizable `balance_before` and `balance_after` on the locked row. | Requires re-reading on every retry. | Requires `RETURNING` clause per SQL dialect. |

*(Note: `accounts.version` with `@Version` is also retained as defense-in-depth against any accidental non-locked entity update.)*

### How Pessimistic Locking Prevents Specific Anomalies
1. **Lost Updates:** When Thread A and Thread B both deposit or withdraw on account `100001`, PostgreSQL blocks Thread B's `SELECT ... FOR UPDATE` until Thread A commits. Thread B then reads the post-Thread-A balance, never a stale snapshot.
2. **Negative Balances & Overdraft Races:** In the classic race condition (₹10,000 balance, Thread A withdraws ₹7,000 and Thread B withdraws ₹5,000 simultaneously), Thread A acquires the row lock, sees ₹10,000, debits to ₹3,000, and commits. Thread B then acquires the row lock, sees ₹3,000, fails the `balance >= 5000` check, and throws `InsufficientBalanceException`. PostgreSQL also enforces `CHECK (balance >= 0.00)` at the storage layer.
3. **Avoidable Deadlocks (Canonical Lock Ordering):** During transfers (`executeTransfer`), locks are **always** acquired in ascending lexicographical order of `accountNumber` (`min(from, to)` first, then `max(from, to)`). If Thread 1 transfers `100001 -> 100003` while Thread 2 transfers `100003 -> 100001`, both threads attempt to lock `100001` first, eliminating circular wait and making deadlocks impossible.

---

## 2. Transaction Boundaries & Failure Persistence Architecture

### Avoiding Connection Pool Deadlocks with `REQUIRES_NEW`
A common Spring pitfall occurs when an `@Transactional` service invokes a `REQUIRES_NEW` audit service *while still inside the outer transaction*: with 20 worker threads and a bounded HikariCP pool (size 25), holding 1 connection in the outer transaction while requesting a 2nd connection for `REQUIRES_NEW` can exhaust the pool and deadlock under load.

### Solution Used in This System
1. `AccountService` acts as a **non-transactional orchestrator**.
2. `TransactionExecutionService` executes the ACID business unit inside `@Transactional`:
   - On success: updates account balance(s), inserts `transactions` (`SUCCESS`), inserts `transaction_audit` (`SUCCESS`), commits, and releases the DB connection. `AccountService` emits the `SUCCESS` log and returns **only after** commit succeeds.
   - On failure (e.g., `AccountInactiveException`, `InsufficientBalanceException`, or a mid-transfer exception after debiting): Spring rolls back the entire transaction (restoring debited funds) and **releases the connection back to HikariCP**.
3. Only after rollback and connection release does `AccountService` catch the exception and invoke `TransactionAuditService.recordFailureOutcome(...)` (`Propagation.REQUIRES_NEW`), persisting the `FAILED` / `REJECTED` row in `transactions`, `failed_transactions`, and `transaction_audit`.

---

## 3. Idempotency Protection

Every mutating transaction carries a unique `transactionId` (client-supplied or UUID-generated). Duplicate protection is enforced at **two layers**:
1. **Application Check:** Inside `TransactionExecutionService`, `transactionRepository.existsByTransactionId(txnId)` rejects already-processed IDs with `DuplicateTransactionException` (HTTP `409 Conflict`).
2. **Database Uniqueness Constraint:** `transactions.transaction_id` has a `UNIQUE` index/constraint (`uq` / `idx_transactions_txn_id`). If two concurrent threads pass the application check simultaneously before either commits, PostgreSQL rejects the second insert with `DataIntegrityViolationException`, rolls back its balance update, and `AccountService` translates it into `DuplicateTransactionException`.
3. Duplicate attempts are logged in `transaction_audit` (`status = 'DUPLICATE'`) and `failed_transactions` without modifying `transactions` or account balances.

---

## 4. Indexing Strategy

Indexes in `sql/schema.sql` are aligned directly with transactional hot paths and the 5 analytical reports:
- `idx_accounts_number` (unique): O(log N) lookup for every `SELECT ... FOR UPDATE`.
- `idx_accounts_customer`: fast customer-to-accounts joins (`Report 4`, `Report 5`).
- `idx_transactions_txn_id` (unique): O(log N) idempotency checks (`existsByTransactionId`).
- `idx_transactions_account_date (account_number, transaction_date DESC)`: covers per-account history queries and volume aggregations (`Report 1`, `Report 4`, `Report 5`) with an index scan instead of sorting all rows.
- `idx_transactions_type_date (transaction_type, transaction_date)` & `idx_transactions_status`: accelerates daily summaries (`Report 3`).
- `idx_failed_category` & `idx_failed_reason`: supports failure breakdown reports (`Report 2`).

---

## 5. Structured Observability vs. Database Audit

- **Application Logs (SLF4J + Logback MDC):** Every transaction emits structured log lines to console and rolling files (`logs/banking-transactions.log`) containing timestamp, log level (`DEBUG`/`INFO`/`WARN`/`ERROR`), thread name, `transactionId`, `accountNumber`, `operation`, `result`, `durationMs`, and `errorCategory`.
- **Database Audit (`transaction_audit` & `failed_transactions`):** Queryable, durable records persisted in PostgreSQL for compliance, dispute resolution, and SQL reporting.
