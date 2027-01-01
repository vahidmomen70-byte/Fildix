package com.fieldix.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class FieldProject(val id: String, val name: String)

/**
 * Each project has its own database file, so point numbers start from 1 in every project.
 * The original database stays as the default project, so existing data is not moved.
 */
object ProjectStore {
    const val DEFAULT_ID = "default"
    private const val PREFS = "fieldix_projects"
    private const val KEY_LIST = "list"
    private const val KEY_ACTIVE = "active"
    private const val KEY_PENDING_DELETIONS = "pending_deletions"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun savedProjects(context: Context): List<FieldProject> {
        val raw = prefs(context).getString(KEY_LIST, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            List(array.length()) {
                val item = array.getJSONObject(it)
                FieldProject(item.getString("id"), item.getString("name"))
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** The default project first, then the projects the user created. */
    fun all(context: Context): List<FieldProject> =
        listOf(FieldProject(DEFAULT_ID, "")) + savedProjects(context)

    fun activeId(context: Context): String = prefs(context).getString(KEY_ACTIVE, DEFAULT_ID) ?: DEFAULT_ID

    fun active(context: Context): FieldProject {
        val id = activeId(context)
        return all(context).firstOrNull { it.id == id } ?: all(context).first()
    }

    /** Database file name of a project. The default project keeps the original file. */
    fun dbName(id: String): String = if (id == DEFAULT_ID) "fieldix_local.db" else "fieldix_project_$id.db"

    /** Preference key of the next point number. Each project has its own counter. */
    fun nextKey(id: String): String = if (id == DEFAULT_ID) "next_wpt" else "next_wpt_$id"

    @Synchronized
    fun setActive(context: Context, id: String) {
        if (id == DEFAULT_ID || savedProjects(context).any { it.id == id }) {
            prefs(context).edit().putString(KEY_ACTIVE, id).apply()
        }
    }

    /**
     * Remove a user-created project and queue its database for deletion.
     * Active project changes and the deletion queue are saved together.
     */
    @Synchronized
    fun delete(context: Context, id: String): Boolean {
        if (id == DEFAULT_ID) return false
        val current = savedProjects(context)
        if (current.none { it.id == id }) return false
        val array = JSONArray()
        current.filterNot { it.id == id }.forEach {
            array.put(JSONObject().put("id", it.id).put("name", it.name))
        }
        val pending = pendingDeletions(context) + id
        val editor = prefs(context).edit()
            .putString(KEY_LIST, array.toString())
            .putStringSet(KEY_PENDING_DELETIONS, pending)
        if (activeId(context) == id) editor.putString(KEY_ACTIVE, DEFAULT_ID)
        editor.apply()
        context.getSharedPreferences("fieldix_local_data", Context.MODE_PRIVATE)
            .edit().remove(nextKey(id)).apply()
        return true
    }

    @Synchronized
    fun pendingDeletions(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_PENDING_DELETIONS, emptySet()).orEmpty().toSet()

    @Synchronized
    fun finishDeletion(context: Context, id: String) {
        prefs(context).edit()
            .putStringSet(KEY_PENDING_DELETIONS, pendingDeletions(context) - id).apply()
    }

    @Synchronized
    fun create(context: Context, name: String): FieldProject {
        val project = FieldProject(UUID.randomUUID().toString().replace("-", "").take(12), name.trim())
        val array = JSONArray()
        (savedProjects(context) + project).forEach {
            array.put(JSONObject().put("id", it.id).put("name", it.name))
        }
        prefs(context).edit().putString(KEY_LIST, array.toString()).putString(KEY_ACTIVE, project.id).apply()
        return project
    }
}
