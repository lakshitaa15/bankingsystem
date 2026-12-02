-- ============================================================================
-- Required SQL Reporting Queries
-- ============================================================================

-- Report 1: Top 10 accounts by transaction volume (count and total monetary amount)
SELECT
    a.account_number,
    a.account_holder_name,
    a.status AS account_status,
    COUNT(t.id) AS total_transactions,
    COALESCE(SUM(CASE WHEN t.status = 'SUCCESS' THEN t.amount ELSE 0 END), 0.00) AS total_successful_volume,
    COUNT(CASE WHEN t.status = 'SUCCESS' THEN 1 END) AS success_count,
    COUNT(CASE WHEN t.status <> 'SUCCESS' THEN 1 END) AS non_success_count
FROM accounts a
JOIN transactions t
  ON t.account_number = a.account_number
GROUP BY a.account_number, a.account_holder_name, a.status
ORDER BY total_transactions DESC, total_successful_volume DESC
LIMIT 10;

-- Report 2: Failed and rejected transactions grouped by reason and error category
SELECT
    ft.error_category,
    ft.failure_reason,
    ft.status,
    COUNT(*) AS failure_count,
    COALESCE(SUM(ft.amount), 0.00) AS total_attempted_amount,
    MIN(ft.failed_at) AS first_occurrence,
    MAX(ft.failed_at) AS last_occurrence
FROM failed_transactions ft
GROUP BY ft.error_category, ft.failure_reason, ft.status
ORDER BY failure_count DESC;

-- Report 3: Daily transaction amount by transaction type (successful transactions)
SELECT
    DATE(t.transaction_date) AS transaction_day,
    t.transaction_type,
    COUNT(*) AS transaction_count,
    SUM(t.amount) AS total_amount,
    ROUND(AVG(t.amount), 2) AS avg_amount,
    MIN(t.amount) AS min_amount,
    MAX(t.amount) AS max_amount
FROM transactions t
WHERE t.status = 'SUCCESS'
GROUP BY DATE(t.transaction_date), t.transaction_type
ORDER BY transaction_day DESC, t.transaction_type;

-- Report 4: Accounts with more than N transactions (e.g., N = 10)
SELECT
    a.account_number,
    a.account_holder_name,
    c.customer_code,
    a.balance,
    COUNT(t.id) AS transaction_count,
    SUM(CASE WHEN t.status = 'SUCCESS' THEN t.amount ELSE 0 END) AS total_volume
FROM accounts a
JOIN customers c ON c.id = a.customer_id
JOIN transactions t ON t.account_number = a.account_number
GROUP BY a.account_number, a.account_holder_name, c.customer_code, a.balance
HAVING COUNT(t.id) > 10
ORDER BY transaction_count DESC;

-- Report 5: Complete transaction history for a customer (by customer_code, e.g., 'CUST1001')
SELECT
    c.customer_code,
    c.full_name AS customer_name,
    a.account_number,
    t.transaction_id,
    t.transaction_type,
    t.amount,
    t.status,
    t.target_account_number,
    t.balance_before,
    t.balance_after,
    t.failure_reason,
    t.thread_name,
    t.duration_ms,
    t.transaction_date
FROM customers c
JOIN accounts a ON a.customer_id = c.id
JOIN transactions t
  ON t.account_number = a.account_number
  OR t.target_account_number = a.account_number
WHERE c.customer_code = 'CUST1001'
ORDER BY t.transaction_date DESC;
