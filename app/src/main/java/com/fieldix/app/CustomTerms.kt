package com.fieldix.app

import android.content.Context
import org.json.JSONArray

private const val CUSTOM_TERMS_PREFS = "fieldix_custom_terms"

/** Terms the geologist adds to a reference list. They are stored per list label on this phone only. */
internal object CustomTerms {
    private fun prefs(context: Context) = context.getSharedPreferences(CUSTOM_TERMS_PREFS, Context.MODE_PRIVATE)

    fun list(context: Context, key: String): List<String> {
        val raw = prefs(context).getString(key, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            List(array.length()) { array.getString(it) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun add(context: Context, key: String, term: String) {
        val clean = term.trim()
        if (clean.isEmpty()) return
        val current = list(context, key)
        if (current.any { it.equals(clean, ignoreCase = true) }) return
        val array = JSONArray()
        (current + clean).forEach { array.put(it) }
        prefs(context).edit().putString(key, array.toString()).apply()
    }

    fun remove(context: Context, key: String, term: String) {
        val array = JSONArray()
        list(context, key).filterNot { it.equals(term, ignoreCase = true) }.forEach { array.put(it) }
        prefs(context).edit().putString(key, array.toString()).apply()
    }

    /** Labels of all lists that have at least one saved term. */
    fun allLabels(context: Context): List<String> =
        prefs(context).all.keys.filterNot { it.startsWith("only_new_") }.filter { list(context, it).isNotEmpty() }.sorted()

    // A single app-wide filter; legacy per-list flags are no longer used.
    private const val ONLY_NEW_ALL = "only_new_all"

    fun onlyNew(context: Context): Boolean = prefs(context).getBoolean(ONLY_NEW_ALL, false)

    fun setOnlyNew(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(ONLY_NEW_ALL, enabled).apply()
    }
}
