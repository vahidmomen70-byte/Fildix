# FIELDIX license server

Cloudflare Worker + D1. Verifies the signed code, checks the device ID, and records activations.

## Deploy (once)
1. `npm install -g wrangler` then `wrangler login`
2. `wrangler d1 create fieldix-license` and paste the printed `database_id` into `wrangler.toml`
3. `wrangler d1 execute fieldix-license --remote --file=schema.sql`
4. `wrangler deploy`
5. Copy the URL (e.g. `https://fieldix-license.<account>.workers.dev/activate`) and set `LICENSE_SERVER_URL` in `LicenseManager.kt`.

## Revoke a license
`wrangler d1 execute fieldix-license --remote --command "INSERT INTO revoked (license_id, revoked_at) VALUES ('LICENSE_ID', 0)"`

Until `LICENSE_SERVER_URL` is set, the app uses offline activation only.


## Accounts and subscriptions

1. Run `schema_accounts.sql` in the D1 Console (once).
2. In Worker Settings, add two secrets (Variables and Secrets, type Secret):
   - `SIGNING_KEY_PKCS8`: the license private key as an **unencrypted** PKCS#8 PEM (must match the public key in the code).
   - `ADMIN_TOKEN`: a long random string. Keep it in a password manager.
3. Open `https://<your-worker>/admin` on the phone, paste the admin token, and create accounts or set subscriptions.

Endpoints: `POST /login` (email, password, deviceId) returns a signed code for that device.
`/admin/*` needs `Authorization: Bearer <ADMIN_TOKEN>`.
