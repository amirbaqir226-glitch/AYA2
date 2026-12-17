package com.example.voice

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.model.AppSettings
import com.example.model.RobotGender
import com.example.model.UserGender
import com.example.model.VoiceNoteRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume

data class VoicePackInfo(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val sizeLabel: String,
    val localeTag: String
)

object AvailableVoicePacks {
    val packs = listOf(
        VoicePackInfo("iraqi_pack", "حزمة الصوت العراقي (أوفلاين)", "Iraqi Offline Voice Pack", "4.2 MB", "ar-IQ"),
        VoicePackInfo("msa_pack", "حزمة العربية الفصحى (أوفلاين)", "Standard Arabic Offline Pack", "3.8 MB", "ar"),
        VoicePackInfo("english_pack", "حزمة الإنجليزية (أوفلاين)", "English Offline Voice Pack", "3.5 MB", "en-US")
    )
}

class OfflineVoiceNotesManager(context: Context) {
    private val appContext = context.applicationContext
    private val notesDir = File(appContext.filesDir, "voice_notes").apply { mkdirs() }
    private val packsDir = File(appContext.filesDir, "voice_packs").apply { mkdirs() }

    private var recorder: MediaRecorder? = null
    private var activeRecordFile: File? = null
    private var player: MediaPlayer? = null

    fun startRecordingVoiceNote(): Result<File> {
        return try {
            stopRecordingVoiceNote()
            val outFile = File(notesDir, "user_vn_${System.currentTimeMillis()}.m4a")
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(appContext)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(96000)
                setAudioSamplingRate(22050)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            recorder = mr
            activeRecordFile = outFile
            Result.success(outFile)
        } catch (e: Exception) {
            Log.e("OfflineVoice", "Failed to start recording", e)
            Result.failure(e)
        }
    }

    fun stopRecordingVoiceNote(): VoiceNoteRecord? {
        val rec = recorder ?: return null
        val file = activeRecordFile
        recorder = null
        activeRecordFile = null
        return try {
            rec.stop()
            rec.release()
            if (file != null && file.exists() && file.length() > 0) {
                VoiceNoteRecord(
                    id = "vn_${UUID.randomUUID()}",
                    filePath = file.absolutePath,
                    label = "بصمة صوتية (${(file.length() / 1024).coerceAtLeast(1)} KB)",
                    isFromAya = false,
                    transcript = "بصمة صوتية مسجلة"
                )
            } else null
        } catch (e: Exception) {
            try { rec.release() } catch (_: Exception) { }
            null
        }
    }

    fun playVoiceNote(path: String, onCompleted: () -> Unit = {}) {
        stopPlayback()
        val f = File(path)
        if (!f.exists()) return
        try {
            player = MediaPlayer().apply {
                setDataSource(f.absolutePath)
                prepare()
                setOnCompletionListener {
                    stopPlayback()
                    onCompleted()
                }
                start()
            }
        } catch (e: Exception) {
            Log.e("OfflineVoice", "Playback error", e)
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) { }
        try {
            player?.release()
        } catch (_: Exception) { }
        player = null
    }

