package com.fieldix.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fieldix.app.data.SampleDescEntity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SampleDescScreen(
    pointNumbers: List<String>,
    records: List<SampleDescEntity>,
    onAdd: (SampleDescEntity) -> Unit,
    onBack: () -> Unit
) {
    val SampleNavy = MaterialTheme.colorScheme.background
    val SampleCard = MaterialTheme.colorScheme.surfaceVariant
    val SampleGreen = MaterialTheme.colorScheme.primary
    val SampleText = MaterialTheme.colorScheme.onBackground
    val sampleIds = remember(records) { records.map { it.sampleId }.filter { it.isNotBlank() }.distinct().sorted() }
    var waypoint by rememberSaveable { mutableStateOf(pointNumbers.lastOrNull().orEmpty()) }
    var sampleId by rememberSaveable { mutableStateOf("") }
    var analysisType by rememberSaveable { mutableStateOf("") }
    var property by rememberSaveable { mutableStateOf("BH") }
    var description by rememberSaveable { mutableStateOf("") }
    var suggestionsExpanded by remember { mutableStateOf(false) }
    var propertyExpanded by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    val suggestions = remember(sampleId, sampleIds) {
        sampleIds.filter { sampleId.isBlank() || it.contains(sampleId, ignoreCase = true) }.take(8)
    }

    Column(Modifier.fillMaxSize().background(SampleNavy).padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("SMP & DESC", color = SampleGreen, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text(tr("بازگشت")) }
        }
        Text(tr("ثبت نمونه و توضیحات مرتبط با نقطه برداشت"), color = Color.LightGray, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        if (pointNumbers.isEmpty()) Text(tr("برای ثبت نمونه، ابتدا یک نقطه در بخش WP & CS ثبت کنید."), color = SampleGreen)

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            item {
                OutlinedTextField(
                    value = waypoint,
                    onValueChange = { waypoint = it.filter(Char::isDigit).take(6) },
                    label = { Text("WPT_NO") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Box(Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = sampleId,
                        onValueChange = { sampleId = it; suggestionsExpanded = true },
                        label = { Text("Sample ID") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                    )
                    DropdownMenu(
                        expanded = suggestionsExpanded && suggestions.isNotEmpty(),
                        onDismissRequest = { suggestionsExpanded = false },
                        modifier = Modifier.background(SampleCard)
                    ) {
                        suggestions.forEach { suggestion ->
                            DropdownMenuItem(
                                text = { Text(suggestion, color = SampleText) },
                                onClick = { sampleId = suggestion; suggestionsExpanded = false }
                            )
                        }
                    }
                }
                Text(tr("کدهای ثبت‌شده قبلی به‌عنوان پیشنهاد نمایش داده می‌شوند؛ ورود کد جدید نیز مجاز است."), color = Color.LightGray, fontSize = 11.sp)
                OutlinedTextField(
                    value = analysisType, onValueChange = { analysisType = it },
                    label = { Text("Anlz_Typ") }, modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                Text(tr("این فیلد کاملاً دستی است و از فهرست مرجع استفاده نمی‌کند."), color = Color.LightGray, fontSize = 11.sp)

                ExposedDropdownMenuBox(expanded = propertyExpanded, onExpandedChange = { propertyExpanded = !propertyExpanded }) {
                    OutlinedTextField(
                        value = property, onValueChange = {}, readOnly = true,
                        label = { Text("Prop_BH/TR") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = propertyExpanded) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = propertyExpanded, onDismissRequest = { propertyExpanded = false }) {
                        listOf("BH", "TR").forEach { option ->
                            DropdownMenuItem(text = { Text(option) }, onClick = { property = option; propertyExpanded = false })
                        }
                    }
                }

                OutlinedTextField(
                    value = waypoint.trim().toIntOrNull()?.toString()?.padStart(3, '0') ?: "",
                    onValueChange = {}, readOnly = true,
                    label = { Text(tr("Pic_Num (خودکار از WPT_NO)")) },
                    modifier = Modifier.fillMaxWidth(), singleLine = true
                )
                OutlinedTextField(
                    value = description, onValueChange = { description = it },
                    label = { Text("Describe") }, modifier = Modifier.fillMaxWidth(),
                    minLines = 3, maxLines = 8, singleLine = false
                )
                Button(
                    onClick = {
                        val normalized = waypoint.toIntOrNull()?.toString()?.padStart(3, '0')
                        when {
                            normalized == null || pointNumbers.lastOrNull()?.toIntOrNull()?.toString()?.padStart(3, '0') != normalized ->
                                message = tr("WPT_NO باید با شماره نقطه فعال یکسان باشد.")
                            sampleId.isBlank() -> message = tr("Sample ID را وارد کنید.")
                            property !in listOf("BH", "TR") -> message = tr("Prop_BH/TR فقط می‌تواند BH یا TR باشد.")
                            else -> {
                                val record = SampleDescEntity(
                                    waypointNo = normalized,
                                    sampleId = sampleId,
                                    analysisType = analysisType,
                                    property = property,
                                    picNum = normalized,
                                    description = description
                                )
                                onAdd(record)
                                analysisType = ""
                                description = ""
                                message = tr("اطلاعات نمونه $sampleId به پیش‌نویس نقطه $normalized اضافه شد.", "Sample $sampleId was added to the draft for point $normalized.")
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(), enabled = pointNumbers.isNotEmpty()
                ) { Text(tr("افزودن نمونه به پیش‌نویس نقطه")) }
                if (message.isNotBlank()) Text(message, color = SampleGreen, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Text(tr("سوابق ثبت‌شده"), color = SampleGreen, fontWeight = FontWeight.SemiBold)
            }
            items(records.asReversed()) { record ->
                Card(colors = CardDefaults.cardColors(containerColor = SampleCard), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.fillMaxWidth().padding(12.dp)) {
                        Text(tr("نقطه ${record.waypointNo}  |  Sample ID: ${record.sampleId}", "Point ${record.waypointNo}  |  Sample ID: ${record.sampleId}"), color = SampleGreen, fontWeight = FontWeight.Bold)
                        Text("Anlz_Typ: ${record.analysisType}  |  Prop_BH/TR: ${record.property}", color = SampleText)
                        Text("Pic_Num: ${record.picNum}", color = SampleText)
                        if (record.description.isNotBlank()) {
                            Spacer(Modifier.height(4.dp))
                            Text(record.description, color = SampleText)
                        }
                    }
                }
            }
        }
    }
}
