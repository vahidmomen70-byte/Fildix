package com.fieldix.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

const val PRIVACY_POLICY_URL = "https://vahidmomen70-byte.github.io/Fildix/privacy/"
const val DATA_DISCLOSURE_KEY = "data_disclosure_accepted"

/**
 * Shown once, before the app is used. It states what data is collected and why,
 * as required before collecting user data. The user must accept to continue.
 */
@Composable
fun DataDisclosureScreen(onAccept: () -> Unit, onCancel: (() -> Unit)? = null) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal().navy)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            tr("پیش از شروع", "Before you start"),
            style = MaterialTheme.typography.headlineSmall,
            color = pal().text
        )
        Text(
            tr(
                "فیلدیکس برای کارکرد حساب و ثبت برداشت از داده‌های زیر استفاده می‌کند:",
                "Fieldix needs a few kinds of data to work. Before you continue, here is what it uses:"
            ),
            color = pal().text
        )
        Text(
            tr(
                "• ایمیل و رمز عبور: فقط برای ساخت حساب و ورود. رمز به صورت هش ذخیره می‌شه.\n" +
                    "• شناسه‌ی دستگاه: برای محدود کردن تعداد دستگاه‌ها و دوره‌ی آزمایشی. شماره‌ی تلفن یا نام شما نیست.\n" +
                    "• موقعیت مکانی (GPS): برای ثبت نقاط برداشت. فقط روی گوشی شما ذخیره می‌شه و به سرور فرستاده نمی‌شه.\n" +
                    "• فایل‌ها: خروجی‌های اکسل به‌صورت دستی یا پشتیبان روزانه روی گوشی ذخیره می‌شوند. اطلاعات برداشت به سرور ارسال نمی‌شود.",
                "• Email and password: only to create an account and sign in. The password is stored as a hash.\n" +
                    "• Device ID: to limit the number of devices and the trial period. It is not your name or phone number.\n" +
                    "• Location (GPS): to record survey points. It stays on your phone and is not sent to the server.\n" +
                    "• Files: manual Excel exports and daily local backups are saved on your device. Survey data is not sent to the server."
            ),
            color = pal().text
        )
        TextButton(onClick = {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)))
        }) {
            Text(tr("متن کامل حریم خصوصی", "Full privacy policy"), color = pal().accent)
        }
        Button(
            onClick = onAccept,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(tr("متوجه شدم، ادامه", "I understand, continue"))
        }
        if (onCancel != null) {
            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text(tr("انصراف", "Cancel"), color = pal().secondary)
            }
        }
    }
}
