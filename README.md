# Multi-Threaded Banking Transaction Processing System

A concurrent, ACID-compliant Java / Spring Boot / PostgreSQL banking transaction processing system engineered for high-throughput multi-threaded execution, row-level locking, idempotency protection, structured observability, SQL analytics, and 50,000+ transaction load benchmarking.

---

## Key Engineering Features

- **Customer & Account Management:** Full customer registration (`customers`), multi-account ownership, and account lifecycle states (`ACTIVE`, `INACTIVE`, `FROZEN`, `CLOSED`). Inactive/frozen/closed accounts are blocked from performing transactions.
- **Deposit, Withdrawal & Atomic Transfer:** Pessimistic row-level exclusive locking (`SELECT ... FOR UPDATE`) with canonical ascending `accountNumber` lock ordering to guarantee zero lost updates, zero negative balances, and zero deadlocks during concurrent bidirectional transfers.
- **Idempotency Protection:** Client-supplied or auto-generated `transactionId` enforced via both application pre-check and PostgreSQL `UNIQUE` constraint (`transactions.transaction_id`), returning HTTP `409 Conflict` (`DuplicateTransactionException`) without double-applying funds.
- **Transactional Rollback & Independent Failure Persistence:** Failed and rejected operations (`FAILED`, `REJECTED`) roll back all balance changes cleanly and persist records into `transactions`, `failed_transactions`, and `transaction_audit` via `Propagation.REQUIRES_NEW` *after* business connection release (preventing HikariCP pool deadlocks).
- **Bounded Multi-Threaded Engine:** `ConcurrentTransactionProcessor` built on `ThreadPoolExecutor`, `Callable`, and `Future` supporting configurable worker pools (`1`, `5`, `10`, `20`).
- **50,000+ Transaction Simulator & Benchmarking:** Generates realistic mixed workloads (`DEPOSIT`, `WITHDRAWAL`, `TRANSFER`, plus intentional insufficient-balance and invalid-amount cases) and verifies the mathematical balance conservation invariant (`initial + deposits - withdrawals == final`).
- **Structured Logging (SLF4J + Logback MDC):** Captures `timestamp`, `level`, `thread`, `transactionId`, `accountNumber`, `operation`, `result`, `durationMs`, and `errorCategory` to console and rolling log files (`logs/banking-transactions.log`).
- **SQL Reporting & Query Tuning:** 5 native SQL analytical reports via `JdbcTemplate` + `sql/reports.sql`, backed by PostgreSQL `EXPLAIN (ANALYZE, BUFFERS)` query verification.

---

## Tech Stack

- **Language & Build:** Java 21+ (verified on JDK 23.0.1), Maven Wrapper (`mvnw.cmd`)
- **Framework:** Spring Boot 4.2.0 (Web MVC, Spring Data JPA, JDBC, Validation)
- **Database & Pool:** PostgreSQL 17, HikariCP (`maximum-pool-size=25`)
- **Logging:** SLF4J + Logback (`logback-spring.xml`)
- **Testing:** JUnit 5, Mockito, MockMvc, Spring Boot Integration Tests

---

## Project Structure

```text
├── sql/
│   ├── schema.sql                  # Complete DDL for 5 tables, constraints & indexes
│   ├── seed.sql                    # Sample customers, accounts, transactions & audits
│   └── reports.sql                 # 5 required analytical SQL queries
├── docs/
│   ├── architecture-diagram.md     # Component & sequence diagrams (Mermaid + ASCII)
│   ├── er-diagram.md               # 5-table ER diagram & constraint summary
│   ├── design-note.md              # Locking, ACID, deadlock prevention, idempotency & indexes
│   ├── performance-report.md       # 50,000-txn benchmark results (1, 5, 10, 20 threads)
│   ├── sql-explain-analysis.md     # PostgreSQL EXPLAIN (ANALYZE, BUFFERS) plans & analysis
│   └── sample-logs.log             # Captured structured DEBUG/INFO/WARN/ERROR logs
└── src/
    ├── main/java/com/banking/bankingsystem/
    │   ├── controller/             # Customer, Account, Transaction, Reporting, Simulator APIs
    │   ├── dto/                    # Request/Response DTOs
    │   ├── entity/                 # Customer, Account, Transaction, TransactionAudit, FailedTransaction
    │   ├── exception/              # Custom BankingException hierarchy + GlobalExceptionHandler
    │   ├── logging/                # StructuredTransactionLogger (SLF4J MDC)
    │   ├── repository/             # JPA repositories (with PESSIMISTIC_WRITE lock query)
    │   ├── service/                # Business logic, locking, idempotency, JDBC reports, simulator
    │   └── simulator/              # BenchmarkRunner CLI
    └── test/java/com/banking/bankingsystem/
        ├── service/                # Unit tests (AccountServiceTest, CustomerServiceTest)
        └── integration/            # Concurrency, Idempotency, Rollback, REST & Reporting tests
```

