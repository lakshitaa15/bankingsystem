-- ============================================================================
-- Seed Data for Banking Transaction Processing System
-- ============================================================================

INSERT INTO customers (customer_code, full_name, email, phone, address, status)
VALUES
    ('CUST1001', 'Rahul Sharma',   'rahul.sharma@example.com',   '+91-9876543210', 'New Delhi, India', 'ACTIVE'),
    ('CUST1002', 'Priya Sharma',   'priya.sharma@example.com',   '+91-9876543211', 'Mumbai, India',    'ACTIVE'),
    ('CUST1003', 'Amit Verma',     'amit.verma@example.com',     '+91-9876543212', 'Bengaluru, India', 'ACTIVE'),
    ('CUST1004', 'Neha Gupta',     'neha.gupta@example.com',     '+91-9876543213', 'Pune, India',      'ACTIVE'),
    ('CUST1005', 'Vikram Mehta',   'vikram.mehta@example.com',   '+91-9876543214', 'Hyderabad, India', 'INACTIVE');

INSERT INTO accounts (customer_id, account_holder_name, account_number, account_type, balance, status)
VALUES
    ((SELECT id FROM customers WHERE customer_code = 'CUST1001'), 'Rahul Sharma', '100001', 'SAVINGS', 10000.00, 'ACTIVE'),
    ((SELECT id FROM customers WHERE customer_code = 'CUST1001'), 'Rahul Sharma', '100002', 'CURRENT', 25000.00, 'ACTIVE'),
    ((SELECT id FROM customers WHERE customer_code = 'CUST1002'), 'Priya Sharma', '100003', 'SAVINGS', 15000.00, 'ACTIVE'),
    ((SELECT id FROM customers WHERE customer_code = 'CUST1003'), 'Amit Verma',   '100004', 'SAVINGS', 50000.00, 'ACTIVE'),
    ((SELECT id FROM customers WHERE customer_code = 'CUST1004'), 'Neha Gupta',   '100005', 'SAVINGS',  8000.00, 'ACTIVE'),
    ((SELECT id FROM customers WHERE customer_code = 'CUST1005'), 'Vikram Mehta', '100006', 'SAVINGS',  2000.00, 'INACTIVE');

INSERT INTO transactions (
    transaction_id, account_id, target_account_id, account_number, target_account_number,
    transaction_type, amount, status, failure_reason, balance_before, balance_after,
    thread_name, duration_ms, transaction_date
)
VALUES
    ('TXN-SEED-0001', (SELECT id FROM accounts WHERE account_number = '100001'), NULL,
     '100001', NULL, 'DEPOSIT', 2000.00, 'SUCCESS', NULL, 8000.00, 10000.00,
     'seed-init', 4, CURRENT_TIMESTAMP - INTERVAL '2 days'),
    ('TXN-SEED-0002', (SELECT id FROM accounts WHERE account_number = '100003'), NULL,
     '100003', NULL, 'WITHDRAWAL', 1000.00, 'SUCCESS', NULL, 16000.00, 15000.00,
     'seed-init', 5, CURRENT_TIMESTAMP - INTERVAL '1 day'),
    ('TXN-SEED-0003', (SELECT id FROM accounts WHERE account_number = '100004'),
     (SELECT id FROM accounts WHERE account_number = '100005'),
     '100004', '100005', 'TRANSFER', 3000.00, 'SUCCESS', NULL, 53000.00, 50000.00,
     'seed-init', 7, CURRENT_TIMESTAMP - INTERVAL '12 hours'),
    ('TXN-SEED-0004', (SELECT id FROM accounts WHERE account_number = '100001'), NULL,
     '100001', NULL, 'WITHDRAWAL', 95000.00, 'FAILED', 'Insufficient balance for withdrawal', 10000.00, 10000.00,
     'seed-init', 2, CURRENT_TIMESTAMP - INTERVAL '6 hours'),
    ('TXN-SEED-0005', (SELECT id FROM accounts WHERE account_number = '100006'), NULL,
     '100006', NULL, 'DEPOSIT', 500.00, 'REJECTED', 'Account 100006 is INACTIVE and cannot perform transactions', 2000.00, 2000.00,
     'seed-init', 1, CURRENT_TIMESTAMP - INTERVAL '3 hours');

INSERT INTO transaction_audit (
    transaction_id, account_number, target_account_number, operation, status,
    amount, thread_name, duration_ms, error_category, message, created_at
)
VALUES
    ('TXN-SEED-0001', '100001', NULL,     'DEPOSIT',    'SUCCESS',  2000.00, 'seed-init', 4, 'NONE', 'Deposit committed successfully', CURRENT_TIMESTAMP - INTERVAL '2 days'),
    ('TXN-SEED-0002', '100003', NULL,     'WITHDRAWAL', 'SUCCESS',  1000.00, 'seed-init', 5, 'NONE', 'Withdrawal committed successfully', CURRENT_TIMESTAMP - INTERVAL '1 day'),
    ('TXN-SEED-0003', '100004', '100005', 'TRANSFER',   'SUCCESS',  3000.00, 'seed-init', 7, 'NONE', 'Atomic transfer committed successfully', CURRENT_TIMESTAMP - INTERVAL '12 hours'),
    ('TXN-SEED-0004', '100001', NULL,     'WITHDRAWAL', 'FAILED',  95000.00, 'seed-init', 2, 'INSUFFICIENT_BALANCE', 'Insufficient balance for withdrawal', CURRENT_TIMESTAMP - INTERVAL '6 hours'),
    ('TXN-SEED-0005', '100006', NULL,     'DEPOSIT',    'REJECTED',  500.00, 'seed-init', 1, 'ACCOUNT_INACTIVE', 'Account 100006 is INACTIVE and cannot perform transactions', CURRENT_TIMESTAMP - INTERVAL '3 hours');

INSERT INTO failed_transactions (
    transaction_id, account_id, account_number, target_account_number,
    transaction_type, amount, status, error_category, failure_reason, thread_name, failed_at
)
VALUES
    ('TXN-SEED-0004', (SELECT id FROM accounts WHERE account_number = '100001'), '100001', NULL,
     'WITHDRAWAL', 95000.00, 'FAILED', 'INSUFFICIENT_BALANCE', 'Insufficient balance for withdrawal',
     'seed-init', CURRENT_TIMESTAMP - INTERVAL '6 hours'),
    ('TXN-SEED-0005', (SELECT id FROM accounts WHERE account_number = '100006'), '100006', NULL,
     'DEPOSIT', 500.00, 'REJECTED', 'ACCOUNT_INACTIVE', 'Account 100006 is INACTIVE and cannot perform transactions',
     'seed-init', CURRENT_TIMESTAMP - INTERVAL '3 hours');
