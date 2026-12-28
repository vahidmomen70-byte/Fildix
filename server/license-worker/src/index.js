// FIELDIX licensing and accounts (Cloudflare Worker + D1).
// Secrets, set in Cloudflare and never written into this file:
//   SIGNING_KEY_PKCS8  unencrypted PKCS#8 PEM of the license signing key (matches PUBLIC_KEY_PEM)
//   ADMIN_TOKEN        long random string for the admin API and /admin page

const PUBLIC_KEY_PEM = `-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA38B0RHlwgtGsBxC3e8ZC
Xr0UuCNeFdEyCfxDMZbs+Id7qF4/OWFhDwBajaJnDqT9ohQrjvE75/gAkhhAep0f
hlJrBkKzPJdgaqW8nxyRZ6Lr86K7RyMkM6NkphyPFbzA3Y7jOECZYQPZ4v3chG0/
LnIBQk7T6/YgIqD8t+CJMQ7PVuRF0UuVYkcUp09mlP4UjM8VZncussGcBKONxnNm
2mFEEszfFJ238GIU2qG81OBR5TUEY6BncqZTDhzCQKFmzeoDBrFT8wNF7BRxfv4h
jKidgMV/AcQTPf5IDrkJYUwdX9JVIDCohs+homsAS0uS/wQ86OwighWGK0AY0Cso
nQIDAQAB
-----END PUBLIC KEY-----`;

const MAX_DEVICES = 2;
const PBKDF2_ITERATIONS = 10000;
const LOCK_AFTER = 5;
const LOCK_MS = 15 * 60 * 1000;
const PLAN_DAYS = { monthly: 30, quarterly: 90, semiannual: 180, yearly: 365 };
const PLAN_LABELS = { monthly: "Monthly", quarterly: "Quarterly", semiannual: "Semiannual", yearly: "Yearly" };
const RESET_CODE_MS = 30 * 60 * 1000;
const GENERIC_LOGIN_FAIL = "ایمیل یا رمز عبور اشتباه است.";
const DEVICE_RE = /^[0-9a-f]{64}$/;
const TRIAL_MS = 14 * 24 * 60 * 60 * 1000;
// Sender for reset emails. The domain must be verified in Resend first.
const RESET_FROM = "Fildix <noreply@fildix.ir>";

const json = (obj, status = 200) =>
  new Response(JSON.stringify(obj), { status, headers: { "content-type": "application/json; charset=utf-8" } });

const reject = (message = "کد لایسنس معتبر نیست.") => json({ ok: false, message }, 403);

function b64urlToBytes(input) {
  let s = input.replace(/-/g, "+").replace(/_/g, "/");
  while (s.length % 4) s += "=";
  return Uint8Array.from(atob(s), (c) => c.charCodeAt(0));
}

function bytesToB64url(bytes) {
  let s = "";
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
}

function pemToDer(pem) {
  const b64 = pem.replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  return Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));
}

function sameText(a, b) {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

function isAdmin(request, env) {
  const header = request.headers.get("authorization") || "";
  if (!env.ADMIN_TOKEN || !header.startsWith("Bearer ")) return false;
  return sameText(header.slice(7), env.ADMIN_TOKEN);
}

async function readJson(request) {
  try { return await request.json(); } catch { return null; }
}

async function pbkdf2(password, salt, iterations) {
  const key = await crypto.subtle.importKey("raw", new TextEncoder().encode(password), "PBKDF2", false, ["deriveBits"]);
  const bits = await crypto.subtle.deriveBits({ name: "PBKDF2", salt, iterations, hash: "SHA-256" }, key, 256);
  return bytesToB64url(new Uint8Array(bits));
}

async function hashPassword(password) {
  const salt = crypto.getRandomValues(new Uint8Array(16));
  const hash = await pbkdf2(password, salt, PBKDF2_ITERATIONS);
  return "pbkdf2$" + PBKDF2_ITERATIONS + "$" + bytesToB64url(salt) + "$" + hash;
}

async function verifyPassword(password, stored) {
  const parts = String(stored || "").split("$");
  if (parts.length !== 4 || parts[0] !== "pbkdf2") return false;
  const hash = await pbkdf2(password, b64urlToBytes(parts[2]), Number(parts[1]));
  return sameText(hash, parts[3]);
}

// Signs the license payload with the server-held private key.
// The signature covers the base64url text of the payload, which is how the app verifies it.
async function issueCode(payload, env) {
  const payloadB64 = bytesToB64url(new TextEncoder().encode(JSON.stringify(payload)));
  const key = await crypto.subtle.importKey(
    "pkcs8", pemToDer(env.SIGNING_KEY_PKCS8),
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]
  );
  const signature = new Uint8Array(
    await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(payloadB64))
  );
  return payloadB64 + "." + bytesToB64url(signature);
}

async function sha256Hex(text) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(text));
  return Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, "0")).join("");
}

// One free trial per device. The server remembers each device, so reinstalling the app does not start a new one.
const TRIAL_USED_MESSAGE = "این دستگاه قبلاً دوره‌ی آزمایشی را استفاده کرده است.";

async function handleTrial(request, env) {
  const body = await readJson(request);
  if (!body) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  const deviceId = String(body.deviceId || "").trim();
  if (!DEVICE_RE.test(deviceId)) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);

  const used = await env.DB.prepare("SELECT device_id FROM trials WHERE device_id = ?").bind(deviceId).first();
  if (used) return json({ ok: false, error: "trial_used", message: TRIAL_USED_MESSAGE }, 409);

  const now = Date.now();
  const payload = {
    product: "FIELDIX",
    licenseId: "TRIAL-" + deviceId.slice(0, 16),
    edition: "Trial",
    deviceIds: [deviceId],
    deviceId,
    issuedAt: now,
    expiresAt: now + TRIAL_MS,
  };
  const code = await issueCode(payload, env);
  // Recording the device is what blocks a second trial. INSERT OR IGNORE keeps two parallel requests from both succeeding.
  const result = await env.DB.prepare("INSERT OR IGNORE INTO trials (device_id, started_at) VALUES (?, ?)")
    .bind(deviceId, now).run();
  if (!result.meta || result.meta.changes !== 1) {
    return json({ ok: false, error: "trial_used", message: TRIAL_USED_MESSAGE }, 409);
  }
  return json({ ok: true, code, expiresAt: payload.expiresAt });
}

// The account owner deletes their own account. The password is required, so a stolen phone alone cannot do it.
// Trials are kept on purpose: they are per device, and keeping them stops a deleted account from restarting the trial.
async function handleDeleteAccount(request, env) {
  const body = await readJson(request);
  if (!body) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  const email = String(body.email || "").trim().toLowerCase();
  const password = String(body.password || "");
  const deviceId = String(body.deviceId || "").trim();
  if (!email || !password || !DEVICE_RE.test(deviceId)) {
    return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  }
  const now = Date.now();
  const account = await env.DB.prepare("SELECT * FROM accounts WHERE email = ?").bind(email).first();
  if (!account) return reject(GENERIC_LOGIN_FAIL);
  if (account.locked_until > now) return reject("حساب موقتاً قفل شده است. چند دقیقه دیگر دوباره امتحان کنید.");
  const ok = await verifyPassword(password, account.password_hash);
  if (!ok) {
    const failed = account.failed_logins + 1;
    await env.DB.prepare("UPDATE accounts SET failed_logins = ?, locked_until = ? WHERE id = ?")
      .bind(failed >= LOCK_AFTER ? 0 : failed, failed >= LOCK_AFTER ? now + LOCK_MS : 0, account.id).run();
    return reject(GENERIC_LOGIN_FAIL);
  }
  await env.DB.prepare("DELETE FROM sessions WHERE account_id = ?").bind(account.id).run();
  await env.DB.prepare("DELETE FROM account_devices WHERE account_id = ?").bind(account.id).run();
  await env.DB.prepare("DELETE FROM accounts WHERE id = ?").bind(account.id).run();
  return json({ ok: true, message: "حساب شما حذف شد." });
}

