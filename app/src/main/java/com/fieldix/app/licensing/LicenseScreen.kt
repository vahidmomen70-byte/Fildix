package com.fieldix.app.licensing

import com.fieldix.app.tr
import com.fieldix.app.activeLanguage
import com.fieldix.app.pal
import com.fieldix.app.FieldworkReliefIcon
import com.fieldix.app.ReliefMark

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Send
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
private val LicenseWarn: Color get() = if (pal().isDark) Color(0xFFF5C26B) else Color(0xFF895B15)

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

    val savedEmail = LicenseManager.savedEmail(context)
    val dateFormat = java.text.DateFormat.getDateInstance(
        java.text.DateFormat.DEFAULT,
        if (activeLanguage == "en") java.util.Locale.ENGLISH else java.util.Locale.getDefault()
    )
    val statusColor = if (status.isValid) LicenseGreen else LicenseWarn

    Column(Modifier.fillMaxSize().background(LicenseNavy).imePadding()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(tr("لایسنس و حساب"), color = LicenseText, fontSize = 23.sp,
                fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, LicenseMuted.copy(alpha = 0.28f))) {
                Text(tr("بازگشت"), color = LicenseText)
            }
        }
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LicenseCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(tr("وضعیت اشتراک", "Subscription status"), color = LicenseMuted, fontSize = 12.sp)
                        Text(
                            when {
                                status.isValid -> tr("فعال")
                                status.isTrial -> tr("دوره آزمایشی")
                                else -> tr("نیازمند فعال‌سازی")
                            },
                            color = statusColor, fontWeight = FontWeight.Bold, fontSize = 23.sp
                        )
                    }
                    Surface(color = statusColor.copy(alpha = 0.11f), shape = RoundedCornerShape(16.dp)) {
                        Box(Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                            FieldworkReliefIcon(ReliefMark.CRYSTAL, Modifier.size(40.dp),
                                surface = androidx.compose.ui.graphics.lerp(LicenseSurface, statusColor, 0.11f),
                                accent = statusColor)
                        }
                    }
                }
                Text(status.message, color = LicenseMuted, fontSize = 13.sp, lineHeight = 19.sp)
                if (status.isTrial || status.isValid) {
                    HorizontalDivider(color = LicenseMuted.copy(alpha = 0.16f))
                    val expiresAt = if (status.isTrial) status.trialEndsAt else status.expiresAt
                    if (expiresAt != 0L) {
                        val daysLeft = ((expiresAt - System.currentTimeMillis()) / (24L * 60L * 60L * 1000L)).coerceAtLeast(0L) +
                            (if (status.isTrial) 1L else 0L)
                        Surface(color = LicenseSurfaceSoft, shape = RoundedCornerShape(12.dp)) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(daysLeft.toString(), color = statusColor, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                                Text(tr("روزهای باقی‌مانده", "Days remaining"), color = LicenseText,
                                    fontSize = 13.sp, modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    if (status.isTrial) {
                        LicenseRow(tr("پایان دوره آزمایشی"), dateFormat.format(java.util.Date(status.trialEndsAt)))
                    } else {
                        LicenseRow(tr("نوع اشتراک", "Subscription plan"), status.edition)
                        LicenseRow(tr("اعتبار"), if (expiresAt == 0L) tr("دائمی") else dateFormat.format(java.util.Date(expiresAt)))
                        LicenseRow(tr("شناسه لایسنس"), status.licenseId)
                    }
                }
                if (!status.isValid) {
                    Button(
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/$ADMIN_TELEGRAM"))
                            runCatching { context.startActivity(intent) }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(tr("خرید یا تمدید اشتراک از طریق تلگرام", "Buy or renew on Telegram"),
                            fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    }
                } else {
                    Text(tr("این دستگاه قبلاً فعال شده است. کد جدیدی لازم نیست."),
                        color = LicenseMuted, fontSize = 12.sp)
                }
            }

        // Copyable device identifier.
        LicenseCard {
            Text(tr("شناسه این دستگاه"), color = LicenseText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(tr("این شناسه را برای صدور کد به مالک نرم‌افزار بدهید."), color = LicenseMuted, fontSize = 12.sp)
            Surface(color = LicenseSurfaceSoft, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    SelectionContainer(Modifier.weight(1f)) {
                        Text(deviceId.ifBlank { "..." }, color = LicenseText, fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace, lineHeight = 18.sp)
                    }
                    IconButton(onClick = { clipboard.setText(AnnotatedString(deviceId)) }, enabled = deviceId.isNotBlank()) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = tr("کپی"), tint = LicenseGreen)
                    }
                }
            }
        }

        if (!locked) {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = LicenseText, unfocusedTextColor = LicenseText,
                focusedBorderColor = LicenseGreen, unfocusedBorderColor = LicenseMuted.copy(alpha = 0.4f),
                focusedLabelColor = LicenseGreen, unfocusedLabelColor = LicenseMuted
            )
            LicenseCard {
                    if (mode != 2) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(LicenseSurfaceSoft).padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            LicenseModeTab(tr("ورود", "Sign in"), mode == 0, Modifier.weight(1f)) { mode = 0; loginFeedback = "" }
                            LicenseModeTab(tr("ساخت حساب", "Create account"), mode == 1, Modifier.weight(1f)) { mode = 1; loginFeedback = "" }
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
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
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
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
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
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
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
            LicenseCard {
                    Text(tr("فعال‌سازی با کد", "Activate with a code"), color = LicenseText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(tr("فعال‌سازی بدون اینترنت انجام می‌شود. هر کد فقط برای شناسه همین دستگاه معتبر است."),
                        color = LicenseMuted, fontSize = 12.sp)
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
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) { Text(tr("فعال‌سازی"), fontWeight = FontWeight.Bold) }
                    if (feedback.isNotBlank()) Text(feedback, color = LicenseText, fontSize = 13.sp)
            }
        }

        LicenseCard {
            Text(tr("تماس با پشتیبانی", "Contact support"), color = LicenseText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            LicenseContact(
                label = tr("ایمیل"), value = ADMIN_EMAIL,
                actionIcon = Icons.Filled.Email, actionLabel = tr("ارسال ایمیل", "Send email"),
                onAction = {
                    val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$ADMIN_EMAIL"))
                    runCatching { context.startActivity(intent) }
                },
                onCopy = { clipboard.setText(AnnotatedString(ADMIN_EMAIL)) }
            )
            HorizontalDivider(color = LicenseMuted.copy(alpha = 0.16f))
            LicenseContact(
                label = tr("تلفن", "Phone"), value = ADMIN_PHONE,
                actionIcon = Icons.Filled.Call, actionLabel = tr("تماس", "Call"),
                onAction = {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$ADMIN_PHONE"))
                    runCatching { context.startActivity(intent) }
                },
                onCopy = { clipboard.setText(AnnotatedString(ADMIN_PHONE)) }
            )
            HorizontalDivider(color = LicenseMuted.copy(alpha = 0.16f))
            LicenseContact(
                label = tr("تلگرام", "Telegram"), value = "@$ADMIN_TELEGRAM",
                actionIcon = Icons.Filled.Send, actionLabel = tr("باز کردن تلگرام", "Open Telegram"),
                onAction = {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/$ADMIN_TELEGRAM"))
                    runCatching { context.startActivity(intent) }
                },
                onCopy = { clipboard.setText(AnnotatedString("@$ADMIN_TELEGRAM")) }
            )
        }

        if (savedEmail.isNotBlank()) {
            LicenseCard {
                Text(tr("مدیریت حساب", "Manage account"), color = LicenseText, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                SelectionContainer {
                    Text(savedEmail, color = LicenseMuted, fontSize = 13.sp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onLogout, modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)) {
                        Text(tr("خروج از حساب", "Sign out"), color = LicenseText, textAlign = TextAlign.Center)
                    }
                    TextButton(onClick = {
                        deletePassword = ""
                        deleteError = ""
                        showDelete = true
                    }, modifier = Modifier.weight(1f)) {
                        Text(tr("حذف حساب", "Delete account"),
                            color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    }
                }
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
                            Text(deleteError, color = MaterialTheme.colorScheme.error)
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
                    ) { Text(tr("حذف حساب", "Delete account"), color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = { showDelete = false }) { Text(tr("انصراف", "Cancel")) }
                }
            )
        }
        }
    }
}

/** Consistent neutral cards for the license dashboard, using the selected app theme. */
@Composable
private fun LicenseCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = LicenseSurface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, LicenseMuted.copy(alpha = 0.16f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun LicenseModeTab(title: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(9.dp))
            .background(if (selected) LicenseSurface else Color.Transparent)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(title, color = if (selected) LicenseGreen else LicenseMuted,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 14.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun LicenseContact(
    label: String, value: String, actionIcon: ImageVector, actionLabel: String,
    onAction: () -> Unit, onCopy: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(label, color = LicenseMuted, fontSize = 12.sp)
            SelectionContainer {
                Text(value, color = LicenseText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        IconButton(onClick = onCopy) {
            Icon(Icons.Filled.ContentCopy, contentDescription = tr("کپی"), tint = LicenseMuted)
        }
        IconButton(onClick = onAction) {
            Icon(actionIcon, contentDescription = actionLabel, tint = LicenseGreen)
        }
    }
}

@Composable
private fun LicenseRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, color = LicenseMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = LicenseText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}
