package com.fieldix.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val ONBOARDING_KEY = "onboarding_done"

private data class OnboardingPage(val title: String, val text: String)

/**
 * Short guide shown once after the data disclosure. Can be skipped at any time.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val pages = listOf(
        OnboardingPage(
            tr("به فیلدیکس خوش آمدید", "Welcome to FIELDIX"),
            tr("ابزار ثبت برداشت صحرایی برای زمین‌شناسان. این راهنما چند دقیقه طول می‌کشد و مراحل اصلی را نشان می‌دهد.",
                "A field data tool for geologists. This guide takes a few minutes and shows the main steps.")
        ),
        OnboardingPage(
            tr("ثبت نقطه‌ی برداشت", "Record a point"),
            tr("از صفحه‌ی اصلی، «برداشت نقطه‌ی جدید» را بزنید و فرم را بخش به بخش پر کنید. با کشیدن انگشت بین بخش‌ها جابه‌جا می‌شوید.",
                "From the home screen, tap the new point button and fill the form section by section. Swipe between sections.")
        ),
        OnboardingPage(
            tr("نقشه، گمانه و خروجی", "Map, drilling and export"),
            tr("نقاط ثبت‌شده را روی نقشه ببینید، گمانه‌ها را ثبت کنید و همه‌ی داده‌ها را در فایل Excel خروجی بگیرید.",
                "See recorded points on the map, log drill holes, and export all data to an Excel file.")
        ),
        OnboardingPage(
            tr("تنظیمات و حساب", "Settings and account"),
            tr("زبان، تم و ظاهر را از تنظیمات تغییر دهید. برای فعال‌سازی اشتراک یا مدیریت حساب، بخش لایسنس را ببینید.",
                "Change language, theme and appearance in Settings. For subscription or account, open the license section.")
        )
    )
    var index by remember { mutableIntStateOf(0) }
    val page = pages[index]
    val last = index == pages.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal().navy)
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDone) {
                Text(tr("رد کردن", "Skip"), color = pal().secondary)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(pal().accent),
                contentAlignment = Alignment.Center
            ) {
                Text("${index + 1}", color = pal().navy, fontWeight = FontWeight.Bold, fontSize = 30.sp)
            }
            Text(
                page.title,
                color = pal().text,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                textAlign = TextAlign.Center
            )
            Text(
                page.text,
                color = pal().secondary,
                fontSize = 15.sp,
                textAlign = TextAlign.Center,
                lineHeight = 24.sp
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                pages.indices.forEach { i ->
                    Box(
                        Modifier
                            .height(8.dp)
                            .size(if (i == index) 22.dp else 8.dp, 8.dp)
                            .clip(CircleShape)
                            .background(if (i == index) pal().accent else pal().card)
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (index > 0) {
                    TextButton(onClick = { index-- }, modifier = Modifier.weight(1f)) {
                        Text(tr("قبلی", "Back"), color = pal().secondary)
                    }
                }
                Button(
                    onClick = { if (last) onDone() else index++ },
                    modifier = Modifier.weight(if (index > 0) 2f else 1f).height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = pal().accent, contentColor = pal().navy)
                ) {
                    Text(
                        if (last) tr("شروع کار", "Start") else tr("بعدی", "Next"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
