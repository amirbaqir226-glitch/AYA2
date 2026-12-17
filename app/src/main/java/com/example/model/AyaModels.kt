package com.example.model

import android.graphics.Bitmap
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class RobotGender(val labelAr: String, val labelEn: String) {
    FEMALE("بنية", "Female"),
    MALE("ولد", "Male")
}

enum class UserGender(val labelAr: String, val labelEn: String) {
    MALE("ولد", "Male"),
    FEMALE("بنية", "Female")
}

enum class DialectOption(val labelAr: String, val labelEn: String, val promptHint: String) {
    IRAQI("عراقي", "Iraqi Arabic", "Speak in warm, natural Iraqi Arabic dialect (لهجة عراقية بغدادية محببة وواضحة)."),
    MSA("فصحى", "Modern Standard Arabic", "Speak in clear, eloquent Modern Standard Arabic (العربية الفصحى)."),
    GULF("خليجي", "Gulf Arabic", "Speak in friendly Gulf Arabic dialect."),
    LEVANTINE("شامي", "Levantine Arabic", "Speak in warm Levantine Arabic dialect."),
    EGYPTIAN("مصري", "Egyptian Arabic", "Speak in lively Egyptian Arabic dialect."),
    ENGLISH("English", "English", "Respond clearly in natural English.")
}

enum class AiProviderType(val labelAr: String, val labelEn: String) {
    FIREBASE_GEMINI("Gemini المدمج (Firebase AI)", "Built-in Gemini (Firebase AI)"),
    OPENAI_COMPATIBLE("OpenAI / ChatGPT أو توكن مخصص", "OpenAI / Custom Token Endpoint")
}

/**
 * 5 AI Modes: Only ADAPTIVE ("المتكيف") is unlocked by default on entry;
 * the other 4 show a lock icon until unlocked (or Admin login).
 */
enum class AiCapabilityMode(
    val labelAr: String,
    val labelEn: String,
    val unlockedByDefault: Boolean,
    val systemDirective: String
) {
    ADAPTIVE(
        "المتكيف",
        "Adaptive",
        true,
        "Adaptive mode: match user's mood, dialect, and query complexity fluidly."
    ),
    DAILY_HELP(
        "مساعدة يومية",
        "Daily Help",
        false,
        "Daily Help mode: practical schedules, reminders, daily life advice, translation, and quick organization."
    ),
    DEEP_ANALYSIS(
        "تحليل عميق",
        "Deep Analysis",
        false,
        "Deep Analysis mode: break down complex documents, pros/cons, structured evidence, and rigorous reasoning."
    ),
    CODER(
        "مبرمج",
        "Coder",
        false,
        "Coder mode: expert Kotlin/Python/Web debugging, clean code snippets, architecture, and bug fixing."
    ),
    COMPLEX_TASKS(
        "مهام معقدة",
        "Complex Tasks",
        false,
        "Complex Tasks mode: multi-step execution plans, deep problem solving, edge cases, and verification checklists."
    )
}

/**
 * Account Tiers: everyone enters as NORMAL ("الفئة العادية") by default.
 */
enum class UserTier(val labelAr: String, val labelEn: String, val levelRank: Int) {
    NORMAL("الفئة العادية", "Normal", 0),
    DEVELOPER("فئة المطور", "Developer", 1),
    MODERATOR("فئة المشرف", "Moderator", 2),
    ADMIN("فئة المسؤول", "Admin", 3)
}

data class ProviderTokenEntry(
    val id: String,
    val label: String,
    val token: String,
    val baseUrl: String = "https://api.openai.com/v1/chat/completions",
    val modelName: String = "gpt-4o-mini",
    val isPaidVideoToken: Boolean = false,
    val enabled: Boolean = true
)

