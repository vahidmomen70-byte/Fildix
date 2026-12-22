-- One free trial per device. Run once in the D1 Console.
CREATE TABLE IF NOT EXISTS trials (
  device_id TEXT PRIMARY KEY,
  started_at INTEGER NOT NULL
);
