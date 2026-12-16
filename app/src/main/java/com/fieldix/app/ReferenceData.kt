package com.fieldix.app

import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.util.zip.GZIPInputStream

internal data class ReferenceOption(val name: String, val abbreviation: String)

internal object FieldixReferenceData {
    private const val compressed = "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"
    private val data: JSONObject by lazy {
        val bytes = Base64.decode(compressed, Base64.DEFAULT)
        val json = GZIPInputStream(ByteArrayInputStream(bytes)).bufferedReader(Charsets.UTF_8).use { it.readText() }
        JSONObject(json)
    }

    @Volatile private var imported: Map<String, List<ReferenceOption>>? = null

    fun setImported(values: Map<String, List<ReferenceOption>>?) {
        if (values == null) return
        imported = imported.orEmpty() + values
    }

    fun get(key: String): List<ReferenceOption> {
        imported?.get(key)?.takeIf { it.isNotEmpty() }?.let { return it }
        val legacyKey = when (key) {
            "alterationWeak", "alterationModerate", "alterationStrong" -> "alteration"
            "typeFault" -> "structure"
            else -> key
        }
        imported?.get(legacyKey)?.takeIf { it.isNotEmpty() }?.let { legacy ->
            return if (key == "typeFault") legacy.filter { it.name.contains("fault", true) } else legacy
        }
        val array = data.optJSONArray(legacyKey) ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                add(ReferenceOption(item.getString("name"), item.getString("abbr")))
            }
        }
    }
}
