package com.fieldix.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
            tr("به فیلدیکس خوش آمدید"),
            tr("ابزار ثبت برداشت صحرایی برای زمین‌شناسان. این راهنما چند دقیقه طول می‌کشد و مراحل اصلی را نشان می‌دهد.")
        ),
        OnboardingPage(
            tr("ثبت نقطه‌ی برداشت"),
            tr("از صفحه‌ی اصلی، «برداشت نقطه‌ی جدید» را بزنید و فرم را بخش به بخش پر کنید. با کشیدن انگشت بین بخش‌ها جابه‌جا می‌شوید.")
        ),
        OnboardingPage(
            tr("گمانه و خروجی"),
            tr("نقاط ثبت‌شده را ببینید، گمانه‌ها را با نام، ازیموت، شیب و عمق ثبت کنید و همه‌ی داده‌ها را در فایل Excel خروجی بگیرید.")
        ),
        OnboardingPage(
            tr("تنظیمات و حساب"),
            tr("زبان، تم و ظاهر را از تنظیمات تغییر دهید. برای فعال‌سازی اشتراک یا مدیریت حساب، بخش لایسنس را ببینید.")
        )
    )
    var index by remember { mutableIntStateOf(0) }
    val page = pages[index]
    val last = index == pages.lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(pal().navy)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDone) {
                Text(tr("رد کردن"), color = pal().secondary)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(pal().accent),
                contentAlignment = Alignment.Center
            ) {
                Text("${index + 1}", color = pal().navy, fontWeight = FontWeight.Bold, fontSize = 26.sp)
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

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        Text(tr("قبلی"), color = pal().secondary)
                    }
                }
                Button(
                    onClick = { if (last) onDone() else index++ },
                    modifier = Modifier.weight(if (index > 0) 2f else 1f).heightIn(min = 48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = pal().accent, contentColor = pal().navy)
                ) {
                    Text(
                        if (last) tr("شروع کار") else tr("بعدی"),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
