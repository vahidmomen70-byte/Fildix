package com.fieldix.app.licensing

import com.fieldix.app.tr
import com.fieldix.app.activeLanguage

import android.content.Context
import android.util.Base64
import android.provider.Settings
import java.security.MessageDigest
import org.json.JSONObject
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.UUID
import java.net.HttpURLConnection
import java.net.URL

data class LicenseStatus(
    val isValid: Boolean,
    val licenseId: String = "",
    val edition: String = "",
    val expiresAt: Long = 0L,
    val message: String,
    val isTrial: Boolean = false,
    val trialEndsAt: Long = 0L,
    val canCollect: Boolean = false
)

object LicenseManager {
    private const val PREFS = "fieldix_license"
    private const val LICENSE_KEY = "signed_license"
    private const val DEVICE_KEY = "installation_device_id"
    private const val TRIAL_USED_KEY = "trial_used"
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    // Activation server endpoint (server/license-worker). Leave blank to use offline activation only.
    private const val LICENSE_SERVER_URL = ""

    // Account login endpoint (server/license-worker, POST /login).
    private const val LOGIN_URL = "https://shiny-credit-8482.vahidmomen70.workers.dev/login"
    private const val REGISTER_URL = "https://shiny-credit-8482.vahidmomen70.workers.dev/register"
    private const val VERIFY_URL = "https://shiny-credit-8482.vahidmomen70.workers.dev/register/verify"
    private const val RESET_REQUEST_URL = "https://shiny-credit-8482.vahidmomen70.workers.dev/reset/request"
    private const val RESET_CONFIRM_URL = "https://shiny-credit-8482.vahidmomen70.workers.dev/reset/confirm"
    private const val SESSION_REFRESH_URL = "https://shiny-credit-8482.vahidmomen70.workers.dev/session/refresh"
    private const val SESSION_LOGOUT_URL = "https://shiny-credit-8482.vahidmomen70.workers.dev/session/logout"
    private const val TRIAL_URL = "https://shiny-credit-8482.vahidmomen70.workers.dev/trial/start"
    private const val DELETE_ACCOUNT_URL = "https://shiny-credit-8482.vahidmomen70.workers.dev/account/delete"
    private const val SESSION_TOKEN_KEY = "session_token"
    private const val ACCOUNT_EMAIL_KEY = "account_email"

    // Public verification key only. Never include the private signing key in the APK or repository.
    private const val PUBLIC_KEY_PEM = """
-----BEGIN PUBLIC KEY-----
MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA38B0RHlwgtGsBxC3e8ZC
Xr0UuCNeFdEyCfxDMZbs+Id7qF4/OWFhDwBajaJnDqT9ohQrjvE75/gAkhhAep0f
hlJrBkKzPJdgaqW8nxyRZ6Lr86K7RyMkM6NkphyPFbzA3Y7jOECZYQPZ4v3chG0/
LnIBQk7T6/YgIqD8t+CJMQ7PVuRF0UuVYkcUp09mlP4UjM8VZncussGcBKONxnNm
2mFEEszfFJ238GIU2qG81OBR5TUEY6BncqZTDhzCQKFmzeoDBrFT8wNF7BRxfv4h
jKidgMV/AcQTPf5IDrkJYUwdX9JVIDCohs+homsAS0uS/wQ86OwighWGK0AY0Cso
nQIDAQAB
-----END PUBLIC KEY-----
    """

