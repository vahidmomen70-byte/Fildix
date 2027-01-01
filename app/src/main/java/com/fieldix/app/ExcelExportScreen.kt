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
    var askName by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf(fileName.removeSuffix(".xls")) }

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
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(tr("خروجی Excel"), style = MaterialTheme.typography.headlineSmall, color = colors.onBackground, fontWeight = FontWeight.SemiBold)
            Text(
                tr("یک فایل Excel (.xls) با تمام نقاط و اطلاعات شش بخش فرم ساخته می‌شود. داده‌ها فقط خوانده می‌شوند."),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant
            )
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExportInfoRow(tr("نام فایل"), fileName)
                HorizontalDivider(color = colors.outlineVariant)
                ExportInfoRow(tr("تعداد نقاط"), pointCount?.toString() ?: "...")
                HorizontalDivider(color = colors.outlineVariant)
                ExportInfoRow(tr("نام شیت"), "FIELDIX")
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = colors.surface),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("ترتیب ستون‌ها"), style = MaterialTheme.typography.titleMedium, color = colors.onSurface, fontWeight = FontWeight.SemiBold)
                Text(
                    tr("ستون‌ها مطابق ترتیب بخش‌های فرم هستند: نقطه، سنگ‌شناسی، کانی‌سازی و دگرسانی، ساختار، گسل، نمونه و توضیحات، گمانه. شناسه‌های FID و Id در ابتدای فایل قرار دارند."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant
                )
            }
        }

        if (askName) {
            OutlinedTextField(
                value = customName,
                onValueChange = { customName = it },
                label = { Text(tr("نام فایل اکسل", "Excel file name")) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {
                    askName = false
                    val base = customName.trim().ifEmpty { fileName.removeSuffix(".xls") }
                    createDocument.launch("$base.xls")
                }) { Text(tr("ذخیره", "Save")) }
                TextButton(onClick = { askName = false }) { Text(tr("انصراف", "Cancel")) }
            }
        } else {
            Button(
                onClick = { askName = true },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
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
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp)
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
        }
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
    }
}