data class AppSettings(
    val robotName: String = "آية",
    val robotGender: RobotGender = RobotGender.FEMALE,
    val userGender: UserGender = UserGender.MALE,
    val dialect: DialectOption = DialectOption.IRAQI,
    val customInstructions: String = "",
    val speechRate: Float = 1.0f,
    val speechPitch: Float = 1.08f,
    val autoSpeakReplies: Boolean = true,
    val wakeWordEnabled: Boolean = true,
    val backgroundWakeEnabled: Boolean = false,
    val isOfflineMode: Boolean = false,
    val downloadedVoicePacks: Set<String> = emptySet(),
    val selectedAiMode: AiCapabilityMode = AiCapabilityMode.ADAPTIVE,
    val unlockedModes: Set<AiCapabilityMode> = setOf(AiCapabilityMode.ADAPTIVE),
    val darkTheme: Boolean = true,
    val useArabicUi: Boolean = true,
    val providerType: AiProviderType = AiProviderType.FIREBASE_GEMINI,
    val activeTokenId: String = "",
    val tokenPool: List<ProviderTokenEntry> = emptyList(),
    val fallbackToGeminiOnTokenError: Boolean = true,
    val updateManifestUrl: String = "",
    val safeModeFallback: Boolean = false
)

enum class MainTab(val labelAr: String, val labelEn: String) {
    STUDIO("الاستوديو", "Studio"),
    FRIENDS("الأصدقاء", "Friends"),
    TASKS("المهام", "Tasks"),
    HEAVY("المهام الصعبة", "Heavy Tasks")
}

enum class StudioSection(val labelAr: String, val labelEn: String) {
    CHAT("الدردشة والصوت", "Voice & Chat"),
    CHARACTERS("الشخصيات والترند", "Characters & Trends"),
    GAMES("الألعاب", "Games"),
    BUILDER("الصناعة", "Builder")
}

enum class TaskCategory(val labelAr: String, val labelEn: String) {
    DAILY("يومي", "Daily"),
    PROJECT("مشروع", "Project"),
    HEAVY("مهمة صعبة", "Heavy")
}

enum class TaskPriority(val labelAr: String, val labelEn: String) {
    LOW("هادئة", "Low"),
    MEDIUM("متوسطة", "Medium"),
    HIGH("عالية", "High"),
    CRITICAL("حرجة جداً", "Critical")
}

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val details: String = "",
    val category: String = TaskCategory.DAILY.name,
    val priority: String = TaskPriority.MEDIUM.name,
    val completed: Boolean = false,
    val timerMinutes: Long = 25L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): TaskCategory =
        TaskCategory.entries.firstOrNull { it.name == category } ?: TaskCategory.DAILY

    fun priorityEnum(): TaskPriority =
        TaskPriority.entries.firstOrNull { it.name == priority } ?: TaskPriority.MEDIUM
}

@Keep
@IgnoreExtraProperties
data class LivingCharacter(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val role: String = "",
    val personality: String = "",
    val dialect: String = DialectOption.IRAQI.name,
    val gender: String = RobotGender.FEMALE.name,
    val userSelf: Boolean = false,
    val hunger: Long = 85L,
    val thirst: Long = 85L,
    val happiness: Long = 90L,
    val energy: Long = 90L,
    val level: Long = 1L,
    val xp: Long = 0L,
    val mood: String = "مبسوطة",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun genderEnum(): RobotGender =
        RobotGender.entries.firstOrNull { it.name == gender } ?: RobotGender.FEMALE

    fun dialectEnum(): DialectOption =
        DialectOption.entries.firstOrNull { it.name == dialect } ?: DialectOption.IRAQI
}

enum class ChatSender { USER, ASSISTANT, SYSTEM }

enum class ChatMode { CHAT, HEAVY, TREND, GAME }