async function handleLogin(request, env) {
  const body = await readJson(request);
  if (!body) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  const email = String(body.email || "").trim().toLowerCase();
  const password = String(body.password || "");
  const deviceId = String(body.deviceId || "").trim();
  if (!email || !password || !DEVICE_RE.test(deviceId)) {
    return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  }

  const now = Date.now();
  const account = await env.DB.prepare("SELECT * FROM accounts WHERE email = ?").bind(email).first();
  if (!account) return reject(GENERIC_LOGIN_FAIL);
  if (account.locked_until > now) return reject("حساب موقتاً قفل شده است. چند دقیقه دیگر دوباره امتحان کنید.");
  if (account.disabled) return reject("این حساب غیرفعال است.");

  const ok = await verifyPassword(password, account.password_hash);
  if (!ok) {
    const failed = account.failed_logins + 1;
    const lockedUntil = failed >= LOCK_AFTER ? now + LOCK_MS : 0;
    await env.DB.prepare("UPDATE accounts SET failed_logins = ?, locked_until = ? WHERE id = ?")
      .bind(failed >= LOCK_AFTER ? 0 : failed, lockedUntil, account.id).run();
    return reject(GENERIC_LOGIN_FAIL);
  }
  await env.DB.prepare("UPDATE accounts SET failed_logins = 0, locked_until = 0 WHERE id = ?").bind(account.id).run();
  if (!account.email_verified) return reject("ایمیل این حساب هنوز تأیید نشده است. از بخش ساخت حساب، کد تأیید را وارد کنید.");

  if (!account.expires_at || account.expires_at <= now) {
    return reject("اشتراک این حساب فعال نیست یا تمام شده است. برای تمدید با پشتیبانی تماس بگیرید.");
  }

  const devices = await env.DB.prepare("SELECT device_id FROM account_devices WHERE account_id = ?")
    .bind(account.id).all();
  const known = devices.results.map((d) => d.device_id);
  if (!known.includes(deviceId)) {
    // Limit reached: the oldest registered device is released so the new one can sign in.
    if (known.length >= MAX_DEVICES) {
      const oldest = await env.DB.prepare(
        "SELECT device_id FROM account_devices WHERE account_id = ? ORDER BY added_at ASC LIMIT 1"
      ).bind(account.id).first();
      await env.DB.prepare("DELETE FROM account_devices WHERE account_id = ? AND device_id = ?")
        .bind(account.id, oldest.device_id).run();
    }
    await env.DB.prepare("INSERT INTO account_devices (account_id, device_id, added_at) VALUES (?, ?, ?)")
      .bind(account.id, deviceId, now).run();
  }

  const payload = {
    product: "FIELDIX",
    licenseId: "ACC-" + account.id,
    edition: PLAN_LABELS[account.plan] || "Subscription",
    deviceIds: [deviceId],
    deviceId,
    issuedAt: now,
    expiresAt: account.expires_at,
  };
  // A session token lets this device get new codes later without the password. Only its hash is stored.
  const sessionToken = bytesToB64url(crypto.getRandomValues(new Uint8Array(32)));
  await env.DB.prepare("INSERT INTO sessions (token_hash, account_id, device_id, created_at) VALUES (?, ?, ?, ?)")
    .bind(await sha256Hex(sessionToken), account.id, deviceId, now).run();
  const code = await issueCode(payload, env);
  return json({ ok: true, code, expiresAt: account.expires_at, plan: payload.edition, sessionToken });
}

// Public sign-up. Creates an account with no subscription; access only starts when an admin adds one.
const VERIFY_SENT = "کد تأیید به ایمیل شما ارسال شد.";
const VERIFY_SEND_FAIL = "ارسال کد تأیید انجام نشد. کمی بعد دوباره تلاش کنید.";
const VERIFY_CODE_MS = 15 * 60 * 1000;

// Emails a new 6-digit confirmation code. Only its hash is stored.
async function issueVerifyCode(env, email) {
  const random = crypto.getRandomValues(new Uint32Array(1))[0];
  const code = String(100000 + (random % 900000));
  const hash = await hashPassword(code);
  await env.DB.prepare(
    "UPDATE accounts SET verify_code_hash = ?, verify_expires = ?, failed_logins = 0, locked_until = 0 WHERE email = ?"
  ).bind(hash, Date.now() + VERIFY_CODE_MS, email).run();
  try {
    const res = await fetch("https://api.resend.com/emails", {
      method: "POST",
      headers: { authorization: "Bearer " + env.RESEND_API_KEY, "content-type": "application/json" },
      body: JSON.stringify({
        from: RESET_FROM,
        to: [email],
        subject: "کد تأیید ایمیل فیلدیکس",
        text: "کد تأیید ایمیل شما: " + code + "\n\nاین کد ۱۵ دقیقه معتبر است. اگر شما درخواست نکرده‌اید، این پیام را نادیده بگیرید.",
      }),
    });
    return res.ok;
  } catch (_) {
    return false;
  }
}

// Creates an account that stays unconfirmed until its email is verified with the code.
async function handleRegister(request, env) {
  const body = await readJson(request);
  if (!body) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  const email = String(body.email || "").trim().toLowerCase();
  const password = String(body.password || "");
  const firstName = String(body.firstName || "").trim();
  const lastName = String(body.lastName || "").trim();
  if (email.length > 120 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    return json({ ok: false, message: "ایمیل معتبر نیست." }, 400);
  }
  if (!firstName || !lastName || firstName.length > 50 || lastName.length > 50) {
    return json({ ok: false, message: "نام و نام خانوادگی را وارد کنید." }, 400);
  }
  if (password.length < 8 || password.length > 128) {
    return json({ ok: false, message: "رمز باید بین ۸ تا ۱۲۸ کاراکتر باشد." }, 400);
  }
  const existing = await env.DB.prepare(
    "SELECT password_hash, email_verified FROM accounts WHERE email = ?"
  ).bind(email).first();
  if (existing) {
    // Not confirmed yet and the right password: send a fresh code instead of failing.
    if (!existing.email_verified && (await verifyPassword(password, existing.password_hash))) {
      if (!(await issueVerifyCode(env, email))) return json({ ok: false, message: VERIFY_SEND_FAIL }, 500);
      return json({ ok: true, needsCode: true, message: VERIFY_SENT });
    }
    return json({ ok: false, message: "این ایمیل قبلاً ثبت شده است." }, 409);
  }

  const id = Array.from(crypto.getRandomValues(new Uint8Array(12)), (b) => b.toString(16).padStart(2, "0")).join("");
  const hash = await hashPassword(password);
  try {
    await env.DB.prepare(
      "INSERT INTO accounts (id, email, password_hash, plan, expires_at, disabled, failed_logins, locked_until, created_at, email_verified, first_name, last_name) VALUES (?, ?, ?, NULL, 0, 0, 0, 0, ?, 0, ?, ?)"
    ).bind(id, email, hash, Date.now(), firstName, lastName).run();
  } catch {
    return json({ ok: false, message: "ثبت حساب انجام نشد. دوباره تلاش کنید." }, 500);
  }
  if (!(await issueVerifyCode(env, email))) {
    // Without a code the account could never be confirmed, so it is removed again.
    await env.DB.prepare("DELETE FROM accounts WHERE email = ?").bind(email).run();
    return json({ ok: false, message: VERIFY_SEND_FAIL }, 500);
  }
  return json({ ok: true, needsCode: true, message: VERIFY_SENT });
}

