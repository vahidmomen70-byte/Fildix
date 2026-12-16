package com.fieldix.app.data

import android.content.Context
import android.net.Uri
import jxl.Workbook
import jxl.WorkbookSettings
import jxl.write.Label
import jxl.write.WritableSheet
import jxl.write.WritableWorkbook

/**
 * Exports the unified FIELDIX table: one worksheet and one row per WPT_NO.
 * Reference-controlled fields are exported using their abbreviations.
 */
suspend fun exportFieldixXls(context: Context, dao: FieldixDao, destination: Uri) {
    val output = context.contentResolver.openOutputStream(destination)
        ?: throw IllegalStateException("امکان ایجاد فایل خروجی وجود ندارد.")
    var workbook: WritableWorkbook? = null
    try {
        val settings = WorkbookSettings().apply { setEncoding("UTF-8") }
        workbook = Workbook.createWorkbook(output, settings)
        val records = dao.getAllFieldPoints()
        val sheet = workbook.createSheet("FIELDIX", 0)
        writeRow(sheet, 0, listOf(
            "WPT_NO", "Date", "Geologist", "Profile_No", "X_UTM", "Y_UTM", "Z_UTM",
            "Lithology", "colour", "colour Modifier", "Contact",
            "Mineral", "Alt_Weak", "Alt_Modrate", "Alt_Strong",
            "Structur", "Azimut_lay", "Dip", "DDirection", "Length", "Thickness",
            "Type_Fault", "Azim_Fault", "Dip_Fault", "Dddirection_Fault", "Rake",
            "Anlz", "Anlz_Typ", "Prop_BH/TR", "Pic_Num", "Describe", "Old_Works",
            "Drill_Name", "Drill_Azimuth", "Drill_Depth_Proposed", "Drill_Depth_Actual",
            "FID", "Id"
        ))
        records.forEachIndexed { index, row ->
            writeRow(sheet, index + 1, listOf(
                row.wptNo, row.date, row.geologist, row.profileNo,
                row.xUtm, row.yUtm, row.zUtm,
                row.lithology, row.colour, row.colourModifier, row.contact,
                row.mineral, row.weak, row.moderate, row.strong,
                row.structure, row.azimuth, row.dip, row.dipDirection, row.length, row.thickness,
                row.typeFault, row.faultAzimuth, row.faultDip, row.faultDipDirection, row.rake,
                row.anlz, row.anlzTyp, row.propBhTr, row.picNum, row.description, if (row.oldWorks) "Yes" else "No",
                row.drillName, row.drillAzimuth, row.drillDepth, row.drillDepthActual,
                row.fid, row.id.toString()
            ))
        }
        workbook.write()
    } finally {
        try { workbook?.close() } finally { output.close() }
    }
}

private fun writeRow(sheet: WritableSheet, rowIndex: Int, values: List<String>) {
    values.forEachIndexed { columnIndex, value ->
        sheet.addCell(Label(columnIndex, rowIndex, value))
    }
}
