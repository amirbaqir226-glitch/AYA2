package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.CrashRecoveryManager
import com.example.core.configureAppCheck
import com.example.model.MainTab
import com.example.model.RobotGender
import com.example.model.StudioSection
import com.example.overlay.FloatingCompanionService
import com.example.ui.components.AdminControlPanelDialog
import com.example.ui.components.AdminCrownWatermark
import com.example.ui.components.AnimatedRobotStage
import com.example.ui.components.BottomHalfWakeOverlay
import com.example.ui.components.InAppFloatingCompanionOverlay
import com.example.ui.modals.AccountSignInModal
import com.example.ui.modals.SettingsModal
import com.example.ui.screens.CharactersTrendsScreen
import com.example.ui.screens.ChatAndVoiceScreen
import com.example.ui.screens.FriendsAndCallsScreen
import com.example.ui.screens.GamesScreen
import com.example.ui.screens.HeavyTasksScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.VisualBuilderScreen
import com.example.ui.theme.AyaTheme
import com.example.viewmodel.AiUiState
import com.example.viewmodel.AyaViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashRecoveryManager.install(this)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            if (intent?.getBooleanExtra("EXTRA_WAKE_HALF_SHEET", false) == true) {
                setShowWhenLocked(true)
                setTurnScreenOn(true)
            }
        }

        setContent {
            val viewModel: AyaViewModel = viewModel()
            LaunchedEffect(Unit) {
                viewModel.attachActivity(this@MainActivity)
                if (intent?.getBooleanExtra("EXTRA_WAKE_HALF_SHEET", false) == true) {
                    viewModel.triggerWakeHalfOverlay()
                }
            }
            AyaRootScreen(viewModel = viewModel)
        }
    }
}