// Confirms the email with the code sent at sign-up.
async function handleRegisterVerify(request, env) {
  const body = await readJson(request);
  if (!body) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  const email = String(body.email || "").trim().toLowerCase();
  const code = String(body.code || "").trim();
  const invalid = "کد نامعتبر است یا منقضی شده است.";
  const row = await env.DB.prepare(
    "SELECT email_verified, verify_code_hash, verify_expires, failed_logins, locked_until FROM accounts WHERE email = ?"
  ).bind(email).first();
  if (!row || row.email_verified || !row.verify_code_hash) return json({ ok: false, message: invalid }, 400);
  if ((row.locked_until || 0) > Date.now()) {
    return json({ ok: false, message: "چند بار کد اشتباه وارد شده. کمی بعد دوباره تلاش کنید." }, 429);
  }
  if ((row.verify_expires || 0) < Date.now()) return json({ ok: false, message: invalid }, 400);
  if (!(await verifyPassword(code, row.verify_code_hash))) {
    const fails = (row.failed_logins || 0) + 1;
    await env.DB.prepare("UPDATE accounts SET failed_logins = ?, locked_until = ? WHERE email = ?")
      .bind(fails, fails >= LOCK_AFTER ? Date.now() + LOCK_MS : 0, email).run();
    return json({ ok: false, message: invalid }, 400);
  }
  await env.DB.prepare(
    "UPDATE accounts SET email_verified = 1, verify_code_hash = NULL, verify_expires = 0, failed_logins = 0, locked_until = 0 WHERE email = ?"
  ).bind(email).run();
  await notifyAdmin(env, "حساب جدید تأیید شد: " + email);
  return json({ ok: true, message: "ایمیل تأیید شد. حالا وارد شوید." });
}

// Public password reset. The app asks for a reset; the admin issues a code by hand.
// Creates a new reset code, stores only its hash, and emails the code through Resend.
async function issueAndEmailReset(env, email) {
  const random = crypto.getRandomValues(new Uint32Array(1))[0];
  const code = String(100000 + (random % 900000));
  const hash = await hashPassword(code);
  await env.DB.prepare(
    "UPDATE accounts SET reset_code_hash = ?, reset_expires = ?, reset_requested_at = 0, failed_logins = 0, locked_until = 0 WHERE email = ?"
  ).bind(hash, Date.now() + RESET_CODE_MS, email).run();
  try {
    const minutes = Math.round(RESET_CODE_MS / 60000);
    const res = await fetch("https://api.resend.com/emails", {
      method: "POST",
      headers: { authorization: "Bearer " + env.RESEND_API_KEY, "content-type": "application/json" },
      body: JSON.stringify({
        from: RESET_FROM,
        to: [email],
        subject: "کد بازیابی رمز فیلدیکس",
        text: "کد بازیابی رمز شما: " + code + "\n\nاین کد " + minutes + " دقیقه معتبر است. اگر شما درخواست نکرده‌اید، این پیام را نادیده بگیرید.",
      }),
    });
    return res.ok;
  } catch (_) {
    return false;
  }
}

async function handleReset(request, env, url) {
  const body = await readJson(request);
  if (!body) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  const email = String(body.email || "").trim().toLowerCase();

  if (url.pathname === "/reset/request") {
    // Same answer whether or not the email exists, so nobody can check which emails are registered.
    if (email) {
      const account = await env.DB.prepare("SELECT id FROM accounts WHERE email = ?").bind(email).first();
      if (account) {
        const sent = env.RESEND_API_KEY ? await issueAndEmailReset(env, email) : false;
        // If the email could not be sent, the admin can still issue a code by hand.
        if (!sent) {
          await env.DB.prepare("UPDATE accounts SET reset_requested_at = ? WHERE email = ?").bind(Date.now(), email).run();
        }
      }
    }
    return json({ ok: true, message: "اگر این ایمیل در سیستم ثبت شده باشد، کد بازیابی برای آن ارسال می‌شود." });
  }

  const code = String(body.code || "").trim();
  const password = String(body.password || "");
  const invalid = "کد نامعتبر است یا منقضی شده است.";
  if (password.length < 8 || password.length > 128) {
    return json({ ok: false, message: "رمز باید بین ۸ تا ۱۲۸ کاراکتر باشد." }, 400);
  }
  const row = await env.DB.prepare(
    "SELECT reset_code_hash, reset_expires, failed_logins, locked_until FROM accounts WHERE email = ?"
  ).bind(email).first();
  if (!row || !row.reset_code_hash) return json({ ok: false, message: invalid }, 400);
  if ((row.locked_until || 0) > Date.now()) {
    return json({ ok: false, message: "چند بار کد اشتباه وارد شده. کمی بعد دوباره تلاش کنید." }, 429);
  }
  if ((row.reset_expires || 0) < Date.now()) return json({ ok: false, message: invalid }, 400);
  if (!(await verifyPassword(code, row.reset_code_hash))) {
    const fails = (row.failed_logins || 0) + 1;
    await env.DB.prepare("UPDATE accounts SET failed_logins = ?, locked_until = ? WHERE email = ?")
      .bind(fails, fails >= LOCK_AFTER ? Date.now() + LOCK_MS : 0, email).run();
    return json({ ok: false, message: invalid }, 400);
  }
  const hash = await hashPassword(password);
  await env.DB.prepare(
    "UPDATE accounts SET password_hash = ?, reset_code_hash = NULL, reset_expires = 0, reset_requested_at = 0, failed_logins = 0, locked_until = 0 WHERE email = ?"
  ).bind(hash, email).run();
  return json({ ok: true, message: "رمز با موفقیت تغییر کرد. حالا وارد شوید." });
}

// Refreshes a license code with a session token, or ends the session.
async function handleSession(request, env, url) {
  const body = await readJson(request);
  if (!body) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  const token = String(body.token || "");
  if (!token || token.length > 200) return reject("نشست معتبر نیست.");
  const tokenHash = await sha256Hex(token);

  if (url.pathname === "/session/logout") {
    await env.DB.prepare("DELETE FROM sessions WHERE token_hash = ?").bind(tokenHash).run();
    return json({ ok: true });
  }

  const deviceId = String(body.deviceId || "").trim();
  if (!DEVICE_RE.test(deviceId)) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  const session = await env.DB.prepare("SELECT account_id, device_id FROM sessions WHERE token_hash = ?")
    .bind(tokenHash).first();
  if (!session || session.device_id !== deviceId) return reject("نشست منقضی شده است. دوباره وارد شوید.");
  const account = await env.DB.prepare("SELECT * FROM accounts WHERE id = ?").bind(session.account_id).first();
  const now = Date.now();
  if (!account || account.disabled) return reject("این حساب غیرفعال است.");
  if (!account.expires_at || account.expires_at <= now) {
    return reject("اشتراک این حساب فعال نیست یا تمام شده است. برای تمدید با پشتیبانی تماس بگیرید.");
  }
  const registered = await env.DB.prepare("SELECT 1 AS found FROM account_devices WHERE account_id = ? AND device_id = ?")
    .bind(account.id, deviceId).first();
  if (!registered) return reject("این دستگاه دیگر به حساب متصل نیست. دوباره وارد شوید.");

  const payload = {
    product: "FIELDIX",
    licenseId: "ACC-" + account.id,
    edition: PLAN_LABELS[account.plan] || "Subscription",
    deviceIds: [deviceId],
    deviceId,
    issuedAt: now,
    expiresAt: account.expires_at,
  };
  const code = await issueCode(payload, env);
  return json({ ok: true, code, expiresAt: account.expires_at, plan: payload.edition });
}

