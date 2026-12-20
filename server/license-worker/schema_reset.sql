-- Password reset fields. Run once in the D1 Console after schema_accounts.sql.
ALTER TABLE accounts ADD COLUMN reset_requested_at INTEGER NOT NULL DEFAULT 0;
ALTER TABLE accounts ADD COLUMN reset_code_hash TEXT;
ALTER TABLE accounts ADD COLUMN reset_expires INTEGER NOT NULL DEFAULT 0;
