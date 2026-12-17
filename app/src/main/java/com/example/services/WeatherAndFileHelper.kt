package com.example.services

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.example.model.AttachmentKind
import com.example.model.AttachmentPayload
import com.example.model.WeatherSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

data class CityCoord(val nameAr: String, val nameEn: String, val lat: Double, val lon: Double)

object WeatherPresets {
    val cities = listOf(
        CityCoord("بغداد", "Baghdad", 33.3152, 44.3661),
        CityCoord("البصرة", "Basra", 30.5085, 47.7804),
        CityCoord("أربيل", "Erbil", 36.1911, 44.0092),
        CityCoord("النجف", "Najaf", 32.0000, 44.3333),
        CityCoord("دبي", "Dubai", 25.2048, 55.2708),
        CityCoord("الرياض", "Riyadh", 24.7136, 46.6753),
        CityCoord("القاهرة", "Cairo", 30.0444, 31.2357),
        CityCoord("لندن", "London", 51.5072, -0.1276)
    )
}

class WeatherService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()
) {
    suspend fun fetchWeather(lat: Double, lon: Double, cityLabel: String): Result<WeatherSnapshot> =
        withContext(Dispatchers.IO) {
            try {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,wind_speed_10m,weather_code"
                val request = Request.Builder().url(url).get().build()
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Weather HTTP ${resp.code}"))
                    }
                    val json = JSONObject(resp.body?.string().orEmpty())
                    val current = json.getJSONObject("current")
                    val temp = current.optDouble("temperature_2m", 0.0)
                    val wind = current.optDouble("wind_speed_10m", 0.0)
                    val code = current.optInt("weather_code", 0)
                    val (condAr, condEn) = mapWmoCode(code)
                    Result.success(
                        WeatherSnapshot(
                            cityName = cityLabel,
                            temperatureC = temp,
                            windSpeedKmh = wind,
                            conditionAr = condAr,
                            conditionEn = condEn
                        )
                    )
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun mapWmoCode(code: Int): Pair<String, String> = when (code) {
        0 -> "سماء صافية" to "Clear sky"
        1, 2 -> "غائم جزئياً" to "Partly cloudy"
        3 -> "غائم" to "Overcast"
        45, 48 -> "ضباب" to "Foggy"
        51, 53, 55, 61, 63, 65 -> "أمطار" to "Rain"
        71, 73, 75 -> "ثلوج" to "Snow"
        95, 96, 99 -> "عاصفة رعدية" to "Thunderstorm"
        else -> "معتدل" to "Fair"
    }
}

object FileHelper {
    suspend fun readUriAsAttachment(context: Context, uri: Uri): Result<AttachmentPayload> =
        withContext(Dispatchers.IO) {
            try {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri) ?: "application/octet-stream"
                val fileName = resolveFileName(context, uri)
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@withContext Result.failure(IllegalStateException("تعذر فتح الملف المحدد."))

                val size = bytes.size.toLong()
                val kind = when {
                    mime.startsWith("image/") -> AttachmentKind.IMAGE
                    mime.startsWith("audio/") -> AttachmentKind.AUDIO
                    mime.startsWith("text/") ||
                        mime.contains("json") ||
                        mime.contains("xml") ||
                        fileName.endsWith(".kt", true) ||
                        fileName.endsWith(".py", true) ||
                        fileName.endsWith(".js", true) ||
                        fileName.endsWith(".ts", true) ||
                        fileName.endsWith(".md", true) ||
                        fileName.endsWith(".txt", true) ||
                        fileName.endsWith(".csv", true) -> AttachmentKind.TEXT
                    else -> AttachmentKind.BINARY
                }

                val bitmap: Bitmap? = if (kind == AttachmentKind.IMAGE) {
                    decodeScaledBitmap(bytes, 1280)
                } else null

                val textContent: String? = if (kind == AttachmentKind.TEXT) {
                    bytes.toString(Charsets.UTF_8)
                } else null

                Result.success(
                    AttachmentPayload(
                        id = UUID.randomUUID().toString(),
                        name = fileName,
                        mimeType = mime,
                        kind = kind,
                        textContent = textContent,
                        bitmap = bitmap,
                        rawBytes = if (kind == AttachmentKind.AUDIO || kind == AttachmentKind.BINARY) bytes else null,
                        sizeBytes = size
                    )
                )
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun writeTextToUri(context: Context, uri: Uri, content: String): Result<Unit> {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            } ?: return Result.failure(IllegalStateException("تعذر الكتابة إلى المسار المحدد."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareExportedFile(context: Context, fileName: String, content: String): Intent {
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportsDir, fileName)
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, fileName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun exportInstalledApkToUri(context: Context, destinationUri: Uri): Result<Unit> {
        return try {
            val sourceApk = File(context.applicationInfo.sourceDir)
            if (!sourceApk.exists()) {
                return Result.failure(IllegalStateException("ملف APK غير موجود في المسار الحالي."))
            }
            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                sourceApk.inputStream().use { input ->
                    input.copyTo(out)
                }
                out.flush()
            } ?: return Result.failure(IllegalStateException("تعذر فتح مسار حفظ ملف APK."))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun buildShareApkIntent(context: Context): Result<Intent> {
        return try {
            val sourceApk = File(context.applicationInfo.sourceDir)
            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outApk = File(exportsDir, "AYA-Assistant-v${com.example.BuildConfig.VERSION_NAME}.apk")
            sourceApk.copyTo(outApk, overwrite = true)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outApk)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "AYA AI Assistant APK")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            Result.success(intent)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                val name = cursor.getString(idx)
                if (!name.isNullOrBlank()) return name
            }
        }
        return uri.lastPathSegment ?: "attachment_${System.currentTimeMillis()}"
    }

    private fun decodeScaledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }
}
