package com.example.voice

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import android.util.Log
import com.example.model.AppSettings
import com.example.model.RobotGender
import com.example.model.UserGender
import java.util.Locale

sealed interface InstantCommandResult {
    data class WakeWordTriggered(val replyText: String) : InstantCommandResult
    data class TorchToggled(val turnOn: Boolean, val replyText: String) : InstantCommandResult
    data class MicCommand(val openMic: Boolean, val replyText: String) : InstantCommandResult
    data class OverlayCommand(val show: Boolean, val fly: Boolean, val replyText: String) : InstantCommandResult
    data class WeatherCommand(val replyText: String) : InstantCommandResult
    data object None : InstantCommandResult
}

object DeviceCommandParser {
    private fun normalizeArabic(input: String): String = input
        .trim()
        .lowercase(Locale.ROOT)
        .replace('أ', 'ا')
        .replace('إ', 'ا')
        .replace('آ', 'ا')
        .replace('ة', 'ه')
        .replace('ى', 'ي')

    fun parse(rawInput: String, settings: AppSettings): InstantCommandResult {
        val text = normalizeArabic(rawInput)
        val robotNorm = normalizeArabic(settings.robotName)
        val isArabic = settings.useArabicUi

        // 1. Wake-word detection: "أوكي يا آية" or "أوكي يا <robotName>" or "ok <robotName>"
        if (settings.wakeWordEnabled) {
            val wakePatterns = listOf(
                "اوكي يا $robotNorm",
                "اوكي $robotNorm",
                "يا $robotNorm",
                "ok $robotNorm",
                "hey $robotNorm",
                "اوكي يا ايه",
                "اوكي ايه"
            )
            if (wakePatterns.any { text == it || text.startsWith("$it ") || (text.contains(it) && text.length <= it.length + 6) }) {
                val reply = when {
                    !isArabic && settings.userGender == UserGender.MALE -> "Yes sir, I'm listening!"
                    !isArabic && settings.userGender == UserGender.FEMALE -> "Yes miss, I'm listening!"
                    settings.userGender == UserGender.MALE -> "نعم أستاذ، تفضل شنو تحتاج؟"
                    else -> "نعم يا فتاة، نعم أستاذة، تفضلي شنو تحتاجين؟"
                }
                return InstantCommandResult.WakeWordTriggered(reply)
            }
        }

        // 2. Flashlight ON / OFF
        val hasFlashWord = text.contains("فلاش") || text.contains("ضوء") || text.contains("ضوه") ||
            text.contains("flash") || text.contains("torch") || text.contains("light")
        if (hasFlashWord) {
            if (text.contains("شغل") || text.contains("افتح") || text.contains("on") || text.contains("enable")) {
                val msg = if (isArabic) "تدلل، شغلت ضوء الفلاش فوراً." else "Turned the flashlight on."
                return InstantCommandResult.TorchToggled(true, msg)
            }
            if (text.contains("طفي") || text.contains("اطفي") || text.contains("سد") || text.contains("off") || text.contains("disable")) {
                val msg = if (isArabic) "تم، طفيت ضوء الفلاش." else "Turned the flashlight off."
                return InstantCommandResult.TorchToggled(false, msg)
            }
        }

        // 3. Mic open / close
        val hasMicWord = text.contains("مايك") || text.contains("ميكروفون") || text.contains("mic")
        if (hasMicWord) {
            if (text.contains("افتح") || text.contains("شغل") || text.contains("open") || text.contains("start")) {
                val msg = if (isArabic) "المايك مفتوح، تفضل احجي." else "Microphone is open, go ahead."
                return InstantCommandResult.MicCommand(true, msg)
            }
            if (text.contains("سد") || text.contains("طفي") || text.contains("اغلق") || text.contains("close") || text.contains("stop")) {
                val msg = if (isArabic) "تم إغلاق المايك." else "Microphone closed."
                return InstantCommandResult.MicCommand(false, msg)
            }
        }

        // 4. Floating character on screen
        val hasFloatingWord = text.contains("عائم") || text.contains("بالشاشه") || text.contains("شخصيه") ||
            text.contains("طير") || text.contains("overlay") || text.contains("floating")
        if (hasFloatingWord) {
            if (text.contains("اخفي") || text.contains("نزل") || text.contains("طفي") || text.contains("hide") || text.contains("close")) {
                val msg = if (isArabic) "تم إخفاء الشخصية العائمة من الشاشة." else "Floating companion hidden."
                return InstantCommandResult.OverlayCommand(show = false, fly = false, replyText = msg)
            }
            if (text.contains("طير") || text.contains("حرك") || text.contains("fly")) {
                val msg = if (isArabic) "هسه خليتها تطير وتتحرك على الشاشة!" else "Flying companion activated!"
                return InstantCommandResult.OverlayCommand(show = true, fly = true, replyText = msg)
            }
            if (text.contains("شغل") || text.contains("طلع") || text.contains("اظهر") || text.contains("show")) {
                val msg = if (isArabic) "ظهرت الشخصية العائمة على الشاشة." else "Floating companion is now on screen."
                return InstantCommandResult.OverlayCommand(show = true, fly = false, replyText = msg)
            }
        }

        // 5. Quick weather command
        if (text == "الطقس" || text == "شنو الجو" || text == "حالة الطقس" || text == "weather") {
            val msg = if (isArabic) "جاري جلب حالة الطقس المباشرة..." else "Fetching live weather..."
            return InstantCommandResult.WeatherCommand(msg)
        }

        return InstantCommandResult.None
    }
}