async function handleAdmin(request, env, url) {
  if (!isAdmin(request, env)) return json({ ok: false, message: "دسترسی مجاز نیست." }, 401);
  const now = Date.now();

  if (request.method === "GET" && url.pathname === "/admin/accounts") {
    const rows = await env.DB.prepare(
      "SELECT a.email, a.plan, a.expires_at, a.disabled, a.created_at, a.reset_requested_at, (SELECT COUNT(*) FROM account_devices d WHERE d.account_id = a.id) AS devices FROM accounts a ORDER BY a.created_at DESC LIMIT 1000"
    ).all();
    return json({ ok: true, accounts: rows.results || [] });
  }

  if (request.method === "GET" && url.pathname === "/admin/account") {
    const email = String(url.searchParams.get("email") || "").trim().toLowerCase();
    const row = await env.DB.prepare(
      "SELECT email, plan, expires_at, disabled, created_at FROM accounts WHERE email = ?"
    ).bind(email).first();
    if (!row) return json({ ok: false, message: "حسابی با این ایمیل پیدا نشد." }, 404);
    const devices = await env.DB.prepare("SELECT COUNT(*) AS n FROM account_devices WHERE account_id = (SELECT id FROM accounts WHERE email = ?)")
      .bind(email).first();
    return json({ ok: true, account: { ...row, devices: devices.n } });
  }

  const body = await readJson(request);
  if (!body) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
  const email = String(body.email || "").trim().toLowerCase();
  if (!email) return json({ ok: false, message: "ایمیل لازم است." }, 400);

  if (url.pathname === "/admin/reset-code") {
    const exists = await env.DB.prepare("SELECT 1 AS found FROM accounts WHERE email = ?").bind(email).first();
    if (!exists) return json({ ok: false, message: "حسابی با این ایمیل پیدا نشد." }, 404);
    const random = crypto.getRandomValues(new Uint32Array(1))[0];
    const code = String(100000 + (random % 900000));
    const expiresAt = now + RESET_CODE_MS;
    const hash = await hashPassword(code);
    await env.DB.prepare(
      "UPDATE accounts SET reset_code_hash = ?, reset_expires = ?, reset_requested_at = 0, failed_logins = 0, locked_until = 0 WHERE email = ?"
    ).bind(hash, expiresAt, email).run();
    return json({ ok: true, code, expiresAt });
  }

  if (url.pathname === "/admin/create") {
    const password = String(body.password || "");
    if (password.length < 8) return json({ ok: false, message: "رمز باید حداقل ۸ کاراکتر باشد." }, 400);
    const id = Array.from(crypto.getRandomValues(new Uint8Array(12)), (b) => b.toString(16).padStart(2, "0")).join("");
    const exists = await env.DB.prepare("SELECT 1 AS found FROM accounts WHERE email = ?").bind(email).first();
    if (exists) return json({ ok: false, message: "این ایمیل قبلاً ثبت شده است." }, 409);
    const hash = await hashPassword(password);
    try {
      await env.DB.prepare(
        "INSERT INTO accounts (id, email, password_hash, plan, expires_at, disabled, failed_logins, locked_until, created_at) VALUES (?, ?, ?, NULL, 0, 0, 0, 0, ?)"
      ).bind(id, email, hash, now).run();
    } catch (err) {
      return json({ ok: false, message: "خطای دیتابیس: " + String(err && err.message ? err.message : err) }, 500);
    }
    return json({ ok: true });
  }

  if (url.pathname === "/admin/subscription") {
    const plan = String(body.plan || "");
    const days = PLAN_DAYS[plan];
    if (!days) return json({ ok: false, message: "پلن نامعتبر است." }, 400);
    const account = await env.DB.prepare("SELECT expires_at FROM accounts WHERE email = ?").bind(email).first();
    if (!account) return json({ ok: false, message: "حسابی با این ایمیل پیدا نشد." }, 404);
    // Renewals stack on top of any remaining time.
    const base = Math.max(now, account.expires_at || 0);
    const expiresAt = base + days * 24 * 60 * 60 * 1000;
    await env.DB.prepare("UPDATE accounts SET plan = ?, expires_at = ? WHERE email = ?").bind(plan, expiresAt, email).run();
    return json({ ok: true, expiresAt });
  }

  if (url.pathname === "/admin/disable") {
    await env.DB.prepare("UPDATE accounts SET disabled = ? WHERE email = ?").bind(body.disabled ? 1 : 0, email).run();
    return json({ ok: true });
  }

  if (url.pathname === "/admin/reset-devices") {
    await env.DB.prepare(
      "DELETE FROM account_devices WHERE account_id = (SELECT id FROM accounts WHERE email = ?)"
    ).bind(email).run();
    return json({ ok: true });
  }

  return json({ ok: false, message: "Not found" }, 404);
}

const ADMIN_PAGE = `<!doctype html>
<html lang="fa" dir="rtl"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>FIELDIX admin</title>
<style>
body{font-family:system-ui,sans-serif;margin:0;padding:16px;background:#f6f4ef;color:#1d2a24}
h1{font-size:20px}h2{font-size:16px;margin:18px 0 8px}
.card{background:#fff;border:1px solid #d9d4c7;border-radius:12px;padding:14px;margin-bottom:12px}
input,select,button{font:inherit;padding:10px;border-radius:8px;border:1px solid #bdb6a4;width:100%;box-sizing:border-box;margin-top:6px}
button{background:#1f5c59;color:#fff;border:0;margin-top:8px}
pre{white-space:pre-wrap;word-break:break-all;font-size:13px;background:#f1efe8;padding:8px;border-radius:8px}
</style></head><body>
<h1>FIELDIX · مدیریت حساب‌ها</h1>
<div class="card"><label>رمز مدیر<input id="token" type="password" autocomplete="off"></label></div>
<div class="card"><h2>ساخت حساب</h2>
<input id="c_email" placeholder="ایمیل" dir="ltr"><input id="c_pass" placeholder="رمز اولیه (حداقل ۸ کاراکتر)" dir="ltr">
<button onclick="call('/admin/create',{email:v('c_email'),password:v('c_pass')})">ساخت</button></div>
<div class="card"><h2>اشتراک (تمدید)</h2>
<input id="s_email" placeholder="ایمیل" dir="ltr">
<select id="s_plan"><option value="monthly">ماهانه</option><option value="quarterly">۳ ماهه</option><option value="semiannual">۶ ماهه</option><option value="yearly">۱ ساله</option></select>
<button onclick="call('/admin/subscription',{email:v('s_email'),plan:v('s_plan')})">ثبت اشتراک</button></div>
<div class="card"><h2>وضعیت حساب</h2>
<input id="q_email" placeholder="ایمیل" dir="ltr">
<button onclick="call('/admin/account?email='+encodeURIComponent(v('q_email')),null,'GET')">نمایش</button>
<button onclick="call('/admin/disable',{email:v('q_email'),disabled:true})">غیرفعال کردن</button>
<button onclick="call('/admin/disable',{email:v('q_email'),disabled:false})">فعال کردن</button>
<button onclick="call('/admin/reset-devices',{email:v('q_email')})">ریست دستگاه‌ها</button></div>
<div class="card"><h2>کد بازیابی رمز</h2>
<input id="r_email" placeholder="ایمیل" dir="ltr">
<button onclick="call('/admin/reset-code',{email:v('r_email')})">ساخت کد بازیابی</button>
<p style="font-size:13px">کد را همین‌جا بسازید و برای کاربر بفرستید. کد ۳۰ دقیقه معتبر است.</p></div>
<div class="card"><h2>همه‌ی حساب‌ها</h2>
<button onclick="loadAccounts()">نمایش لیست</button>
<p style="font-size:13px">روی هر حساب بزنید تا ایمیلش در بخش‌های بالا پر شود.</p>
<div id="list"></div></div>
<div class="card"><pre id="out">آماده</pre></div>
<script>
function v(id){return document.getElementById(id).value.trim();}
function call(path, data, method){
  var token = document.getElementById('token').value.trim();
  var opts = {method: method || 'POST', headers: {authorization: 'Bearer ' + token}};
  if (data) { opts.headers['content-type'] = 'application/json'; opts.body = JSON.stringify(data); }
  fetch(path, opts).then(function(r){ return r.json(); }).then(function(j){
    document.getElementById('out').textContent = JSON.stringify(j, null, 2);
  }).catch(function(e){
    document.getElementById('out').textContent = 'خطا: ' + e;
  });
}
function loadAccounts(){
  var token = document.getElementById('token').value.trim();
  fetch('/admin/accounts', {headers: {authorization: 'Bearer ' + token}}).then(function(r){ return r.json(); }).then(function(j){
    var box = document.getElementById('list');
    box.textContent = '';
    if (!j.ok) { box.textContent = j.message; return; }
    if (!j.accounts.length) { box.textContent = 'حسابی وجود ندارد.'; return; }
    j.accounts.forEach(function(a){
      var row = document.createElement('div');
      row.style.cssText = 'border-top:1px solid #d9d4c7;padding:8px 0;cursor:pointer;font-size:14px';
      var status = a.disabled ? 'غیرفعال' : (a.expires_at > Date.now() ? 'فعال تا ' + new Date(a.expires_at).toLocaleDateString('fa-IR') : 'بدون اشتراک یا منقضی');
      row.textContent = a.email + ' | ' + (a.plan || '-') + ' | ' + status + ' | دستگاه: ' + a.devices + (a.reset_requested_at ? ' | درخواست بازیابی' : '');
      row.onclick = function(){ ['q_email','s_email','r_email'].forEach(function(id){ document.getElementById(id).value = a.email; }); };
      box.appendChild(row);
    });
  }).catch(function(e){ document.getElementById('list').textContent = 'خطا: ' + e; });
}
</script></body></html>`;