@Composable
fun AyaRootScreen(viewModel: AyaViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val session by viewModel.authSession.collectAsStateWithLifecycle()
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val studioSection by viewModel.studioSection.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val heavyMessages by viewModel.heavyMessages.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val imageGenState by viewModel.imageGenState.collectAsStateWithLifecycle()
    val videoGenState by viewModel.videoGenState.collectAsStateWithLifecycle()
    val tasks by viewModel.tasks.collectAsStateWithLifecycle()
    val characters by viewModel.characters.collectAsStateWithLifecycle()
    val pendingAttachments by viewModel.pendingAttachments.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val isRecordingVoiceNote by viewModel.isRecordingVoiceNote.collectAsStateWithLifecycle()
    val wakeOverlayVisible by viewModel.wakeOverlayVisible.collectAsStateWithLifecycle()
    val wakeReplyText by viewModel.wakeReplyText.collectAsStateWithLifecycle()
    val screenObservation by viewModel.screenObservation.collectAsStateWithLifecycle()
    val friends by viewModel.friends.collectAsStateWithLifecycle()
    val groupCall by viewModel.groupCall.collectAsStateWithLifecycle()
    val builderWidgets by viewModel.builderWidgets.collectAsStateWithLifecycle()
    val adminState by viewModel.adminState.collectAsStateWithLifecycle()
    val selfUpdateProgress by viewModel.selfUpdateProgress.collectAsStateWithLifecycle()
    val torchOn by viewModel.torchOn.collectAsStateWithLifecycle()
    val weather by viewModel.weather.collectAsStateWithLifecycle()
    val selectedCity by viewModel.selectedCity.collectAsStateWithLifecycle()
    val trendSkit by viewModel.trendSkit.collectAsStateWithLifecycle()
    val trendLoading by viewModel.trendLoading.collectAsStateWithLifecycle()
    val inAppFloatVisible by viewModel.inAppFloatingVisible.collectAsStateWithLifecycle()
    val inAppFloatFlying by viewModel.inAppFloatingFlying.collectAsStateWithLifecycle()
    val serviceFloatState by FloatingCompanionService.state.collectAsStateWithLifecycle()
    val focusTimer by viewModel.focusTimer.collectAsStateWithLifecycle()
    val ticTacToe by viewModel.ticTacToe.collectAsStateWithLifecycle()
    val playableGame by viewModel.playableGame.collectAsStateWithLifecycle()
    val gameLoading by viewModel.gameLoading.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val pendingCrash by viewModel.pendingCrashReport.collectAsStateWithLifecycle()
    val updateResult by viewModel.updateResult.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showSettings by remember { mutableStateOf(false) }
    var showAccount by remember { mutableStateOf(false) }
    var showWeatherDialog by remember { mutableStateOf(false) }
    var showAdminPanel by remember { mutableStateOf(false) }

    val mediaProjectionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        val data = res.data
        if (res.resultCode == Activity.RESULT_OK && data != null) {
            viewModel.onMediaProjectionGranted(res.resultCode, data)
        } else {
            // Fallback to proactive in-app window observation if system projection is declined
            viewModel.startProactiveScreenObservation(usingMediaProjection = false)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.attemptSilentSignIn(context)
    }

    LaunchedEffect(settings.backgroundWakeEnabled) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1 && context is Activity) {
            context.setShowWhenLocked(settings.backgroundWakeEnabled)
            context.setTurnScreenOn(settings.backgroundWakeEnabled)
        }
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val floatingActive = serviceFloatState.isActiveOnScreen || inAppFloatVisible
    val floatingFlying = serviceFloatState.isFlying || inAppFloatFlying
    val isArabic = settings.useArabicUi

    AyaTheme(darkTheme = settings.darkTheme, isRtl = isArabic) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val icon = when (tab) {
                                MainTab.STUDIO -> Icons.Filled.AutoAwesome
                                MainTab.FRIENDS -> Icons.Filled.Group
                                MainTab.TASKS -> Icons.Filled.CheckCircle
                                MainTab.HEAVY -> Icons.Filled.Psychology
                            }
                            NavigationBarItem(
                                selected = currentTab == tab,
                                onClick = { viewModel.selectTab(tab) },
                                icon = { Icon(icon, contentDescription = null) },
                                label = { Text(if (isArabic) tab.labelAr else tab.labelEn, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        // Admin Broadcast / Active Event Banner
                        if (adminState.broadcastBanner.isNotBlank() || adminState.activeEventTitle.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                    Text(
                                        text = buildString {
                                            if (adminState.broadcastBanner.isNotBlank()) append(adminState.broadcastBanner)
                                            if (adminState.activeEventTitle.isNotBlank()) {
                                                if (isNotEmpty()) append(" • ")
                                                append("🎉 ${adminState.activeEventTitle}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        AnimatedRobotStage(
                            settings = settings,
                            session = session,
                            isThinking = aiState is AiUiState.Loading || aiState is AiUiState.Streaming,
                            isListening = isListening,
                            torchOn = torchOn,
                            weather = weather,
                            floatingActive = floatingActive,
                            onToggleTorch = { viewModel.toggleFlashlight() },
                            onOpenWeather = { showWeatherDialog = true },
                            onToggleFloating = {
                                if (floatingActive) viewModel.hideFloatingCompanion()
                                else viewModel.activateFloatingCompanion(fly = false)
                            },
                            onOpenSettings = { showSettings = true },
                            onOpenAccount = { showAccount = true }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        when (currentTab) {
                            MainTab.STUDIO -> {
                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                ) {
                                    StudioSection.entries.forEachIndexed { idx, section ->
                                        SegmentedButton(
                                            selected = studioSection == section,
                                            onClick = { viewModel.selectStudioSection(section) },
                                            shape = SegmentedButtonDefaults.itemShape(
                                                index = idx,
                                                count = StudioSection.entries.size
                                            ),
                                            modifier = Modifier.testTag("studio_seg_${section.name.lowercase()}")
                                        ) {
                                            Text(
                                                text = if (isArabic) section.labelAr else section.labelEn,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                Box(modifier = Modifier.weight(1f)) {
                                    when (studioSection) {
                                        StudioSection.CHAT -> ChatAndVoiceScreen(
                                            settings = settings,
                                            messages = messages,
                                            aiState = aiState,
                                            imageGenState = imageGenState,
                                            videoGenState = videoGenState,
                                            hasPaidVideoToken = viewModel.hasPaidVideoToken(),
                                            pendingAttachments = pendingAttachments,
                                            isListening = isListening,
                                            partialTranscript = partialTranscript,
                                            isRecordingVoiceNote = isRecordingVoiceNote,
                                            screenObservation = screenObservation,
                                            weather = weather,
                                            selectedCity = selectedCity,
                                            showWeatherDialog = showWeatherDialog,
                                            isModeUnlocked = { viewModel.isModeUnlocked(it) },
                                            onSelectAiMode = { viewModel.selectAiMode(it) },
                                            onUnlockAiMode = { viewModel.unlockAiMode(it) },
                                            onToggleOfflineMode = { viewModel.toggleOfflineMode(it) },
                                            onTriggerWakeHalfOverlay = { viewModel.triggerWakeHalfOverlay() },
                                            onStartScreenObservation = {
                                                val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
                                                if (mgr != null) {
                                                    mediaProjectionLauncher.launch(mgr.createScreenCaptureIntent())
                                                } else {
                                                    viewModel.startProactiveScreenObservation(false)
                                                }
                                            },
                                            onStopScreenObservation = { viewModel.stopProactiveScreenObservation() },
                                            onDismissWeatherDialog = { showWeatherDialog = false },
                                            onSelectCity = { viewModel.refreshWeather(it) },
                                            onSendMessage = { viewModel.sendChatMessage(it, isHeavyMode = false) },
                                            onStartListening = { viewModel.startVoiceListening() },
                                            onStopListening = { viewModel.stopVoiceListening() },
                                            onStartRecordingVoiceNote = { viewModel.startRecordingVoiceNote() },
                                            onStopAndSendVoiceNote = { viewModel.stopAndSendVoiceNote() },
                                            onPlayVoiceNote = { viewModel.playVoiceNote(it) },
                                            onAttachUri = { viewModel.attachFileFromUri(it) },
                                            onRemoveAttachment = { viewModel.removePendingAttachment(it) },
                                            onTranscribeAudio = { viewModel.transcribePendingAudio(it) },
                                            onGenerateImage = { viewModel.generateAiImage(it) },
                                            onEditAttachedImage = { viewModel.editAttachedImage(it) },
                                            onGenerateOrPublishVideo = { prompt, pub -> viewModel.generateOrPublishVideo(prompt, pub) },
                                            onOpenSettingsForToken = { showSettings = true },
                                            onSpeakText = { viewModel.speakText(it) },
                                            onStopSpeaking = { viewModel.stopSpeaking() },
                                            onExportToUri = { viewModel.exportToUri(it) },
                                            onShareExport = {
                                                context.startActivity(
                                                    Intent.createChooser(
                                                        viewModel.buildShareExportIntent(),
                                                        if (isArabic) "مشاركة جلسة ${settings.robotName}" else "Share Session"
                                                    )
                                                )
                                            },
                                            onClearChat = { viewModel.clearChatHistory(heavyOnly = false) },
                                            onShowMessage = { viewModel.showToast(it) }
                                        )

                                        StudioSection.CHARACTERS -> CharactersTrendsScreen(
                                            settings = settings,
                                            characters = characters,
                                            trendSkit = trendSkit,
                                            trendLoading = trendLoading,
                                            floatingActive = floatingActive,
                                            floatingFlying = floatingFlying,
                                            onCreateCharacter = { name, role, pers, gender, dial, isSelf ->
                                                viewModel.createCharacter(name, role, pers, gender, dial, isSelf)
                                            },
                                            onCareCharacter = { id, act -> viewModel.careForCharacter(id, act) },
                                            onActivateFloating = { fly, ch -> viewModel.activateFloatingCompanion(fly, ch) },
                                            onToggleFloatingFly = { viewModel.toggleFloatingFly() },
                                            onHideFloating = { viewModel.hideFloatingCompanion() },
                                            onGenerateTrend = { aiC, uC, topic -> viewModel.generateTrendScene(aiC, uC, topic) },
                                            onSpeakLine = { viewModel.speakText(it) }
                                        )

                                        StudioSection.GAMES -> GamesScreen(
                                            settings = settings,
                                            ticTacToe = ticTacToe,
                                            playableGame = playableGame,
                                            gameLoading = gameLoading,
                                            onPlayTicTacToe = { viewModel.playTicTacToeMove(it) },
                                            onResetTicTacToe = { viewModel.resetTicTacToe() },
                                            onStartIdeaGame = { viewModel.startIdeaGame(it) },
                                            onChooseGameOption = { viewModel.chooseGameOption(it) }
                                        )

                                        StudioSection.BUILDER -> VisualBuilderScreen(
                                            settings = settings,
                                            widgets = builderWidgets,
                                            onAddWidget = { type, title, instr -> viewModel.addBuilderWidget(type, title, instr) },
                                            onMoveWidget = { from, to -> viewModel.moveBuilderWidget(from, to) },
                                            onDeleteWidget = { viewModel.deleteBuilderWidget(it) },
                                            onToggleWidgetState = { viewModel.toggleBuilderWidgetState(it) },
                                            onRunWidgetWithAi = { viewModel.runBuilderWidgetWithAi(it) }
                                        )
                                    }
                                }
                            }

                            MainTab.FRIENDS -> Box(modifier = Modifier.weight(1f)) {
                                FriendsAndCallsScreen(
                                    settings = settings,
                                    session = session,
                                    friends = friends,
                                    groupCall = groupCall,
                                    onAddFriend = { n, e, id -> viewModel.addFriend(n, e, id) },
                                    onInviteFriendToGame = { viewModel.inviteFriendToGame(it) },
                                    onStartGroupCall = { viewModel.startGroupCall(it) },
                                    onToggleMuteCall = { viewModel.toggleMuteCall() },
                                    onToggleSpeakerCall = { viewModel.toggleSpeakerCall() },
                                    onSendCallMessage = { viewModel.sendGroupCallMessage(it) },
                                    onEndGroupCall = { viewModel.endGroupCall() },
                                    onGrantOrRevokeRole = { id, tier -> viewModel.grantOrRevokeRole(id, tier) },
                                    onPublishApp = { viewModel.publishDeveloperApp(it) }
                                )
                            }

                            MainTab.TASKS -> Box(modifier = Modifier.weight(1f)) {
                                TasksScreen(
                                    settings = settings,
                                    tasks = tasks,
                                    focusTimer = focusTimer,
                                    onAddTask = { title, det, cat, prio, mins ->
                                        viewModel.addTask(title, det, cat, prio, mins)
                                    },
                                    onToggleComplete = { viewModel.toggleTaskComplete(it) },
                                    onDeleteTask = { viewModel.deleteTask(it) },
                                    onStartTimer = { viewModel.startFocusTimer(it) },
                                    onStopTimer = { viewModel.stopFocusTimer() }
                                )
                            }

                            MainTab.HEAVY -> Box(modifier = Modifier.weight(1f)) {
                                HeavyTasksScreen(
                                    settings = settings,
                                    heavyMessages = heavyMessages,
                                    aiState = aiState,
                                    pendingAttachments = pendingAttachments,
                                    onSendHeavyTask = { viewModel.sendChatMessage(it, isHeavyMode = true) },
                                    onAttachUri = { viewModel.attachFileFromUri(it) },
                                    onExportToUri = { viewModel.exportToUri(it) },
                                    onClearHeavy = { viewModel.clearChatHistory(heavyOnly = true) }
                                )
                            }
                        }
                    }
                }
            }

            // In-App Floating Companion Fallback
            val mainChar = characters.firstOrNull { !it.userSelf }
            InAppFloatingCompanionOverlay(
                visible = inAppFloatVisible,
                isFlying = inAppFloatFlying,
                robotName = mainChar?.name ?: settings.robotName,
                isFemale = (mainChar?.genderEnum() ?: settings.robotGender) == RobotGender.FEMALE,
                onFeed = { mainChar?.let { viewModel.careForCharacter(it.id, "FEED") } },
                onDrink = { mainChar?.let { viewModel.careForCharacter(it.id, "DRINK") } },
                onToggleFly = { viewModel.toggleFloatingFly() },
                onDismiss = { viewModel.hideFloatingCompanion() }
            )

            // Half-Screen Wake Overlay ("أوكي آية") with tap-outside OR X next to mic dismiss
            BottomHalfWakeOverlay(
                visible = wakeOverlayVisible,
                settings = settings,
                wakeReplyText = wakeReplyText,
                isListening = isListening,
                partialTranscript = partialTranscript,
                onSendText = { viewModel.sendChatMessage(it, isHeavyMode = false) },
                onStartVoice = { viewModel.startVoiceListening() },
                onStopVoice = { viewModel.stopVoiceListening() },
                onDismiss = { viewModel.dismissWakeHalfOverlay() }
            )

            // Draggable Yellow Circle Crown Watermark ONLY for Admin ("المسؤول")
            AdminCrownWatermark(
                visible = session.isAdmin,
                onClick = { showAdminPanel = true }
            )
        }

        if (showAdminPanel && session.isAdmin) {
            AdminControlPanelDialog(
                isArabic = isArabic,
                adminState = adminState,
                friends = friends,
                onDismiss = { showAdminPanel = false },
                onSendBroadcast = { viewModel.sendAdminBroadcast(it) },
                onTriggerEvent = { viewModel.triggerAdminEvent(it) },
                onToggleGlobalUnlock = { viewModel.toggleGlobalUnlock(it) },
                onAddUserOrBot = { n, e, b -> viewModel.addAdminUserOrBot(n, e, b) },
                onToggleBanUser = { viewModel.toggleBanUser(it) },
                onKickAllUsers = { viewModel.kickAllUsersFromApp() },
                onOpenVisualBuilder = {
                    viewModel.selectTab(MainTab.STUDIO)
                    viewModel.selectStudioSection(StudioSection.BUILDER)
                }
            )
        }

        if (showSettings) {
            SettingsModal(
                settings = settings,
                updateResult = updateResult,
                selfUpdateProgress = selfUpdateProgress,
                onDismiss = { showSettings = false },
                onUpdateSettings = { viewModel.updateSettings(it) },
                onAddToken = { viewModel.addOrUpdateToken(it, makeActive = true) },
                onActivateToken = { viewModel.activateToken(it) },
                onRemoveToken = { viewModel.removeToken(it) },
                onDownloadVoicePack = { viewModel.downloadVoicePack(it) },
                onApplyAiSelfUpdate = { viewModel.applyAiSelfUpdate(it) },
                onExportApkToUri = { viewModel.exportApkToUri(it) },
                onShareApk = {
                    viewModel.buildShareApkIntent().onSuccess { shareIntent ->
                        context.startActivity(Intent.createChooser(shareIntent, "مشاركة ملف AYA APK"))
                    }.onFailure { err ->
                        viewModel.showToast(err.localizedMessage ?: "تعذر مشاركة ملف APK.")
                    }
                },
                onCheckUpdates = { viewModel.checkForAppUpdates() }
            )
        }

        if (showAccount) {
            AccountSignInModal(
                settings = settings,
                session = session,
                onDismiss = { showAccount = false },
                onGoogleSignIn = {
                    viewModel.signInWithGoogle(context) { ok ->
                        if (ok) showAccount = false
                    }
                },
                onEmailCodeSignIn = { email, code, cb ->
                    viewModel.signInWithEmailAndCode(email, code, cb)
                },
                onImportExternalHookFile = { uri -> viewModel.importExternalLoginHookFile(uri) },
                onSignOutToGuest = { viewModel.signOutToGuestMode() }
            )
        }

        pendingCrash?.let { report ->
            AlertDialog(
                onDismissRequest = { viewModel.dismissCrashReport() },
                icon = { Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                title = { Text(if (isArabic) "استرداد بعد خطأ سابق" else "Crash Recovery") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (isArabic) "رصد التطبيق خطأ في الجلسة السابقة: ${report.summary}" else "Previous error detected: ${report.summary}"
                        )
                        Text(
                            if (isArabic) "يمكنك تفعيل الوضع الآمن أو فحص التحديثات لإصلاح المشكلة فوراً." else "Enable Safe Mode or check for updates.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                },
                confirmButton = {
                    Button(onClick = { viewModel.enableSafeRecoveryMode() }) {
                        Text(if (isArabic) "تفعيل الوضع الآمن" else "Enable Safe Mode")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.dismissCrashReport() }) {
                        Text(if (isArabic) "تجاهل" else "Dismiss")
                    }
                }
            )
        }
    }
}
