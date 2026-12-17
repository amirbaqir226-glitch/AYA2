package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AdminControlState
import com.example.model.AiCapabilityMode
import com.example.model.AiProviderType
import com.example.model.AppSettings
import com.example.model.BuilderWidgetItem
import com.example.model.BuilderWidgetType
import com.example.model.ChatMessageRecord
import com.example.model.ChatMode
import com.example.model.ChatSender
import com.example.model.DialectOption
import com.example.model.FriendMember
import com.example.model.LivingCharacter
import com.example.model.ProviderTokenEntry
import com.example.model.RobotGender
import com.example.model.TaskCategory
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.model.UserGender
import com.example.model.UserTier
import com.example.model.VoiceNoteRecord
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date

private val Context.ayaDataStore by preferencesDataStore(name = "aya_guest_prefs")

class LocalGuestStore(context: Context) {
    private val appContext = context.applicationContext
    private val settingsKey = stringPreferencesKey("app_settings_json")
    private val tasksFile = File(appContext.filesDir, "aya_guest_tasks.json")
    private val charsFile = File(appContext.filesDir, "aya_guest_characters.json")
    private val chatsFile = File(appContext.filesDir, "aya_guest_chats.json")
    private val friendsFile = File(appContext.filesDir, "aya_friends.json")
    private val builderFile = File(appContext.filesDir, "aya_builder_widgets.json")
    private val adminFile = File(appContext.filesDir, "aya_admin_state.json")
    private val voiceNotesFile = File(appContext.filesDir, "aya_voice_notes.json")

    val settingsFlow: Flow<AppSettings> = appContext.ayaDataStore.data.map { prefs ->
        val raw = prefs[settingsKey]
        if (raw.isNullOrBlank()) AppSettings() else decodeSettings(raw)
    }

    suspend fun getSettingsOnce(): AppSettings = settingsFlow.first()

    suspend fun saveSettings(settings: AppSettings) {
        val json = encodeSettings(settings)
        appContext.ayaDataStore.edit { prefs ->
            prefs[settingsKey] = json
        }
    }