// ---- Telegram bot: support messages, sign-up notices and subscription requests ----
const TG_HELP = "سلام! به پشتیبانی فیلدیکس خوش آمدید.\n\n" +
  "• برای خرید اشتراک، دکمه‌ی «خرید اشتراک» را بزنید.\n" +
  "• برای پشتیبانی، دکمه‌ی «پشتیبانی» را بزنید یا پیام خود را بنویسید.\n" +
  "• بعد از پرداخت و بررسی، اشتراک فعال می‌شود و به شما اطلاع داده می‌شود.";

async function sendTelegram(env, chatId, text, replyMarkup) {
  if (!env.TELEGRAM_BOT_TOKEN || !chatId) return false;
  try {
    const res = await fetch("https://api.telegram.org/bot" + env.TELEGRAM_BOT_TOKEN + "/sendMessage", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify(Object.assign({ chat_id: String(chatId), text: String(text).slice(0, 4000) }, replyMarkup ? { reply_markup: replyMarkup } : {})),
    });
    return res.ok;
  } catch (_) {
    return false;
  }
}

function notifyAdmin(env, text) {
  return sendTelegram(env, env.TELEGRAM_ADMIN_CHAT_ID, text);
}

async function createSubscriptionRequest(env, chatId, email, plan) {
  const account = await env.DB.prepare("SELECT email_verified FROM accounts WHERE email = ?").bind(email).first();
  if (!account || !account.email_verified) {
    await sendTelegram(env, chatId, "این ایمیل در فیلدیکس ثبت نشده است. ابتدا در اپ حساب بسازید و ایمیل را تأیید کنید.");
    return;
  }
  const result = await env.DB.prepare(
    "INSERT INTO subscription_requests (chat_id, email, plan, status, created_at) VALUES (?, ?, ?, 'pending', ?)"
  ).bind(chatId, email, plan, Date.now()).run();
  const id = result.meta && result.meta.last_row_id;
  await sendTelegram(env, env.TELEGRAM_ADMIN_CHAT_ID, "درخواست اشتراک #" + id + "\nایمیل: " + email + "\nپلن: " + plan + "\n\nبعد از دریافت پرداخت، تأیید کنید:\n/approve " + id, { inline_keyboard: [[{ text: "✅ تأیید درخواست #" + id, callback_data: "approve:" + id }]] });
  await sendTelegram(env, chatId, "درخواست شما ثبت شد (شماره #" + id + "). مبلغ را طبق «💳 اطلاعات پرداخت» واریز کنید و بعد از واریز برای پشتیبانی پیام بدهید. پس از بررسی پرداخت، اشتراک فعال و به شما اطلاع داده می‌شود.");
}

async function approveSubscriptionRequest(env, id) {
  const req = await env.DB.prepare("SELECT * FROM subscription_requests WHERE id = ? AND status = 'pending'").bind(id).first();
  if (!req) return notifyAdmin(env, "درخواست #" + id + " پیدا نشد یا قبلاً انجام شده است.");
  const days = PLAN_DAYS[req.plan];
  const account = await env.DB.prepare("SELECT expires_at FROM accounts WHERE email = ?").bind(req.email).first();
  if (!days || !account) return notifyAdmin(env, "امکان فعال‌سازی درخواست #" + id + " نیست (حساب یا پلن پیدا نشد).");
  const base = Math.max(Date.now(), account.expires_at || 0);
  const expiresAt = base + days * 24 * 60 * 60 * 1000;
  await env.DB.prepare("UPDATE accounts SET plan = ?, expires_at = ? WHERE email = ?").bind(req.plan, expiresAt, req.email).run();
  await env.DB.prepare("UPDATE subscription_requests SET status = 'approved' WHERE id = ?").bind(id).run();
  await sendTelegram(env, req.chat_id, "اشتراک شما فعال شد. از اپ وارد شوید و مدت اشتراک را ببینید.");
  return notifyAdmin(env, "اشتراک درخواست #" + id + " فعال شد: " + req.email);
}

const BUY_PROMPT = "ایمیل حساب فیلدیکس خود را بنویسید:";
const PLANS = [["monthly", "ماهانه"], ["quarterly", "۳ ماهه"], ["semiannual", "۶ ماهه"], ["yearly", "۱ ساله"]];
// Prices shown to users. Change them here and deploy again.
const PLAN_PRICES = { monthly: "۵۰۰ هزار تومان", quarterly: "۱ میلیون و ۲۰۰ هزار تومان", semiannual: "۲ میلیون و ۵۰۰ هزار تومان", yearly: "۴ میلیون تومان" };

function mainMenu() {
  return { inline_keyboard: [
    [{ text: "🛒 خرید اشتراک", callback_data: "buy" }],
    [{ text: "💳 اطلاعات پرداخت", callback_data: "pay" }],
    [{ text: "💬 پشتیبانی", callback_data: "support" }],
    [{ text: "⬇️ دانلود اپ", callback_data: "getapk" }],
  ] };
}

function planKeyboard(email) {
  return { inline_keyboard: PLANS.map(([p, label]) => [{ text: label + " - " + PLAN_PRICES[p], callback_data: "plan:" + p + ":" + email }]) };
}

