
package com.banking.bankingsystem.service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
public class ReportingService {

    private final JdbcTemplate jdbcTemplate;

    public ReportingService(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<Map<String, Object>> getTop10AccountsByVolume() {
        String sql = """
                SELECT
                    a.account_number,
                    a.account_holder_name,
                    a.status AS account_status,
                    COUNT(t.id) AS total_transactions,
                    COALESCE(SUM(CASE WHEN t.status = 'SUCCESS'
                        THEN t.amount ELSE 0 END), 0.00)
                        AS total_successful_volume,
                    COUNT(CASE WHEN t.status = 'SUCCESS'
                        THEN 1 END) AS success_count,
                    COUNT(CASE WHEN t.status <> 'SUCCESS'
                        THEN 1 END) AS non_success_count
                FROM accounts a
                JOIN transactions t
                    ON t.account_number = a.account_number
                GROUP BY
                    a.account_number,
                    a.account_holder_name,
                    a.status
                ORDER BY
                    total_transactions DESC,
                    total_successful_volume DESC
                LIMIT 10
                """;

        return jdbcTemplate.queryForList(sql);
    }

    public List<Map<String, Object>> getFailedTransactionsGroupedByReason() {
        String sql = """
                SELECT
                    ft.error_category,
                    COUNT(*) AS failure_count,
                    COALESCE(SUM(ft.amount), 0.00)
                        AS total_attempted_amount,
                    MIN(ft.failed_at) AS first_occurrence,
                    MAX(ft.failed_at) AS last_occurrence
                FROM failed_transactions ft
                GROUP BY ft.error_category
                ORDER BY failure_count DESC
                """;

        return jdbcTemplate.queryForList(sql);
    }

    public List<Map<String, Object>> getDailyTransactionAmountsByType() {
        String sql = """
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
                ORDER BY transaction_day DESC, t.transaction_type
                """;

        return jdbcTemplate.queryForList(sql);
    }

    public List<Map<String, Object>> getAccountsWithMoreThanNTransactions(
            int minTransactions) {

        String sql = """
                SELECT
                    a.account_number,
                    a.account_holder_name,
                    c.customer_code,
                    a.balance,
                    COUNT(t.id) AS transaction_count,
                    SUM(CASE WHEN t.status = 'SUCCESS'
                        THEN t.amount ELSE 0 END) AS total_volume
                FROM accounts a
                JOIN customers c ON c.id = a.customer_id
                JOIN transactions t
                    ON t.account_number = a.account_number
                GROUP BY
                    a.account_number,
                    a.account_holder_name,
                    c.customer_code,
                    a.balance
                HAVING COUNT(t.id) > ?
                ORDER BY transaction_count DESC
                """;

        return jdbcTemplate.queryForList(sql, minTransactions);
    }

    public List<Map<String, Object>> getCompleteCustomerHistory(
            String customerCode) {

        String sql = """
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
                WHERE c.customer_code = ?
                ORDER BY t.transaction_date DESC
                """;

        return jdbcTemplate.queryForList(sql, customerCode);
    }
}
