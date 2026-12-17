package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AiProviderType
import com.example.model.AppSettings
import com.example.model.AttachmentKind
import com.example.model.AttachmentPayload
import com.example.model.DialectOption
import com.example.model.GameChoice
import com.example.model.LivingCharacter
import com.example.model.PlayableGameSession
import com.example.model.ProviderTokenEntry
import com.example.model.RobotGender
import com.example.model.TrendSkitLine
import com.example.model.UserGender
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "AyaAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

sealed interface StreamChunkEvent {
    data class Delta(val accumulatedText: String) : StreamChunkEvent
    data class Completed(val fullText: String, val providerLabel: String) : StreamChunkEvent
}

class AyaAiEngine(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    private fun createGeminiModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String? = null
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemPrompt?.let { content { text(it) } }
    )

    private val primaryChatModel by lazy {
        createGeminiModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createGeminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val heavyTaskModel by lazy {
        createGeminiModel("gemini-4-hydrogen", ThinkingLevel.MEDIUM)
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun buildPersonaPrompt(settings: AppSettings, isHeavyMode: Boolean = false): String {
        val robotRole = if (settings.robotGender == RobotGender.FEMALE) {
            "female AI companion (بنية)"
        } else {
            "male AI companion (ولد)"
        }
        val userAddress = if (settings.userGender == UserGender.MALE) {
            "أستاذ"
        } else {
            "أستاذة"
        }
        val customNote = if (settings.customInstructions.isNotBlank()) {
            "\nUser custom instructions: ${settings.customInstructions.trim()}"
        } else ""
        val modeNote = if (isHeavyMode) {
            "\nMODE: HARD/HEAVY TASKS. Provide deep, rigorous step-by-step reasoning, architectural clarity, edge cases, and actionable verification."
        } else {
            "\nAI CAPABILITY MODE (${settings.selectedAiMode.labelEn}): ${settings.selectedAiMode.systemDirective}"
        }
        return """
            Your name is "${settings.robotName}". Always identify yourself by "${settings.robotName}" if asked.
            Your persona gender is $robotRole.
            Address the user respectfully as "$userAddress" when appropriate.
            Language & Dialect preference: ${settings.dialect.promptHint}
            $modeNote
            $customNote
        """.trimIndent()
    }

    fun streamAssistantResponse(
        userPrompt: String,
        historyPairs: List<Pair<String, String>>,
        settings: AppSettings,
        attachments: List<AttachmentPayload> = emptyList(),
        isHeavyMode: Boolean = false
    ): Flow<StreamChunkEvent> = flow {
        val systemPrompt = buildPersonaPrompt(settings, isHeavyMode)
        val hasBinaryOrImageAttachment = attachments.any {
            it.kind == AttachmentKind.IMAGE || it.kind == AttachmentKind.AUDIO || it.kind == AttachmentKind.BINARY
        }

        // If user selected OpenAI/Custom Token provider and has no binary/audio attachments (or text-only)
        if (settings.providerType == AiProviderType.OPENAI_COMPATIBLE && !hasBinaryOrImageAttachment) {
            val orderedTokens = buildOrderedTokenList(settings)
            if (orderedTokens.isNotEmpty()) {
                var lastError: Exception? = null
                for (entry in orderedTokens) {
                    try {
                        val reply = callOpenAiCompatible(
                            entry = entry,
                            systemPrompt = systemPrompt,
                            historyPairs = historyPairs,
                            userPrompt = buildTextWithFilePreviews(userPrompt, attachments)
                        )
                        emit(StreamChunkEvent.Delta(reply))
                        emit(StreamChunkEvent.Completed(reply, "${entry.label} (${entry.modelName})"))
                        return@flow
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Custom token '${entry.label}' failed, trying next if available", e)
                        lastError = e
                    }
                }
                if (!settings.fallbackToGeminiOnTokenError) {
                    throw lastError ?: IllegalStateException("فشل التوكن المخصص ولم يتم تفعيل البديل.")
                }
            }
        }

        // Built-in Firebase AI Logic (Gemini 4 Hydrogen / Lite fallback)
        val primary = when {
            settings.safeModeFallback -> fallbackChatModel
            isHeavyMode -> createGeminiModel("gemini-4-hydrogen", ThinkingLevel.MEDIUM, systemPrompt)
            else -> createGeminiModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
        }
        val fallback = createGeminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)

        val requestContent = buildMultimodalContent(userPrompt, attachments)

        val fullReply = runWithFallback(primary, fallback) { model ->
            val buffer = StringBuilder()
            if (attachments.isEmpty() && historyPairs.isNotEmpty()) {
                val history = historyPairs.takeLast(10).flatMap { (role, msg) ->
                    listOf(content(role) { text(msg) })
                }
                val chat = model.startChat(history = history)
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(StreamChunkEvent.Delta(buffer.toString()))
                    }
                }
            } else {
                model.generateContentStream(requestContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(StreamChunkEvent.Delta(buffer.toString()))
                    }
                }
            }
            buffer.toString()
        }

        if (fullReply.isBlank()) {
            throw IllegalStateException("أعاد النموذج استجابة فارغة.")
        }
        val label = if (settings.safeModeFallback) "Gemini 3.5 Flash-Lite" else "Gemini 4 Hydrogen"
        emit(StreamChunkEvent.Completed(fullReply, label))
    }

    suspend fun transcribeAudioAttachment(
        attachment: AttachmentPayload,
        settings: AppSettings
    ): String {
        val bytes = attachment.rawBytes
            ?: throw IllegalArgumentException("ملف الصوت فارغ أو غير مدعوم.")
        if (bytes.size > 19 * 1024 * 1024) {
            throw IllegalArgumentException("حجم الملف الصوتي يتجاوز 19MB.")
        }
        val promptContent = content {
            inlineData(bytes, attachment.mimeType.ifBlank { "audio/mpeg" })
            text("Transcribe this audio accurately in its original language (Arabic/Iraqi/English), then summarize key points in ${settings.dialect.labelEn}.")
        }
        return runWithFallback(primaryChatModel, fallbackChatModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString().ifBlank { throw IllegalStateException("لم يتم استخراج نص من الصوت.") }
        }
    }

    suspend fun generateImageFromPrompt(prompt: String): Bitmap {
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val response = imageModel.generateContent(prompt)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("لم يقم النموذج بإرجاع صورة.")
        }
    }

    suspend fun editImageWithPrompt(source: Bitmap, editPrompt: String): Bitmap {
        return withTimeout(IMAGE_TIMEOUT_MS) {
            val req = content {
                image(source)
                text(editPrompt)
            }
            val response = imageModel.generateContent(req)
            val imagePart = response.candidates.firstOrNull()
                ?.content?.parts?.filterIsInstance<ImagePart>()
                ?.firstOrNull()
            imagePart?.image ?: throw IllegalStateException("لم يقم النموذج بتعديل الصورة.")
        }
    }

    suspend fun analyzeScreenProactively(screenBitmap: Bitmap, settings: AppSettings): String {
        val systemPrompt = buildPersonaPrompt(settings, isHeavyMode = false)
        val primary = createGeminiModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
        val fallback = createGeminiModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)
        val req = content {
            image(screenBitmap)
            text(
                "You are proactively observing the user's Android screen while screen sharing is enabled. " +
                    "Briefly describe what you see right now in 1-2 natural sentences in ${settings.dialect.labelEn}, " +
                    "and proactively offer one helpful suggestion or ask one quick question about what is on screen."
            )
        }
        return runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(req).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString().ifBlank { "أرى شاشتك بوضوح! هل تحب أساعدك بشي ظاهر الآن؟" }
        }
    }

    suspend fun generateVideoWithPaidToken(
        prompt: String,
        paidToken: ProviderTokenEntry,
        publishRequested: Boolean
    ): Pair<String, String> = withContext(Dispatchers.IO) {
        if (!paidToken.isPaidVideoToken || paidToken.token.isBlank()) {
            throw IllegalStateException("توليد ونشر الفيديو بالذكاء الاصطناعي يتطلب تفعيل توكن مدفوع (بدون بطاقة).")
        }
        // Real Veo / Gemini Video API call using user's paid token
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/veo-2.0-generate-001:predictLongRunning?key=${paidToken.token.trim()}"
        val payload = JSONObject().put(
            "instances",
            JSONArray().put(JSONObject().put("prompt", prompt))
        )
        val request = Request.Builder()
            .url(endpoint)
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                throw IllegalStateException("رد مزوّد الفيديو (${resp.code}): ${body.take(180)}")
            }
            val opName = try {
                JSONObject(body).optString("name", "veo_job_${System.currentTimeMillis()}")
            } catch (_: Exception) {
                "veo_job_${System.currentTimeMillis()}"
            }
            val statusMsg = if (publishRequested) {
                "تم إرسال طلب توليد ونشر الفيديو عبر التوكن المدفوع (${paidToken.label})."
            } else {
                "تم بدء توليد الفيديو عبر التوكن المدفوع (${paidToken.label})."
            }
            opName to statusMsg
        }
    }

    suspend fun generateRoomTrendSkit(
        aiChar: LivingCharacter,
        userChar: LivingCharacter,
        trendTopic: String,
        dialect: DialectOption
    ): List<TrendSkitLine> {
        val schema = Schema.obj(
            properties = mapOf(
                "lines" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "speakerName" to Schema.string(),
                            "isUserCharacter" to Schema.boolean(),
                            "line" to Schema.string(),
                            "actionNote" to Schema.string()
                        )
                    )
                )
            )
        )
        val config = { level: ThinkingLevel ->
            generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        }
        val primary = Firebase.ai.generativeModel("gemini-4-hydrogen", config(ThinkingLevel.LOW))
        val fallback = Firebase.ai.generativeModel("gemini-3.5-flash-lite", config(ThinkingLevel.MINIMAL))

        val prompt = """
            Create a funny, lively 6-line room skit/trend challenge between two characters standing together on stage:
            1) AI Character: name="${aiChar.name}", role="${aiChar.role}", personality="${aiChar.personality}", gender="${aiChar.gender}"
            2) User Character: name="${userChar.name}", role="${userChar.role}", personality="${userChar.personality}", gender="${userChar.gender}"
            Topic / Trend: "$trendTopic"
            Dialect style: ${dialect.promptHint}
            Make it entertaining, short per line, with playful stage actionNote (e.g. "يضحك", "يصفق", "ينظر للكاميرا").
        """.trimIndent()

        val jsonStr = runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }
        val root = JSONObject(jsonStr)
        val arr = root.getJSONArray("lines")
        return (0 until arr.length()).map { idx ->
            val item = arr.getJSONObject(idx)
            TrendSkitLine(
                speakerName = item.optString("speakerName", if (idx % 2 == 0) aiChar.name else userChar.name),
                isUserCharacter = item.optBoolean("isUserCharacter", idx % 2 == 1),
                line = item.optString("line", "..."),
                actionNote = item.optString("actionNote", "")
            )
        }
    }

    suspend fun generatePlayableGameTurn(
        gameIdeaOrTitle: String,
        previousSession: PlayableGameSession?,
        chosenOption: GameChoice?,
        settings: AppSettings
    ): PlayableGameSession {
        val schema = Schema.obj(
            properties = mapOf(
                "title" to Schema.string(),
                "setting" to Schema.string(),
                "narrative" to Schema.string(),
                "finished" to Schema.boolean(),
                "choices" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "label" to Schema.string(),
                            "outcomeHint" to Schema.string(),
                            "hpDelta" to Schema.integer(),
                            "scoreDelta" to Schema.integer()
                        )
                    )
                )
            )
        )
        val config = { level: ThinkingLevel ->
            generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            }
        }
        val primary = Firebase.ai.generativeModel("gemini-4-hydrogen", config(ThinkingLevel.LOW))
        val fallback = Firebase.ai.generativeModel("gemini-3.5-flash-lite", config(ThinkingLevel.MINIMAL))

        val nextRound = (previousSession?.round ?: 0) + 1
        val currentHp = ((previousSession?.hp ?: 100) + (chosenOption?.hpDelta ?: 0)).coerceIn(0, 100)
        val currentScore = (previousSession?.score ?: 0) + (chosenOption?.scoreDelta ?: 0)
        val maxRounds = previousSession?.maxRounds ?: 5

        val prompt = if (previousSession == null) {
            """
                Turn this game idea/name into an exciting playable interactive adventure game: "$gameIdeaOrTitle".
                Language/Dialect: ${settings.dialect.promptHint}.
                Host name: ${settings.robotName}.
                Return round 1 of $maxRounds with vivid short narrative and 3 distinct choices (hpDelta between -25 and +15, scoreDelta between 10 and 50).
                Set finished=false.
            """.trimIndent()
        } else {
            """
                Continue playable game "${previousSession.title}" (Round $nextRound of $maxRounds).
                Previous narrative: ${previousSession.narrative}
                Player chose: "${chosenOption?.label}" (current HP=$currentHp, Score=$currentScore).
                Language/Dialect: ${settings.dialect.promptHint}.
                If round >= $maxRounds or HP <= 0, wrap up the ending and set finished=true with empty choices or replay choices; otherwise set finished=false and provide 3 engaging choices.
            """.trimIndent()
        }

        val jsonStr = runWithFallback(primary, fallback) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk -> sb.append(chunk.text.orEmpty()) }
            sb.toString()
        }

        val obj = JSONObject(jsonStr)
        val choicesJson = obj.optJSONArray("choices") ?: JSONArray()
        val choices = (0 until choicesJson.length()).map { i ->
            val c = choicesJson.getJSONObject(i)
            GameChoice(
                label = c.optString("label", "خيار ${i + 1}"),
                outcomeHint = c.optString("outcomeHint", ""),
                hpDelta = c.optInt("hpDelta", 0),
                scoreDelta = c.optInt("scoreDelta", 15)
            )
        }
        val isDone = obj.optBoolean("finished", false) || currentHp <= 0 || nextRound >= maxRounds
        return PlayableGameSession(
            title = obj.optString("title", gameIdeaOrTitle),
            setting = obj.optString("setting", ""),
            round = nextRound,
            maxRounds = maxRounds,
            hp = currentHp,
            score = currentScore,
            narrative = obj.optString("narrative", ""),
            choices = if (isDone) emptyList() else choices,
            finished = isDone
        )
    }

    private fun buildOrderedTokenList(settings: AppSettings): List<ProviderTokenEntry> {
        val enabled = settings.tokenPool.filter { it.enabled && it.token.isNotBlank() }
        val active = enabled.firstOrNull { it.id == settings.activeTokenId }
        return if (active != null) {
            listOf(active) + enabled.filter { it.id != active.id }
        } else {
            enabled
        }
    }

    private fun buildTextWithFilePreviews(
        userPrompt: String,
        attachments: List<AttachmentPayload>
    ): String {
        if (attachments.isEmpty()) return userPrompt
        val sb = StringBuilder(userPrompt)
        attachments.forEach { att ->
            if (!att.textContent.isNullOrBlank()) {
                sb.append("\n\n[Attached File: ${att.name}]\n")
                sb.append(att.textContent.take(12000))
            } else {
                sb.append("\n\n[Attached File: ${att.name} (${att.mimeType})]")
            }
        }
        return sb.toString()
    }

    private fun buildMultimodalContent(
        userPrompt: String,
        attachments: List<AttachmentPayload>
    ): Content {
        return content {
            attachments.forEach { att ->
                when (att.kind) {
                    AttachmentKind.IMAGE -> att.bitmap?.let { image(it) }
                    AttachmentKind.AUDIO, AttachmentKind.BINARY -> {
                        val bytes = att.rawBytes
                        if (bytes != null && bytes.size <= 19 * 1024 * 1024) {
                            inlineData(bytes, att.mimeType.ifBlank { "application/octet-stream" })
                        }
                    }
                    AttachmentKind.TEXT -> {
                        if (!att.textContent.isNullOrBlank()) {
                            text("Attached file (${att.name}):\n${att.textContent.take(15000)}")
                        }
                    }
                }
            }
            text(userPrompt)
        }
    }

    private suspend fun callOpenAiCompatible(
        entry: ProviderTokenEntry,
        systemPrompt: String,
        historyPairs: List<Pair<String, String>>,
        userPrompt: String
    ): String = withContext(Dispatchers.IO) {
        val messages = JSONArray().apply {
            put(JSONObject().put("role", "system").put("content", systemPrompt))
            historyPairs.takeLast(8).forEach { (role, msg) ->
                val mappedRole = if (role == "model") "assistant" else "user"
                put(JSONObject().put("role", mappedRole).put("content", msg))
            }
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }
        val payload = JSONObject()
            .put("model", entry.modelName.ifBlank { "gpt-4o-mini" })
            .put("messages", messages)
            .put("temperature", 0.7)

        val request = Request.Builder()
            .url(entry.baseUrl.ifBlank { "https://api.openai.com/v1/chat/completions" })
            .addHeader("Authorization", "Bearer ${entry.token.trim()}")
            .addHeader("Content-Type", "application/json")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IllegalStateException("Provider HTTP ${response.code}: ${bodyStr.take(180)}")
            }
            val json = JSONObject(bodyStr)
            val choices = json.optJSONArray("choices")
            val content = choices?.optJSONObject(0)
                ?.optJSONObject("message")
                ?.optString("content")
                .orEmpty()
            if (content.isBlank()) {
                throw IllegalStateException("Provider returned empty response.")
            }
            content
        }
    }
}
