package com.fieldix.app.licensing

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext

private val LicenseNavy = Color(0xFF111820)
private val LicenseSurface = Color(0xFF202D38)
private val LicenseGreen = Color(0xFF8ED7B5)
private val LicenseText = Color(0xFFF2F5F7)

@Composable
fun LicenseScreen(
    status: LicenseStatus,
    onActivate: (String) -> String?,
    onBack: () -> Unit
) {
    var code by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf("") }
    var deviceId by remember { mutableStateOf("") }
    val context = LocalContext.current
    LaunchedEffect(Unit) { deviceId = LicenseManager.getDeviceId(context) }

    Column(
        Modifier.fillMaxSize().background(LicenseNavy).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("مدیریت لایسنس FIELDIX", color = LicenseGreen, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = LicenseSurface), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when {
                        status.isValid -> "وضعیت: لایسنس فعال"
                        status.isTrial -> "وضعیت: دوره آزمایشی"
                        else -> "وضعیت: نیازمند فعال‌سازی"
                    },
                    color = LicenseGreen,
                    fontWeight = FontWeight.Bold
                )
                Text(status.message, color = LicenseText)
                if (status.isTrial) {
                    Text("پایان دوره آزمایشی: ${java.text.DateFormat.getDateInstance().format(java.util.Date(status.trialEndsAt))}", color = LicenseText)
                }
                if (status.isValid) {
                    Text("شناسه لایسنس: ${status.licenseId}", color = LicenseText)
                    Text("ویرایش: ${status.edition}", color = LicenseText)
                    Text(if (status.expiresAt == 0L) "اعتبار: دائمی" else "اعتبار تا: ${java.text.DateFormat.getDateInstance().format(java.util.Date(status.expiresAt))}", color = LicenseText)
                }
            }
        }
        Text("شناسه این دستگاه", color = LicenseText, fontWeight = FontWeight.SemiBold)
        SelectionContainer {
            Text(deviceId, color = LicenseGreen, fontSize = 12.sp)
        }
        OutlinedTextField(
            value = code,
            onValueChange = { code = it; feedback = "" },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("کد لایسنس") },
            placeholder = { Text("کد دریافتی را وارد کنید") },
            minLines = 3,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = LicenseText, unfocusedTextColor = LicenseText,
                focusedBorderColor = LicenseGreen, unfocusedBorderColor = Color.Gray
            )
        )
        Button(
            onClick = { feedback = onActivate(code) ?: "لایسنس با موفقیت فعال شد." },
            enabled = code.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text("فعال‌سازی") }
        if (feedback.isNotBlank()) Text(feedback, color = LicenseGreen)
        Text(
            "برای صدور کد، شناسه دستگاه را برای مالک نرم‌افزار ارسال کنید. فعال‌سازی پس از دریافت کد امضاشده، بدون اینترنت نیز قابل بررسی است.",
            color = Color.LightGray,
            fontSize = 12.sp
        )
        Spacer(Modifier.weight(1f))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("بازگشت") }
    }
}