---

## Setup & Execution

### 1. Database Setup (PostgreSQL)

Ensure PostgreSQL is running on `localhost:5432` and create the database `banking_db`:

```sql
CREATE DATABASE banking_db;
```

Update credentials in `src/main/resources/application.properties` if needed (default: `postgres` / `abcde`), then initialize schema and seed data:

```powershell
$env:PGPASSWORD='abcde'
& "C:\Program Files\PostgreSQL\17\bin\psql.exe" -U postgres -d banking_db -f sql\schema.sql -f sql\seed.sql
```

### 2. Run Automated Tests (Unit + Concurrency + Idempotency + Rollback)

```powershell
.\mvnw.cmd test
```

### 3. Run the REST API Server

```powershell
.\mvnw.cmd spring-boot:run
```

Server starts at `http://localhost:8080`.

### 4. Run the 50,000-Transaction Benchmark (1, 5, 10, 20 Threads)

Package and run the CLI benchmark runner:

```powershell
.\mvnw.cmd package -DskipTests
java -jar target\banking-system-0.0.1-SNAPSHOT.jar --banking.benchmark.enabled=true --spring.main.web-application-type=none
```

Or run via REST while the server is up:
```powershell
Invoke-RestMethod -Method POST "http://localhost:8080/api/simulator/benchmark?transactionCount=50000&accountCount=50"
```

---

## REST API Endpoints

### Customers (`/api/customers`)
- `POST /api/customers` — Create a customer
- `GET /api/customers` — List all customers
- `GET /api/customers/{customerCode}` — Get customer details
- `GET /api/customers/{customerCode}/accounts` — Get customer's accounts
- `GET /api/customers/{customerCode}/transactions` — Complete transaction history for customer

### Accounts (`/api/accounts`)
- `POST /api/accounts` — Create an account (linked to `customerCode`/`customerId` or auto-creates customer)
- `GET /api/accounts` — List all accounts
- `GET /api/accounts/{accountNumber}` — Get account details
- `GET /api/accounts/{accountNumber}/balance` — Get balance & status
- `PATCH /api/accounts/{accountNumber}/status` — Update status (`ACTIVE`, `INACTIVE`, `FROZEN`, `CLOSED`)
- `POST /api/accounts/{accountNumber}/deposit` — Deposit (`{"transactionId": "TXN1001", "amount": 2000}`)
- `POST /api/accounts/{accountNumber}/withdraw` — Withdraw (`{"transactionId": "TXN1002", "amount": 1000}`)
- `POST /api/accounts/transfer` — Atomic transfer (`{"transactionId": "TXN1003", "fromAccountNumber": "100001", "toAccountNumber": "100003", "amount": 2000}`)
- `GET /api/accounts/{accountNumber}/transactions` — Account transaction history

### Transactions & Batch Execution (`/api/transactions`)
- `POST /api/transactions/{accountNumber}/deposit`
- `POST /api/transactions/{accountNumber}/withdraw`
- `POST /api/transactions/transfer`
- `POST /api/transactions/batch?workers=10` — Execute a list of commands concurrently via `ExecutorService`
- `GET /api/transactions/{transactionId}` — Lookup by idempotency key
- `GET /api/transactions/{transactionId}/audit` — Audit trail for transaction
- `GET /api/transactions/failed` — List failed/rejected transactions

### SQL Reports (`/api/reports`)
- `GET /api/reports/top-accounts` — Top 10 accounts by transaction volume
- `GET /api/reports/failed-by-reason` — Failed transactions grouped by reason
- `GET /api/reports/daily-summary` — Daily transaction amount by transaction type
- `GET /api/reports/active-accounts?minTransactions=10` — Accounts with more than N transactions
- `GET /api/reports/customer-history/{customerCode}` — Complete customer transaction history

---

## Summary of Benchmark Results (50,000 Txns / Run)

| Worker Threads | Time (s) | Throughput (TPS) | Avg Latency (ms) | P95 Latency (ms) | Balance Invariant |
| :---: | :---: | :---: | :---: | :---: | :---: |
| 1 | 97.592 | 512.34 | 1.49 | 3 | Preserved (₹7,303,751.00) |
| 5 | 25.371 | 1,970.75 | 1.97 | 4 | Preserved (₹7,303,751.00) |
| 10 | 17.949 | **2,785.67** | 3.09 | 6 | Preserved (₹7,303,751.00) |
| 20 | 20.963 | 2,385.15 | 7.87 | 18 | Preserved (₹7,303,751.00) |

See [performance-report.md](docs/performance-report.md) and [sql-explain-analysis.md](docs/sql-explain-analysis.md) for detailed findings.
