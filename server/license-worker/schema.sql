CREATE TABLE IF NOT EXISTS activations (
  license_id TEXT NOT NULL,
  device_id TEXT NOT NULL,
  activated_at INTEGER NOT NULL,
  PRIMARY KEY (license_id, device_id)
);
CREATE TABLE IF NOT EXISTS revoked (
  license_id TEXT PRIMARY KEY,
  revoked_at INTEGER NOT NULL
);
