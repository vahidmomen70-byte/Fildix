package com.fieldix.app

import android.content.Context
import android.net.Uri
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

internal object XlsxReferenceImporter {
    private const val LEGACY_FILE_NAME = "fieldix_reference.xlsx"
    private val listKeys = listOf("rock", "color", "colorModifier", "mineral", "alterationWeak", "alterationModerate", "alterationStrong", "structure", "typeFault")
    private const val REL_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    data class Result(val fileName: String, val values: Map<String, List<ReferenceOption>>)

    fun importList(context: Context, uri: Uri, listKey: String): Result {
        require(listKey in listKeys) { tr("نوع فهرست انتخاب‌شده معتبر نیست.") }
        val temp = File(context.cacheDir, "reference_import_" + listKey + ".xlsx")
        context.contentResolver.openInputStream(uri).use { input ->
            requireNotNull(input) { tr("امکان خواندن فایل انتخاب‌شده وجود ندارد.") }
            FileOutputStream(temp).use { output -> input.copyTo(output) }
        }
        try {
            val sourceKey = sourceKeyFor(listKey)
            val parsed = parse(temp, sourceKey)
            var options = parsed[sourceKey].orEmpty()
            if (listKey == "typeFault") options = options.filter { it.name.contains("fault", true) }
            require(options.isNotEmpty()) { tr("فهرست مربوط به این بخش در فایل پیدا نشد. نام شیت و ستون‌های فایل را بررسی کن.") }
            val target = File(context.filesDir, "fieldix_reference_" + listKey + ".xlsx")
            temp.copyTo(target, overwrite = true)
            return Result(target.name, mapOf(listKey to options))
        } finally { temp.delete() }
    }

    fun loadSaved(context: Context): Map<String, List<ReferenceOption>>? {
        val result = linkedMapOf<String, List<ReferenceOption>>()
        val legacy = File(context.filesDir, LEGACY_FILE_NAME)
        if (legacy.exists() && legacy.length() > 0L) runCatching { result.putAll(parse(legacy)) }
        listKeys.forEach { key ->
            val file = File(context.filesDir, "fieldix_reference_" + key + ".xlsx")
            if (file.exists() && file.length() > 0L) {
                val sourceKey = sourceKeyFor(key)
                runCatching {
                    var options = parse(file, sourceKey)[sourceKey].orEmpty()
                    if (key == "typeFault") options = options.filter { it.name.contains("fault", true) }
                    if (options.isNotEmpty()) result[key] = options
                }
            }
        }
        return result.takeIf { it.isNotEmpty() }
    }
    private fun sourceKeyFor(listKey: String): String = when (listKey) {
        "alterationWeak", "alterationModerate", "alterationStrong" -> "alteration"
        "typeFault" -> "structure"
        else -> listKey
    }