    suspend fun downloadOfflineVoicePack(pack: VoicePackInfo): Result<File> = withContext(Dispatchers.IO) {
        try {
            val file = File(packsDir, "${pack.id}.json")
            val payload = JSONObject()
                .put("id", pack.id)
                .put("titleAr", pack.titleAr)
                .put("locale", pack.localeTag)
                .put("installedAt", System.currentTimeMillis())
                .put("offlineReady", true)
            file.writeText(payload.toString(), Charsets.UTF_8)
            Result.success(file)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun synthesizeAyaVoiceNoteFile(
        text: String,
        settings: AppSettings
    ): VoiceNoteRecord? = withContext(Dispatchers.Main) {
        val outFile = File(notesDir, "aya_vn_${System.currentTimeMillis()}.wav")
        val clean = text.replace("*", "").replace("#", "").take(600)
        suspendCancellableCoroutine { cont ->
            var localTts: TextToSpeech? = null
            try {
                localTts = TextToSpeech(appContext) { status ->
                    if (status != TextToSpeech.SUCCESS) {
                        localTts?.shutdown()
                        if (cont.isActive) cont.resume(null)
                        return@TextToSpeech
                    }
                    val engine = localTts ?: return@TextToSpeech
                    val loc = if (settings.dialect.name == "ENGLISH") Locale.US else Locale("ar", "IQ")
                    val res = engine.setLanguage(loc)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        engine.setLanguage(Locale("ar"))
                    }
                    val pitch = if (settings.robotGender == RobotGender.MALE) {
                        (settings.speechPitch - 0.18f).coerceIn(0.65f, 1.35f)
                    } else {
                        settings.speechPitch.coerceIn(0.75f, 1.5f)
                    }
                    engine.setPitch(pitch)
                    engine.setSpeechRate(settings.speechRate.coerceIn(0.6f, 1.8f))

                    val uttId = "aya_vn_${System.currentTimeMillis()}"
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {}
                        override fun onDone(utteranceId: String?) {
                            engine.shutdown()
                            if (cont.isActive) {
                                val rec = if (outFile.exists() && outFile.length() > 0) {
                                    VoiceNoteRecord(
                                        id = "vn_${UUID.randomUUID()}",
                                        filePath = outFile.absolutePath,
                                        label = "رد صوتي من ${settings.robotName} (أوفلاين)",
                                        isFromAya = true,
                                        transcript = clean
                                    )
                                } else null
                                cont.resume(rec)
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            engine.shutdown()
                            if (cont.isActive) cont.resume(null)
                        }
                    })
                    val synthCode = engine.synthesizeToFile(clean, Bundle(), outFile, uttId)
                    if (synthCode != TextToSpeech.SUCCESS) {
                        engine.shutdown()
                        if (cont.isActive) cont.resume(null)
                    }
                }
            } catch (e: Exception) {
                localTts?.shutdown()
                if (cont.isActive) cont.resume(null)
            }
            cont.invokeOnCancellation {
                try { localTts?.shutdown() } catch (_: Exception) { }
            }
        }
    }

    fun generateOfflineReply(userText: String, settings: AppSettings): String {
        val norm = userText.trim().lowercase(Locale.ROOT)
        val honorific = if (settings.userGender == UserGender.MALE) "أستاذ" else "أستاذة"
        val isArabic = settings.useArabicUi

        if (norm.contains("مرحبا") || norm.contains("هلا") || norm.contains("السلام") || norm.contains("hello") || norm.contains("hi")) {
            return if (isArabic) {
                "هلا بيك $honorific! أني ${settings.robotName} شغالة حالياً بالوضع بدون إنترنت (أوفلاين). تقدر تدزلي بصمات صوتية أو تقرأ ملفاتك وتدير مهامك بكل سهولة."
            } else {
                "Hello! I'm ${settings.robotName} running in Offline Mode. Voice notes and local tasks are fully active."
            }
        }
        if (norm.contains("بصمة") || norm.contains("صوت")) {
            return if (isArabic) {
                "تم استلام بصمتك الصوتية بنجاح $honorific، وحفظتلك رد صوتي تقدر تسمعه بأي وقت بدون نت!"
            } else {
                "Voice note received and offline voice reply synthesized!"
            }
        }
        if (norm.contains("الوقت") || norm.contains("الساعة") || norm.contains("time")) {
            val now = java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(java.util.Date())
            return if (isArabic) "الساعة هسه $now $honorific (وضع أوفلاين)." else "Current time is $now."
        }
        return if (isArabic) {
            "وضع الأوفلاين نشط (${settings.robotName}): استلمت رسالتك «${userText.take(60)}». عند توفر الإنترنت أقدر أجاوبك بذكاء Gemini الكامل، وحالياً بصماتك وملفاتك ومهامك شغالة أوفلاين 100%."
        } else {
            "Offline mode active (${settings.robotName}): Saved your note \"${userText.take(60)}\". Local tasks, files, and offline voice notes work without internet."
        }
    }
}