    fun getDeviceId(context: Context): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ).orEmpty()
        val source = if (androidId.isNotBlank()) {
            "${context.packageName}:$androidId"
        } else {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.getString(DEVICE_KEY, null) ?: UUID.randomUUID().toString().also {
                prefs.edit().putString(DEVICE_KEY, it).apply()
            }
        }
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(source.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it.toInt() and 0xff) }
    }

    /** Blocking call: run it off the main thread. */
    fun activate(context: Context, rawCode: String): String? {
        val code = rawCode.trim()
        if (verify(context, code) == null) {
            return tr("کد لایسنس معتبر نیست، برای این دستگاه صادر نشده یا اعتبار آن پایان یافته است.")
        }
        if (LICENSE_SERVER_URL.isNotBlank()) {
            val reply = try {
                postActivation(code, getDeviceId(context))
            } catch (_: Exception) {
                return tr("برای فعال‌سازی اولیه به اینترنت نیاز است. اتصال را بررسی کنید و دوباره تلاش کنید.")
            }
            if (!reply.optBoolean("ok", false)) {
                return reply.localizedMessage(tr("فعال‌سازی توسط سرور رد شد."))
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(LICENSE_KEY, code).apply()
        return null
    }

    /** Signs in with an account. On success the server-issued code is stored like any other license. */
    fun login(context: Context, email: String, password: String): String? {
        val reply = try {
            postLogin(email.trim().lowercase(), password, getDeviceId(context))
        } catch (_: Exception) {
            return tr("برای ورود به اینترنت نیاز است. اتصال را بررسی کنید و دوباره تلاش کنید.")
        }
        if (!reply.optBoolean("ok", false)) {
            return reply.localizedMessage(tr("ورود انجام نشد."))
        }
        val code = reply.optString("code", "")
        if (verify(context, code) == null) {
            return tr("کد دریافتی از سرور معتبر نیست.")
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(LICENSE_KEY, code)
            .putString(ACCOUNT_EMAIL_KEY, email.trim().lowercase())
            .putString(SESSION_TOKEN_KEY, reply.optString("sessionToken", ""))
            .apply()
        return null
    }

    /** Result of sign-up: needsCode means the email must be confirmed with the code that was sent. */
    data class RegisterReply(val needsCode: Boolean, val message: String)

    fun register(email: String, password: String, firstName: String, lastName: String): RegisterReply {
        val reply = try {
            postJson(
                REGISTER_URL,
                JSONObject()
                    .put("email", email.trim().lowercase())
                    .put("password", password)
                    .put("firstName", firstName.trim())
                    .put("lastName", lastName.trim())
            )
        } catch (_: Exception) {
            return RegisterReply(false, tr("برای ساخت حساب به اینترنت نیاز است. اتصال را بررسی کنید و دوباره تلاش کنید."))
        }
        return if (reply.optBoolean("ok", false)) {
            RegisterReply(reply.optBoolean("needsCode", false), reply.localizedMessage(""))
        } else {
            RegisterReply(false, reply.localizedMessage(tr("ثبت حساب انجام نشد.")))
        }
    }

    /** Confirms the email with the code. Returns null on success, otherwise the message to show. */
    fun verifyEmail(email: String, code: String): String? {
        val reply = try {
            postJson(VERIFY_URL, JSONObject().put("email", email.trim().lowercase()).put("code", code.trim()))
        } catch (_: Exception) {
            return tr("برای تأیید ایمیل به اینترنت نیاز است.")
        }
        return if (reply.optBoolean("ok", false)) null else reply.localizedMessage(tr("تأیید انجام نشد."))
    }

    /** The email of the last signed-in account, used to pre-fill the sign-in form. */
    fun savedEmail(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(ACCOUNT_EMAIL_KEY, "").orEmpty()

    /** Gets a new code with the saved session, without asking for the password. Returns true when a valid code was stored. */
    fun refreshSession(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val token = prefs.getString(SESSION_TOKEN_KEY, "").orEmpty()
        if (token.isBlank()) return false
        val reply = try {
            postJson(SESSION_REFRESH_URL, JSONObject().put("token", token).put("deviceId", getDeviceId(context)))
        } catch (_: Exception) {
            return false
        }
        if (!reply.optBoolean("ok", false)) return false
        val code = reply.optString("code", "")
        if (verify(context, code) == null) return false
        prefs.edit().putString(LICENSE_KEY, code).apply()
        return true
    }

    /** Signs out on this device: forgets the session and the stored code. The email stays for the next sign-in. */
    // Asks the server for this device's one-time trial code. The server refuses a device that already had one.
    fun startTrial(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!prefs.getString(LICENSE_KEY, null).isNullOrBlank()) return false
        val reply = try {
            postJson(TRIAL_URL, JSONObject().put("deviceId", getDeviceId(context)))
        } catch (_: Exception) {
            return false
        }
        if (reply.optBoolean("ok", false)) {
            val code = reply.optString("code", "")
            if (verify(context, code) == null) return false
            prefs.edit().putString(LICENSE_KEY, code).putBoolean(TRIAL_USED_KEY, true).apply()
            return true
        }
        if (reply.optString("error") == "trial_used") {
            prefs.edit().putBoolean(TRIAL_USED_KEY, true).apply()
        }
        return false
    }

    // Deletes the signed-in account and its devices on the server. Points saved on the phone are kept.
    fun deleteAccount(context: Context, password: String): Pair<Boolean, String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val email = prefs.getString(ACCOUNT_EMAIL_KEY, "").orEmpty()
        if (email.isBlank()) return false to tr("ابتدا وارد حساب شوید.", "Sign in first.")
        val reply = try {
            postJson(
                DELETE_ACCOUNT_URL,
                JSONObject().put("email", email).put("password", password).put("deviceId", getDeviceId(context))
            )
        } catch (_: Exception) {
            return false to tr("برای حذف حساب به اینترنت نیاز است. اتصال را بررسی کنید و دوباره تلاش کنید.", "An internet connection is needed to delete the account.")
        }
        if (!reply.optBoolean("ok", false)) {
            return false to reply.localizedMessage(tr("حذف حساب انجام نشد.", "The account could not be deleted."))
        }
        prefs.edit().remove(LICENSE_KEY).remove(SESSION_TOKEN_KEY).remove(ACCOUNT_EMAIL_KEY).apply()
        return true to tr("حساب شما حذف شد.", "Your account was deleted.")
    }

    /** True when this device has a saved session, so the user has signed in before. */
    fun isSignedIn(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SESSION_TOKEN_KEY, "").orEmpty().isNotBlank()

    fun logout(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val token = prefs.getString(SESSION_TOKEN_KEY, "").orEmpty()
        prefs.edit().remove(SESSION_TOKEN_KEY).remove(LICENSE_KEY).apply()
        if (token.isNotBlank()) {
            Thread {
                try {
                    postJson(SESSION_LOGOUT_URL, JSONObject().put("token", token))
                } catch (_: Exception) {
                }
            }.start()
        }
    }

    /** Asks the admin for a reset code. Returns (ok, message to show). */
    fun requestReset(email: String): Pair<Boolean, String> {
        val reply = try {
            postJson(RESET_REQUEST_URL, JSONObject().put("email", email.trim().lowercase()))
        } catch (_: Exception) {
            return false to tr("برای این کار به اینترنت نیاز است. اتصال را بررسی کنید.", "An internet connection is needed. Check your connection.")
        }
        return reply.optBoolean("ok", false) to reply.localizedMessage(
            if (reply.optBoolean("ok", false)) tr("اگر این ایمیل در سیستم ثبت شده باشد، کد بازیابی برای آن ارسال می‌شود.")
            else tr("درخواست انجام نشد.", "The request failed.")
        )
    }

    /** Sets a new password with the code from the admin. Returns (ok, message to show). */
    fun confirmReset(email: String, code: String, password: String): Pair<Boolean, String> {
        val reply = try {
            postJson(
                RESET_CONFIRM_URL,
                JSONObject().put("email", email.trim().lowercase()).put("code", code.trim()).put("password", password)
            )
        } catch (_: Exception) {
            return false to tr("برای این کار به اینترنت نیاز است. اتصال را بررسی کنید.", "An internet connection is needed. Check your connection.")
        }
        return reply.optBoolean("ok", false) to reply.localizedMessage(
            if (reply.optBoolean("ok", false)) tr("رمز با موفقیت تغییر کرد. حالا وارد شوید.")
            else tr("تغییر رمز انجام نشد.", "Password change failed.")
        )
    }

    /** The licensing server may return Persian. Translate known replies on-device. */
    private fun JSONObject.localizedMessage(fallback: String): String {
        val raw = optString("message", "").trim()
        if (raw.isBlank()) return fallback
        if (activeLanguage != "en") return raw
        val translated = tr(raw)
        return if (translated.any { it in '\u0600'..'\u06FF' }) fallback else translated
    }

    private fun postJson(url: String, body: JSONObject): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return JSONObject(text.ifBlank { "{}" })
        } finally {
            connection.disconnect()
        }
    }

    private fun postLogin(email: String, password: String, deviceId: String): JSONObject {
        val connection = URL(LOGIN_URL).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val body = JSONObject()
                .put("email", email)
                .put("password", password)
                .put("deviceId", deviceId)
                .toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return JSONObject(text.ifBlank { "{}" })
        } finally {
            connection.disconnect()
        }
    }

    private fun postActivation(code: String, deviceId: String): JSONObject {
        val connection = URL(LICENSE_SERVER_URL).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            val body = JSONObject().put("code", code).put("deviceId", deviceId).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return JSONObject(text.ifBlank { "{}" })
        } finally {
            connection.disconnect()
        }
    }

    fun getStatus(context: Context): LicenseStatus {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val code = prefs.getString(LICENSE_KEY, null)
        if (!code.isNullOrBlank()) {
            val payload = verify(context, code)
            if (payload != null) {
                val edition = payload.optString("edition", "Standard")
                if (edition == "Trial") {
                    val trialEnd = payload.optLong("expiresAt", 0L)
                    val remaining = ((trialEnd - now) / DAY_MS) + 1L
                    return LicenseStatus(
                        isValid = false,
                        message = tr("نسخه آزمایشی فعال است؛ $remaining روز تا پایان دوره باقی مانده است.", "Trial is active; $remaining days remain."),
                        isTrial = true,
                        trialEndsAt = trialEnd,
                        canCollect = true
                    )
                }
                return LicenseStatus(
                    isValid = true,
                    licenseId = payload.optString("licenseId"),
                    edition = edition,
                    expiresAt = payload.optLong("expiresAt", 0L),
                    message = tr("لایسنس با موفقیت تأیید شده است."),
                    canCollect = true
                )
            }
        }

        // No valid code: the trial either ran out, or this device has not got one yet (needs internet once).
        if (!code.isNullOrBlank() || prefs.getBoolean(TRIAL_USED_KEY, false)) {
            return LicenseStatus(
                isValid = false,
                message = tr("دوره‌ی آزمایشی تمام شده است. برای ادامه برداشت، لایسنس را فعال کنید. اطلاعات قبلی و خروجی Excel همچنان در دسترس هستند."),
                canCollect = false
            )
        }
        return LicenseStatus(
            isValid = false,
            message = tr("برای شروع دوره‌ی آزمایشی ۸ روزه، یک‌بار به اینترنت وصل شوید."),
            canCollect = false
        )
    }

    private fun verify(context: Context, code: String): JSONObject? {
        return try {
            val parts = code.split(".")
            if (parts.size != 2) return null
            val payloadBytes = Base64.decode(parts[0], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val signatureBytes = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val keyBytes = Base64.decode(
                PUBLIC_KEY_PEM.replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "").filterNot { it.isWhitespace() },
                Base64.DEFAULT
            )
            val publicKey = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(keyBytes))
            val verifier = Signature.getInstance("SHA256withRSA")
            verifier.initVerify(publicKey)
            verifier.update(parts[0].toByteArray(Charsets.US_ASCII))
            if (!verifier.verify(signatureBytes)) return null

            val payload = JSONObject(String(payloadBytes, Charsets.UTF_8))
            if (payload.optString("product") != "FIELDIX") return null
            val currentDeviceId = getDeviceId(context)
            val allowedDevices = payload.optJSONArray("deviceIds")
            val deviceIsAuthorized = if (allowedDevices != null) {
                (0 until allowedDevices.length()).any { index ->
                    allowedDevices.optString(index) == currentDeviceId
                }
            } else {
                // Backward compatibility with single-device licenses issued by older versions.
                payload.optString("deviceId") == currentDeviceId
            }
            if (!deviceIsAuthorized) return null
            val expiresAt = payload.optLong("expiresAt", -1L)
            if (expiresAt < 0L) return null
            if (expiresAt != 0L && System.currentTimeMillis() > expiresAt) return null
            if (payload.optString("licenseId").isBlank()) return null
            payload
        } catch (_: Exception) {
            null
        }
    }
}
