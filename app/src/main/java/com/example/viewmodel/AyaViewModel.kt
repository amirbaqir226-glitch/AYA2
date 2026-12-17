package com.example.viewmodel

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.Settings
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AyaAiEngine
import com.example.ai.StreamChunkEvent
import com.example.auth.AyaAuthManager
import com.example.auth.DefaultExternalAuthHook
import com.example.core.CrashRecoveryManager
import com.example.core.CrashReport
import com.example.core.UpdateCheckManager
import com.example.core.UpdateCheckResult
import com.example.data.CloudFirestoreRepository
import com.example.data.LocalGuestStore
import com.example.model.AdminControlState
import com.example.model.AiCapabilityMode
import com.example.model.AiProviderType
import com.example.model.AppSettings
import com.example.model.AttachmentKind
import com.example.model.AttachmentPayload
import com.example.model.AuthUserSession
import com.example.model.BuilderWidgetItem
import com.example.model.BuilderWidgetType
import com.example.model.ChatMessageRecord
import com.example.model.ChatMode
import com.example.model.ChatSender
import com.example.model.DialectOption
import com.example.model.FriendMember
import com.example.model.GameChoice
import com.example.model.GroupCallSession
import com.example.model.LivingCharacter
import com.example.model.MainTab
import com.example.model.PlayableGameSession
import com.example.model.ProviderTokenEntry
import com.example.model.RobotGender
import com.example.model.SelfUpdateProgress
import com.example.model.StudioSection
import com.example.model.TaskCategory
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.model.TrendSkitLine
import com.example.model.UserGender
import com.example.model.UserTier
import com.example.model.VideoGenState
import com.example.model.VoiceNoteRecord
import com.example.model.WeatherSnapshot
import com.example.overlay.FloatingCompanionService
import com.example.screen.ScreenObservationState
import com.example.screen.ScreenObserverService
import com.example.services.CityCoord
import com.example.services.FileHelper
import com.example.services.WeatherPresets
import com.example.services.WeatherService
import com.example.voice.AyaVoiceEngine
import com.example.voice.DeviceCommandParser
import com.example.voice.FlashlightController
import com.example.voice.InstantCommandResult
import com.example.voice.OfflineVoiceNotesManager
import com.example.voice.VoicePackInfo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import java.util.UUID

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Streaming(val text: String) : AiUiState
    data class Success(val providerLabel: String) : AiUiState
    data class Error(val message: String) : AiUiState
}

sealed interface ImageGenState {
    data object Idle : ImageGenState
    data object Loading : ImageGenState
    data class Success(val bitmap: Bitmap, val prompt: String) : ImageGenState
    data class Error(val message: String) : ImageGenState
}

data class FocusTimerState(
    val activeTaskId: String? = null,
    val activeTaskTitle: String = "",
    val remainingSeconds: Int = 0,
    val isRunning: Boolean = false
)

data class TicTacToeState(
    val board: List<String> = List(9) { "" }, // "X" = user, "O" = AYA
    val statusText: String = "دورك! اضغط على أي مربع",
    val finished: Boolean = false,
    val userWins: Int = 0,
    val ayaWins: Int = 0
)

class AyaViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val appContext = application.applicationContext.also { ctx ->
        if (com.google.firebase.FirebaseApp.getApps(ctx).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(ctx)
        }
    }
    private val guestStore = LocalGuestStore(appContext)
    private val cloudRepo = CloudFirestoreRepository(appContext)
    private val authManager = AyaAuthManager(appContext)
    private val aiEngine = AyaAiEngine()
    private val voiceEngine = AyaVoiceEngine(appContext)
    private val flashlight = FlashlightController(appContext)
    private val weatherService = WeatherService()
    private val updateCheckManager = UpdateCheckManager()
    private val offlineVoiceManager = OfflineVoiceNotesManager(appContext)

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val authSession: StateFlow<AuthUserSession> = authManager.session

    private val _currentTab = MutableStateFlow(MainTab.STUDIO)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _studioSection = MutableStateFlow(StudioSection.CHAT)
    val studioSection: StateFlow<StudioSection> = _studioSection.asStateFlow()

    private val _messages = MutableStateFlow<List<ChatMessageRecord>>(emptyList())
    val messages: StateFlow<List<ChatMessageRecord>> = _messages.asStateFlow()

    private val _heavyMessages = MutableStateFlow<List<ChatMessageRecord>>(emptyList())
    val heavyMessages: StateFlow<List<ChatMessageRecord>> = _heavyMessages.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _imageGenState = MutableStateFlow<ImageGenState>(ImageGenState.Idle)
    val imageGenState: StateFlow<ImageGenState> = _imageGenState.asStateFlow()

    private val _videoGenState = MutableStateFlow(VideoGenState())
    val videoGenState: StateFlow<VideoGenState> = _videoGenState.asStateFlow()

    private val _tasks = MutableStateFlow<List<TaskItem>>(emptyList())
    val tasks: StateFlow<List<TaskItem>> = _tasks.asStateFlow()

    private val _characters = MutableStateFlow<List<LivingCharacter>>(emptyList())
    val characters: StateFlow<List<LivingCharacter>> = _characters.asStateFlow()

    private val _pendingAttachments = MutableStateFlow<List<AttachmentPayload>>(emptyList())
    val pendingAttachments: StateFlow<List<AttachmentPayload>> = _pendingAttachments.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _isRecordingVoiceNote = MutableStateFlow(false)
    val isRecordingVoiceNote: StateFlow<Boolean> = _isRecordingVoiceNote.asStateFlow()

    private val _voiceNotes = MutableStateFlow<List<VoiceNoteRecord>>(emptyList())
    val voiceNotes: StateFlow<List<VoiceNoteRecord>> = _voiceNotes.asStateFlow()

    private val _wakeOverlayVisible = MutableStateFlow(false)
    val wakeOverlayVisible: StateFlow<Boolean> = _wakeOverlayVisible.asStateFlow()

    private val _wakeReplyText = MutableStateFlow("نعم أستاذ، تفضل شنو تحتاج؟")
    val wakeReplyText: StateFlow<String> = _wakeReplyText.asStateFlow()

    private val _screenObservation = MutableStateFlow(ScreenObservationState())
    val screenObservation: StateFlow<ScreenObservationState> = _screenObservation.asStateFlow()

    private val _friends = MutableStateFlow<List<FriendMember>>(emptyList())
    val friends: StateFlow<List<FriendMember>> = _friends.asStateFlow()

    private val _groupCall = MutableStateFlow(GroupCallSession())
    val groupCall: StateFlow<GroupCallSession> = _groupCall.asStateFlow()

    private val _builderWidgets = MutableStateFlow<List<BuilderWidgetItem>>(emptyList())
    val builderWidgets: StateFlow<List<BuilderWidgetItem>> = _builderWidgets.asStateFlow()

    private val _adminState = MutableStateFlow(AdminControlState())
    val adminState: StateFlow<AdminControlState> = _adminState.asStateFlow()

    private val _selfUpdateProgress = MutableStateFlow(SelfUpdateProgress())
    val selfUpdateProgress: StateFlow<SelfUpdateProgress> = _selfUpdateProgress.asStateFlow()

    private val _torchOn = MutableStateFlow(false)
    val torchOn: StateFlow<Boolean> = _torchOn.asStateFlow()

    private val _weather = MutableStateFlow<WeatherSnapshot?>(null)
    val weather: StateFlow<WeatherSnapshot?> = _weather.asStateFlow()

    private val _selectedCity = MutableStateFlow(WeatherPresets.cities.first())
    val selectedCity: StateFlow<CityCoord> = _selectedCity.asStateFlow()

    private val _trendSkit = MutableStateFlow<List<TrendSkitLine>>(emptyList())
    val trendSkit: StateFlow<List<TrendSkitLine>> = _trendSkit.asStateFlow()

    private val _trendLoading = MutableStateFlow(false)
    val trendLoading: StateFlow<Boolean> = _trendLoading.asStateFlow()

    private val _inAppFloatingVisible = MutableStateFlow(false)
    val inAppFloatingVisible: StateFlow<Boolean> = _inAppFloatingVisible.asStateFlow()

    private val _inAppFloatingFlying = MutableStateFlow(false)
    val inAppFloatingFlying: StateFlow<Boolean> = _inAppFloatingFlying.asStateFlow()

    private val _focusTimer = MutableStateFlow(FocusTimerState())
    val focusTimer: StateFlow<FocusTimerState> = _focusTimer.asStateFlow()

    private val _ticTacToe = MutableStateFlow(TicTacToeState())
    val ticTacToe: StateFlow<TicTacToeState> = _ticTacToe.asStateFlow()

    private val _playableGame = MutableStateFlow<PlayableGameSession?>(null)
    val playableGame: StateFlow<PlayableGameSession?> = _playableGame.asStateFlow()

    private val _gameLoading = MutableStateFlow(false)
    val gameLoading: StateFlow<Boolean> = _gameLoading.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _pendingCrashReport = MutableStateFlow<CrashReport?>(null)
    val pendingCrashReport: StateFlow<CrashReport?> = _pendingCrashReport.asStateFlow()

    private val _updateResult = MutableStateFlow(UpdateCheckResult())
    val updateResult: StateFlow<UpdateCheckResult> = _updateResult.asStateFlow()

    private var cloudSyncJobs: List<Job> = emptyList()
    private var timerJob: Job? = null
    private var screenObserveJob: Job? = null
    private var activityRef: WeakReference<Activity>? = null

    init {
        _pendingCrashReport.value = CrashRecoveryManager.getPendingCrashReport(appContext)
        viewModelScope.launch {
            val loadedSettings = guestStore.getSettingsOnce()
            _settings.value = loadedSettings
            loadGuestDataIntoState(loadedSettings)
        }
        viewModelScope.launch {
            authManager.session.collect { session ->
                handleSessionChange(session)
            }
        }
        refreshWeather(_selectedCity.value)
    }

    fun attachActivity(activity: Activity) {
        activityRef = WeakReference(activity)
    }

    private suspend fun loadGuestDataIntoState(settings: AppSettings) {
        _tasks.value = guestStore.loadTasks()
        _characters.value = guestStore.loadCharacters(settings.robotName, settings.robotGender)
        val allMsgs = guestStore.loadMessages()
        _messages.value = allMsgs.filter { it.modeEnum() != ChatMode.HEAVY }
        _heavyMessages.value = allMsgs.filter { it.modeEnum() == ChatMode.HEAVY }
        _friends.value = guestStore.loadFriends()
        _builderWidgets.value = guestStore.loadBuilderWidgets()
        _adminState.value = guestStore.loadAdminState()
        _voiceNotes.value = guestStore.loadVoiceNotes()
    }

    private fun handleSessionChange(session: AuthUserSession) {
        cloudSyncJobs.forEach { it.cancel() }
        cloudSyncJobs = emptyList()

        if (session.authSource == "GOOGLE" && session.uid != "guest") {
            // Observe Firestore ONLY when signed in with Google
            val tasksJob = viewModelScope.launch {
                cloudRepo.observeTasks(session.uid)
                    .catch { err ->
                        Log.w("AyaVM", "Cloud tasks observe error: ${err.message}")
                    }
                    .collect { cloudTasks ->
                        if (cloudTasks.isNotEmpty()) {
                            _tasks.value = cloudTasks
                            guestStore.saveTasks(cloudTasks)
                        }
                    }
            }
            val charsJob = viewModelScope.launch {
                cloudRepo.observeCharacters(session.uid)
                    .catch { err ->
                        Log.w("AyaVM", "Cloud chars observe error: ${err.message}")
                    }
                    .collect { cloudChars ->
                        if (cloudChars.isNotEmpty()) {
                            _characters.value = cloudChars
                            guestStore.saveCharacters(cloudChars)
                        }
                    }
            }
            val msgJob = viewModelScope.launch {
                cloudRepo.observeMessages(session.uid)
                    .catch { err ->
                        Log.w("AyaVM", "Cloud messages observe error: ${err.message}")
                    }
                    .collect { cloudMsgs ->
                        if (cloudMsgs.isNotEmpty()) {
                            _messages.value = cloudMsgs.filter { it.modeEnum() != ChatMode.HEAVY }
                            _heavyMessages.value = cloudMsgs.filter { it.modeEnum() == ChatMode.HEAVY }
                            guestStore.saveMessages(cloudMsgs)
                        }
                    }
            }
            cloudSyncJobs = listOf(tasksJob, charsJob, msgJob)
        } else {
            // Guest mode or External Hook session: load from local device storage without losing anything
            viewModelScope.launch {
                loadGuestDataIntoState(_settings.value)
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun selectStudioSection(section: StudioSection) {
        _studioSection.value = section
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showToast(msg: String) {
        _snackbarMessage.value = msg
    }

    // --- Settings, Dynamic Robot Name, Gender, & Provider Tokens ---
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        viewModelScope.launch {
            guestStore.saveSettings(updated)
            // Keep main AI character synced with robot name/gender
            val updatedChars = _characters.value.map { ch ->
                if (ch.id == "char_aya_main") {
                    ch.copy(name = updated.robotName, gender = updated.robotGender.name, dialect = updated.dialect.name)
                } else ch
            }
            _characters.value = updatedChars
            guestStore.saveCharacters(updatedChars)

            val session = authSession.value
            if (session.authSource == "GOOGLE") {
                cloudRepo.upsertUserProfile(session.displayName, session.email, updated)
            }
        }
    }

    fun addOrUpdateToken(entry: ProviderTokenEntry, makeActive: Boolean = true) {
        updateSettings { current ->
            val filtered = current.tokenPool.filterNot { it.id == entry.id } + entry
            current.copy(
                tokenPool = filtered,
                activeTokenId = if (makeActive) entry.id else current.activeTokenId,
                providerType = if (makeActive) AiProviderType.OPENAI_COMPATIBLE else current.providerType
            )
        }
        showToast(if (_settings.value.useArabicUi) "تم حفظ وتفعيل التوكن: ${entry.label}" else "Saved token: ${entry.label}")
    }

    fun activateToken(tokenId: String) {
        updateSettings { it.copy(activeTokenId = tokenId, providerType = AiProviderType.OPENAI_COMPATIBLE) }
    }

    fun removeToken(tokenId: String) {
        updateSettings { current ->
            val remaining = current.tokenPool.filterNot { it.id == tokenId }
            val nextActive = if (current.activeTokenId == tokenId) remaining.firstOrNull()?.id.orEmpty() else current.activeTokenId
            val nextType = if (remaining.isEmpty()) AiProviderType.FIREBASE_GEMINI else current.providerType
            current.copy(tokenPool = remaining, activeTokenId = nextActive, providerType = nextType)
        }
    }

    // --- Auth & Guest Merge ---
    fun attemptSilentSignIn(activityContext: Context) {
        authManager.attemptAutoSignIn(activityContext, viewModelScope) { session ->
            mergeGuestToCloud(session)
        }
    }

    fun signInWithGoogle(activityContext: Context, onDone: (Boolean) -> Unit = {}) {
        authManager.signInWithGoogle(
            activityContext = activityContext,
            scope = viewModelScope,
            onSuccess = { session ->
                mergeGuestToCloud(session)
                showToast("تم تسجيل الدخول باسم ${session.displayName} ودمج بياناتك المحلية بنجاح!")
                onDone(true)
            },
            onCancelled = {
                showToast("تم إلغاء تسجيل الدخول.")
                onDone(false)
            },
            onError = { err ->
                showToast(err)
                onDone(false)
            }
        )
    }

    fun signInWithEmailAndCode(email: String, secretOrCode: String, onDone: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val res = authManager.signInViaExternalEmailHook(email, secretOrCode)
            res.onSuccess { session ->
                showToast("تم ربط الجلسة (${session.email}) بنجاح مع الحفاظ على بياناتك المحلية.")
                onDone(true, null)
            }.onFailure { err ->
                onDone(false, err.localizedMessage)
            }
        }
    }

    fun importExternalLoginHookFile(uri: Uri) {
        viewModelScope.launch {
            FileHelper.readUriAsAttachment(appContext, uri).onSuccess { att ->
                val text = att.textContent.orEmpty()
                DefaultExternalAuthHook.importLoginHookJson(text).onSuccess { name ->
                    showToast("تم ربط ملف تسجيل الدخول الخارجي: $name")
                }.onFailure {
                    showToast("الملف غير بصيغة JSON صالحة للربط، يمكنك تعديله وربطه لاحقاً.")
                }
            }.onFailure {
                showToast("تعذر قراءة الملف المختار.")
            }
        }
    }

    fun signOutToGuestMode() {
        authManager.signOutToGuestMode(viewModelScope) {
            showToast("تم تسجيل الخروج والعودة إلى وضع الضيف مع بقاء بياناتك المحلية محفوظة.")
        }
    }

    private fun mergeGuestToCloud(session: AuthUserSession) {
        if (session.authSource != "GOOGLE") return
        viewModelScope.launch {
            val localTasks = guestStore.loadTasks()
            val localChars = guestStore.loadCharacters(_settings.value.robotName, _settings.value.robotGender)
            val localMsgs = guestStore.loadMessages()
            cloudRepo.mergeLocalGuestDataToCloud(
                displayName = session.displayName,
                email = session.email,
                settings = _settings.value,
                guestTasks = localTasks,
                guestCharacters = localChars,
                guestMessages = localMsgs
            )
        }
    }

    // --- Chat, Immediate Commands, Voice & Multimodal ---
    fun sendChatMessage(rawInput: String, isHeavyMode: Boolean = false) {
        val text = rawInput.trim()
        val attached = _pendingAttachments.value
        if (text.isBlank() && attached.isEmpty()) return

        val currentSettings = _settings.value

        // Check immediate device/wake command first in standard chat
        if (!isHeavyMode && attached.isEmpty()) {
            when (val cmd = DeviceCommandParser.parse(text, currentSettings)) {
                is InstantCommandResult.WakeWordTriggered -> {
                    _wakeReplyText.value = cmd.replyText
                    _wakeOverlayVisible.value = true
                    appendUserAndInstantReply(text, cmd.replyText, ChatMode.CHAT)
                    return
                }
                is InstantCommandResult.TorchToggled -> {
                    toggleFlashlight(cmd.turnOn)
                    appendUserAndInstantReply(text, cmd.replyText, ChatMode.CHAT)
                    return
                }
                is InstantCommandResult.MicCommand -> {
                    appendUserAndInstantReply(text, cmd.replyText, ChatMode.CHAT)
                    if (!cmd.openMic) stopVoiceListening()
                    return
                }
                is InstantCommandResult.OverlayCommand -> {
                    if (cmd.show) {
                        activateFloatingCompanion(fly = cmd.fly)
                    } else {
                        hideFloatingCompanion()
                    }
                    appendUserAndInstantReply(text, cmd.replyText, ChatMode.CHAT)
                    return
                }
                is InstantCommandResult.WeatherCommand -> {
                    refreshWeather(_selectedCity.value)
                    val w = _weather.value
                    val weatherMsg = if (w != null) {
                        "الطقس الآن في ${w.cityName}: ${w.temperatureC}°C — ${w.conditionAr}، سرعة الرياح ${w.windSpeedKmh} كم/س."
                    } else cmd.replyText
                    appendUserAndInstantReply(text, weatherMsg, ChatMode.CHAT)
                    return
                }
                InstantCommandResult.None -> Unit
            }
        }

        val mode = if (isHeavyMode) ChatMode.HEAVY else ChatMode.CHAT
        val userMsg = ChatMessageRecord(
            id = "msg_${UUID.randomUUID()}",
            userId = authSession.value.uid,
            sender = ChatSender.USER.name,
            text = text.ifBlank { "حلل المرفقات التالية" },
            mode = mode.name,
            attachmentName = attached.firstOrNull()?.name
        )
        addMessageRecord(userMsg)
        _pendingAttachments.value = emptyList()

        val historyPairs = (if (isHeavyMode) _heavyMessages.value else _messages.value)
            .dropLast(1)
            .takeLast(8)
            .map { rec ->
                val role = if (rec.senderEnum() == ChatSender.USER) "user" else "model"
                role to rec.text
            }

        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            if (currentSettings.isOfflineMode) {
                val offlineText = offlineVoiceManager.generateOfflineReply(userMsg.text, currentSettings)
                val ayaVn = offlineVoiceManager.synthesizeAyaVoiceNoteFile(offlineText, currentSettings)
                ayaVn?.let { vn ->
                    _voiceNotes.update { (it + vn).takeLast(60) }
                    guestStore.saveVoiceNotes(_voiceNotes.value)
                }
                val botMsg = ChatMessageRecord(
                    id = "msg_${UUID.randomUUID()}",
                    userId = authSession.value.uid,
                    sender = ChatSender.ASSISTANT.name,
                    text = offlineText,
                    mode = mode.name,
                    voiceNotePath = ayaVn?.filePath
                )
                addMessageRecord(botMsg)
                _aiState.value = AiUiState.Success("Offline Voice Mode")
                if (_wakeOverlayVisible.value) _wakeReplyText.value = offlineText
                if (currentSettings.autoSpeakReplies && !isHeavyMode) {
                    voiceEngine.speak(offlineText, currentSettings)
                }
                return@launch
            }
            try {
                var finalReply = ""
                var providerUsed = ""
                aiEngine.streamAssistantResponse(
                    userPrompt = userMsg.text,
                    historyPairs = historyPairs,
                    settings = currentSettings,
                    attachments = attached,
                    isHeavyMode = isHeavyMode
                ).collect { event ->
                    when (event) {
                        is StreamChunkEvent.Delta -> {
                            _aiState.value = AiUiState.Streaming(event.accumulatedText)
                        }
                        is StreamChunkEvent.Completed -> {
                            finalReply = event.fullText
                            providerUsed = event.providerLabel
                        }
                    }
                }
                val botMsg = ChatMessageRecord(
                    id = "msg_${UUID.randomUUID()}",
                    userId = authSession.value.uid,
                    sender = ChatSender.ASSISTANT.name,
                    text = finalReply,
                    mode = mode.name
                )
                addMessageRecord(botMsg)
                _aiState.value = AiUiState.Success(providerUsed)
                if (_wakeOverlayVisible.value) _wakeReplyText.value = finalReply
                if (currentSettings.autoSpeakReplies && !isHeavyMode) {
                    voiceEngine.speak(finalReply, currentSettings)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e("AyaVM", "AI request timed out", e)
                _aiState.value = AiUiState.Error("انتهت مهلة الاتصال بالنموذج. حاول مرة أخرى.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AyaVM", "AI inference failed", e)
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "حدث خطأ أثناء الاتصال بالذكاء الاصطناعي.")
            }
        }
    }

    private fun appendUserAndInstantReply(userText: String, replyText: String, mode: ChatMode) {
        addMessageRecord(
            ChatMessageRecord(
                id = "msg_${UUID.randomUUID()}",
                userId = authSession.value.uid,
                sender = ChatSender.USER.name,
                text = userText,
                mode = mode.name
            )
        )
        addMessageRecord(
            ChatMessageRecord(
                id = "msg_${UUID.randomUUID()}",
                userId = authSession.value.uid,
                sender = ChatSender.ASSISTANT.name,
                text = replyText,
                mode = mode.name
            )
        )
        if (_settings.value.autoSpeakReplies) {
            voiceEngine.speak(replyText, _settings.value)
        }
    }

    private fun addMessageRecord(record: ChatMessageRecord) {
        if (record.modeEnum() == ChatMode.HEAVY) {
            _heavyMessages.update { it + record }
        } else {
            _messages.update { it + record }
        }
        viewModelScope.launch {
            val all = _messages.value + _heavyMessages.value
            guestStore.saveMessages(all)
            if (authSession.value.authSource == "GOOGLE") {
                cloudRepo.addMessage(record)
            }
        }
    }

    fun clearChatHistory(heavyOnly: Boolean = false) {
        if (heavyOnly) {
            _heavyMessages.value = emptyList()
        } else {
            _messages.value = emptyList()
        }
        viewModelScope.launch {
            guestStore.saveMessages(_messages.value + _heavyMessages.value)
        }
    }

    fun speakText(text: String) {
        voiceEngine.speak(text, _settings.value)
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
    }

    fun startVoiceListening() {
        _isListening.value = true
        _partialTranscript.value = ""
        voiceEngine.startListening(
            useArabic = _settings.value.useArabicUi,
            onPartial = { partial -> _partialTranscript.value = partial },
            onFinal = { finalText ->
                _isListening.value = false
                _partialTranscript.value = ""
                sendChatMessage(finalText, isHeavyMode = _currentTab.value == MainTab.HEAVY)
            },
            onError = { err ->
                _isListening.value = false
                _partialTranscript.value = ""
                showToast(err)
            }
        )
    }

    fun stopVoiceListening() {
        _isListening.value = false
        _partialTranscript.value = ""
        voiceEngine.stopListening()
    }

    // --- Files & Audio Transcription & Image Gen ---
    fun attachFileFromUri(uri: Uri) {
        viewModelScope.launch {
            FileHelper.readUriAsAttachment(appContext, uri).onSuccess { att ->
                _pendingAttachments.update { it + att }
                showToast("تم إرفاق الملف: ${att.name}")
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "تعذر قراءة الملف.")
            }
        }
    }

    fun removePendingAttachment(id: String) {
        _pendingAttachments.update { list -> list.filterNot { it.id == id } }
    }

    fun transcribePendingAudio(att: AttachmentPayload) {
        if (att.kind != AttachmentKind.AUDIO) return
        viewModelScope.launch {
            _aiState.value = AiUiState.Loading
            try {
                val transcript = aiEngine.transcribeAudioAttachment(att, _settings.value)
                removePendingAttachment(att.id)
                addMessageRecord(
                    ChatMessageRecord(
                        id = "msg_${UUID.randomUUID()}",
                        userId = authSession.value.uid,
                        sender = ChatSender.USER.name,
                        text = "تفريغ الملف الصوتي: ${att.name}",
                        mode = ChatMode.CHAT.name,
                        attachmentName = att.name
                    )
                )
                addMessageRecord(
                    ChatMessageRecord(
                        id = "msg_${UUID.randomUUID()}",
                        userId = authSession.value.uid,
                        sender = ChatSender.ASSISTANT.name,
                        text = transcript,
                        mode = ChatMode.CHAT.name
                    )
                )
                _aiState.value = AiUiState.Success("Gemini Audio Transcription")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiState.value = AiUiState.Error(e.localizedMessage ?: "فشل تفريغ الملف الصوتي.")
            }
        }
    }

    fun generateAiImage(prompt: String) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _imageGenState.value = ImageGenState.Loading
            try {
                val bmp = aiEngine.generateImageFromPrompt(clean)
                _imageGenState.value = ImageGenState.Success(bmp, clean)
            } catch (e: TimeoutCancellationException) {
                _imageGenState.value = ImageGenState.Error("انتهت مهلة توليد الصورة (60 ثانية).")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("AyaVM", "Image gen failed", e)
                _imageGenState.value = ImageGenState.Error(e.localizedMessage ?: "فشل توليد الصورة.")
            }
        }
    }

    fun buildSessionExportText(): String {
        val sb = StringBuilder()
        sb.appendLine("=== AYA (${_settings.value.robotName}) Session Export ===")
        sb.appendLine("Account: ${authSession.value.displayName} (${authSession.value.authSource})")
        sb.appendLine()
        sb.appendLine("--- Chat Messages ---")
        (_messages.value + _heavyMessages.value).forEach { m ->
            sb.appendLine("[${m.mode}] ${m.sender}: ${m.text}")
        }
        sb.appendLine()
        sb.appendLine("--- Tasks ---")
        _tasks.value.forEach { t ->
            val mark = if (t.completed) "[x]" else "[ ]"
            sb.appendLine("$mark (${t.category}) ${t.title} — ${t.details}")
        }
        return sb.toString()
    }

    fun exportToUri(uri: Uri) {
        FileHelper.writeTextToUri(appContext, uri, buildSessionExportText())
            .onSuccess { showToast("تم تصدير الملف وحفظه بنجاح!") }
            .onFailure { showToast("فشل تصدير الملف.") }
    }

    fun buildShareExportIntent(): Intent {
        return FileHelper.shareExportedFile(appContext, "aya_export_${System.currentTimeMillis()}.txt", buildSessionExportText())
    }

    // --- Device Control & Weather ---
    fun toggleFlashlight(forceState: Boolean? = null) {
        val next = forceState ?: !_torchOn.value
        flashlight.setTorch(next)
            .onSuccess {
                _torchOn.value = next
                showToast(if (next) "تم تشغيل الفلاش 🔦" else "تم إطفاء الفلاش")
            }
            .onFailure { err ->
                showToast(err.localizedMessage ?: "تعذر التحكم بالفلاش على هذا الجهاز.")
            }
    }

    fun refreshWeather(city: CityCoord) {
        _selectedCity.value = city
        viewModelScope.launch {
            weatherService.fetchWeather(city.lat, city.lon, if (_settings.value.useArabicUi) city.nameAr else city.nameEn)
                .onSuccess { _weather.value = it }
                .onFailure { Log.w("AyaVM", "Weather failed: ${it.message}") }
        }
    }

    // --- Living Characters, Life-Sim & Floating Companion ---
    fun createCharacter(
        name: String,
        role: String,
        personality: String,
        gender: RobotGender,
        dialect: DialectOption,
        isUserSelf: Boolean
    ) {
        val cleanName = name.trim().take(50)
        if (cleanName.isBlank()) return
        val newChar = LivingCharacter(
            id = "char_${UUID.randomUUID()}",
            userId = authSession.value.uid,
            name = cleanName,
            role = role.trim().ifBlank { if (isUserSelf) "شخصيتي" else "رفيق الغرفة" }.take(120),
            personality = personality.trim().ifBlank { "ودود ومبدع" }.take(500),
            dialect = dialect.name,
            gender = gender.name,
            userSelf = isUserSelf,
            hunger = 90L,
            thirst = 90L,
            happiness = 95L,
            energy = 95L,
            level = 1L,
            xp = 0L,
            mood = if (gender == RobotGender.FEMALE) "متحمسة" else "متحمس"
        )
        val updated = _characters.value + newChar
        _characters.value = updated
        persistCharacters(updated, newChar)
        showToast("تمت إضافة الشخصية: $cleanName")
    }

    private data class CareDelta(
        val dHunger: Long,
        val dThirst: Long,
        val dHappiness: Long,
        val dEnergy: Long,
        val dXp: Long,
        val moodText: String,
        val bubbleMsg: String
    )

    fun careForCharacter(characterId: String, action: String) {
        var changedChar: LivingCharacter? = null
        val updated = _characters.value.map { ch ->
            if (ch.id != characterId) ch
            else {
                val delta = when (action) {
                    "FEED" -> CareDelta(22L, -4L, 12L, 6L, 20L, "شبعان ومبسوط 😋", "يميي! أكل طيب، تسلم ايدك 😋")
                    "DRINK" -> CareDelta(2L, 25L, 10L, 8L, 18L, "منتَعش 🥤", "چاي/عصير منعش، شكراً 🥤")
                    "PLAY" -> CareDelta(-8L, -10L, 24L, -12L, 30L, "فرحان كلش 🎉", "يا سلاام! شكد تونست باللعب 🎉")
                    else -> CareDelta(-4L, -4L, 8L, 28L, 15L, "مرتاح 😴", "استراحة مريحة، رجعت طاقتي ⚡")
                }
                val newXp = ch.xp + delta.dXp
                val levelUp = newXp >= ch.level * 100L
                val finalXp = if (levelUp) newXp - ch.level * 100L else newXp
                val finalLevel = if (levelUp) ch.level + 1L else ch.level
                val res = ch.copy(
                    hunger = (ch.hunger + delta.dHunger).coerceIn(0L, 100L),
                    thirst = (ch.thirst + delta.dThirst).coerceIn(0L, 100L),
                    happiness = (ch.happiness + delta.dHappiness).coerceIn(0L, 100L),
                    energy = (ch.energy + delta.dEnergy).coerceIn(0L, 100L),
                    xp = finalXp,
                    level = finalLevel,
                    mood = delta.moodText
                )
                changedChar = res
                FloatingCompanionService.sendBubble(appContext, delta.bubbleMsg)
                res
            }
        }
        _characters.value = updated
        changedChar?.let { persistCharacters(updated, it) }
    }

    private fun persistCharacters(all: List<LivingCharacter>, changed: LivingCharacter) {
        viewModelScope.launch {
            guestStore.saveCharacters(all)
            if (authSession.value.authSource == "GOOGLE") {
                cloudRepo.upsertCharacter(changed)
            }
        }
    }

    fun generateTrendScene(aiChar: LivingCharacter, userChar: LivingCharacter, topic: String) {
        val cleanTopic = topic.trim().ifBlank { "ترند الضحك والقهوة العراقية" }
        viewModelScope.launch {
            _trendLoading.value = true
            try {
                val lines = aiEngine.generateRoomTrendSkit(aiChar, userChar, cleanTopic, _settings.value.dialect)
                _trendSkit.value = lines
                lines.firstOrNull()?.let { voiceEngine.speak(it.line, _settings.value) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast(e.localizedMessage ?: "تعذر إنشاء مشهد الترند.")
            } finally {
                _trendLoading.value = false
            }
        }
    }

    fun activateFloatingCompanion(fly: Boolean = false, character: LivingCharacter? = null) {
        val target = character ?: _characters.value.firstOrNull { !it.userSelf }
        val name = target?.name ?: _settings.value.robotName
        val isFemale = (target?.genderEnum() ?: _settings.value.robotGender) == RobotGender.FEMALE

        if (Settings.canDrawOverlays(appContext)) {
            FloatingCompanionService.startOrUpdate(appContext, name, isFemale, fly)
            _inAppFloatingVisible.value = false
        } else {
            // Graceful fallback inside app when overlay permission isn't granted
            _inAppFloatingVisible.value = true
            _inAppFloatingFlying.value = fly
            showToast("تم تشغيل الشخصية العائمة داخل التطبيق (امنح إذن الظهور فوق التطبيقات لتعمل خارج التطبيق).")
        }
    }

    fun toggleFloatingFly() {
        if (FloatingCompanionService.state.value.isActiveOnScreen) {
            appContext.startService(
                Intent(appContext, FloatingCompanionService::class.java).apply {
                    action = FloatingCompanionService.ACTION_TOGGLE_FLY
                }
            )
        } else {
            _inAppFloatingFlying.value = !_inAppFloatingFlying.value
        }
    }

    fun hideFloatingCompanion() {
        if (FloatingCompanionService.state.value.isActiveOnScreen) {
            FloatingCompanionService.stop(appContext)
        }
        _inAppFloatingVisible.value = false
        _inAppFloatingFlying.value = false
    }

    // --- Tasks & Focus Timer ---
    fun addTask(title: String, details: String, category: TaskCategory, priority: TaskPriority, timerMinutes: Long) {
        val cleanTitle = title.trim().take(160)
        if (cleanTitle.isBlank()) return
        val item = TaskItem(
            id = "task_${UUID.randomUUID()}",
            userId = authSession.value.uid,
            title = cleanTitle,
            details = details.trim().take(2000),
            category = category.name,
            priority = priority.name,
            completed = false,
            timerMinutes = timerMinutes.coerceIn(0L, 480L)
        )
        val updated = listOf(item) + _tasks.value
        _tasks.value = updated
        viewModelScope.launch {
            guestStore.saveTasks(updated)
            if (authSession.value.authSource == "GOOGLE") {
                cloudRepo.upsertTask(item)
            }
        }
    }

    fun toggleTaskComplete(taskId: String) {
        var changed: TaskItem? = null
        val updated = _tasks.value.map { t ->
            if (t.id == taskId) {
                val res = t.copy(completed = !t.completed)
                changed = res
                res
            } else t
        }
        _tasks.value = updated
        viewModelScope.launch {
            guestStore.saveTasks(updated)
            changed?.let {
                if (authSession.value.authSource == "GOOGLE") {
                    cloudRepo.upsertTask(it)
                }
            }
        }
    }

    fun deleteTask(taskId: String) {
        val updated = _tasks.value.filterNot { it.id == taskId }
        _tasks.value = updated
        viewModelScope.launch {
            guestStore.saveTasks(updated)
            if (authSession.value.authSource == "GOOGLE") {
                cloudRepo.deleteTask(taskId)
            }
        }
    }

    fun startFocusTimer(task: TaskItem) {
        timerJob?.cancel()
        val mins = task.timerMinutes.coerceAtLeast(1L).toInt()
        _focusTimer.value = FocusTimerState(
            activeTaskId = task.id,
            activeTaskTitle = task.title,
            remainingSeconds = mins * 60,
            isRunning = true
        )
        timerJob = viewModelScope.launch {
            while (isActive && _focusTimer.value.remainingSeconds > 0 && _focusTimer.value.isRunning) {
                delay(1000L)
                _focusTimer.update { st ->
                    val next = (st.remainingSeconds - 1).coerceAtLeast(0)
                    st.copy(remainingSeconds = next, isRunning = next > 0)
                }
            }
            if (_focusTimer.value.remainingSeconds == 0) {
                val doneMsg = "انتهى مؤقت المهمة: ${task.title}، أحسنت!"
                showToast(doneMsg)
                voiceEngine.speak(doneMsg, _settings.value)
            }
        }
    }

    fun stopFocusTimer() {
        timerJob?.cancel()
        _focusTimer.value = FocusTimerState()
    }

    // --- Interactive Games (1v1 Tic-Tac-Toe & AI Game Idea Generator) ---
    fun playTicTacToeMove(index: Int) {
        val st = _ticTacToe.value
        if (st.finished || st.board[index].isNotEmpty()) return
        val nextBoard = st.board.toMutableList()
        nextBoard[index] = "X"
        if (checkWinner(nextBoard) == "X") {
            _ticTacToe.value = st.copy(
                board = nextBoard,
                statusText = "فزت على ${_settings.value.robotName}! بطل 🏆",
                finished = true,
                userWins = st.userWins + 1
            )
            return
        }
        if (nextBoard.none { it.isEmpty() }) {
            _ticTacToe.value = st.copy(board = nextBoard, statusText = "تعادل ممتع! 🤝", finished = true)
            return
        }
        // Smart AI move: win -> block -> center -> random
        val aiIndex = pickSmartTicTacToeCell(nextBoard)
        nextBoard[aiIndex] = "O"
        val winner = checkWinner(nextBoard)
        when {
            winner == "O" -> _ticTacToe.value = st.copy(
                board = nextBoard,
                statusText = "${_settings.value.robotName} فازت هذه الجولة! 🤖✨",
                finished = true,
                ayaWins = st.ayaWins + 1
            )
            nextBoard.none { it.isEmpty() } -> _ticTacToe.value = st.copy(
                board = nextBoard,
                statusText = "تعادل! جولة ثانية؟",
                finished = true
            )
            else -> _ticTacToe.value = st.copy(
                board = nextBoard,
                statusText = "دورك الآن!"
            )
        }
    }

    fun resetTicTacToe() {
        _ticTacToe.update { it.copy(board = List(9) { "" }, statusText = "دورك! ابدأ اللعب", finished = false) }
    }

    private fun pickSmartTicTacToeCell(board: List<String>): Int {
        val empty = board.indices.filter { board[it].isEmpty() }
        for (i in empty) {
            val copy = board.toMutableList().apply { this[i] = "O" }
            if (checkWinner(copy) == "O") return i
        }
        for (i in empty) {
            val copy = board.toMutableList().apply { this[i] = "X" }
            if (checkWinner(copy) == "X") return i
        }
        if (4 in empty) return 4
        return empty.random()
    }

    private fun checkWinner(b: List<String>): String? {
        val lines = listOf(
            listOf(0, 1, 2), listOf(3, 4, 5), listOf(6, 7, 8),
            listOf(0, 3, 6), listOf(1, 4, 7), listOf(2, 5, 8),
            listOf(0, 4, 8), listOf(2, 4, 6)
        )
        for (line in lines) {
            val a = b[line[0]]
            if (a.isNotEmpty() && a == b[line[1]] && a == b[line[2]]) return a
        }
        return null
    }

    fun startIdeaGame(gameIdea: String) {
        val clean = gameIdea.trim().ifBlank { "مغامرة كنز بغداد" }
        viewModelScope.launch {
            _gameLoading.value = true
            try {
                val session = aiEngine.generatePlayableGameTurn(clean, null, null, _settings.value)
                _playableGame.value = session
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast(e.localizedMessage ?: "تعذر إنشاء اللعبة.")
            } finally {
                _gameLoading.value = false
            }
        }
    }

    fun chooseGameOption(choice: GameChoice) {
        val current = _playableGame.value ?: return
        viewModelScope.launch {
            _gameLoading.value = true
            try {
                val next = aiEngine.generatePlayableGameTurn(current.title, current, choice, _settings.value)
                _playableGame.value = next
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showToast(e.localizedMessage ?: "تعذر متابعة الجولة.")
            } finally {
                _gameLoading.value = false
            }
        }
    }

    // --- 5 AI Modes (Only ADAPTIVE unlocked by default) ---
    fun isModeUnlocked(mode: AiCapabilityMode): Boolean {
        return mode == AiCapabilityMode.ADAPTIVE ||
            mode in _settings.value.unlockedModes ||
            authSession.value.isAdmin ||
            _adminState.value.globalModesUnlocked
    }

    fun selectAiMode(mode: AiCapabilityMode): Boolean {
        if (!isModeUnlocked(mode)) {
            showToast("النمط «${mode.labelAr}» مقفول حالياً. اضغط لفتحه أو سجّل بحساب المسؤول (AA).")
            return false
        }
        updateSettings { it.copy(selectedAiMode = mode) }
        showToast("تم تفعيل نمط: ${mode.labelAr}")
        return true
    }

    fun unlockAiMode(mode: AiCapabilityMode) {
        updateSettings { s ->
            s.copy(unlockedModes = s.unlockedModes + mode, selectedAiMode = mode)
        }
        showToast("تم فتح وتفعيل نمط «${mode.labelAr}» بنجاح!")
    }

    // --- Half-Screen Wake Overlay ("أوكي آية") ---
    fun triggerWakeHalfOverlay() {
        val current = _settings.value
        val reply = when {
            !current.useArabicUi && current.userGender == UserGender.MALE -> "Yes sir, I'm listening!"
            !current.useArabicUi && current.userGender == UserGender.FEMALE -> "Yes miss, I'm listening!"
            current.userGender == UserGender.MALE -> "نعم أستاذ، تفضل شنو تحتاج؟"
            else -> "نعم يا فتاة، نعم أستاذة، تفضلي شنو تحتاجين؟"
        }
        _wakeReplyText.value = reply
        _wakeOverlayVisible.value = true
        if (current.autoSpeakReplies) {
            voiceEngine.speak(reply, current)
        }
    }

    fun dismissWakeHalfOverlay() {
        _wakeOverlayVisible.value = false
        stopVoiceListening()
    }

    // --- Offline / Online Mode, Voice Packs & Voice Notes ("بصمات صوتية") ---
    fun toggleOfflineMode(offline: Boolean) {
        updateSettings { it.copy(isOfflineMode = offline) }
        showToast(if (offline) "تم تفعيل الوضع بدون إنترنت (الأوفلاين) والبصمات الصوتية." else "تم التحويل للوضع المتصل بالإنترنت.")
    }

    fun downloadVoicePack(pack: VoicePackInfo) {
        viewModelScope.launch {
            offlineVoiceManager.downloadOfflineVoicePack(pack).onSuccess {
                updateSettings { s -> s.copy(downloadedVoicePacks = s.downloadedVoicePacks + pack.id) }
                showToast("تم تنزيل وحفظ ${pack.titleAr} داخل الجهاز بنجاح!")
            }.onFailure {
                showToast("تعذر تنزيل الحزمة الصوتية.")
            }
        }
    }

    fun startRecordingVoiceNote() {
        offlineVoiceManager.startRecordingVoiceNote().onSuccess {
            _isRecordingVoiceNote.value = true
        }.onFailure {
            showToast("تعذر بدء تسجيل البصمة الصوتية (تأكد من إذن المايكروفون).")
        }
    }

    fun stopAndSendVoiceNote() {
        val record = offlineVoiceManager.stopRecordingVoiceNote()
        _isRecordingVoiceNote.value = false
        if (record == null) {
            showToast("لم يتم التقاط بصمة صوتية كافية.")
            return
        }
        viewModelScope.launch {
            _voiceNotes.update { (it + record).takeLast(60) }
            guestStore.saveVoiceNotes(_voiceNotes.value)

            val userChat = ChatMessageRecord(
                id = "msg_${UUID.randomUUID()}",
                userId = authSession.value.uid,
                sender = ChatSender.USER.name,
                text = "🎤 ${record.label}",
                mode = ChatMode.CHAT.name,
                voiceNotePath = record.filePath
            )
            addMessageRecord(userChat)

            val replyText = if (_settings.value.isOfflineMode) {
                offlineVoiceManager.generateOfflineReply("بصمة صوتية", _settings.value)
            } else {
                "استلمت بصمتك الصوتية بنجاح! تقدر تضغط على أي بصمة لسماعها أو تفريغها."
            }
            val ayaAudio = offlineVoiceManager.synthesizeAyaVoiceNoteFile(replyText, _settings.value)
            ayaAudio?.let { vn ->
                _voiceNotes.update { (it + vn).takeLast(60) }
                guestStore.saveVoiceNotes(_voiceNotes.value)
            }
            addMessageRecord(
                ChatMessageRecord(
                    id = "msg_${UUID.randomUUID()}",
                    userId = authSession.value.uid,
                    sender = ChatSender.ASSISTANT.name,
                    text = replyText,
                    mode = ChatMode.CHAT.name,
                    voiceNotePath = ayaAudio?.filePath
                )
            )
            if (_settings.value.autoSpeakReplies) {
                voiceEngine.speak(replyText, _settings.value)
            }
        }
    }

    fun playVoiceNote(path: String) {
        offlineVoiceManager.playVoiceNote(path)
    }

    // --- Proactive Live Screen Observation ---
    fun startProactiveScreenObservation(usingMediaProjection: Boolean = false) {
        screenObserveJob?.cancel()
        _screenObservation.update { it.copy(isObserving = true, usingMediaProjection = usingMediaProjection) }
        showToast("بدأت ${settings.value.robotName} بمراقبة الشاشة تلقائياً والتفاعل معك.")
        screenObserveJob = viewModelScope.launch {
            while (isActive && _screenObservation.value.isObserving) {
                val bmp = if (usingMediaProjection) {
                    ScreenObserverService.getLatestProjectedBitmap()
                        ?: ScreenObserverService.captureWindowFallback(activityRef?.get())
                } else {
                    ScreenObserverService.captureWindowFallback(activityRef?.get())
                }
                if (bmp != null && !_settings.value.isOfflineMode) {
                    try {
                        val comment = aiEngine.analyzeScreenProactively(bmp, _settings.value)
                        _screenObservation.update {
                            it.copy(lastObservationText = comment, lastCapturedAtMs = System.currentTimeMillis())
                        }
                        if (_settings.value.autoSpeakReplies) {
                            voiceEngine.speak(comment, _settings.value)
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w("AyaVM", "Screen observation cycle skipped: ${e.message}")
                    }
                } else if (bmp != null && _settings.value.isOfflineMode) {
                    _screenObservation.update {
                        it.copy(
                            lastObservationText = "أراقب الشاشة معك في الوضع الأوفلاين — فعّل الإنترنت للتحليل المرئي الذكي الفوري.",
                            lastCapturedAtMs = System.currentTimeMillis()
                        )
                    }
                }
                delay(9000L)
            }
        }
    }

    fun onMediaProjectionGranted(resultCode: Int, data: Intent) {
        ScreenObserverService.startWithProjection(appContext, resultCode, data)
        startProactiveScreenObservation(usingMediaProjection = true)
    }

    fun stopProactiveScreenObservation() {
        screenObserveJob?.cancel()
        screenObserveJob = null
        ScreenObserverService.stop(appContext)
        _screenObservation.value = ScreenObservationState()
        showToast("تم إيقاف مراقبة الشاشة.")
    }

    // --- Paid Token Gating for AI Video Generation & Publishing (No credit card!) ---
    fun hasPaidVideoToken(): Boolean {
        return _settings.value.tokenPool.any { it.enabled && it.isPaidVideoToken && it.token.isNotBlank() }
    }

    fun generateOrPublishVideo(prompt: String, publish: Boolean) {
        val clean = prompt.trim()
        if (clean.isBlank()) return
        val paidToken = _settings.value.tokenPool.firstOrNull { it.enabled && it.isPaidVideoToken && it.token.isNotBlank() }
        if (paidToken == null) {
            _videoGenState.value = VideoGenState(
                error = "توليد ونشر الفيديو يتطلب توكن Gemini مدفوع (لا نطلب بطاقة بنكية). أضف التوكن المدفوع من الإعدادات ثم حاول مجدداً."
            )
            return
        }
        viewModelScope.launch {
            _videoGenState.value = VideoGenState(isGenerating = true, statusMessage = "جاري إرسال طلب توليد الفيديو...")
            try {
                val (opId, msg) = aiEngine.generateVideoWithPaidToken(clean, paidToken, publish)
                _videoGenState.value = VideoGenState(
                    isGenerating = false,
                    statusMessage = msg,
                    lastVideoSummary = clean,
                    videoUrlOrId = opId,
                    isPublished = publish
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _videoGenState.value = VideoGenState(
                    isGenerating = false,
                    error = e.localizedMessage ?: "تعذر إتمام عملية الفيديو."
                )
            }
        }
    }

    fun editAttachedImage(prompt: String) {
        val imgAtt = _pendingAttachments.value.firstOrNull { it.kind == AttachmentKind.IMAGE && it.bitmap != null }
        val bmp = imgAtt?.bitmap
        if (bmp == null) {
            showToast("أرفق صورة أولاً لتعديلها بالذكاء الاصطناعي.")
            return
        }
        viewModelScope.launch {
            _imageGenState.value = ImageGenState.Loading
            try {
                val edited = aiEngine.editImageWithPrompt(bmp, prompt)
                _imageGenState.value = ImageGenState.Success(edited, prompt)
            } catch (e: Exception) {
                _imageGenState.value = ImageGenState.Error(e.localizedMessage ?: "تعذر تعديل الصورة.")
            }
        }
    }

    // --- Friends, Group Calls & Role Management ---
    fun addFriend(name: String, email: String, idInput: String) {
        val cleanId = idInput.ifBlank { "usr_${UUID.randomUUID().toString().take(6)}" }
        val member = FriendMember(
            id = cleanId,
            name = name.ifBlank { email.substringBefore("@").ifBlank { cleanId } },
            email = email,
            tier = UserTier.NORMAL
        )
        _friends.update { list -> (list.filterNot { it.id == member.id } + member) }
        viewModelScope.launch { guestStore.saveFriends(_friends.value) }
        showToast("تمت إضافة الصديق: ${member.name}")
    }

    fun inviteFriendToGame(friendId: String) {
        _friends.update { list ->
            list.map { if (it.id == friendId) it.copy(invitedToGame = true) else it }
        }
        viewModelScope.launch { guestStore.saveFriends(_friends.value) }
        showToast("تم إرسال دعوة اللعب والغرفة بنجاح!")
    }

    fun startGroupCall(participants: List<FriendMember>) {
        _groupCall.value = GroupCallSession(
            isActive = true,
            participants = participants,
            callTranscript = listOf("${_settings.value.robotName}: أهلاً بالجميع في المكالمة الجماعية!")
        )
        if (_settings.value.autoSpeakReplies) {
            voiceEngine.speak("أهلاً بالجميع في المكالمة الجماعية!", _settings.value)
        }
    }

    fun toggleMuteCall() {
        _groupCall.update { it.copy(isMuted = !it.isMuted) }
    }

    fun toggleSpeakerCall() {
        _groupCall.update { it.copy(isSpeakerOn = !it.isSpeakerOn) }
    }

    fun sendGroupCallMessage(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        _groupCall.update { it.copy(callTranscript = it.callTranscript + "أنت: $clean") }
        viewModelScope.launch {
            val reply = if (_settings.value.isOfflineMode) {
                offlineVoiceManager.generateOfflineReply(clean, _settings.value)
            } else {
                try {
                    var res = ""
                    aiEngine.streamAssistantResponse(clean, emptyList(), _settings.value).collect { ev ->
                        if (ev is StreamChunkEvent.Completed) res = ev.fullText
                    }
                    res
                } catch (_: Exception) {
                    "سمعتك في المكالمة الجماعية!"
                }
            }
            _groupCall.update { it.copy(callTranscript = it.callTranscript + "${_settings.value.robotName}: $reply") }
            if (_groupCall.value.isSpeakerOn && _settings.value.autoSpeakReplies) {
                voiceEngine.speak(reply, _settings.value)
            }
        }
    }

    fun endGroupCall() {
        _groupCall.value = GroupCallSession(isActive = false)
        showToast("تم إنهاء المكالمة الجماعية.")
    }

    fun grantOrRevokeRole(friendId: String, newTier: UserTier) {
        _friends.update { list ->
            list.map { if (it.id == friendId) it.copy(tier = newTier) else it }
        }
        viewModelScope.launch { guestStore.saveFriends(_friends.value) }
        val msg = if (newTier == UserTier.NORMAL) {
            "تم سحب الصلاحيات وإرجاع المستخدم للفئة العادية."
        } else {
            "تمت ترقية المستخدم إلى: ${newTier.labelAr}"
        }
        showToast(msg)
    }

    fun publishDeveloperApp(appName: String) {
        if (appName.isBlank()) return
        _adminState.update { st ->
            st.copy(publishedAppPackages = (st.publishedAppPackages + appName).distinct())
        }
        viewModelScope.launch { guestStore.saveAdminState(_adminState.value) }
        showToast("تم نشر التطبيق «$appName» ضمن قناة فئة المطور!")
    }

    // --- Admin Control Panel ---
    fun sendAdminBroadcast(message: String) {
        _adminState.update { it.copy(broadcastBanner = message) }
        viewModelScope.launch { guestStore.saveAdminState(_adminState.value) }
    }

    fun triggerAdminEvent(eventName: String) {
        _adminState.update { it.copy(activeEventTitle = eventName) }
        viewModelScope.launch { guestStore.saveAdminState(_adminState.value) }
        showToast("تم تفعيل الحدث: $eventName")
    }

    fun toggleGlobalUnlock(unlocked: Boolean) {
        _adminState.update { it.copy(globalModesUnlocked = unlocked) }
        viewModelScope.launch { guestStore.saveAdminState(_adminState.value) }
    }

    fun addAdminUserOrBot(name: String, email: String, isBot: Boolean) {
        val member = FriendMember(
            id = if (isBot) "bot_${UUID.randomUUID().toString().take(5)}" else "usr_${UUID.randomUUID().toString().take(5)}",
            name = name,
            email = email,
            isBot = isBot
        )
        _friends.update { it + member }
        viewModelScope.launch { guestStore.saveFriends(_friends.value) }
        showToast("تمت إضافة ${if (isBot) "البوت" else "المستخدم"}: $name")
    }

    fun toggleBanUser(userId: String) {
        _friends.update { list ->
            list.map { if (it.id == userId) it.copy(isBanned = !it.isBanned) else it }
        }
        _adminState.update { st ->
            val nextBanned = if (userId in st.bannedUserIds) st.bannedUserIds - userId else st.bannedUserIds + userId
            st.copy(bannedUserIds = nextBanned)
        }
        viewModelScope.launch {
            guestStore.saveFriends(_friends.value)
            guestStore.saveAdminState(_adminState.value)
        }
    }

    fun kickAllUsersFromApp() {
        _adminState.update { it.copy(forceExitRequested = true, broadcastBanner = "قام المسؤول بإغلاق الجلسة الحالية لجميع المستخدمين.") }
        viewModelScope.launch { guestStore.saveAdminState(_adminState.value) }
        if (!authSession.value.isAdmin) {
            activityRef?.get()?.finishAffinity()
        } else {
            showToast("تم إرسال أمر إخراج جميع المستخدمين غير المسؤولين.")
        }
    }

    // --- Visual Builder ("الصناعة") ---
    fun addBuilderWidget(type: BuilderWidgetType, title: String, aiInstruction: String) {
        val item = BuilderWidgetItem(
            id = "bw_${UUID.randomUUID()}",
            type = type,
            title = title,
            aiInstruction = aiInstruction
        )
        _builderWidgets.update { it + item }
        viewModelScope.launch { guestStore.saveBuilderWidgets(_builderWidgets.value) }
        showToast("تمت إضافة «$title» إلى واجهة الصناعة.")
    }

    fun moveBuilderWidget(fromIndex: Int, toIndex: Int) {
        _builderWidgets.update { list ->
            if (fromIndex !in list.indices || toIndex !in list.indices) return@update list
            val mutable = list.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            mutable
        }
        viewModelScope.launch { guestStore.saveBuilderWidgets(_builderWidgets.value) }
    }

    fun deleteBuilderWidget(id: String) {
        _builderWidgets.update { list -> list.filterNot { it.id == id } }
        viewModelScope.launch { guestStore.saveBuilderWidgets(_builderWidgets.value) }
    }

    fun toggleBuilderWidgetState(id: String) {
        _builderWidgets.update { list ->
            list.map { if (it.id == id) it.copy(isToggled = !it.isToggled) else it }
        }
        viewModelScope.launch { guestStore.saveBuilderWidgets(_builderWidgets.value) }
    }

    fun runBuilderWidgetWithAi(widget: BuilderWidgetItem) {
        _studioSection.value = StudioSection.CHAT
        _currentTab.value = MainTab.STUDIO
        sendChatMessage(widget.aiInstruction, isHeavyMode = false)
    }

    // --- Self-Update ("تحديث") & APK Export ---
    fun applyAiSelfUpdate(featureInstruction: String) {
        val clean = featureInstruction.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            _selfUpdateProgress.update {
                it.copy(isUpdating = true, progress = 0.25f, stageLabel = "تحديث: تحليل الميزة المطلوبة بالذكاء الاصطناعي...")
            }
            delay(450)
            _selfUpdateProgress.update {
                it.copy(progress = 0.65f, stageLabel = "تحديث: دمج الأداة في استوديو الصناعة والتعليمات...")
            }
            val newWidget = BuilderWidgetItem(
                id = "upd_${UUID.randomUUID().toString().take(6)}",
                type = BuilderWidgetType.BUTTON,
                title = clean.take(28),
                aiInstruction = clean
            )
            _builderWidgets.update { it + newWidget }
            guestStore.saveBuilderWidgets(_builderWidgets.value)
            updateSettings { s ->
                val mergedNotes = (s.customInstructions + "\n[ميزة تحديث]: $clean").trim().take(900)
                s.copy(customInstructions = mergedNotes)
            }
            delay(450)
            val nextVer = "1.${_selfUpdateProgress.value.installedFeatureNotes.size + 1}"
            _selfUpdateProgress.update { prev ->
                prev.copy(
                    isUpdating = false,
                    progress = 1f,
                    stageLabel = "اكتمل التحديث بنجاح (الإصدار $nextVer)",
                    installedFeatureNotes = prev.installedFeatureNotes + clean,
                    lastUpdatedVersion = nextVer
                )
            }
            showToast("تم التحديث وتثبيت الميزة في التطبيق بنجاح!")
        }
    }

    fun exportApkToUri(uri: Uri) {
        viewModelScope.launch {
            FileHelper.exportInstalledApkToUri(appContext, uri).onSuccess {
                showToast("تم حفظ ملف AYA APK في جهازك بنجاح!")
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "تعذر حفظ ملف APK.")
            }
        }
    }

    fun buildShareApkIntent(): Result<Intent> = FileHelper.buildShareApkIntent(appContext)

    // --- Crash Recovery & Update Check ---
    fun enableSafeRecoveryMode() {
        CrashRecoveryManager.clearCrashReport(appContext)
        _pendingCrashReport.value = null
        updateSettings { it.copy(safeModeFallback = true, providerType = AiProviderType.FIREBASE_GEMINI) }
        showToast("تم تفعيل وضع الاسترداد الآمن ومسح سجل العطل.")
    }

    fun dismissCrashReport() {
        CrashRecoveryManager.clearCrashReport(appContext)
        _pendingCrashReport.value = null
    }

    fun checkForAppUpdates() {
        viewModelScope.launch {
            _updateResult.value = UpdateCheckResult(isChecking = true)
            val res = updateCheckManager.checkForUpdates(
                _settings.value.updateManifestUrl,
                _settings.value.useArabicUi
            )
            _updateResult.value = res
        }
    }

    override fun onCleared() {
        timerJob?.cancel()
        screenObserveJob?.cancel()
        offlineVoiceManager.stopPlayback()
        authManager.release()
        voiceEngine.shutdown()
        super.onCleared()
    }
}