async function answerCallback(env, id, text) {
  if (!env.TELEGRAM_BOT_TOKEN || !id) return;
  try {
    await fetch("https://api.telegram.org/bot" + env.TELEGRAM_BOT_TOKEN + "/answerCallbackQuery", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ callback_query_id: id, text: String(text || "").slice(0, 190) }),
    });
  } catch (_) {}
}

async function offerPlans(env, chatId, rawEmail) {
  const email = String(rawEmail || "").trim().toLowerCase();
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email)) {
    await sendTelegram(env, chatId, "ایمیل معتبر نیست. دوباره از دکمه‌ی «خرید اشتراک» شروع کنید.", mainMenu());
    return;
  }
  const account = await env.DB.prepare("SELECT email_verified FROM accounts WHERE email = ?").bind(email).first();
  if (!account || !account.email_verified) {
    await sendTelegram(env, chatId, "این ایمیل در فیلدیکس ثبت نشده یا هنوز تأیید نشده است. ابتدا در اپ حساب بسازید و کد تأیید ایمیل را وارد کنید.", mainMenu());
    return;
  }
  if (email.length > 45) {
    await sendTelegram(env, chatId, "این ایمیل برای دکمه‌ها طولانی است. لطفاً با پشتیبانی تماس بگیرید.", mainMenu());
    return;
  }
  await sendTelegram(env, chatId, "پلن اشتراک را انتخاب کنید:", planKeyboard(email));
}

async function handleCallback(cq, env) {
  const chatId = String((cq.message && cq.message.chat && cq.message.chat.id) || (cq.from && cq.from.id) || "");
  const data = String(cq.data || "");

  if (data === "getapk") {
    const rel = await latestRelease(env);
    if (!rel) {
      await answerCallback(env, cq.id, "هنوز نسخه‌ی جدیدی منتشر نشده است.");
      return json({ ok: true });
    }
    await answerCallback(env, cq.id, "");
    await sendDocument(env, chatId, rel.file_id, "فیلدیکس " + rel.version + "\nفایل را دانلود و نصب کنید.");
    return json({ ok: true });
  }

  if (data.startsWith("bcast:")) {
    if (chatId !== String(env.TELEGRAM_ADMIN_CHAT_ID || "")) {
      await answerCallback(env, cq.id, "فقط مدیر می‌تواند اطلاع دهد.");
      return json({ ok: true });
    }
    const rel = await env.DB.prepare("SELECT id, version, file_id FROM app_releases WHERE id = ?").bind(Number(data.slice(6))).first();
    if (!rel) {
      await answerCallback(env, cq.id, "این نسخه پیدا نشد.");
      return json({ ok: true });
    }
    await answerCallback(env, cq.id, "در حال ارسال...");
    const result = await broadcastRelease(env, rel);
    await sendTelegram(env, chatId, "اطلاع‌رسانی انجام شد: " + result.sent + " از " + result.total + " گفتگو.");
    return json({ ok: true });
  }

  if (data === "buy") {
    await answerCallback(env, cq.id, "");
    await sendTelegram(env, chatId, BUY_PROMPT, { force_reply: true, input_field_placeholder: "example@mail.com" });
    return json({ ok: true });
  }
  if (data === "pay") {
    await answerCallback(env, cq.id, "");
    const info = env.PAYMENT_INFO || "اطلاعات پرداخت هنوز تنظیم نشده است. لطفاً با پشتیبانی تماس بگیرید.";
    await sendTelegram(env, chatId, info, mainMenu());
    return json({ ok: true });
  }
  if (data === "support") {
    await answerCallback(env, cq.id, "");
    await sendTelegram(env, chatId, "پیام خود را همین‌جا بنویسید تا به پشتیبانی ارسال شود.", mainMenu());
    return json({ ok: true });
  }
  const plan = data.match(/^plan:(monthly|quarterly|semiannual|yearly):(.+)$/);
  if (plan) {
    await answerCallback(env, cq.id, "درخواست شما ثبت شد.");
    await createSubscriptionRequest(env, chatId, plan[2], plan[1]);
    return json({ ok: true });
  }
  const approve = data.match(/^approve:(\d+)$/);
  if (approve) {
    if (chatId !== String(env.TELEGRAM_ADMIN_CHAT_ID || "")) {
      await answerCallback(env, cq.id, "فقط مدیر می‌تواند تأیید کند.");
      return json({ ok: true });
    }
    await answerCallback(env, cq.id, "در حال تأیید...");
    await approveSubscriptionRequest(env, Number(approve[1]));
    return json({ ok: true });
  }
  await answerCallback(env, cq.id, "");
  return json({ ok: true });
}

// Telegram keeps the uploaded APK. The bot sends it again by file_id, so no other file hosting is needed.
async function sendDocument(env, chatId, fileId, caption) {
  if (!env.TELEGRAM_BOT_TOKEN || !chatId) return false;
  try {
    const res = await fetch("https://api.telegram.org/bot" + env.TELEGRAM_BOT_TOKEN + "/sendDocument", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({ chat_id: String(chatId), document: fileId, caption: String(caption || "").slice(0, 1000) }),
    });
    return res.ok;
  } catch (_) {
    return false;
  }
}

async function latestRelease(env) {
  return env.DB.prepare("SELECT id, version, file_id FROM app_releases ORDER BY id DESC LIMIT 1").first();
}

// Tells every chat that has used the bot that a new version is available. Telegram Workers on the free plan allow about 50 outgoing requests per run.
async function broadcastRelease(env, release) {
  const rows = await env.DB.prepare("SELECT chat_id FROM bot_users").all();
  const chats = (rows.results || []).map((r) => r.chat_id);
  let sent = 0;
  for (const chatId of chats) {
    const ok = await sendTelegram(env, chatId,
      "نسخه‌ی جدید فیلدیکس (" + release.version + ") منتشر شد. برای دریافت، دکمه‌ی زیر را بزنید.",
      { inline_keyboard: [[{ text: "⬇️ دریافت نسخه‌ی جدید", callback_data: "getapk" }]] });
    if (ok) sent++;
  }
  return { sent, total: chats.length };
}

// Sends a copy of the user's message (receipt photo or file) to the admin chat, keeping the sender's chat id in the caption.
async function copyToAdmin(env, fromChatId, messageId, caption) {
  if (!env.TELEGRAM_BOT_TOKEN || !env.TELEGRAM_ADMIN_CHAT_ID) return false;
  try {
    const res = await fetch("https://api.telegram.org/bot" + env.TELEGRAM_BOT_TOKEN + "/copyMessage", {
      method: "POST",
      headers: { "content-type": "application/json" },
      body: JSON.stringify({
        chat_id: String(env.TELEGRAM_ADMIN_CHAT_ID),
        from_chat_id: String(fromChatId),
        message_id: messageId,
        caption: String(caption).slice(0, 1000),
      }),
    });
    return res.ok;
  } catch (_) {
    return false;
  }
}

