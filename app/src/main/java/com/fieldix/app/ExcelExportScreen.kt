package com.fieldix.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fieldix.app.data.FieldixDao
import com.fieldix.app.data.exportFieldixXls
import kotlinx.coroutines.launch

@Composable
fun ExcelExportScreen(dao: FieldixDao, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf("خروجی شامل یک جدول یکپارچه FIELDIX است؛ هر نقطه در یک ردیف و تمام اطلاعات شش بخش در همان ردیف قرار می‌گیرند.") }
    var busy by remember { mutableStateOf(false) }
    val screenBackground = MaterialTheme.colorScheme.background
    val primaryText = MaterialTheme.colorScheme.onBackground
    val accent = MaterialTheme.colorScheme.primary

    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.ms-excel")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                message = "در حال تهیه فایل Excel..."
                try {
                    exportFieldixXls(context, dao, uri)
                    message = "فایل Excel با موفقیت ذخیره شد."
                } catch (error: Exception) {
                    message = "تهیه خروجی ناموفق بود: ${error.localizedMessage ?: "خطای ناشناخته"}"
                } finally {
                    busy = false
                }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().background(screenBackground).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("خروجی Excel", color = accent, fontSize = 25.sp)
        Text(
            "فایل با فرمت واقعی Excel 97–2003 و پسوند .xls ساخته می‌شود. داده‌ها از پایگاه‌داده محلی خوانده می‌شوند و هیچ رکوردی حذف یا تغییر نمی‌کند.",
            color = primaryText, fontSize = 14.sp
        )
        Text(
            "ساختار خروجی: یک شیت FIELDIX با تمام ستون‌های اطلاعاتی؛ FID و Id نیز در خروجی حفظ می‌شوند.",
            color = Color.LightGray, fontSize = 13.sp
        )
        Button(
            onClick = { createDocument.launch("FIELDIX_Export.xls") },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth()
        ) { Text(if (busy) "در حال آماده‌سازی..." else "ساخت و ذخیره فایل XLS") }
        Text(message, color = accent, fontSize = 13.sp)
        Spacer(Modifier.weight(1f))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("بازگشت") }
    }
}
