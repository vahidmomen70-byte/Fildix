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
    private const val TRIAL_START_KEY = "trial_started_at"
    private const val TRIAL_DAYS = 14L
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    // Activation server endpoint (server/license-worker). Leave blank to use offline activation only.
    private const val LICENSE_SERVER_URL = ""

    // Public verification key only. Never include the private signing key in the APK or repository.
    private const val PUBLIC_KEY_PEM = """
-----BEGIN PUBLIC KEY-----
MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEAxxjMdhKmIGbdl1mLBBBC
dCqkS/0d7MjQ5PrS2Pzf0Mys9bm9lkuvoL9tLB0oWnu4qSkcch07E3PW6BIyJD0S
yCLdoMYMNIYhX1tB6//rH3AVDia9gFOO3/ochKVCXi/DYHf+5linHJ9NllJE4qMH
Sc4pXuyWGXJUNwDylCvTgzHkcGLINh6Lbd8wSlHZ6uVjKTln/2uG6mnmLWQG8LaV
LrnVu+6Y2aXCuosv+Oviq6LRgkPjJ0bdtCel4ecBklESyNtwVPyiKtRVv4yEn4rq
d6xQc/CYbjA44tQCTXwX2o8tBZIVi1B2Hqzp590BPsyU6BcGAs3A5n2zNs8+oYE/
/uSV2SJfJgeFnbnfcBubBIyvvoXJ8amKTNXj8frgs9qU13fn+/HvplT87AaxoLcZ
vpCl0omMMAetY0AERih0dsuNmdsCeKobNQR8LoxaTSK3z16sq078LVnKmIU5+6ok
QtbdQ4F18KqJVW0obqFb5gXWGC0u2V8QssPBC8+avNNLAgMBAAE=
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
                return reply.optString("message", tr("فعال‌سازی توسط سرور رد شد."))
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(LICENSE_KEY, code).apply()
        return null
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
        var trialStart = prefs.getLong(TRIAL_START_KEY, 0L)
        if (trialStart <= 0L) {
            trialStart = now
            prefs.edit().putLong(TRIAL_START_KEY, trialStart).apply()
        }

        val code = prefs.getString(LICENSE_KEY, null)
        if (!code.isNullOrBlank()) {
            val payload = verify(context, code)
            if (payload != null) {
                return LicenseStatus(
                    isValid = true,
                    licenseId = payload.optString("licenseId"),
                    edition = payload.optString("edition", "Standard"),
                    expiresAt = payload.optLong("expiresAt", 0L),
                    message = tr("لایسنس با موفقیت تأیید شده است."),
                    canCollect = true
                )
            }
        }

        val trialEnd = trialStart + TRIAL_DAYS * DAY_MS
        if (now < trialEnd) {
            val remaining = ((trialEnd - now) / DAY_MS) + 1L
            return LicenseStatus(
                isValid = false,
                message = "نسخه آزمایشی فعال است؛ $remaining روز تا پایان دوره باقی مانده است.",
                isTrial = true,
                trialEndsAt = trialEnd,
                canCollect = true
            )
        }

        return LicenseStatus(
            isValid = false,
            message = tr("دوره آزمایشی ۱۴ روزه پایان یافته است. برای ادامه برداشت، لایسنس را فعال کنید. اطلاعات قبلی و خروجی Excel همچنان در دسترس هستند."),
            trialEndsAt = trialEnd,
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
