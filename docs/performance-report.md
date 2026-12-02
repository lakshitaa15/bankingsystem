# Performance Benchmark Report (50,000+ Simulated Transactions)

## Test Environment & Workload Configuration

- **Database:** PostgreSQL 17.12 (`banking_db` on `localhost:5432`)
- **Application Stack:** Spring Boot 4.2.0, Hibernate ORM 7.4.15, Java 23.0.1 (release target 21), HikariCP (`maximum-pool-size=25`, `minimum-idle=5`)
- **Locking Strategy:** Pessimistic row-level exclusive locking (`SELECT ... FOR UPDATE`) with canonical ascending lock ordering for transfers
- **Workload per Run:** **50,000** simulated transactions across **50** active accounts (initial balance ₹100,000.00 per account = ₹5,000,000.00 initial pool)
  - ~40% Deposits, ~35% Withdrawals (including 1,000 intentional insufficient-balance withdrawals and 500 intentional invalid negative-amount deposits), ~25% Transfers
  - Deterministic PRNG seed (`42L`) so every thread-count run processes the exact same transaction mix and amounts.

## Benchmark Results (1, 5, 10, and 20 Worker Threads)

| Worker Threads | Total Txns | Success | Failed (`INSUFFICIENT_BALANCE`) | Rejected (`VALIDATION_ERROR`) | Total Time (s) | Throughput (TPS) | Avg Latency (ms) | P95 Latency (ms) | Expected Total Balance (₹) | Actual Total Balance (₹) | Balance Invariant Preserved |
| :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **1** | 50,000 | 48,500 | 1,000 | 500 | 97.592 | **512.34** | 1.49 | 3 | 7,303,751.00 | 7,303,751.00 | **TRUE** |
| **5** | 50,000 | 48,500 | 1,000 | 500 | 25.371 | **1,970.75** | 1.97 | 4 | 7,303,751.00 | 7,303,751.00 | **TRUE** |
| **10** | 50,000 | 48,500 | 1,000 | 500 | 17.949 | **2,785.67** | 3.09 | 6 | 7,303,751.00 | 7,303,751.00 | **TRUE** |
| **20** | 50,000 | 48,500 | 1,000 | 500 | 20.963 | **2,385.15** | 7.87 | 18 | 7,303,751.00 | 7,303,751.00 | **TRUE** |

> **Correctness Verification:** Across all **200,000** executed transactions (4 runs × 50,000), `actualTotalBalance` matched `expectedTotalBalance` (`initialBalance + successfulDeposits - successfulWithdrawals`) to the exact paisa (**₹7,303,751.00**) with zero lost updates, zero negative balances, and zero deadlocks.

## Throughput Scaling & Bottleneck Observations

1. **1 → 5 Threads (3.85× Speedup: 512.34 → 1,970.75 TPS):**
   - With 1 worker, every transaction pays sequential network round-trip + PostgreSQL WAL `fsync` commit latency (`~1.49 ms` average).
   - Scaling to 5 workers overlaps commit I/O and Java/JPA work across 5 PostgreSQL backend processes, enabling PostgreSQL group commit to flush multiple concurrent WAL records together.

2. **5 → 10 Threads (Peak Throughput: 2,785.67 TPS, 5.44× over 1 thread):**
   - With 50 accounts and 10 workers, lock collision probability remains moderate while PostgreSQL utilizes multi-core parallelism and HikariCP connections efficiently (`p95 = 6 ms`).

3. **10 → 20 Threads (Throughput Regression: 2,785.67 → 2,385.15 TPS, -14.4%):**
   - Increasing threads from 10 to 20 **degraded** throughput and nearly **tripled P95 latency** (`6 ms → 18 ms`, avg `3.09 ms → 7.87 ms`).
   - **Observed Bottlenecks:**
     - **Row-Level Lock Contention (`SELECT ... FOR UPDATE`):** With 20 workers concurrently modifying only 50 accounts (and transfers locking 2 accounts each), workers frequently queue behind PostgreSQL row locks on hot accounts.
     - **WAL / Disk I/O Saturation:** PostgreSQL's `walwriter` and storage `fsync` pipeline saturate around ~10 active writers on the local machine.
     - **CPU Context Switching & Thread Coordination:** 20 application threads + 20 active PostgreSQL backend processes compete for CPU cores, increasing scheduling overhead and tail latency.
     - **Connection Pool Utilization:** Configured `maximum-pool-size=25` prevented HikariCP starvation for 20 workers, proving the regression came from database lock contention and disk WAL saturation rather than pool exhaustion.

## How to Reproduce

```powershell
java -jar target\banking-system-0.0.1-SNAPSHOT.jar --banking.benchmark.enabled=true --spring.main.web-application-type=none
```
