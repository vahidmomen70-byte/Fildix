package com.fieldix.app

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

// Same preferences file as the rest of the app (PREFS in MainActivity.kt, which is private to that file).
private const val TIP_PREFS = "fieldix_local_data"

private data class ScreenTip(val title: String, val text: String)

private fun screenTipFor(page: String): ScreenTip? = when (page) {
    "home" -> ScreenTip(
        tr("صفحه‌ی اصلی", "Home"),
        tr("برای شروع یک نقطه‌ی جدید، «برداشت نقطه‌ی جدید» را بزنید. نقاط ثبت‌شده و خروجی Excel هم از همین صفحه در دسترس هستند.",
            "Tap the new point button to start. Recorded points and the Excel export are also here.")
    )
    "entry" -> ScreenTip(
        tr("فرم ثبت نقطه", "Point form"),
        tr("فرم را بخش به بخش پر کنید. با کشیدن انگشت بین بخش‌ها جابه‌جا می‌شوید. اطلاعات هر بخش ذخیره می‌شود.",
            "Fill the form section by section. Swipe between sections. Each section keeps its data.")
    )
    "recorded" -> ScreenTip(
        tr("نقاط ثبت‌شده", "Recorded points"),
        tr("همه‌ی نقاط ذخیره‌شده اینجا هستند. روی هر نقطه بزنید تا جزئیات یا ویرایش را ببینید.",
            "All saved points are listed here. Tap a point to see its details or edit it.")
    )
    "wp" -> ScreenTip(
        tr("نقطه‌ی برداشت (GPS)", "Waypoint (GPS)"),
        tr("برای گرفتن موقعیت، دکمه‌ی GPS را بزنید. بهتر است کمی صبر کنید تا دقت مناسب شود.",
            "Tap the GPS button to get your location. Wait a moment for a good accuracy.")
    )
    "export" -> ScreenTip(
        tr("خروجی Excel", "Excel export"),
        tr("داده‌های ثبت‌شده را در یک فایل Excel بگیرید. فایل با تاریخ امروز نام‌گذاری می‌شود.",
            "Export recorded data to an Excel file. The file is named with today's date.")
    )
    "settings" -> ScreenTip(
        tr("تنظیمات", "Settings"),
        tr("زبان، تم و اندازه‌ی نوشته را از اینجا تغییر دهید. تغییرات بلافاصله اعمال می‌شوند.",
            "Change language, theme and text size here. Changes apply immediately.")
    )
    "license" -> ScreenTip(
        tr("لایسنس و حساب", "License and account"),
        tr("برای فعال‌سازی اشتراک وارد حساب شوید یا حساب بسازید. هر حساب روی تعداد محدودی دستگاه کار می‌کند.",
            "Sign in or create an account to activate a subscription. An account works on a limited number of devices.")
    )
    else -> null
}

/**
 * Shows a short tip the first time a screen is opened, then never again for that screen.
 */
@Composable
fun FirstVisitTip(page: String) {
    val tip = screenTipFor(page) ?: return
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences(TIP_PREFS, Context.MODE_PRIVATE) }
    val key = "tip_seen_$page"
    var visible by remember(page) { mutableStateOf(!prefs.getBoolean(key, false)) }
    if (!visible) return
    AlertDialog(
        onDismissRequest = {
            prefs.edit().putBoolean(key, true).apply()
            visible = false
        },
        containerColor = pal().card,
        titleContentColor = pal().accent,
        textContentColor = pal().secondary,
        title = { Text(tip.title, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
        text = { Text(tip.text) },
        confirmButton = {
            Button(
                onClick = {
                    prefs.edit().putBoolean(key, true).apply()
                    visible = false
                },
                colors = ButtonDefaults.buttonColors(containerColor = pal().accent, contentColor = pal().navy)
            ) { Text(tr("متوجه شدم", "Got it")) }
        }
    )
}
