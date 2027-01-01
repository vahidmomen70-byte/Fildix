package com.fieldix.app.data

import com.fieldix.app.tr

import android.content.Context
import android.net.Uri
import java.io.OutputStream
import jxl.Workbook
import jxl.WorkbookSettings
import jxl.write.Label
import jxl.write.Number as ExcelNumber
import jxl.write.NumberFormat
import jxl.write.WritableCellFormat
import jxl.write.WritableSheet
import jxl.write.WritableWorkbook

/**
 * Exports the unified FIELDIX table: one worksheet and one row per WPT_NO.
 * Reference-controlled fields are exported using their abbreviations.
 */
suspend fun exportFieldixXls(context: Context, dao: FieldixDao, destination: Uri) {
    val output = context.contentResolver.openOutputStream(destination)
        ?: throw IllegalStateException(tr("امکان ایجاد فایل خروجی وجود ندارد."))
    try {
        writeFieldixXls(output, dao)
    } finally {
        output.close()
    }
}

/** Writes the FIELDIX workbook to [output]. The caller owns and closes the stream. */
suspend fun writeFieldixXls(output: OutputStream, dao: FieldixDao) {
    var workbook: WritableWorkbook? = null
    try {
        val settings = WorkbookSettings().apply { setEncoding("UTF-8") }
        workbook = Workbook.createWorkbook(output, settings)
        val records = dao.getAllFieldPoints()
        val sheet = workbook.createSheet("FIELDIX", 0)
        val headers = listOf(
            "FID", "Id", "WPT_NO", "Date", "Geologist", "Profile_No", "X_UTM", "Y_UTM", "Z_UTM",
            "Lithology", "colour", "colour Modifier", "Contact",
            "Mineral", "Alt Weak", "Alt Moderate", "Alt Strong",
            "Structur", "Azimut_lay", "Dip", "DDirection", "Length", "Thickness",
            "Type_Fault", "Azim_Fault", "Dip_Fault", "Dddirection_Fault", "Rake",
            "Anlz", "Anlz_Typ", "Prop_BH/TR", "Pic_Num", "Describe", "Old_Works",
            "Drill_Name", "Drill_Azimuth", "Drill_Dip", "Drill_Depth_Proposed",
        )
        headers.forEachIndexed { columnIndex, title ->
            sheet.addCell(Label(columnIndex, 0, title))
        }
        val formats = mutableMapOf<String, WritableCellFormat>()
        records.forEachIndexed { index, row ->
            writeRow(sheet, index + 1, headers, formats, listOf(
                row.fid, row.id.toString(), row.wptNo, row.date, row.geologist, row.profileNo,
                row.xUtm, row.yUtm, row.zUtm,
                row.lithology, row.colour, row.colourModifier, row.contact,
                row.mineral, row.weak, row.moderate, row.strong,
                row.structure, row.azimuth, row.dip, row.dipDirection, row.length, row.thickness,
                row.typeFault, row.faultAzimuth, row.faultDip, row.faultDipDirection, row.rake,
                row.anlz, row.anlzTyp, row.propBhTr, row.picNum, row.description, if (row.oldWorks) "Yes" else "No",
                row.drillName, row.drillAzimuth, row.drillDip, row.drillDepth,
            ))
        }
        workbook.write()
    } finally {
        workbook?.close()
    }
}

/** Numeric fields only; dates, rock/mineral abbreviations, sample codes and descriptions stay text. */
private val numericColumns = setOf(
    "FID", "Id", "WPT_NO", "Profile_No", "X_UTM", "Y_UTM", "Z_UTM",
    "Azimut_lay", "Dip", "DDirection", "Length", "Thickness",
    "Azim_Fault", "Dip_Fault", "Dddirection_Fault", "Rake", "Pic_Num",
    "Drill_Azimuth", "Drill_Dip", "Drill_Depth_Proposed"
)

private val decimalPattern = Regex("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)")

private fun writeRow(
    sheet: WritableSheet,
    rowIndex: Int,
    headers: List<String>,
    formats: MutableMap<String, WritableCellFormat>,
    values: List<String>
) {
    require(headers.size == values.size)
    values.forEachIndexed { columnIndex, value ->
        if (value.isBlank()) return@forEachIndexed
        val normalized = value.trim().map { ch ->
            when (ch) {
                ',', '٫' -> '.'
                '−' -> '-'
                else -> ch.digitToIntOrNull()?.let { ('0'.code + it).toChar() } ?: ch
            }
        }.joinToString("")
        // Excel stores at most 15 significant decimal digits; preserve unusually long legacy values as text.
        val digits = normalized.filter { it in '0'..'9' }.trimStart('0').trimEnd('0')
        val number = if (headers[columnIndex] in numericColumns &&
            decimalPattern.matches(normalized) && digits.length <= 15
        ) normalized.toDoubleOrNull()?.takeIf { it.isFinite() && (it != 0.0 || digits.isEmpty()) } else null

        if (number == null) {
            sheet.addCell(Label(columnIndex, rowIndex, value))
        } else {
            // A numeric cell can still display leading zeroes (001) and the entered decimal places (12.50).
            val unsigned = normalized.removePrefix("-").removePrefix("+")
            val whole = unsigned.substringBefore('.')
            val fraction = unsigned.substringAfter('.', "")
            val leadingZeroes = whole.length > 1 && whole.startsWith('0')
            val paddedDigits = if (leadingZeroes) whole.length else 1
            val pattern = if (paddedDigits <= 15 && fraction.length <= 15 &&
                (leadingZeroes || fraction.isNotEmpty())
            ) "0".repeat(paddedDigits) + if (fraction.isNotEmpty()) "." + "0".repeat(fraction.length) else ""
            else null
            if (pattern != null) {
                val format = formats.getOrPut(pattern) { WritableCellFormat(NumberFormat(pattern)) }
                sheet.addCell(ExcelNumber(columnIndex, rowIndex, number, format))
            } else {
                sheet.addCell(ExcelNumber(columnIndex, rowIndex, number))
            }
        }
    }
}
