-- Accounts and subscriptions. Run once in the D1 Console after schema.sql.
CREATE TABLE IF NOT EXISTS accounts (
  id TEXT PRIMARY KEY,
  email TEXT UNIQUE NOT NULL,
  password_hash TEXT NOT NULL,
  plan TEXT,
  expires_at INTEGER NOT NULL DEFAULT 0,
  disabled INTEGER NOT NULL DEFAULT 0,
  failed_logins INTEGER NOT NULL DEFAULT 0,
  locked_until INTEGER NOT NULL DEFAULT 0,
  created_at INTEGER NOT NULL
);
CREATE TABLE IF NOT EXISTS account_devices (
  account_id TEXT NOT NULL,
  device_id TEXT NOT NULL,
  added_at INTEGER NOT NULL,
  PRIMARY KEY (account_id, device_id)
);
