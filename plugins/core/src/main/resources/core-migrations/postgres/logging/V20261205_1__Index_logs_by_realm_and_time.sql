-- flyway:executeInTransaction=false
-- The retention purge finds a realm's oldest logs by time. CONCURRENTLY keeps logs writable while the index builds,
-- and can't run in a transaction.
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_logs_realm_log_time ON logs (realm, log_time);
