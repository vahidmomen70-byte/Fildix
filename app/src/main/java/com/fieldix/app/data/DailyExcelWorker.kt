package com.fieldix.app.data

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fieldix.app.todayJalali
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

/**
 * Saves the FIELDIX table to Downloads/FIELDIX once a day.
 * Today's file is replaced, so there is only one file per day.
 */
class DailyExcelWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val projectLabel = ProjectStore.active(applicationContext).let { if (it.id == ProjectStore.DEFAULT_ID) "اصلی" else it.name }
            val safeLabel = projectLabel.replace(Regex("[\\\\/:*?\"<>|]"), "_")
            val fileName = "FIELDIX_" + safeLabel + "_" + todayJalali().replace('/', '-') + ".xls"
            val dao = FieldixDatabase.getInstance(applicationContext).fieldixDao()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                saveWithMediaStore(fileName, dao)
            } else {
                saveToPublicFolder(fileName, dao)
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    private suspend fun saveWithMediaStore(fileName: String, dao: FieldixDao) {
        val resolver = applicationContext.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val relativePath = Environment.DIRECTORY_DOWNLOADS + "/FIELDIX/"

        // Remove today's file from an earlier run so the name stays unique.
        resolver.delete(
            collection,
            "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
            arrayOf(fileName, "%FIELDIX%")
        )

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/vnd.ms-excel")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: throw IllegalStateException("cannot create file")
        try {
            val output = resolver.openOutputStream(uri) ?: throw IllegalStateException("cannot open file")
            output.use { writeFieldixXls(it, dao) }
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, done, null, null)
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun saveToPublicFolder(fileName: String, dao: FieldixDao) {
        val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "FIELDIX")
        folder.mkdirs()
        FileOutputStream(File(folder, fileName)).use { writeFieldixXls(it, dao) }
    }

    companion object {
        private const val WORK_NAME = "daily_excel"

        /** Queues the daily save. Existing schedules are kept, so calling this on every start is safe. */
        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyExcelWorker>(1, TimeUnit.DAYS).build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
