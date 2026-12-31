package com.fieldix.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fieldix.app.data.FieldixDao
import com.fieldix.app.data.exportFieldixXls
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExcelExportScreen(dao: FieldixDao, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var pointCount by remember { mutableStateOf<Int?>(null) }
    val fileName = remember { "FIELDIX_" + todayJalali().replace('/', '-') + ".xls" }

    LaunchedEffect(Unit) { pointCount = dao.getAllFieldPoints().size }

    val createDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/vnd.ms-excel")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                busy = true
                isError = false
                status = tr("در حال تهیه فایل Excel...")
                try {
                    withContext(Dispatchers.IO) { exportFieldixXls(context, dao, uri) }
                    status = tr("فایل Excel با موفقیت ذخیره شد.")
                } catch (error: Exception) {
                    isError = true
                    status = tr("تهیه خروجی ناموفق بود: ${error.localizedMessage ?: "خطای ناشناخته"}", "Export failed: ${error.localizedMessage ?: "Unknown error"}")
                } finally {
                    busy = false
                }
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .verticalScroll(rememberScrollState())
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr("خروجی Excel"), style = MaterialTheme.typography.headlineSmall, color = colors.onBackground, fontWeight = FontWeight.SemiBold)
            Text(
                tr("یک فایل Excel (.xls) با تمام نقاط و اطلاعات هفت بخش فرم ساخته می‌شود. داده‌ها فقط خوانده می‌شوند.", "Creates an Excel (.xls) file with all points and the information from the seven form sections. Data is only read."),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            shape = RoundedCornerShape(11.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExportInfoRow(tr("نام فایل"), fileName)
                HorizontalDivider(color = colors.outlineVariant)
                ExportInfoRow(tr("تعداد نقاط"), pointCount?.toString() ?: "...")
                HorizontalDivider(color = colors.outlineVariant)
                ExportInfoRow(tr("نام شیت"), "FIELDIX")
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            shape = RoundedCornerShape(11.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("ترتیب ستون‌ها"), style = MaterialTheme.typography.titleMedium, color = colors.onSurface, fontWeight = FontWeight.SemiBold)
                Text(
                    tr("ستون‌ها مطابق ترتیب بخش‌های فرم هستند: نقطه، سنگ‌شناسی، کانی‌سازی و دگرسانی، ساختار، گسل، نمونه و توضیحات، گمانه. شناسه‌های FID و Id در ابتدای فایل قرار دارند."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = { createDocument.launch(fileName) },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(10.dp)
        ) {
            Icon(Icons.Filled.Download, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text(if (busy) tr("در حال آماده‌سازی...") else tr("ذخیره فایل Excel"), fontWeight = FontWeight.SemiBold)
        }

        status?.let {
            Text(
                it,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) colors.error else colors.primary
            )
        }

        OutlinedButton(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = RoundedCornerShape(10.dp)
        ) { Text(tr("بازگشت")) }
    }
}

@Composable
private fun ExportInfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1.7f)
        )
    }
}
