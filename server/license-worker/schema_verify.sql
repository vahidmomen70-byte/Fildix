-- Email confirmation and names at sign-up. Run once in the D1 Console.
-- Existing accounts keep email_verified = 1, so they are not locked out.
ALTER TABLE accounts ADD COLUMN email_verified INTEGER NOT NULL DEFAULT 1;
ALTER TABLE accounts ADD COLUMN verify_code_hash TEXT;
ALTER TABLE accounts ADD COLUMN verify_expires INTEGER NOT NULL DEFAULT 0;
ALTER TABLE accounts ADD COLUMN first_name TEXT NOT NULL DEFAULT '';
ALTER TABLE accounts ADD COLUMN last_name TEXT NOT NULL DEFAULT '';
