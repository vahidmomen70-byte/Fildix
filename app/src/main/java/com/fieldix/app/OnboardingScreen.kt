package com.fieldix.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

const val ONBOARDING_KEY = "onboarding_done"

private data class OnboardingPage(val title: String, val text: String, val icon: ImageVector?)

/**
 * Short guide shown once after the data disclosure. Can be skipped at any time.
 */
@Composable
fun OnboardingScreen(onDone: () -> Unit) {
    val palette = pal()
    val pages = listOf(
        OnboardingPage(
            tr("به فیلدیکس خوش آمدید"),
            tr("ابزار ثبت برداشت صحرایی برای زمین‌شناسان. این راهنما چند دقیقه طول می‌کشد و مراحل اصلی را نشان می‌دهد."),
            null
        ),
        OnboardingPage(
            tr("ثبت نقطه‌ی برداشت"),
            tr("ابتدا یک پروژه بسازید یا انتخاب کنید. از صفحه‌ی اصلی، «شروع برداشت نقطه جدید» را بزنید و فرم را بخش به بخش پر کنید."),
            Icons.Filled.LocationOn
        ),
        OnboardingPage(
            tr("گمانه و خروجی"),
            tr("نقاط ثبت‌شده را ببینید، گمانه‌ها را با نام، ازیموت، شیب و عمق ثبت کنید و همه‌ی داده‌ها را در فایل Excel خروجی بگیرید."),
            Icons.Filled.Download
        ),
        OnboardingPage(
            tr("تنظیمات و حساب"),
            tr("زبان، تم و ظاهر را از تنظیمات تغییر دهید. برای فعال‌سازی اشتراک یا مدیریت حساب، بخش لایسنس را ببینید."),
            Icons.Filled.Settings
        )
    )
    var index by rememberSaveable { mutableIntStateOf(0) }
    val page = pages[index]
    val last = index == pages.lastIndex
    val contentScroll = rememberScrollState()
    LaunchedEffect(index) { contentScroll.scrollTo(0) }

    Column(
        modifier = Modifier.fillMaxSize().background(palette.navy)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("FIELDIX", color = palette.text, fontSize = 21.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = onDone) {
                Text(tr("رد کردن"), color = palette.secondary)
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                pages.indices.forEach { i ->
                    Box(
                        Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (i <= index) palette.accent else palette.secondary.copy(alpha = 0.18f))
                    )
                }
            }
            Text(
                tr("مرحله ${index + 1} از ${pages.size}", "Step ${index + 1} of ${pages.size}"),
                color = palette.secondary, fontSize = 12.sp
            )
        }

        Column(
            Modifier.fillMaxWidth().weight(1f).verticalScroll(contentScroll)
                .padding(vertical = 12.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = palette.card),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, palette.secondary.copy(alpha = 0.16f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(color = palette.menuCard, shape = RoundedCornerShape(14.dp)) {
                        Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                            if (page.icon == null) {
                                Image(painterResource(R.drawable.fieldix_icon), contentDescription = null,
                                    modifier = Modifier.size(38.dp))
                            } else {
                                Icon(page.icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(27.dp))
                            }
                        }
                    }
                    Box(Modifier.width(26.dp).height(3.dp).clip(RoundedCornerShape(2.dp)).background(palette.accent))
                    Text(page.title, color = palette.text, fontWeight = FontWeight.Bold,
                        fontSize = 25.sp, lineHeight = 32.sp)
                    Text(page.text, color = palette.secondary, fontSize = 15.sp, lineHeight = 24.sp)
                }
            }
        }

        HorizontalDivider(color = palette.secondary.copy(alpha = 0.16f))
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (index > 0) {
                OutlinedButton(
                    onClick = { index-- }, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    shape = RoundedCornerShape(13.dp),
                    border = BorderStroke(1.dp, palette.secondary.copy(alpha = 0.28f))
                ) {
                    Text(tr("قبلی"), color = palette.text, textAlign = TextAlign.Center)
                }
            }
            Button(
                onClick = { if (last) onDone() else index++ },
                modifier = Modifier.weight(if (index > 0) 2f else 1f).heightIn(min = 52.dp),
                shape = RoundedCornerShape(13.dp),
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = OnAccent)
            ) {
                Text(if (last) tr("شروع کار") else tr("بعدی"),
                    fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
        }
    }
}
