package com.fieldix.app.licensing

import com.fieldix.app.tr
import com.fieldix.app.activeLanguage
import com.fieldix.app.pal
import com.fieldix.app.OnAccent

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.unit.sp

private const val ADMIN_EMAIL = "vahidmomen70@gmail.com"
private const val ADMIN_PHONE = "09358192378"
private const val ADMIN_TELEGRAM = "FildixSupportbot"

private val LicenseNavy: Color get() = pal().navy
private val LicenseSurface: Color get() = pal().card
private val LicenseSurfaceSoft: Color get() = pal().menuCard
private val LicenseGreen: Color get() = pal().accent
private val LicenseText: Color get() = pal().text
private val LicenseMuted: Color get() = pal().secondary
private val LicenseWarn = Color(0xFFF5C26B)

@Composable
fun LicenseScreen(
    status: LicenseStatus,
    onActivate: (String) -> String?,
    onLogin: (String, String) -> String?,
    onRegister: (String, String, String, String) -> LicenseManager.RegisterReply,
    onVerifyEmail: (String, String) -> String?,
    onRequestReset: (String) -> Pair<Boolean, String>,
    onConfirmReset: (String, String, String) -> Pair<Boolean, String>,
    onLogout: () -> Unit,
    onDeleteAccount: (String) -> Pair<Boolean, String>,
    onBack: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    val context = LocalContext.current
    var email by remember { mutableStateOf(LicenseManager.savedEmail(context)) }
    var showDelete by remember { mutableStateOf(false) }
    var deletePassword by remember { mutableStateOf("") }
    var deleteError by remember { mutableStateOf("") }
    var deleting by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var loginFeedback by remember { mutableStateOf("") }
    var resetFeedback by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf(0) }
    var resetCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var awaitingCode by remember { mutableStateOf(false) }
    var verifyCode by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var deviceId by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    LaunchedEffect(Unit) { deviceId = LicenseManager.getDeviceId(context) }

    // A device that already holds a valid license does not accept another code.
    val locked = status.isValid

    Column(
        Modifier
            .fillMaxSize()
            .background(LicenseNavy)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(tr("لایسنس FIELDIX"), color = LicenseGreen, fontSize = 24.sp, fontWeight = FontWeight.Bold)

        // Status card
        Card(
            colors = CardDefaults.cardColors(containerColor = LicenseSurface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!status.isValid) {
                    Text(
                        tr("برای استفاده از برنامه و خرید اشتراک، به بات تلگرام @FildixSupportbot پیام بدهید.", "To use the app and buy a subscription, message the Telegram bot @FildixSupportbot."),
                        color = LicenseWarn,
                        fontSize = 13.sp
                    )
                }
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Icon(
                        if (status.isValid) Icons.Filled.VerifiedUser else Icons.Filled.Key,
                        contentDescription = null,
                        tint = if (status.isValid) LicenseGreen else LicenseWarn
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        when {
                            status.isValid -> tr("فعال")
                            status.isTrial -> tr("دوره آزمایشی")
                            else -> tr("نیازمند فعال‌سازی")
                        },
                        color = if (status.isValid) LicenseGreen else LicenseWarn,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
                Text(status.message, color = LicenseText, fontSize = 13.sp)
                if (status.isTrial) {
                    LicenseRow(tr("پایان دوره آزمایشی"), java.text.DateFormat.getDateInstance(java.text.DateFormat.DEFAULT, if (activeLanguage == "en") java.util.Locale.ENGLISH else java.util.Locale.getDefault()).format(java.util.Date(status.trialEndsAt)))
                }
                if (status.isValid) {
                    LicenseRow(tr("شناسه لایسنس"), status.licenseId)
                    LicenseRow(tr("نوع اشتراک", "Subscription plan"), status.edition)
                    if (status.expiresAt != 0L) {
                        val daysLeft = ((status.expiresAt - System.currentTimeMillis()) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L)
                        LicenseRow(tr("روزهای باقی‌مانده", "Days remaining"), daysLeft.toString())
                    }
                    LicenseRow(
                        tr("اعتبار"),
                        if (status.expiresAt == 0L) tr("دائمی")
                        else java.text.DateFormat.getDateInstance(java.text.DateFormat.DEFAULT, if (activeLanguage == "en") java.util.Locale.ENGLISH else java.util.Locale.getDefault()).format(java.util.Date(status.expiresAt))
                    )
                }
            }
        }

        // Device card with copy
        Card(
            colors = CardDefaults.cardColors(containerColor = LicenseSurface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("شناسه این دستگاه"), color = LicenseText, fontWeight = FontWeight.SemiBold)
                Text(tr("این شناسه را برای صدور کد به مالک نرم‌افزار بدهید."), color = LicenseMuted, fontSize = 12.sp)
                Surface(
                    color = LicenseSurfaceSoft,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        SelectionContainer(Modifier.weight(1f)) {
                            Text(deviceId.ifBlank { "..." }, color = LicenseGreen, fontSize = 12.sp)
                        }
                        IconButton(onClick = { clipboard.setText(AnnotatedString(deviceId)) }, enabled = deviceId.isNotBlank()) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = tr("کپی"), tint = LicenseGreen)
                        }
                    }
                }
            }
        }

        if (locked) {
            Card(
                colors = CardDefaults.cardColors(containerColor = LicenseSurface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    tr("این دستگاه قبلاً فعال شده است. کد جدیدی لازم نیست."),
                    color = LicenseMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().padding(18.dp)
                )
            }
        } else {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = LicenseText, unfocusedTextColor = LicenseText,
                focusedBorderColor = LicenseGreen, unfocusedBorderColor = LicenseMuted.copy(alpha = 0.4f),
                focusedLabelColor = LicenseGreen, unfocusedLabelColor = LicenseMuted
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = LicenseSurface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (mode != 2) {
                        TabRow(
                            selectedTabIndex = mode,
                            containerColor = LicenseSurface,
                            contentColor = LicenseGreen
                        ) {
                            Tab(selected = mode == 0, onClick = { mode = 0; loginFeedback = "" }, text = { Text(tr("ورود", "Sign in")) })
                            Tab(selected = mode == 1, onClick = { mode = 1; loginFeedback = "" }, text = { Text(tr("ساخت حساب", "Create account")) })
                        }
                    } else {
                        Text(tr("بازیابی رمز عبور", "Reset password"), color = LicenseText, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it; loginFeedback = ""; resetFeedback = "" },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("ایمیل", "Email")) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = fieldColors
                    )
                    if (mode == 1 && !awaitingCode) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = firstName,
                                onValueChange = { firstName = it; loginFeedback = "" },
                                modifier = Modifier.weight(1f),
                                label = { Text(tr("نام", "First name")) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors
                            )
                            OutlinedTextField(
                                value = lastName,
                                onValueChange = { lastName = it; loginFeedback = "" },
                                modifier = Modifier.weight(1f),
                                label = { Text(tr("نام خانوادگی", "Last name")) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors
                            )
                        }
                    }
                    if (mode == 1 && awaitingCode) {
                        OutlinedTextField(
                            value = verifyCode,
                            onValueChange = { verifyCode = it.filter { c -> c.isDigit() }.take(6); loginFeedback = "" },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(tr("کد تأیید ایمیل", "Email code")) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors
                        )
                    }
                    if (mode == 2) {
                        Button(
                            onClick = {
                                busy = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { onRequestReset(email) }
                                    busy = false
                                    resetFeedback = result.second
                                }
                            },
                            enabled = email.isNotBlank() && !busy,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(tr("درخواست کد بازیابی", "Request reset code"), fontWeight = FontWeight.Bold) }
                        Text(
                            tr("کد بازیابی به ایمیل شما ارسال می‌شود. کد و رمز جدید را وارد کنید.", "A reset code is sent to your email. Enter it with your new password."),
                            color = LicenseMuted,
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = resetCode,
                            onValueChange = { resetCode = it; resetFeedback = "" },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(tr("کد بازیابی", "Reset code")) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = fieldColors
                        )
                        OutlinedTextField(
                            value = newPassword,
                            onValueChange = { newPassword = it; resetFeedback = "" },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(tr("رمز جدید (حداقل ۸ کاراکتر)", "New password (at least 8 characters)")) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = fieldColors
                        )
                        Button(
                            onClick = {
                                busy = true
                                scope.launch {
                                    val result = withContext(Dispatchers.IO) { onConfirmReset(email, resetCode, newPassword) }
                                    busy = false
                                    resetFeedback = result.second
                                    if (result.first) {
                                        mode = 0
                                        password = ""
                                        resetCode = ""
                                        newPassword = ""
                                        resetFeedback = ""
                                        loginFeedback = tr("رمز تغییر کرد. حالا وارد شوید.", "Password changed. Sign in now.")
                                    }
                                }
                            },
                            enabled = email.isNotBlank() && resetCode.isNotBlank() && newPassword.length >= 8 && !busy,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) { Text(tr("تغییر رمز", "Change password"), fontWeight = FontWeight.Bold) }
                        TextButton(onClick = { mode = 0; resetFeedback = "" }) {
                            Text(tr("بازگشت به ورود", "Back to sign in"), color = LicenseGreen)
                        }
                        if (resetFeedback.isNotBlank()) Text(resetFeedback, color = LicenseMuted, fontSize = 13.sp)
                    } else {
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it; loginFeedback = "" },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(tr("رمز عبور", "Password")) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            colors = fieldColors
                        )
                        Button(
                            onClick = {
                                busy = true
                                scope.launch {
                                    var registerNeedsCode = false
                                    val result = withContext(Dispatchers.IO) {
                                        if (mode == 0) {
                                            onLogin(email, password)
                                        } else if (awaitingCode) {
                                            onVerifyEmail(email, verifyCode)
                                        } else {
                                            val reply = onRegister(email, password, firstName, lastName)
                                            registerNeedsCode = reply.needsCode
                                            if (reply.needsCode) null else reply.message
                                        }
                                    }
                                    busy = false
                                    if (mode == 1 && registerNeedsCode) {
                                        awaitingCode = true
                                        verifyCode = ""
                                        loginFeedback = tr("کد تأیید به ایمیل شما ارسال شد. کد را وارد کنید.", "A code was sent to your email. Enter it.")
                                    } else if (mode == 1 && awaitingCode && result == null) {
                                        awaitingCode = false
                                        verifyCode = ""
                                        mode = 0
                                        loginFeedback = tr("ایمیل تأیید شد. حالا وارد شوید.", "Email confirmed. Sign in now.")
                                    } else {
                                        loginFeedback = result ?: if (mode == 0) tr("ورود با موفقیت انجام شد.", "Signed in.") else ""
                                    }
                                }
                            },
                            enabled = email.isNotBlank() && (if (mode == 0) password.isNotBlank() else if (awaitingCode) verifyCode.length == 6 else password.length >= 8 && firstName.isNotBlank() && lastName.isNotBlank()) && !busy,
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                if (mode == 0) tr("ورود", "Sign in") else if (awaitingCode) tr("تأیید ایمیل", "Confirm email") else tr("ساخت حساب جدید", "Create account"),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (mode == 0) {
                            TextButton(onClick = { mode = 2; resetFeedback = "" }) {
                                Text(tr("فراموشی رمز عبور", "Forgot password?"), color = LicenseGreen)
                            }
                        }
                        if (loginFeedback.isNotBlank()) Text(loginFeedback, color = LicenseMuted, fontSize = 13.sp)
                    }
                }
            }
            Card(
                colors = CardDefaults.cardColors(containerColor = LicenseSurface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = code,
                        onValueChange = { code = it; feedback = "" },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(tr("کد لایسنس")) },
                        placeholder = { Text(tr("کد دریافتی را وارد کنید")) },
                        minLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LicenseText, unfocusedTextColor = LicenseText,
                            focusedBorderColor = LicenseGreen, unfocusedBorderColor = LicenseMuted.copy(alpha = 0.4f),
                            focusedLabelColor = LicenseGreen, unfocusedLabelColor = LicenseMuted
                        )
                    )
                    Button(
                        onClick = {
                            busy = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) { onActivate(code) }
                                busy = false
                                feedback = result ?: tr("لایسنس با موفقیت فعال شد.")
                            }
                        },
                        enabled = code.isNotBlank() && !busy,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(tr("فعال‌سازی"), fontWeight = FontWeight.Bold) }
                    if (feedback.isNotBlank()) Text(feedback, color = LicenseGreen, fontSize = 13.sp)
                }
            }
        }

        Text(
            tr("فعال‌سازی بدون اینترنت انجام می‌شود. هر کد فقط برای شناسه همین دستگاه معتبر است."),
            color = LicenseMuted,
            fontSize = 12.sp
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = LicenseSurface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("تماس با پشتیبانی", "Contact support"), color = LicenseText, fontWeight = FontWeight.Bold)
                SelectionContainer { Text(ADMIN_EMAIL, color = LicenseGreen) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$ADMIN_EMAIL"))
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("ارسال ایمیل", "Send email")) }
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(ADMIN_EMAIL)) },
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("کپی", "Copy"), color = LicenseText) }
                }
                SelectionContainer { Text(ADMIN_PHONE, color = LicenseGreen) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$ADMIN_PHONE"))
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("تماس", "Call")) }
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(ADMIN_PHONE)) },
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("کپی", "Copy"), color = LicenseText) }
                }
                SelectionContainer { Text("@$ADMIN_TELEGRAM", color = LicenseGreen) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/$ADMIN_TELEGRAM"))
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("تلگرام", "Telegram")) }
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString("@$ADMIN_TELEGRAM")) },
                        modifier = Modifier.weight(1f)
                    ) { Text(tr("کپی", "Copy"), color = LicenseText) }
                }
            }
        }
        if (LicenseManager.savedEmail(context).isNotBlank()) {
            TextButton(onClick = onLogout) {
                Text(tr("خروج از حساب", "Sign out"), color = LicenseMuted)
            }
            TextButton(onClick = {
                deletePassword = ""
                deleteError = ""
                showDelete = true
            }) {
                Text(tr("حذف حساب", "Delete account"), color = LicenseMuted)
            }
        }
        if (showDelete) {
            AlertDialog(
                onDismissRequest = { if (!deleting) showDelete = false },
                title = { Text(tr("حذف حساب", "Delete account")) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(tr(
                            "حساب و دستگاه‌های متصل به آن حذف می‌شوند. نقاط ثبت‌شده‌ی روی این گوشی باقی می‌مانند. برای تأیید، رمز عبور را وارد کنید.",
                            "Your account and its linked devices will be deleted. Points saved on this phone stay on it. Enter your password to confirm."
                        ))
                        OutlinedTextField(
                            value = deletePassword,
                            onValueChange = { deletePassword = it },
                            label = { Text(tr("رمز عبور", "Password")) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (deleteError.isNotBlank()) {
                            Text(deleteError, color = Color(0xFFD32F2F))
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = deletePassword.isNotBlank() && !deleting,
                        onClick = {
                            deleting = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    LicenseManager.deleteAccount(context, deletePassword)
                                }
                                deleting = false
                                if (result.first) {
                                    showDelete = false
                                    onLogout()
                                } else {
                                    deleteError = result.second
                                }
                            }
                        }
                    ) { Text(tr("حذف حساب", "Delete account"), color = Color(0xFFD32F2F)) }
                },
                dismissButton = {
                    TextButton(onClick = { showDelete = false }) { Text(tr("انصراف", "Cancel")) }
                }
            )
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(12.dp)) {
            Text(tr("بازگشت"), color = LicenseText)
        }
    }
}

@Composable
private fun LicenseRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(label, color = LicenseMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = LicenseText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