    private fun parse(file: File, fallbackKey: String? = null): Map<String, List<ReferenceOption>> {
        val entries = linkedMapOf<String, ByteArray>()
        ZipInputStream(FileInputStream(file)).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                if (!entry.isDirectory) entries[entry.name] = zip.readBytes()
                zip.closeEntry()
            }
        }
        val workbook = entries["xl/workbook.xml"] ?: error(tr("ساختار فایل XLSX معتبر نیست."))
        val rels = entries["xl/_rels/workbook.xml.rels"] ?: error(tr("فهرست شیت‌های Excel پیدا نشد."))
        val relationships = linkedMapOf<String, String>()
        xml(rels) { parser ->
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "Relationship") {
                val id = parser.getAttributeValue(null, "Id")
                val target = parser.getAttributeValue(null, "Target")
                if (!id.isNullOrBlank() && !target.isNullOrBlank()) relationships[id] = normalizeTarget(target)
            }
        }
        val sheets = mutableListOf<Pair<String, String>>()
        xml(workbook) { parser ->
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "sheet") {
                val name = parser.getAttributeValue(null, "name") ?: return@xml
                val id = parser.getAttributeValue(REL_NS, "id")
                    ?: parser.getAttributeValue(null, "r:id")
                    ?: return@xml
                relationships[id]?.let { sheets += name to it }
            }
        }
        val shared = entries["xl/sharedStrings.xml"]?.let(::readSharedStrings).orEmpty()
        val result = linkedMapOf<String, List<ReferenceOption>>()
        for ((sheetName, path) in sheets) {
            val key = keyForSheet(sheetName) ?: if (sheets.size == 1) fallbackKey else null
            if (key == null) continue
            val bytes = entries[path] ?: continue
            val rows = readRows(bytes, shared)
            val options = if (key == "alteration") {
                buildList {
                    rows.forEach { row ->
                        addOption(this, row[1].orEmpty(), row[2].orEmpty())
                        addOption(this, row[3].orEmpty(), row[4].orEmpty())
                    }
                }
            } else {
                optionsFromRows(rows)
            }
            if (options.isNotEmpty()) result[key] = (result[key].orEmpty() + options).distinctBy {
                (it.name + "|" + it.abbreviation).lowercase(Locale.ROOT)
            }
        }
        return result
    }

    private fun keyForSheet(name: String): String? {
        val n = name.lowercase(Locale.ROOT).filter { it.isLetterOrDigit() }
        return when (n) {
            "rock", "lithology" -> "rock"
            "color", "colour" -> "color"
            "colormodifier", "colourmodifier" -> "colorModifier"
            "alteration", "alt" -> "alteration"
            "mineral", "minerals" -> "mineral"
            "structuretype", "structure", "structural" -> "structure"
            "minoccurrence", "mineraloccurrence", "occurrence" -> "minOccurrence"
            else -> null
        }
    }

    private fun optionsFromRows(rows: List<Map<Int, String>>): List<ReferenceOption> {
        if (rows.isEmpty()) return emptyList()
        var nameCol = 0
        var abbrCol = 1
        var firstDataRow = 0
        for (i in 0 until minOf(5, rows.size)) {
            val headers = rows[i]
            val name = headers.entries.firstOrNull { (_, value) ->
                val h = value.lowercase(Locale.ROOT)
                h.contains("name") || h.contains("description") || h == "type" || h.contains("lithology")
            }?.key
            val abbr = headers.entries.firstOrNull { (_, value) ->
                val h = value.lowercase(Locale.ROOT)
                h.contains("abbr") || h == "code" || h.contains("short")
            }?.key
            if (name != null && abbr != null) {
                nameCol = name
                abbrCol = abbr
                firstDataRow = i + 1
                break
            }
        }
        val output = mutableListOf<ReferenceOption>()
        rows.drop(firstDataRow).forEach { row ->
            addOption(output, row[nameCol].orEmpty(), row[abbrCol].orEmpty())
        }
        if (output.isEmpty() && firstDataRow == 0) {
            rows.forEach { row ->
                val cells = row.entries.filter { it.value.isNotBlank() }.sortedBy { it.key }
                if (cells.size >= 2) addOption(output, cells[0].value, cells[1].value)
            }
        }
        return output.distinctBy { (it.name + "|" + it.abbreviation).lowercase(Locale.ROOT) }
    }

    private fun addOption(target: MutableList<ReferenceOption>, name: String, abbreviation: String) {
        val n = name.trim()
        val a = abbreviation.trim()
        if (n.isNotEmpty() && a.isNotEmpty() &&
            !n.equals("name", true) && !a.contains("abbr", true) &&
            !a.equals("code", true)
        ) target += ReferenceOption(n, a)
    }

    private fun readSharedStrings(bytes: ByteArray): List<String> {
        val values = mutableListOf<String>()
        xml(bytes) { parser ->
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "si") {
                val text = StringBuilder()
                while (true) {
                    val event = parser.next()
                    if (event == XmlPullParser.END_TAG && parser.name == "si") break
                    if (event == XmlPullParser.START_TAG && parser.name == "t") text.append(parser.nextText())
                }
                values += text.toString()
            }
        }
        return values
    }

    private fun readRows(bytes: ByteArray, shared: List<String>): List<Map<Int, String>> {
        val rows = mutableListOf<Map<Int, String>>()
        xml(bytes) { parser ->
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "row") {
                val row = linkedMapOf<Int, String>()
                var rowDepth = 1
                while (rowDepth > 0) {
                    when (parser.next()) {
                        XmlPullParser.START_TAG -> {
                            if (parser.name == "row") rowDepth++
                            if (parser.name == "c") {
                                val cellRef = parser.getAttributeValue(null, "r").orEmpty()
                                val type = parser.getAttributeValue(null, "t").orEmpty()
                                val column = columnIndex(cellRef)
                                var raw = ""
                                while (true) {
                                    val cellEvent = parser.next()
                                    if (cellEvent == XmlPullParser.END_TAG && parser.name == "c") break
                                    if (cellEvent == XmlPullParser.START_TAG && (parser.name == "v" || parser.name == "t")) {
                                        raw += parser.nextText()
                                    }
                                }
                                val value = if (type == "s") shared.getOrNull(raw.toIntOrNull() ?: -1).orEmpty() else raw
                                if (column >= 0 && value.isNotBlank()) row[column] = value
                            }
                        }
                        XmlPullParser.END_TAG -> if (parser.name == "row") rowDepth--
                    }
                }
                rows += row
            }
        }
        return rows
    }

    private fun columnIndex(reference: String): Int {
        val letters = reference.takeWhile { it.isLetter() }.uppercase(Locale.ROOT)
        if (letters.isEmpty()) return -1
        var result = 0
        letters.forEach { result = result * 26 + (it - 'A' + 1) }
        return result - 1
    }

    private fun normalizeTarget(target: String): String {
        val base = when {
            target.startsWith("/") -> target.trimStart('/')
            target.startsWith("xl/") -> target
            else -> "xl/" + target
        }
        val parts = mutableListOf<String>()
        base.replace('\\', '/').split('/').forEach { part ->
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isNotEmpty()) parts.removeAt(parts.lastIndex)
                else -> parts += part
            }
        }
        return parts.joinToString("/")
    }

    private inline fun xml(bytes: ByteArray, action: (XmlPullParser) -> Unit) {
        val parser = Xml.newPullParser()
        parser.setInput(bytes.inputStream(), "UTF-8")
        while (parser.next() != XmlPullParser.END_DOCUMENT) action(parser)
    }
}
