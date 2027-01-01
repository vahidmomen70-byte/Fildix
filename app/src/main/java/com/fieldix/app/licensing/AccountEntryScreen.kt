package com.fieldix.app.licensing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.fieldix.app.DataDisclosureScreen
import com.fieldix.app.FieldworkReliefIcon
import com.fieldix.app.ReliefMark
import com.fieldix.app.R
import com.fieldix.app.tr
import com.fieldix.app.activeLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AccountStage { SIGN_IN, REGISTER, VERIFY, RESET }
private val EntryInk = Color(0xFFF0F7F8)
private val EntryMuted = Color(0xFFC1D7DE)
private val EntryAccent = Color(0xFF9FE5DB)
private val EntryPanel = Color(0xE6162F3E)
private val EntryInput = Color(0x1AFFFFFF)

/** First-run and signed-out account screen. The license page remains a separate screen. */
@Composable
internal fun AccountEntryScreen(
    disclosureAccepted: Boolean,
    onAcceptDisclosure: () -> Unit,
    onLanguageChange: (String) -> Unit,
    onSignedIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var stage by rememberSaveable { mutableStateOf(AccountStage.SIGN_IN) }
    var email by rememberSaveable { mutableStateOf(LicenseManager.savedEmail(context)) }
    var password by remember { mutableStateOf("") }
    var firstName by rememberSaveable { mutableStateOf("") }
    var lastName by rememberSaveable { mutableStateOf("") }
    var verifyCode by remember { mutableStateOf("") }
    var resetCode by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showDisclosure by rememberSaveable { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<(suspend () -> Unit)?>(null) }

    fun switchTo(target: AccountStage) {
        if (busy) return
        stage = target
        password = ""
        verifyCode = ""
        resetCode = ""
        newPassword = ""
        feedback = ""
    }

    fun runRequest(action: suspend () -> Unit) {
        if (busy) return
        feedback = ""
        busy = true
        scope.launch {
            try { action() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) {
                feedback = tr("ارتباط برقرار نشد. دوباره تلاش کنید.", "Connection failed. Please try again.")
            } finally {
                busy = false
            }
        }
    }

    // The first screen is the account form, but data is not sent until the disclosure is accepted.
    fun submit(action: suspend () -> Unit) {
        if (busy) return
        if (!disclosureAccepted) {
            pendingAction = action
            showDisclosure = true
        } else runRequest(action)
    }

    fun closeDisclosure() {
        pendingAction = null
        showDisclosure = false
    }

    BackHandler(enabled = stage != AccountStage.SIGN_IN && !busy) {
        switchTo(AccountStage.SIGN_IN)
    }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF0A1B29), Color(0xFF14374A), Color(0xFF0A212E))))
    ) {
        // Soft original atmospheric highlights, not a copied background image.
        Canvas(Modifier.matchParentSize()) {
            drawRect(Brush.radialGradient(
                listOf(Color(0x8054AFAF), Color.Transparent),
                center = Offset(size.width * 0.12f, size.height * 0.18f),
                radius = size.width * 0.95f
            ))
            drawRect(Brush.radialGradient(
                listOf(Color(0x60307B95), Color.Transparent),
                center = Offset(size.width * 0.90f, size.height * 0.78f),
                radius = size.width * 0.85f
            ))
        }

        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).imePadding().verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                FieldworkReliefIcon(ReliefMark.HAMMER, Modifier.size(32.dp),
                    surface = Color(0xFF17394A), accent = EntryAccent)
                Box(
                    Modifier.size(76.dp).clip(RoundedCornerShape(23.dp))
                        .background(Color.White.copy(alpha = 0.09f))
                        .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(23.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painterResource(R.drawable.fieldix_icon),
                        contentDescription = null,
                        modifier = Modifier.size(56.dp)
                    )
                }
                FieldworkReliefIcon(ReliefMark.CRYSTAL, Modifier.size(32.dp),
                    surface = Color(0xFF17394A), accent = EntryAccent)
            }
            Spacer(Modifier.height(14.dp))
            Text("FIELDIX", color = EntryInk, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
            Text(tr("سامانه ثبت اطلاعات صحرایی زمین‌شناسی", "Geological field data collection"),
                color = EntryMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
            TextButton(
                enabled = !busy,
                onClick = {
                    onLanguageChange(if (activeLanguage == "en") "fa" else "en")
                    feedback = ""
                }
            ) {
                Text(if (activeLanguage == "en") "Persian" else "English", color = EntryAccent)
            }
            Spacer(Modifier.height(12.dp))

            Surface(
                modifier = Modifier.widthIn(max = 430.dp).fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = EntryPanel,
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        when (stage) {
                            AccountStage.SIGN_IN -> tr("ورود به حساب", "Sign in")
                            AccountStage.REGISTER -> tr("ساخت حساب جدید", "Create account")
                            AccountStage.VERIFY -> tr("تأیید ایمیل", "Verify email")
                            AccountStage.RESET -> tr("بازیابی رمز عبور", "Reset password")
                        },
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        color = EntryInk, fontWeight = FontWeight.Bold, fontSize = 21.sp
                    )
                    if (stage == AccountStage.SIGN_IN || stage == AccountStage.REGISTER) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.06f)).padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            EntryTab(tr("ورود", "Sign in"), stage == AccountStage.SIGN_IN,
                                enabled = !busy, modifier = Modifier.weight(1f)) { switchTo(AccountStage.SIGN_IN) }
                            EntryTab(tr("ثبت‌نام", "Sign up"), stage == AccountStage.REGISTER,
                                enabled = !busy, modifier = Modifier.weight(1f)) { switchTo(AccountStage.REGISTER) }
                        }
                    }
                    if (stage == AccountStage.REGISTER) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            EntryField(firstName, { firstName = it }, tr("نام", "First name"),
                                Modifier.weight(1f), enabled = !busy, icon = Icons.Filled.Person)
                            EntryField(lastName, { lastName = it }, tr("نام خانوادگی", "Last name"),
                                Modifier.weight(1f), enabled = !busy)
                        }
                    }
                    EntryField(email, { email = it; feedback = "" }, tr("ایمیل", "Email"),
                        Modifier.fillMaxWidth(), enabled = !busy, readOnly = stage == AccountStage.VERIFY,
                        keyboard = KeyboardType.Email, icon = Icons.Filled.Email)
                    when (stage) {
                        AccountStage.SIGN_IN, AccountStage.REGISTER -> {
                            EntryField(password, { password = it; feedback = "" },
                                if (stage == AccountStage.REGISTER) tr("رمز عبور (حداقل ۸ کاراکتر)", "Password (8+ characters)") else tr("رمز عبور", "Password"),
                                Modifier.fillMaxWidth(), enabled = !busy, secret = true,
                                keyboard = KeyboardType.Password, icon = Icons.Filled.Lock)
                            if (stage == AccountStage.SIGN_IN) {
                                TextButton(onClick = { switchTo(AccountStage.RESET) }, enabled = !busy,
                                    modifier = Modifier.align(Alignment.End)) {
                                    Text(tr("رمز عبور را فراموش کرده‌اید؟", "Forgot password?"), color = EntryAccent)
                                }
                            }
                            val registering = stage == AccountStage.REGISTER
                            EntryPrimary(
                                title = if (registering) tr("ساخت حساب", "Create account") else tr("ورود", "Sign in"),
                                busy = busy,
                                enabled = email.trim().isNotBlank() &&
                                    (if (registering) password.length >= 8 && firstName.isNotBlank() && lastName.isNotBlank()
                                    else password.isNotBlank())
                            ) {
                                submit {
                                    if (registering) {
                                        val reply = withContext(Dispatchers.IO) {
                                            LicenseManager.register(email, password, firstName, lastName)
                                        }
                                        if (reply.needsCode) {
                                            stage = AccountStage.VERIFY
                                            password = ""
                                            verifyCode = ""
                                            feedback = tr("کد تأیید به ایمیل شما ارسال شد.", "A verification code was sent to your email.")
                                        } else {
                                            feedback = reply.message
                                        }
                                    } else {
                                        val error = withContext(Dispatchers.IO) {
                                            LicenseManager.login(context, email, password)
                                        }
                                        if (error == null && LicenseManager.isSignedIn(context)) {
                                            password = ""
                                            onSignedIn()
                                        } else {
                                            feedback = error ?: tr("ورود انجام نشد. دوباره تلاش کنید.", "Sign-in failed. Please try again.")
                                        }
                                    }
                                }
                            }
                        }
                        AccountStage.VERIFY -> {
                            Text(tr("کد شش رقمی ارسال‌شده به ایمیل را وارد کنید.", "Enter the six-digit code sent to your email."),
                                color = EntryMuted, fontSize = 13.sp)
                            EntryField(verifyCode, { verifyCode = it.filter(Char::isDigit).take(6) },
                                tr("کد تأیید", "Verification code"), Modifier.fillMaxWidth(),
                                enabled = !busy, keyboard = KeyboardType.Number)
                            EntryPrimary(tr("تأیید ایمیل", "Verify email"), busy, verifyCode.length == 6) {
                                submit {
                                    val error = withContext(Dispatchers.IO) { LicenseManager.verifyEmail(email, verifyCode) }
                                    if (error == null) {
                                        stage = AccountStage.SIGN_IN
                                        verifyCode = ""
                                        feedback = tr("ایمیل تأیید شد. حالا وارد شوید.", "Email verified. You can now sign in.")
                                    } else feedback = error
                                }
                            }
                        }
                        AccountStage.RESET -> {
                            EntryPrimary(tr("ارسال کد بازیابی", "Send reset code"), busy, email.isNotBlank()) {
                                submit {
                                    val result = withContext(Dispatchers.IO) { LicenseManager.requestReset(email) }
                                    feedback = result.second
                                }
                            }
                            EntryField(resetCode, { resetCode = it.filter(Char::isDigit) },
                                tr("کد بازیابی", "Reset code"), Modifier.fillMaxWidth(), enabled = !busy, keyboard = KeyboardType.Number)
                            EntryField(newPassword, { newPassword = it },
                                tr("رمز عبور جدید", "New password"), Modifier.fillMaxWidth(), enabled = !busy,
                                secret = true, keyboard = KeyboardType.Password, icon = Icons.Filled.Lock)
                            EntryPrimary(tr("تغییر رمز عبور", "Change password"), busy,
                                email.isNotBlank() && resetCode.isNotBlank() && newPassword.length >= 8) {
                                submit {
                                    val result = withContext(Dispatchers.IO) { LicenseManager.confirmReset(email, resetCode, newPassword) }
                                    if (result.first) {
                                        stage = AccountStage.SIGN_IN
                                        password = ""
                                        resetCode = ""
                                        newPassword = ""
                                        feedback = tr("رمز عبور تغییر کرد. وارد شوید.", "Password changed. Sign in now.")
                                    } else feedback = result.second
                                }
                            }
                        }
                    }
                    if (feedback.isNotBlank()) Text(feedback, color = EntryInk, fontSize = 13.sp)
                    if (stage == AccountStage.VERIFY || stage == AccountStage.RESET) {
                        TextButton(onClick = { switchTo(AccountStage.SIGN_IN) }, enabled = !busy,
                            modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text(tr("بازگشت به ورود", "Back to sign in"), color = EntryAccent)
                        }
                    }
                }
            }

            TextButton(onClick = { pendingAction = null; showDisclosure = true }, enabled = !busy) {
                Text(tr("حریم خصوصی و استفاده از داده‌ها", "Privacy and data use"), color = EntryMuted, fontSize = 12.sp)
            }
        }
    }

    if (showDisclosure) {
        Dialog(onDismissRequest = { closeDisclosure() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(
                Modifier.fillMaxWidth(0.94f).fillMaxHeight(0.88f),
                shape = RoundedCornerShape(20.dp)
            ) {
                DataDisclosureScreen(
                    onAccept = {
                        onAcceptDisclosure()
                        val action = pendingAction
                        closeDisclosure()
                        if (action != null) runRequest(action)
                    },
                    onCancel = { closeDisclosure() }
                )
            }
        }
    }
}