class FlashlightController(private val context: Context) {
    fun setTorch(enabled: Boolean): Result<Boolean> {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return Result.failure(IllegalStateException("لا يوجد فلاش مدعوم على هذا الجهاز."))
            cameraManager.setTorchMode(cameraId, enabled)
            Result.success(enabled)
        } catch (e: SecurityException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class AyaVoiceEngine(context: Context) {
    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null

    init {
        tts = try {
            TextToSpeech(appContext) { status ->
                ttsReady = (status == TextToSpeech.SUCCESS)
            }
        } catch (e: Exception) {
            Log.w("AyaVoiceEngine", "TTS initialization skipped: ${e.message}")
            null
        }
    }

    fun speak(text: String, settings: AppSettings) {
        val engine = tts ?: return
        if (!ttsReady || text.isBlank()) return

        val locale = if (settings.dialect.name == "ENGLISH" || isMostlyEnglish(text)) {
            Locale.US
        } else {
            Locale("ar", "IQ")
        }
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale("ar"))
        }

        selectGenderVoice(engine, locale, settings.robotGender)

        val effectivePitch = if (settings.robotGender == RobotGender.MALE) {
            (settings.speechPitch - 0.18f).coerceIn(0.65f, 1.35f)
        } else {
            settings.speechPitch.coerceIn(0.75f, 1.5f)
        }
        engine.setPitch(effectivePitch)
        engine.setSpeechRate(settings.speechRate.coerceIn(0.6f, 1.8f))

        val cleanText = text.replace("*", "").replace("#", "").take(2500)
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, "aya_tts_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        tts?.stop()
    }

    private fun selectGenderVoice(engine: TextToSpeech, targetLocale: Locale, gender: RobotGender) {
        try {
            val voices: Set<Voice> = engine.voices ?: return
            val matchingLocale = voices.filter { v ->
                v.locale.language == targetLocale.language && !v.isNetworkConnectionRequired
            }.ifEmpty {
                voices.filter { it.locale.language == targetLocale.language }
            }
            if (matchingLocale.isEmpty()) return

            val keywords = if (gender == RobotGender.MALE) {
                listOf("male", "man", "boy", "m-", "-m", "ard", "wavenet-b", "wavenet-d", "network-b", "network-d")
            } else {
                listOf("female", "woman", "girl", "f-", "-f", "wavenet-a", "wavenet-c", "network-a", "network-c")
            }
            val best = matchingLocale.firstOrNull { voice ->
                val name = voice.name.lowercase(Locale.ROOT)
                keywords.any { kw -> name.contains(kw) }
            } ?: matchingLocale.first()
            engine.voice = best
        } catch (e: Exception) {
            Log.w("AyaVoiceEngine", "Voice selection fallback: ${e.message}")
        }
    }

    fun startListening(
        useArabic: Boolean,
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError(if (useArabic) "التعرف الصوتي غير متوفر على هذا الجهاز." else "Speech recognition unavailable.")
            return
        }
        stopListening()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> if (useArabic) "لم أسمع كلاماً واضحاً، حاول مرة ثانية." else "No speech matched."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> if (useArabic) "يرجى منح إذن المايكروفون." else "Microphone permission required."
                    else -> if (useArabic) "توقف الاستماع ($error)" else "Speech error ($error)"
                }
                onError(msg)
            }

            override fun onResults(results: Bundle?) {
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty()
                if (text.isNotBlank()) onFinal(text)
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull().orEmpty()
                if (text.isNotBlank()) onPartial(text)
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (useArabic) "ar-IQ" else "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        recognizer.startListening(intent)
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    fun shutdown() {
        stopListening()
        tts?.stop()
        tts?.shutdown()
    }

    private fun isMostlyEnglish(text: String): Boolean {
        val latin = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        val arabic = text.count { it in '\u0600'..'\u06FF' }
        return latin > arabic
    }
}
