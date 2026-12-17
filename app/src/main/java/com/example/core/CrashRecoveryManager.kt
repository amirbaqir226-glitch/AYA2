package com.example.core

import android.content.Context
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.PrintWriter
import java.io.StringWriter
import java.util.concurrent.TimeUnit

data class CrashReport(
    val timestamp: Long,
    val summary: String,
    val stackTrace: String
)

data class UpdateCheckResult(
    val isChecking: Boolean = false,
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val statusMessage: String = "",
    val hasUpdate: Boolean = false,
    val remoteVersion: String? = null,
    val releaseNotes: String? = null,
    val error: String? = null
)

object CrashRecoveryManager {
    private const val PREFS_NAME = "aya_crash_recovery"
    private const val KEY_CRASH_TIME = "crash_time"
    private const val KEY_CRASH_SUMMARY = "crash_summary"
    private const val KEY_CRASH_STACK = "crash_stack"
    private const val TAG = "CrashRecovery"

    @Volatile
    private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val stack = sw.toString().take(3500)
                val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                prefs.edit()
                    .putLong(KEY_CRASH_TIME, System.currentTimeMillis())
                    .putString(KEY_CRASH_SUMMARY, throwable.message ?: throwable::class.java.simpleName)
                    .putString(KEY_CRASH_STACK, stack)
                    .commit()
                Log.e(TAG, "Recorded crash for recovery on thread ${thread.name}", throwable)
            } catch (_: Exception) {
            } finally {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }
    }

    fun getPendingCrashReport(context: Context): CrashReport? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val time = prefs.getLong(KEY_CRASH_TIME, 0L)
        if (time == 0L) return null
        val summary = prefs.getString(KEY_CRASH_SUMMARY, "Unknown error").orEmpty()
        val stack = prefs.getString(KEY_CRASH_STACK, "").orEmpty()
        return CrashReport(time, summary, stack)
    }

    fun clearCrashReport(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }
}

class UpdateCheckManager(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()
) {
    suspend fun checkForUpdates(manifestUrl: String, isArabic: Boolean): UpdateCheckResult =
        withContext(Dispatchers.IO) {
            val trimmed = manifestUrl.trim()
            if (trimmed.isBlank()) {
                return@withContext UpdateCheckResult(
                    currentVersion = BuildConfig.VERSION_NAME,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    statusMessage = if (isArabic) {
                        "النسخة الحالية (${BuildConfig.VERSION_NAME}) تعمل بشكل مستقر ومحدّثة محلياً."
                    } else {
                        "Current build (${BuildConfig.VERSION_NAME}) is healthy and up to date."
                    },
                    hasUpdate = false
                )
            }
            try {
                val request = Request.Builder().url(trimmed).get().build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext UpdateCheckResult(
                            error = if (isArabic) "تعذر التحقق من التحديث (${response.code})" else "Update check failed (${response.code})"
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    val json = JSONObject(body)
                    val remoteCode = json.optInt("versionCode", BuildConfig.VERSION_CODE)
                    val remoteName = json.optString("versionName", BuildConfig.VERSION_NAME)
                    val notes = json.optString("notes", "")
                    val hasUpdate = remoteCode > BuildConfig.VERSION_CODE
                    UpdateCheckResult(
                        currentVersion = BuildConfig.VERSION_NAME,
                        currentVersionCode = BuildConfig.VERSION_CODE,
                        hasUpdate = hasUpdate,
                        remoteVersion = remoteName,
                        releaseNotes = notes,
                        statusMessage = if (hasUpdate) {
                            if (isArabic) "يتوفر تحديث جديد: $remoteName" else "New update available: $remoteName"
                        } else {
                            if (isArabic) "أنت تستخدم أحدث إصدار ($remoteName)" else "You are on the latest version ($remoteName)"
                        }
                    )
                }
            } catch (e: Exception) {
                UpdateCheckResult(
                    error = if (isArabic) "خطأ بالاتصال أثناء فحص التحديث: ${e.localizedMessage}" else "Update check error: ${e.localizedMessage}"
                )
            }
        }
}
