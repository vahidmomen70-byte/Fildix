// FIELDIX license activation endpoint (Cloudflare Worker + D1).
// Holds only the PUBLIC key. The private signing key never leaves the owner's machine.

const PUBLIC_KEY_PEM = `-----BEGIN PUBLIC KEY-----
MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEAxxjMdhKmIGbdl1mLBBBC
dCqkS/0d7MjQ5PrS2Pzf0Mys9bm9lkuvoL9tLB0oWnu4qSkcch07E3PW6BIyJD0S
yCLdoMYMNIYhX1tB6//rH3AVDia9gFOO3/ochKVCXi/DYHf+5linHJ9NllJE4qMH
Sc4pXuyWGXJUNwDylCvTgzHkcGLINh6Lbd8wSlHZ6uVjKTln/2uG6mnmLWQG8LaV
LrnVu+6Y2aXCuosv+Oviq6LRgkPjJ0bdtCel4ecBklESyNtwVPyiKtRVv4yEn4rq
d6xQc/CYbjA44tQCTXwX2o8tBZIVi1B2Hqzp590BPsyU6BcGAs3A5n2zNs8+oYE/
/uSV2SJfJgeFnbnfcBubBIyvvoXJ8amKTNXj8frgs9qU13fn+/HvplT87AaxoLcZ
vpCl0omMMAetY0AERih0dsuNmdsCeKobNQR8LoxaTSK3z16sq078LVnKmIU5+6ok
QtbdQ4F18KqJVW0obqFb5gXWGC0u2V8QssPBC8+avNNLAgMBAAE=
-----END PUBLIC KEY-----`;

const json = (obj, status = 200) =>
  new Response(JSON.stringify(obj), { status, headers: { "content-type": "application/json; charset=utf-8" } });

const reject = (message = "کد لایسنس معتبر نیست.") => json({ ok: false, message }, 403);

function b64urlToBytes(input) {
  let s = input.replace(/-/g, "+").replace(/_/g, "/");
  while (s.length % 4) s += "=";
  return Uint8Array.from(atob(s), (c) => c.charCodeAt(0));
}

function pemToDer(pem) {
  const b64 = pem.replace(/-----[^-]+-----/g, "").replace(/\s+/g, "");
  return Uint8Array.from(atob(b64), (c) => c.charCodeAt(0));
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (request.method !== "POST" || url.pathname !== "/activate") {
      return json({ ok: false, message: "Not found" }, 404);
    }

    let body;
    try { body = await request.json(); } catch { return json({ ok: false, message: "درخواست نامعتبر است." }, 400); }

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