// Admin commands in the bot. They do the same things as the /admin page.
async function runAdminCommand(env, name, email, extra) {
  const say = (t) => sendTelegram(env, env.TELEGRAM_ADMIN_CHAT_ID, t);
  const now = Date.now();
  const date = (ms) => (ms ? new Date(ms).toISOString().slice(0, 10) : "-");
  const fullName = (a) => ((a.first_name || "") + " " + (a.last_name || "")).trim() || "-";

  if (name === "accounts") {
    const rows = await env.DB.prepare(
      "SELECT email, first_name, last_name, plan, expires_at, disabled, email_verified FROM accounts ORDER BY created_at DESC"
    ).all();
    const lines = (rows.results || []).map((r) =>
      "• " + r.email + " | " + fullName(r) +
      " | " + (r.email_verified ? "تأیید شده" : "تأیید نشده") +
      " | " + (r.disabled ? "غیرفعال" : (r.expires_at > now ? "تا " + date(r.expires_at) : "بدون اشتراک"))
    );
    if (!lines.length) return say("حسابی وجود ندارد.");
    // Telegram messages hold at most 4096 characters, so send the list in parts.
    const parts = [];
    let current = "تعداد کل حساب‌ها: " + lines.length + "\n";
    for (const line of lines) {
      if ((current + "\n" + line).length > 3500) {
        parts.push(current);
        current = "";
      }
      current += (current ? "\n" : "") + line;
    }
    if (current) parts.push(current);
    for (const part of parts) await say(part);
    return true;
  }

  if (!email) return say("ایمیل را وارد کنید.");

  if (name === "create") {
    if (!extra || extra.length < 8) return say("رمز باید حداقل ۸ کاراکتر باشد.");
    const exists = await env.DB.prepare("SELECT 1 AS found FROM accounts WHERE email = ?").bind(email).first();
    if (exists) return say("این ایمیل قبلاً ثبت شده است.");
    const id = Array.from(crypto.getRandomValues(new Uint8Array(12)), (b) => b.toString(16).padStart(2, "0")).join("");
    await env.DB.prepare(
      "INSERT INTO accounts (id, email, password_hash, plan, expires_at, disabled, failed_logins, locked_until, created_at, email_verified) VALUES (?, ?, ?, NULL, 0, 0, 0, 0, ?, 1)"
    ).bind(id, email, await hashPassword(extra), now).run();
    return say("حساب ساخته شد: " + email + "\nبرای امنیت، پیام حاوی رمز را در این چت پاک کنید.");
  }

  const acc = await env.DB.prepare("SELECT * FROM accounts WHERE email = ?").bind(email).first();
  if (!acc) return say("حسابی با این ایمیل پیدا نشد.");

  if (name === "account") {
    const d = await env.DB.prepare("SELECT COUNT(*) AS n FROM account_devices WHERE account_id = ?").bind(acc.id).first();
    return say("ایمیل: " + acc.email + "\nنام: " + fullName(acc) +
      "\nپلن: " + (acc.plan || "-") + "\nانقضا: " + date(acc.expires_at) +
      "\nغیرفعال: " + (acc.disabled ? "بله" : "خیر") +
      "\nتأیید ایمیل: " + (acc.email_verified ? "بله" : "خیر") +
      "\nدستگاه‌ها: " + (d ? d.n : 0));
  }

  if (name === "extend") {
    const plan = String(extra || "").toLowerCase();
    const days = PLAN_DAYS[plan];
    if (!days) return say("پلن نامعتبر است: monthly یا quarterly یا semiannual یا yearly");
    const expiresAt = Math.max(now, acc.expires_at || 0) + days * 24 * 60 * 60 * 1000;
    await env.DB.prepare("UPDATE accounts SET plan = ?, expires_at = ? WHERE id = ?").bind(plan, expiresAt, acc.id).run();
    return say("اشتراک تمدید شد: " + acc.email + "\nتا " + date(expiresAt));
  }

  if (name === "disable" || name === "enable") {
    await env.DB.prepare("UPDATE accounts SET disabled = ? WHERE id = ?").bind(name === "disable" ? 1 : 0, acc.id).run();
    return say((name === "disable" ? "حساب غیرفعال شد: " : "حساب فعال شد: ") + acc.email);
  }

  if (name === "resetdevices") {
    await env.DB.prepare("DELETE FROM account_devices WHERE account_id = ?").bind(acc.id).run();
    return say("دستگاه‌های حساب پاک شدند: " + acc.email);
  }

  if (name === "resetcode") {
    const random = crypto.getRandomValues(new Uint32Array(1))[0];
    const code = String(100000 + (random % 900000));
    await env.DB.prepare(
      "UPDATE accounts SET reset_code_hash = ?, reset_expires = ?, reset_requested_at = 0, failed_logins = 0, locked_until = 0 WHERE id = ?"
    ).bind(await hashPassword(code), now + RESET_CODE_MS, acc.id).run();
    return say("کد بازیابی برای " + acc.email + ": " + code + "\nاین کد " + Math.round(RESET_CODE_MS / 60000) + " دقیقه معتبر است.");
  }

  return say("دستور نامعتبر است.");
}

