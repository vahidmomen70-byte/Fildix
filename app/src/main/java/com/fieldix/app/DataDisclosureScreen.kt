package com.fieldix.app

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val PRIVACY_POLICY_URL = "https://vahidmomen70-byte.github.io/Fildix/privacy/"
const val DATA_DISCLOSURE_KEY = "data_disclosure_accepted"

/**
 * Shown before the app sends account data. The user must accept to continue.
 * All disclosures remain visible in a scrollable layout, including in the sign-in dialog.
 */
@Composable
fun DataDisclosureScreen(onAccept: () -> Unit, onCancel: (() -> Unit)? = null) {
    val context = LocalContext.current
    val palette = pal()
    Column(
        modifier = Modifier.fillMaxSize().background(palette.navy).padding(horizontal = 18.dp)
    ) {
        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())
                .padding(top = 22.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("FIELDIX", color = palette.accent, fontWeight = FontWeight.Bold,
                    fontSize = 14.sp, letterSpacing = 1.2.sp)
                Box(Modifier.width(28.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(palette.accent))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("حریم خصوصی و داده‌ها", "Privacy and data"), color = palette.text,
                        fontWeight = FontWeight.Bold, fontSize = 25.sp, modifier = Modifier.weight(1f))
                    FieldworkReliefIcon(ReliefMark.WAYPOINT, Modifier.size(32.dp), surface = palette.navy)
                }
                Text(
                    tr(
                        "فیلدیکس برای کارکرد حساب و ثبت برداشت از داده‌های زیر استفاده می‌کند:",
                        "FIELDIX uses the following data for your account and field surveys:"
                    ),
                    color = palette.secondary, fontSize = 14.sp, lineHeight = 21.sp
                )
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = palette.card),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, palette.secondary.copy(alpha = 0.16f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DisclosureItem(
                        tr("ایمیل و رمز عبور", "Email and password"),
                        tr("فقط برای ساخت حساب و ورود. رمز به صورت هش ذخیره می‌شود.",
                            "Only to create an account and sign in. The password is stored as a hash.")
                    )
                    HorizontalDivider(color = palette.secondary.copy(alpha = 0.15f))
                    DisclosureItem(
                        tr("شناسه دستگاه", "Device ID"),
                        tr("برای محدود کردن تعداد دستگاه‌ها و دوره‌ی آزمایشی. شماره‌ی تلفن یا نام شما نیست.",
                            "Used to limit the number of devices and the trial period. It is not your name or phone number.")
                    )
                    HorizontalDivider(color = palette.secondary.copy(alpha = 0.15f))
                    DisclosureItem(
                        tr("موقعیت مکانی (GPS)", "Location (GPS)"),
                        tr("برای ثبت نقاط برداشت. فقط روی گوشی شما ذخیره می‌شود و به سرور فرستاده نمی‌شود.",
                            "Used to record survey points. It stays on your phone and is not sent to the server.")
                    )
                    HorizontalDivider(color = palette.secondary.copy(alpha = 0.15f))
                    DisclosureItem(
                        tr("فایل‌ها", "Files"),
                        tr("خروجی‌های اکسل به‌صورت دستی یا پشتیبان روزانه روی گوشی ذخیره می‌شوند. اطلاعات برداشت به سرور ارسال نمی‌شود.",
                            "Manual Excel exports and daily local backups are saved on your device. Survey data is not sent to the server.")
                    )
                }
            }
            OutlinedButton(
                onClick = {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_POLICY_URL)))
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, palette.secondary.copy(alpha = 0.30f))
            ) {
                Text(tr("متن کامل حریم خصوصی", "Full privacy policy"), color = palette.accent, textAlign = TextAlign.Center)
            }
        }

        HorizontalDivider(color = palette.secondary.copy(alpha = 0.16f))
        Column(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(
                onClick = onAccept,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = OnAccent)
            ) {
                Text(tr("متوجه شدم، ادامه", "I understand, continue"), fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center)
            }
            if (onCancel != null) {
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(tr("انصراف", "Cancel"), color = palette.secondary)
                }
            }
        }
    }
}

@Composable
private fun DisclosureItem(title: String, description: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(Modifier.padding(top = 3.dp).width(3.dp).height(18.dp)
            .clip(RoundedCornerShape(2.dp)).background(pal().accent))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = pal().text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = pal().secondary, fontSize = 13.sp, lineHeight = 20.sp)
        }
    }
}