    suspend fun loadTasks(): List<TaskItem> = withContext(Dispatchers.IO) {
        if (!tasksFile.exists()) return@withContext defaultGuestTasks()
        try {
            val arr = JSONArray(tasksFile.readText(Charsets.UTF_8))
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                TaskItem(
                    id = o.optString("id", "local_$idx"),
                    userId = "guest",
                    title = o.optString("title", ""),
                    details = o.optString("details", ""),
                    category = o.optString("category", TaskCategory.DAILY.name),
                    priority = o.optString("priority", TaskPriority.MEDIUM.name),
                    completed = o.optBoolean("completed", false),
                    timerMinutes = o.optLong("timerMinutes", 25L),
                    createdAt = Timestamp(Date(o.optLong("createdMs", System.currentTimeMillis()))),
                    updatedAt = Timestamp(Date(o.optLong("updatedMs", System.currentTimeMillis())))
                )
            }
        } catch (_: Exception) {
            defaultGuestTasks()
        }
    }

    suspend fun saveTasks(tasks: List<TaskItem>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        tasks.forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("details", t.details)
                    .put("category", t.category)
                    .put("priority", t.priority)
                    .put("completed", t.completed)
                    .put("timerMinutes", t.timerMinutes)
                    .put("createdMs", t.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    .put("updatedMs", t.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
            )
        }
        tasksFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    suspend fun loadCharacters(robotName: String, robotGender: RobotGender): List<LivingCharacter> =
        withContext(Dispatchers.IO) {
            if (!charsFile.exists()) return@withContext defaultCharacters(robotName, robotGender)
            try {
                val arr = JSONArray(charsFile.readText(Charsets.UTF_8))
                if (arr.length() == 0) return@withContext defaultCharacters(robotName, robotGender)
                (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    LivingCharacter(
                        id = o.optString("id", "char_$idx"),
                        userId = "guest",
                        name = o.optString("name", robotName),
                        role = o.optString("role", "مساعد ذكي"),
                        personality = o.optString("personality", "ودود وذكي"),
                        dialect = o.optString("dialect", DialectOption.IRAQI.name),
                        gender = o.optString("gender", robotGender.name),
                        userSelf = o.optBoolean("userSelf", false),
                        hunger = o.optLong("hunger", 85L),
                        thirst = o.optLong("thirst", 85L),
                        happiness = o.optLong("happiness", 90L),
                        energy = o.optLong("energy", 90L),
                        level = o.optLong("level", 1L),
                        xp = o.optLong("xp", 0L),
                        mood = o.optString("mood", "نشيط")
                    )
                }
            } catch (_: Exception) {
                defaultCharacters(robotName, robotGender)
            }
        }

    suspend fun saveCharacters(list: List<LivingCharacter>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        list.forEach { c ->
            arr.put(
                JSONObject()
                    .put("id", c.id)
                    .put("name", c.name)
                    .put("role", c.role)
                    .put("personality", c.personality)
                    .put("dialect", c.dialect)
                    .put("gender", c.gender)
                    .put("userSelf", c.userSelf)
                    .put("hunger", c.hunger)
                    .put("thirst", c.thirst)
                    .put("happiness", c.happiness)
                    .put("energy", c.energy)
                    .put("level", c.level)
                    .put("xp", c.xp)
                    .put("mood", c.mood)
            )
        }
        charsFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    suspend fun loadMessages(): List<ChatMessageRecord> = withContext(Dispatchers.IO) {
        if (!chatsFile.exists()) return@withContext emptyList()
        try {
            val arr = JSONArray(chatsFile.readText(Charsets.UTF_8))
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                ChatMessageRecord(
                    id = o.optString("id", "msg_$idx"),
                    userId = "guest",
                    sender = o.optString("sender", ChatSender.USER.name),
                    text = o.optString("text", ""),
                    mode = o.optString("mode", ChatMode.CHAT.name),
                    attachmentName = o.optString("attachmentName").takeIf { it.isNotBlank() },
                    voiceNotePath = o.optString("voiceNotePath").takeIf { it.isNotBlank() },
                    createdAt = Timestamp(Date(o.optLong("createdMs", System.currentTimeMillis())))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveMessages(messages: List<ChatMessageRecord>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        messages.takeLast(120).forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("sender", m.sender)
                    .put("text", m.text)
                    .put("mode", m.mode)
                    .put("attachmentName", m.attachmentName ?: "")
                    .put("voiceNotePath", m.voiceNotePath ?: "")
                    .put("createdMs", m.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            )
        }
        chatsFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    suspend fun loadFriends(): List<FriendMember> = withContext(Dispatchers.IO) {
        if (!friendsFile.exists()) return@withContext defaultFriends()
        try {
            val arr = JSONArray(friendsFile.readText(Charsets.UTF_8))
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                FriendMember(
                    id = o.optString("id", "usr_$idx"),
                    name = o.optString("name", "صديق"),
                    email = o.optString("email", ""),
                    tier = UserTier.entries.firstOrNull { it.name == o.optString("tier") } ?: UserTier.NORMAL,
                    isBot = o.optBoolean("isBot", false),
                    isOnline = o.optBoolean("isOnline", true),
                    isBanned = o.optBoolean("isBanned", false),
                    invitedToGame = o.optBoolean("invitedToGame", false)
                )
            }
        } catch (_: Exception) {
            defaultFriends()
        }
    }

    suspend fun saveFriends(list: List<FriendMember>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        list.forEach { f ->
            arr.put(
                JSONObject()
                    .put("id", f.id)
                    .put("name", f.name)
                    .put("email", f.email)
                    .put("tier", f.tier.name)
                    .put("isBot", f.isBot)
                    .put("isOnline", f.isOnline)
                    .put("isBanned", f.isBanned)
                    .put("invitedToGame", f.invitedToGame)
            )
        }
        friendsFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    suspend fun loadBuilderWidgets(): List<BuilderWidgetItem> = withContext(Dispatchers.IO) {
        if (!builderFile.exists()) return@withContext defaultBuilderWidgets()
        try {
            val arr = JSONArray(builderFile.readText(Charsets.UTF_8))
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                BuilderWidgetItem(
                    id = o.optString("id", "bw_$idx"),
                    type = BuilderWidgetType.entries.firstOrNull { it.name == o.optString("type") } ?: BuilderWidgetType.BUTTON,
                    title = o.optString("title", "زر"),
                    aiInstruction = o.optString("aiInstruction", ""),
                    isToggled = o.optBoolean("isToggled", false)
                )
            }
        } catch (_: Exception) {
            defaultBuilderWidgets()
        }
    }

    suspend fun saveBuilderWidgets(list: List<BuilderWidgetItem>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        list.forEach { w ->
            arr.put(
                JSONObject()
                    .put("id", w.id)
                    .put("type", w.type.name)
                    .put("title", w.title)
                    .put("aiInstruction", w.aiInstruction)
                    .put("isToggled", w.isToggled)
            )
        }
        builderFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    suspend fun loadAdminState(): AdminControlState = withContext(Dispatchers.IO) {
        if (!adminFile.exists()) return@withContext AdminControlState()
        try {
            val o = JSONObject(adminFile.readText(Charsets.UTF_8))
            val banned = o.optJSONArray("bannedUserIds") ?: JSONArray()
            val pkgs = o.optJSONArray("publishedAppPackages") ?: JSONArray()
            AdminControlState(
                broadcastBanner = o.optString("broadcastBanner", ""),
                activeEventTitle = o.optString("activeEventTitle", ""),
                forceExitRequested = o.optBoolean("forceExitRequested", false),
                globalModesUnlocked = o.optBoolean("globalModesUnlocked", false),
                publishedAppPackages = (0 until pkgs.length()).map { pkgs.optString(it) }.filter { it.isNotBlank() },
                bannedUserIds = (0 until banned.length()).map { banned.optString(it) }.toSet()
            )
        } catch (_: Exception) {
            AdminControlState()
        }
    }

    suspend fun saveAdminState(state: AdminControlState) = withContext(Dispatchers.IO) {
        val obj = JSONObject()
            .put("broadcastBanner", state.broadcastBanner)
            .put("activeEventTitle", state.activeEventTitle)
            .put("forceExitRequested", state.forceExitRequested)
            .put("globalModesUnlocked", state.globalModesUnlocked)
            .put("publishedAppPackages", JSONArray(state.publishedAppPackages))
            .put("bannedUserIds", JSONArray(state.bannedUserIds.toList()))
        adminFile.writeText(obj.toString(), Charsets.UTF_8)
    }

    suspend fun loadVoiceNotes(): List<VoiceNoteRecord> = withContext(Dispatchers.IO) {
        if (!voiceNotesFile.exists()) return@withContext emptyList()
        try {
            val arr = JSONArray(voiceNotesFile.readText(Charsets.UTF_8))
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                VoiceNoteRecord(
                    id = o.optString("id", "vn_$idx"),
                    filePath = o.optString("filePath", ""),
                    label = o.optString("label", "بصمة صوتية"),
                    isFromAya = o.optBoolean("isFromAya", false),
                    transcript = o.optString("transcript", ""),
                    createdAtMs = o.optLong("createdAtMs", System.currentTimeMillis())
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveVoiceNotes(notes: List<VoiceNoteRecord>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        notes.takeLast(60).forEach { n ->
            arr.put(
                JSONObject()
                    .put("id", n.id)
                    .put("filePath", n.filePath)
                    .put("label", n.label)
                    .put("isFromAya", n.isFromAya)
                    .put("transcript", n.transcript)
                    .put("createdAtMs", n.createdAtMs)
            )
        }
        voiceNotesFile.writeText(arr.toString(), Charsets.UTF_8)
    }

    private fun defaultFriends(): List<FriendMember> = listOf(
        FriendMember(
            id = "aya_bot_1",
            name = "بوت آية المساعد",
            email = "bot@aya.assistant",
            tier = UserTier.NORMAL,
            isBot = true,
            isOnline = true
        )
    )

    private fun defaultBuilderWidgets(): List<BuilderWidgetItem> = listOf(
        BuilderWidgetItem(
            id = "bw_welcome_btn",
            type = BuilderWidgetType.BUTTON,
            title = "تلخيص يومي ذكي",
            aiInstruction = "لخّص لي أهم أولويات اليوم باللهجة العراقية بـ 3 نقاط واضحة."
        ),
        BuilderWidgetItem(
            id = "bw_tip_card",
            type = BuilderWidgetType.CARD,
            title = "وضع الصناعة الحر",
            aiInstruction = "اقترح فكرة ميزة جديدة أضيفها لتطبيق آية."
        )
    )

    private fun defaultGuestTasks(): List<TaskItem> = listOf(
        TaskItem(
            id = "guest_task_1",
            userId = "guest",
            title = "جرّب التحدث مع آية أو قول أوكي آية",
            details = "من الإعدادات يمكنك تغيير اسم الروبوت وجنس الصوت بين ولد وبنية وتفعيل التنبيه بالخلفية.",
            category = TaskCategory.DAILY.name,
            priority = TaskPriority.MEDIUM.name,
            completed = false,
            timerMinutes = 15L
        ),
        TaskItem(
            id = "guest_task_2",
            userId = "guest",
            title = "تحليل خطة مشروع معقد",
            details = "استخدم تبويب المهام الصعبة جداً لتفكيك المشاكل البرمجية والمنطقية.",
            category = TaskCategory.HEAVY.name,
            priority = TaskPriority.HIGH.name,
            completed = false,
            timerMinutes = 45L
        )
    )

    private fun defaultCharacters(robotName: String, robotGender: RobotGender): List<LivingCharacter> = listOf(
        LivingCharacter(
            id = "char_aya_main",
            userId = "guest",
            name = robotName,
            role = "المساعدة الذكية الأساسية",
            personality = "مرحة، سريعة البديهة، تحب اللهجة العراقية والترندات",
            dialect = DialectOption.IRAQI.name,
            gender = robotGender.name,
            userSelf = false,
            hunger = 82L,
            thirst = 78L,
            happiness = 92L,
            energy = 88L,
            level = 2L,
            xp = 45L,
            mood = "متحمسة"
        ),
        LivingCharacter(
            id = "char_user_self",
            userId = "guest",
            name = "شخصيتي",
            role = "أنا داخل الغرفة",
            personality = "مبدع، يحب التحديات والتمثيل والمقالب الحلوة",
            dialect = DialectOption.IRAQI.name,
            gender = RobotGender.MALE.name,
            userSelf = true,
            hunger = 90L,
            thirst = 85L,
            happiness = 95L,
            energy = 90L,
            level = 1L,
            xp = 15L,
            mood = "جاهز للترند"
        )
    )

    private fun encodeSettings(s: AppSettings): String {
        val tokensArr = JSONArray()
        s.tokenPool.forEach { t ->
            tokensArr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("label", t.label)
                    .put("token", t.token)
                    .put("baseUrl", t.baseUrl)
                    .put("modelName", t.modelName)
                    .put("isPaidVideoToken", t.isPaidVideoToken)
                    .put("enabled", t.enabled)
            )
        }
        return JSONObject()
            .put("robotName", s.robotName)
            .put("robotGender", s.robotGender.name)
            .put("userGender", s.userGender.name)
            .put("dialect", s.dialect.name)
            .put("customInstructions", s.customInstructions)
            .put("speechRate", s.speechRate.toDouble())
            .put("speechPitch", s.speechPitch.toDouble())
            .put("autoSpeakReplies", s.autoSpeakReplies)
            .put("wakeWordEnabled", s.wakeWordEnabled)
            .put("backgroundWakeEnabled", s.backgroundWakeEnabled)
            .put("isOfflineMode", s.isOfflineMode)
            .put("downloadedVoicePacks", JSONArray(s.downloadedVoicePacks.toList()))
            .put("selectedAiMode", s.selectedAiMode.name)
            .put("unlockedModes", JSONArray(s.unlockedModes.map { it.name }))
            .put("darkTheme", s.darkTheme)
            .put("useArabicUi", s.useArabicUi)
            .put("providerType", s.providerType.name)
            .put("activeTokenId", s.activeTokenId)
            .put("tokenPool", tokensArr)
            .put("fallbackToGeminiOnTokenError", s.fallbackToGeminiOnTokenError)
            .put("updateManifestUrl", s.updateManifestUrl)
            .put("safeModeFallback", s.safeModeFallback)
            .toString()
    }

    private fun decodeSettings(raw: String): AppSettings {
        return try {
            val o = JSONObject(raw)
            val arr = o.optJSONArray("tokenPool") ?: JSONArray()
            val pool = (0 until arr.length()).map { i ->
                val t = arr.getJSONObject(i)
                ProviderTokenEntry(
                    id = t.optString("id", "tok_$i"),
                    label = t.optString("label", "Token"),
                    token = t.optString("token", ""),
                    baseUrl = t.optString("baseUrl", "https://api.openai.com/v1/chat/completions"),
                    modelName = t.optString("modelName", "gpt-4o-mini"),
                    isPaidVideoToken = t.optBoolean("isPaidVideoToken", false),
                    enabled = t.optBoolean("enabled", true)
                )
            }
            val packsArr = o.optJSONArray("downloadedVoicePacks") ?: JSONArray()
            val packs = (0 until packsArr.length()).map { packsArr.optString(it) }.filter { it.isNotBlank() }.toSet()

            val modesArr = o.optJSONArray("unlockedModes") ?: JSONArray()
            val unlocked = (0 until modesArr.length())
                .mapNotNull { i -> AiCapabilityMode.entries.firstOrNull { it.name == modesArr.optString(i) } }
                .toMutableSet()
            unlocked.add(AiCapabilityMode.ADAPTIVE) // Adaptive is ALWAYS unlocked

            val selectedMode = AiCapabilityMode.entries.firstOrNull { it.name == o.optString("selectedAiMode") }
                ?.takeIf { it in unlocked } ?: AiCapabilityMode.ADAPTIVE

            AppSettings(
                robotName = o.optString("robotName", "آية").ifBlank { "آية" },
                robotGender = RobotGender.entries.firstOrNull { it.name == o.optString("robotGender") } ?: RobotGender.FEMALE,
                userGender = UserGender.entries.firstOrNull { it.name == o.optString("userGender") } ?: UserGender.MALE,
                dialect = DialectOption.entries.firstOrNull { it.name == o.optString("dialect") } ?: DialectOption.IRAQI,
                customInstructions = o.optString("customInstructions", ""),
                speechRate = o.optDouble("speechRate", 1.0).toFloat(),
                speechPitch = o.optDouble("speechPitch", 1.08).toFloat(),
                autoSpeakReplies = o.optBoolean("autoSpeakReplies", true),
                wakeWordEnabled = o.optBoolean("wakeWordEnabled", true),
                backgroundWakeEnabled = o.optBoolean("backgroundWakeEnabled", false),
                isOfflineMode = o.optBoolean("isOfflineMode", false),
                downloadedVoicePacks = packs,
                selectedAiMode = selectedMode,
                unlockedModes = unlocked,
                darkTheme = o.optBoolean("darkTheme", true),
                useArabicUi = o.optBoolean("useArabicUi", true),
                providerType = AiProviderType.entries.firstOrNull { it.name == o.optString("providerType") } ?: AiProviderType.FIREBASE_GEMINI,
                activeTokenId = o.optString("activeTokenId", ""),
                tokenPool = pool,
                fallbackToGeminiOnTokenError = o.optBoolean("fallbackToGeminiOnTokenError", true),
                updateManifestUrl = o.optString("updateManifestUrl", ""),
                safeModeFallback = o.optBoolean("safeModeFallback", false)
            )
        } catch (_: Exception) {
            AppSettings()
        }
    }
}
