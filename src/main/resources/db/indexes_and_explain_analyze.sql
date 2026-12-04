-- ============================================================================
-- PostgreSQL Indexes & EXPLAIN (ANALYZE, BUFFERS) Benchmarks
-- ============================================================================
-- Run this script against your PostgreSQL database to ensure optimal indexes
-- exist and to inspect query execution plans before/after indexing.
-- ============================================================================

-- 1. Transaction Indexes (Account Statements, Date Ranges, Analytics)
CREATE INDEX IF NOT EXISTS idx_tx_from_account_created
    ON transactions (from_account_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_tx_to_account_created
    ON transactions (to_account_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_tx_created_at
    ON transactions (created_at DESC);

CREATE INDEX IF NOT EXISTS idx_tx_status_created
    ON transactions (transaction_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_tx_type_status
    ON transactions (transaction_type, transaction_status);

-- 2. Account Indexes (Customer Lookup, Status Filtering)
CREATE INDEX IF NOT EXISTS idx_account_customer_id
    ON accounts (customer_id);

CREATE INDEX IF NOT EXISTS idx_account_status
    ON accounts (status);

CREATE INDEX IF NOT EXISTS idx_account_created_at
    ON accounts (created_at DESC);

-- Refresh planner statistics after creating indexes
ANALYZE accounts;
ANALYZE transactions;
ANALYZE customers;
ANALYZE idempotency_records;

-- ============================================================================
-- EXPLAIN (ANALYZE, BUFFERS) Queries
-- ============================================================================

-- Query 1: Account Statement (recent transactions for an account)
-- Expected plan: Bitmap Index Scan / Index Scan using idx_tx_from_account_created & idx_tx_to_account_created
EXPLAIN (ANALYZE, BUFFERS)
SELECT t.transaction_id,
       t.amount,
       t.transaction_type,
       t.transaction_status,
       t.description,
       t.created_at
FROM transactions t
WHERE t.from_account_id = 1
   OR t.to_account_id = 1
ORDER BY t.created_at DESC
LIMIT 20;

-- Query 2: Daily Transaction Volume & Count (last 30 days)
-- Expected plan: Index Scan / Bitmap Index Scan on idx_tx_created_at + HashAggregate
EXPLAIN (ANALYZE, BUFFERS)
SELECT DATE(t.created_at)       AS tx_date,
       t.transaction_type       AS tx_type,
       t.transaction_status     AS tx_status,
       COUNT(*)                 AS tx_count,
       COALESCE(SUM(t.amount), 0) AS total_amount
FROM transactions t
WHERE t.created_at >= NOW() - INTERVAL '30 days'
GROUP BY DATE(t.created_at), t.transaction_type, t.transaction_status
ORDER BY tx_date DESC;

-- Query 3: Transaction Breakdown by Type and Status
-- Expected plan: Index Only Scan / Seq Scan depending on table size, HashAggregate
EXPLAIN (ANALYZE, BUFFERS)
SELECT t.transaction_type       AS tx_type,
       t.transaction_status     AS tx_status,
       COUNT(*)                 AS tx_count,
       COALESCE(SUM(t.amount), 0) AS total_amount
FROM transactions t
GROUP BY t.transaction_type, t.transaction_status;

-- Query 4: Top Accounts by Outgoing + Incoming Transaction Volume
EXPLAIN (ANALYZE, BUFFERS)
SELECT a.account_number,
       a.account_type,
       a.balance,
       a.status,
       COUNT(t.id)                AS transaction_count,
       COALESCE(SUM(t.amount), 0) AS total_volume
FROM accounts a
LEFT JOIN transactions t
       ON t.from_account_id = a.id OR t.to_account_id = a.id
GROUP BY a.id, a.account_number, a.account_type, a.balance, a.status
ORDER BY total_volume DESC
LIMIT 10;

-- Query 5: Idempotency Key Lookup (Hot Path)
-- Expected plan: Index Scan using idx_idempotency_key
EXPLAIN (ANALYZE, BUFFERS)
SELECT *
FROM idempotency_records
WHERE idempotency_key = 'sample-key-123';