async function handleTelegram(request, env) {
  if (!env.TELEGRAM_WEBHOOK_SECRET || request.headers.get("x-telegram-bot-api-secret-token") !== env.TELEGRAM_WEBHOOK_SECRET) {
    return new Response("forbidden", { status: 403 });
  }
  const update = await request.json().catch(() => null);
  if (update && update.callback_query) return handleCallback(update.callback_query, env);
  const msg = update && update.message;
  if (!msg || !msg.chat) return json({ ok: true });
  const chatId = String(msg.chat.id);
  const text = String(msg.text || "").trim();
  const name = (msg.from && msg.from.first_name) || "";

  // Remember every chat that has used the bot, so a new version can be announced to them.
  if (chatId !== String(env.TELEGRAM_ADMIN_CHAT_ID || "")) {
    await env.DB.prepare("INSERT OR IGNORE INTO bot_users (chat_id, first_seen) VALUES (?, ?)").bind(chatId, Date.now()).run();
  }

  // /announce shows the button that tells every user about the newest version.
  if (text === "/announce" && chatId === String(env.TELEGRAM_ADMIN_CHAT_ID || "")) {
    const rel = await latestRelease(env);
    if (!rel) {
      await sendTelegram(env, chatId, "هنوز هیچ نسخه‌ای ذخیره نشده است. اول فایل APK را بفرستید.");
      return json({ ok: true });
    }
    await sendTelegram(env, chatId, "آخرین نسخه: " + rel.version + "\nبرای اطلاع به همه‌ی کاربران، دکمه‌ی زیر را بزنید.",
      { inline_keyboard: [[{ text: "📣 اطلاع به همه‌ی کاربران", callback_data: "bcast:" + rel.id }]] });
    return json({ ok: true });
  }

  // The admin sends the new APK here, with the version number as the caption (for example 1.0.4).
  if (msg.document && chatId === String(env.TELEGRAM_ADMIN_CHAT_ID || "")) {
    const doc = msg.document;
    // Without a caption, the version is the upload date (for example 2026-12-28 20:30), so the file can be sent with no caption.
    const version = String(msg.caption || "").trim() || new Date(Date.now() + 3.5 * 3600 * 1000).toISOString().slice(0, 16).replace("T", " ");
    if (!String(doc.file_name || "").toLowerCase().endsWith(".apk")) {
      await sendTelegram(env, chatId, "این فایل APK نیست. فایل .apk را بفرستید.");
      return json({ ok: true });
    }
    if (doc.file_size && doc.file_size > 20 * 1024 * 1024) {
      await sendTelegram(env, chatId, "حجم فایل بیشتر از ۲۰ مگابایت است و بات نمی‌تواند آن را دریافت کند.");
      return json({ ok: true });
    }
    await env.DB.prepare("INSERT INTO app_releases (version, file_id, file_name, created_at) VALUES (?, ?, ?, ?)")
      .bind(version, doc.file_id, doc.file_name || "", Date.now()).run();
    const row = await env.DB.prepare("SELECT id FROM app_releases ORDER BY id DESC LIMIT 1").first();
    await sendTelegram(env, chatId, "نسخه‌ی " + version + " ذخیره شد. برای اطلاع به همه‌ی کاربران، دکمه‌ی زیر را بزنید.",
      { inline_keyboard: [[{ text: "📣 اطلاع به همه‌ی کاربران", callback_data: "bcast:" + row.id }]] });
    return json({ ok: true });
  }

  // Receipts are photos or files. Forward them to the admin with the sender's chat id.
  if ((msg.photo || msg.document) && chatId !== String(env.TELEGRAM_ADMIN_CHAT_ID || "")) {
    // Lists this chat's pending requests so the admin knows which one the receipt belongs to.
    const pending = await env.DB.prepare(
      "SELECT r.id, r.email, r.plan, a.first_name, a.last_name FROM subscription_requests r LEFT JOIN accounts a ON a.email = r.email WHERE r.chat_id = ? AND r.status = 'pending' ORDER BY r.created_at DESC LIMIT 10"
    ).bind(chatId).all();
    const list = (pending.results || []).map((r) =>
      "• درخواست #" + r.id + " - " + ((PLANS.find(([k]) => k === r.plan) || [0, r.plan])[1]) +
      "\n   نام در فیدیکس: " + ((((r.first_name || "") + " " + (r.last_name || "")).trim()) || "-") +
      "\n   ایمیل (نام کاربری فیدیکس): " + r.email
    ).join("\n") || "درخواست در انتظاری برای این چت پیدا نشد.";
    const username = msg.from && msg.from.username ? "@" + msg.from.username : "بدون نام کاربری";
    const note = "رسید پرداخت\nنام: " + (name || "-") + "\nنام کاربری: " + username + "\nچت: " + chatId +
      "\n\nدرخواست‌های در انتظار:\n" + list +
      "\n\nبرای تأیید، دکمه‌ی همان درخواست را بزنید یا /approve شماره.\nبرای پاسخ: /reply " + chatId + " متن شما";
    await copyToAdmin(env, chatId, msg.message_id, note);
    await sendTelegram(env, chatId, "رسید شما ثبت شد. بعد از بررسی، اشتراک فعال و به شما اطلاع داده می‌شود.", mainMenu());
    return json({ ok: true });
  }

  if (chatId === String(env.TELEGRAM_ADMIN_CHAT_ID || "")) {
    const reply = text.match(/^\/reply\s+(\d+)\s+([\s\S]+)$/);
    if (reply) {
      await sendTelegram(env, reply[1], reply[2]);
      return json({ ok: true });
    }
    const approve = text.match(/^\/approve\s+(\d+)$/);
    if (approve) {
      await approveSubscriptionRequest(env, Number(approve[1]));
      return json({ ok: true });
    }
    const cmd = text.match(/^\/(accounts|account|extend|disable|enable|resetdevices|resetcode|create)(?:\s+(\S+))?(?:\s+(\S+))?$/);
    if (cmd) {
      await runAdminCommand(env, cmd[1], (cmd[2] || "").trim().toLowerCase(), cmd[3] || "");
      return json({ ok: true });
    }
    await sendTelegram(env, chatId, "دستورهای مدیر:\n/reply چت_آیدی متن\n/approve شماره_درخواست\n/accounts\n/account ایمیل\n/extend ایمیل پلن\n/disable ایمیل\n/enable ایمیل\n/resetdevices ایمیل\n/resetcode ایمیل\n/create ایمیل رمز", mainMenu());
    return json({ ok: true });
  }

  if (text === "/start" || text === "/help") {
    await sendTelegram(env, chatId, TG_HELP, mainMenu());
    return json({ ok: true });
  }
  const sub = text.match(/^\/subscribe\s+(\S+@\S+)\s+(monthly|quarterly|semiannual|yearly)$/i);
  if (sub) {
    await createSubscriptionRequest(env, chatId, sub[1].trim().toLowerCase(), sub[2].toLowerCase());
    return json({ ok: true });
  }
  const isBuyReply = !!(msg.reply_to_message && msg.reply_to_message.text === BUY_PROMPT);
  if (isBuyReply || /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(text)) {
    await offerPlans(env, chatId, text);
    return json({ ok: true });
  }
  if (text.startsWith("/")) {
    await sendTelegram(env, chatId, "دستور نامعتبر است. از دکمه‌های زیر استفاده کنید.", mainMenu());
    return json({ ok: true });
  }
  if (text) {
    await notifyAdmin(env, "پیام پشتیبانی\nنام: " + name + "\nچت: " + chatId + "\n\n" + text + "\n\nبرای پاسخ:\n/reply " + chatId + " متن شما");
    await sendTelegram(env, chatId, "پیام شما ثبت شد. به‌زودی پاسخ می‌دهیم.", mainMenu());
  }
  return json({ ok: true });
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "GET" && url.pathname === "/admin") {
      return new Response(ADMIN_PAGE, { headers: { "content-type": "text/html; charset=utf-8" } });
    }
    if (url.pathname.startsWith("/admin/")) return handleAdmin(request, env, url);
    if (request.method === "POST" && url.pathname === "/trial/start") return handleTrial(request, env);
    if (request.method === "POST" && url.pathname === "/account/delete") return handleDeleteAccount(request, env);
    if (request.method === "POST" && url.pathname === "/login") return handleLogin(request, env);
    if (request.method === "POST" && url.pathname === "/register") return handleRegister(request, env);
    if (request.method === "POST" && url.pathname === "/register/verify") return handleRegisterVerify(request, env);
    if (request.method === "POST" && url.pathname === "/telegram/webhook") return handleTelegram(request, env);
    if (request.method === "POST" && (url.pathname === "/reset/request" || url.pathname === "/reset/confirm")) {
      return handleReset(request, env, url);
    }
    if (request.method === "POST" && (url.pathname === "/session/refresh" || url.pathname === "/session/logout")) {
      return handleSession(request, env, url);
    }

    if (request.method !== "POST" || url.pathname !== "/activate") {
      return json({ ok: false, message: "Not found" }, 404);
    }

    // Legacy device-code activation, kept for codes issued by tools/issue_license.py.
    const body = await readJson(request);
    if (!body) return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
    const code = String(body.code || "").trim();
    const deviceId = String(body.deviceId || "").trim();
    if (!code || !/^[0-9a-f]{64}$/.test(deviceId)) {
      return json({ ok: false, message: "درخواست نامعتبر است." }, 400);
    }

    const parts = code.split(".");
    if (parts.length !== 2) return reject();

    const key = await crypto.subtle.importKey(
      "spki", pemToDer(PUBLIC_KEY_PEM),
      { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]
    );
    const signatureOk = await crypto.subtle.verify(
      "RSASSA-PKCS1-v1_5", key, b64urlToBytes(parts[1]), new TextEncoder().encode(parts[0])
    );
    if (!signatureOk) return reject();

    let payload;
    try { payload = JSON.parse(new TextDecoder().decode(b64urlToBytes(parts[0]))); } catch { return reject(); }
    if (payload.product !== "FIELDIX" || !payload.licenseId) return reject();

    const expiresAt = Number(payload.expiresAt ?? -1);
    if (expiresAt < 0) return reject();
    if (expiresAt !== 0 && Date.now() > expiresAt) return reject("اعتبار این کد پایان یافته است.");

    const allowed = Array.isArray(payload.deviceIds) ? payload.deviceIds : payload.deviceId ? [payload.deviceId] : [];
    if (!allowed.includes(deviceId)) return reject("این کد برای این دستگاه صادر نشده است.");

    const revoked = await env.DB.prepare("SELECT 1 FROM revoked WHERE license_id = ?").bind(payload.licenseId).first();
    if (revoked) return reject("این لایسنس لغو شده است.");

    await env.DB.prepare(
      "INSERT OR IGNORE INTO activations (license_id, device_id, activated_at) VALUES (?, ?, ?)"
    ).bind(payload.licenseId, deviceId, Date.now()).run();

    return json({ ok: true });
  }
};