@Keep
@IgnoreExtraProperties
data class ChatMessageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sender: String = ChatSender.USER.name,
    val text: String = "",
    val mode: String = ChatMode.CHAT.name,
    val attachmentName: String? = null,
    val voiceNotePath: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun senderEnum(): ChatSender =
        ChatSender.entries.firstOrNull { it.name == sender } ?: ChatSender.USER

    fun modeEnum(): ChatMode =
        ChatMode.entries.firstOrNull { it.name == mode } ?: ChatMode.CHAT
}

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val robotName: String = "آية",
    val robotGender: String = RobotGender.FEMALE.name,
    val userGender: String = UserGender.MALE.name,
    val dialect: String = DialectOption.IRAQI.name,
    val customInstructions: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class AttachmentKind { TEXT, IMAGE, AUDIO, BINARY }

data class AttachmentPayload(
    val id: String,
    val name: String,
    val mimeType: String,
    val kind: AttachmentKind,
    val textContent: String? = null,
    val bitmap: Bitmap? = null,
    val rawBytes: ByteArray? = null,
    val sizeBytes: Long = 0L
)

data class VoiceNoteRecord(
    val id: String,
    val filePath: String,
    val label: String,
    val isFromAya: Boolean,
    val transcript: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class TrendSkitLine(
    val speakerName: String,
    val isUserCharacter: Boolean,
    val line: String,
    val actionNote: String
)

data class GameChoice(
    val label: String,
    val outcomeHint: String,
    val hpDelta: Int,
    val scoreDelta: Int
)

data class PlayableGameSession(
    val title: String,
    val setting: String,
    val round: Int,
    val maxRounds: Int,
    val hp: Int,
    val score: Int,
    val narrative: String,
    val choices: List<GameChoice>,
    val finished: Boolean = false
)

data class WeatherSnapshot(
    val cityName: String,
    val temperatureC: Double,
    val windSpeedKmh: Double,
    val conditionAr: String,
    val conditionEn: String
)

data class AuthUserSession(
    val uid: String,
    val displayName: String,
    val email: String?,
    val authSource: String, // "GUEST", "GOOGLE", "EXTERNAL_EMAIL_CODE", "ADMIN_AA"
    val tier: UserTier = UserTier.NORMAL,
    val isAdmin: Boolean = false
)

data class FriendMember(
    val id: String,
    val name: String,
    val email: String,
    val tier: UserTier = UserTier.NORMAL,
    val isBot: Boolean = false,
    val isOnline: Boolean = true,
    val isBanned: Boolean = false,
    val invitedToGame: Boolean = false
)

data class GroupCallSession(
    val isActive: Boolean = false,
    val roomTitle: String = "مكالمة آية والأصدقاء",
    val participants: List<FriendMember> = emptyList(),
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = true,
    val callTranscript: List<String> = emptyList()
)

enum class BuilderWidgetType(val labelAr: String, val labelEn: String) {
    BUTTON("زر أمر ذكي", "AI Action Button"),
    CARD("بطاقة محتوى", "Info Card"),
    TOGGLE("مفتاح تشغيل", "Toggle Switch"),
    TEXT("عنوان / نص", "Text Label")
}

data class BuilderWidgetItem(
    val id: String,
    val type: BuilderWidgetType,
    val title: String,
    val aiInstruction: String,
    val isToggled: Boolean = false
)

data class AdminControlState(
    val broadcastBanner: String = "",
    val activeEventTitle: String = "",
    val forceExitRequested: Boolean = false,
    val globalModesUnlocked: Boolean = false,
    val publishedAppPackages: List<String> = emptyList(),
    val bannedUserIds: Set<String> = emptySet()
)

data class SelfUpdateProgress(
    val isUpdating: Boolean = false,
    val progress: Float = 0f,
    val stageLabel: String = "",
    val installedFeatureNotes: List<String> = emptyList(),
    val lastUpdatedVersion: String = "1.0"
)

data class VideoGenState(
    val isGenerating: Boolean = false,
    val statusMessage: String = "",
    val lastVideoSummary: String = "",
    val videoUrlOrId: String? = null,
    val isPublished: Boolean = false,
    val error: String? = null
)