@Composable
private fun EntryTab(title: String, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    TextButton(
        onClick = onClick, enabled = enabled, modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.textButtonColors(
            containerColor = if (selected) EntryAccent else Color.Transparent,
            contentColor = if (selected) Color(0xFF102B34) else EntryMuted
        ),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 7.dp)
    ) { Text(title, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) }
}

@Composable
private fun EntryPrimary(title: String, busy: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled && !busy,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(13.dp),
        colors = ButtonDefaults.buttonColors(containerColor = EntryAccent, contentColor = Color(0xFF102B34),
            disabledContainerColor = EntryAccent.copy(alpha = 0.26f), disabledContentColor = EntryMuted)
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(19.dp), color = EntryAccent, strokeWidth = 2.dp)
            Spacer(Modifier.width(9.dp))
        }
        Text(if (busy) tr("در حال پردازش…", "Please wait…") else title, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun EntryField(
    value: String, onChange: (String) -> Unit, label: String, modifier: Modifier,
    enabled: Boolean = true, readOnly: Boolean = false,
    keyboard: KeyboardType = KeyboardType.Text, secret: Boolean = false, icon: ImageVector? = null
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, modifier = modifier,
        enabled = enabled, readOnly = readOnly, singleLine = true, shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        visualTransformation = if (secret && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        leadingIcon = if (icon != null) { { Icon(icon, contentDescription = null, tint = EntryMuted) } } else null,
        trailingIcon = if (secret) {
            {
                IconButton(onClick = { visible = !visible }, enabled = enabled) {
                    Icon(if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (visible) tr("پنهان کردن رمز", "Hide password") else tr("نمایش رمز", "Show password"),
                        tint = EntryMuted)
                }
            }
        } else null,
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = EntryInk, unfocusedTextColor = EntryInk, disabledTextColor = EntryMuted,
            focusedContainerColor = EntryInput, unfocusedContainerColor = EntryInput,
            focusedBorderColor = EntryAccent, unfocusedBorderColor = Color.White.copy(alpha = 0.26f),
            focusedLabelColor = EntryAccent, unfocusedLabelColor = EntryMuted, cursorColor = EntryAccent,
            disabledLabelColor = EntryMuted
        )
    )
}
