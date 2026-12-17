package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.VoiceChat
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.AiCapabilityMode
import com.example.model.AppSettings
import com.example.model.AttachmentKind
import com.example.model.AttachmentPayload
import com.example.model.ChatMessageRecord
import com.example.model.ChatSender
import com.example.model.VideoGenState
import com.example.model.WeatherSnapshot
import com.example.screen.ScreenObservationState
import com.example.services.CityCoord
import com.example.services.WeatherPresets
import com.example.viewmodel.AiUiState
import com.example.viewmodel.ImageGenState

@Composable
fun ChatAndVoiceScreen(
    settings: AppSettings,
    messages: List<ChatMessageRecord>,
    aiState: AiUiState,
    imageGenState: ImageGenState,
    videoGenState: VideoGenState,
    hasPaidVideoToken: Boolean,
    pendingAttachments: List<AttachmentPayload>,
    isListening: Boolean,
    partialTranscript: String,
    isRecordingVoiceNote: Boolean,
    screenObservation: ScreenObservationState,
    weather: WeatherSnapshot?,
    selectedCity: CityCoord,
    showWeatherDialog: Boolean,
    isModeUnlocked: (AiCapabilityMode) -> Boolean,
    onSelectAiMode: (AiCapabilityMode) -> Boolean,
    onUnlockAiMode: (AiCapabilityMode) -> Unit,
    onToggleOfflineMode: (Boolean) -> Unit,
    onTriggerWakeHalfOverlay: () -> Unit,
    onStartScreenObservation: () -> Unit,
    onStopScreenObservation: () -> Unit,
    onDismissWeatherDialog: () -> Unit,
    onSelectCity: (CityCoord) -> Unit,
    onSendMessage: (String) -> Unit,
    onStartListening: () -> Unit,
    onStopListening: () -> Unit,
    onStartRecordingVoiceNote: () -> Unit,
    onStopAndSendVoiceNote: () -> Unit,
    onPlayVoiceNote: (String) -> Unit,
    onAttachUri: (Uri) -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onTranscribeAudio: (AttachmentPayload) -> Unit,
    onGenerateImage: (String) -> Unit,
    onEditAttachedImage: (String) -> Unit,
    onGenerateOrPublishVideo: (String, Boolean) -> Unit,
    onOpenSettingsForToken: () -> Unit,
    onSpeakText: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onExportToUri: (Uri) -> Unit,
    onShareExport: () -> Unit,
    onClearChat: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isArabic = settings.useArabicUi
    var inputText by remember { mutableStateOf("") }
    var showImageGenDialog by remember { mutableStateOf(false) }
    var imagePrompt by remember { mutableStateOf("") }
    var showVideoDialog by remember { mutableStateOf(false) }
    var videoPrompt by remember { mutableStateOf("") }
    var lockedModeDialog by remember { mutableStateOf<AiCapabilityMode?>(null) }

    val listState = rememberLazyListState()

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartListening() else onShowMessage(if (isArabic) "تحتاج آية إلى إذن المايكروفون." else "Microphone permission required.")
    }

    val voiceNoteMicLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onStartRecordingVoiceNote() else onShowMessage(if (isArabic) "يرجى السماح بالمايكروفون لتسجيل البصمة الصوتية." else "Microphone permission required.")
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri -> uri?.let(onAttachUri) }

    val docPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onAttachUri) }

    val exportDocLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> uri?.let(onExportToUri) }

    LaunchedEffect(messages.size, aiState) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem((messages.size - 1).coerceAtLeast(0))
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 1. 5 AI Modes Selector (Only "المتكيف" unlocked by default; others show Lock icon)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AiCapabilityMode.entries.forEach { mode ->
                val unlocked = isModeUnlocked(mode)
                FilterChip(
                    selected = settings.selectedAiMode == mode && unlocked,
                    onClick = {
                        if (unlocked) {
                            onSelectAiMode(mode)
                        } else {
                            lockedModeDialog = mode
                        }
                    },
                    leadingIcon = if (!unlocked) {
                        { Icon(Icons.Filled.Lock, contentDescription = "مقفول", modifier = Modifier.size(14.dp)) }
                    } else null,
                    label = { Text(if (isArabic) mode.labelAr else mode.labelEn, maxLines = 1) },
                    modifier = Modifier.testTag("ai_mode_${mode.name.lowercase()}")
                )
            }
        }

        // 2. Quick Action Ribbon (Wake, Live Screen Share, Online/Offline, Video, Image, Files, Export)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            AssistChip(
                onClick = onTriggerWakeHalfOverlay,
                label = { Text(if (isArabic) "أوكي يا ${settings.robotName}" else "Wake ${settings.robotName}") },
                leadingIcon = { Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("wake_word_chip")
            )
            AssistChip(
                onClick = {
                    if (screenObservation.isObserving) onStopScreenObservation() else onStartScreenObservation()
                },
                label = {
                    Text(
                        if (screenObservation.isObserving) (if (isArabic) "إيقاف رؤية الشاشة" else "Stop Screen")
                        else (if (isArabic) "مراقبة الشاشة" else "Live Screen")
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Cast, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("screen_observe_chip")
            )
            AssistChip(
                onClick = { onToggleOfflineMode(!settings.isOfflineMode) },
                label = {
                    Text(
                        if (settings.isOfflineMode) (if (isArabic) "أوفلاين" else "Offline")
                        else (if (isArabic) "متصل" else "Online")
                    )
                },
                leadingIcon = {
                    Icon(
                        if (settings.isOfflineMode) Icons.Filled.CloudOff else Icons.Filled.Wifi,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                modifier = Modifier.testTag("offline_toggle_chip")
            )
            AssistChip(
                onClick = { showVideoDialog = true },
                label = { Text(if (isArabic) "فيديو AI" else "AI Video") },
                leadingIcon = { Icon(Icons.Filled.VideoCall, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("video_gen_chip")
            )
            AssistChip(
                onClick = { showImageGenDialog = true },
                label = { Text(if (isArabic) "توليد/تعديل صورة" else "AI Image") },
                leadingIcon = { Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                modifier = Modifier.testTag("image_gen_chip")
            )
            AssistChip(
                onClick = { photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                label = { Text(if (isArabic) "صورة" else "Photo") },
                leadingIcon = { Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = { docPickerLauncher.launch(arrayOf("*/*")) },
                label = { Text(if (isArabic) "ملف / صوت" else "File / Audio") },
                leadingIcon = { Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = { exportDocLauncher.launch("aya_session_${System.currentTimeMillis()}.txt") },
                label = { Text(if (isArabic) "حفظ" else "Export") },
                leadingIcon = { Icon(Icons.Filled.SaveAlt, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = onShareExport,
                label = { Text(if (isArabic) "مشاركة" else "Share") },
                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            if (messages.isNotEmpty()) {
                AssistChip(
                    onClick = onClearChat,
                    label = { Text(if (isArabic) "مسح" else "Clear") },
                    leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        // 3. Proactive Live Screen Observation Card (when active)
        if (screenObservation.isObserving) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isArabic) "👁️ ${settings.robotName} تشاهد الشاشة تلقائياً:" else "👁️ ${settings.robotName} watching screen:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = screenObservation.lastObservationText.ifBlank {
                                if (isArabic) "جاري تحليل ما يظهر على الشاشة تلقائياً..." else "Observing screen..."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    IconButton(onClick = onStopScreenObservation) {
                        Icon(Icons.Filled.Close, contentDescription = "إيقاف مراقبة الشاشة")
                    }
                }
            }
        }

        // 4. Chat Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    EmptyChatWelcomeCard(
                        robotName = settings.robotName,
                        isArabic = isArabic,
                        onQuickPrompt = { onSendMessage(it) }
                    )
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubbleItem(
                    message = msg,
                    robotName = settings.robotName,
                    onSpeak = { onSpeakText(msg.text) },
                    onStopSpeak = onStopSpeaking,
                    onPlayVoiceNote = { msg.voiceNotePath?.let(onPlayVoiceNote) }
                )
            }

            when (aiState) {
                is AiUiState.Loading -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.padding(end = 36.dp)
                        ) {
                            Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(if (isArabic) "${settings.robotName} تكتب الرد..." else "${settings.robotName} is thinking...")
                            }
                        }
                    }
                }
                is AiUiState.Streaming -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.padding(end = 24.dp)
                        ) {
                            Text(text = aiState.text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(14.dp))
                        }
                    }
                }
                is AiUiState.Error -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                        ) {
                            Text(text = aiState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                        }
                    }
                }
                else -> Unit
            }
        }

        // Pending Attachments Preview
        if (pendingAttachments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                pendingAttachments.forEach { att ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(att.name.take(22), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            if (att.kind == AttachmentKind.AUDIO) {
                                Spacer(modifier = Modifier.width(6.dp))
                                TextButton(onClick = { onTranscribeAudio(att) }) {
                                    Text(if (isArabic) "تفريغ" else "Transcribe")
                                }
                            }
                            IconButton(onClick = { onRemoveAttachment(att.id) }) {
                                Icon(Icons.Filled.Close, contentDescription = "إزالة المرفق", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }

        // Listening / Voice Note Recording Banner
        if (isListening || isRecordingVoiceNote) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isRecordingVoiceNote) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.GraphicEq, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isRecordingVoiceNote) {
                                if (isArabic) "جاري تسجيل بصمة صوتية (أوفلاين/أونلاين)..." else "Recording voice note..."
                            } else {
                                partialTranscript.ifBlank { if (isArabic) "تحدث الآن..." else "Speak now..." }
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    TextButton(onClick = {
                        if (isRecordingVoiceNote) onStopAndSendVoiceNote() else onStopListening()
                    }) {
                        Text(if (isRecordingVoiceNote) (if (isArabic) "إرسال البصمة" else "Send Note") else (if (isArabic) "إيقاف" else "Stop"))
                    }
                }
            }
        }

        // Input Composer + Mic + Offline Voice Note Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledIconButton(
                onClick = {
                    if (isListening) {
                        onStopListening()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) onStartListening() else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                ),
                modifier = Modifier.testTag("mic_button")
            ) {
                Icon(
                    imageVector = if (isListening) Icons.Filled.MicOff else Icons.Filled.Mic,
                    contentDescription = if (isArabic) "التحدث بالصوت" else "Voice input"
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            FilledIconButton(
                onClick = {
                    if (isRecordingVoiceNote) {
                        onStopAndSendVoiceNote()
                    } else {
                        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                        if (granted) onStartRecordingVoiceNote() else voiceNoteMicLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = if (isRecordingVoiceNote) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary
                ),
                modifier = Modifier.testTag("voice_note_button")
            ) {
                Icon(
                    imageVector = if (isRecordingVoiceNote) Icons.Filled.Stop else Icons.Filled.VoiceChat,
                    contentDescription = if (isArabic) "بصمة صوتية أوفلاين" else "Offline Voice Note"
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text(if (isArabic) "اسأل ${settings.robotName}..." else "Ask ${settings.robotName}...") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input"),
                shape = RoundedCornerShape(20.dp),
                maxLines = 3
            )

            Spacer(modifier = Modifier.width(6.dp))

            FilledIconButton(
                onClick = {
                    val toSend = inputText
                    inputText = ""
                    onSendMessage(toSend)
                },
                modifier = Modifier.testTag("send_chat_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = if (isArabic) "إرسال" else "Send")
            }
        }
    }

    // Locked AI Mode Dialog
    lockedModeDialog?.let { mode ->
        BackHandler { lockedModeDialog = null }
        AlertDialog(
            onDismissRequest = { lockedModeDialog = null },
            icon = { Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(if (isArabic) "النمط «${mode.labelAr}» مقفول" else "Mode Locked") },
            text = {
                Text(
                    if (isArabic) {
                        "في البداية يكون نمط «المتكيف» فقط مفتوحاً. يمكنك فتح نمط «${mode.labelAr}» الآن أو الدخول بحساب المسؤول (AA) لفتح كل الأنماط مجاناً."
                    } else {
                        "Only Adaptive is unlocked by default. Unlock ${mode.labelEn} now or sign in as Admin."
                    }
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUnlockAiMode(mode)
                    lockedModeDialog = null
                }) {
                    Text(if (isArabic) "فتح وتفعيل النمط" else "Unlock Mode")
                }
            },
            dismissButton = {
                TextButton(onClick = { lockedModeDialog = null }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }

    // AI Video Generation & Publishing Dialog (Paid Token Gated - No Credit Card!)
    if (showVideoDialog) {
        BackHandler { showVideoDialog = false }
        AlertDialog(
            onDismissRequest = { showVideoDialog = false },
            title = { Text(if (isArabic) "توليد ونشر فيديو بالذكاء الاصطناعي" else "AI Video Generation & Publish") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasPaidVideoToken) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (hasPaidVideoToken) {
                                if (isArabic) "✅ توكن الفيديو المدفوع مفعّل وجاهز للتوليد والنشر." else "✅ Paid video token ready."
                            } else {
                                if (isArabic) "🔒 يتطلب توكن Gemini مدفوع (بدون طلب بطاقة بنكية) حتى لا يتحمل المطور تكاليف الفيديو." else "🔒 Paid Gemini API token required (no credit card requested)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    OutlinedTextField(
                        value = videoPrompt,
                        onValueChange = { videoPrompt = it },
                        label = { Text(if (isArabic) "وصف مشهد الفيديو" else "Video scene prompt") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (videoGenState.isGenerating) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(videoGenState.statusMessage)
                        }
                    } else if (videoGenState.statusMessage.isNotBlank()) {
                        Text(videoGenState.statusMessage, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                    }
                    videoGenState.error?.let { err ->
                        Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    if (!hasPaidVideoToken) {
                        OutlinedButton(onClick = {
                            showVideoDialog = false
                            onOpenSettingsForToken()
                        }, modifier = Modifier.fillMaxWidth()) {
                            Text(if (isArabic) "إضافة توكن مدفوع في الإعدادات (بدون بطاقة)" else "Add Paid Token in Settings")
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = { onGenerateOrPublishVideo(videoPrompt, false) },
                        enabled = videoPrompt.isNotBlank() && !videoGenState.isGenerating
                    ) {
                        Text(if (isArabic) "توليد" else "Generate")
                    }
                    Button(
                        onClick = { onGenerateOrPublishVideo(videoPrompt, true) },
                        enabled = videoPrompt.isNotBlank() && !videoGenState.isGenerating
                    ) {
                        Text(if (isArabic) "توليد ونشر" else "Generate & Publish")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showVideoDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close")
                }
            }
        )
    }

    // AI Image Generation / Editing Dialog
    if (showImageGenDialog) {
        BackHandler { showImageGenDialog = false }
        val hasAttachedImage = pendingAttachments.any { it.kind == AttachmentKind.IMAGE && it.bitmap != null }
        AlertDialog(
            onDismissRequest = { showImageGenDialog = false },
            title = { Text(if (isArabic) "توليد وتعديل الصور بالذكاء الاصطناعي" else "AI Image Create & Edit") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = imagePrompt,
                        onValueChange = { imagePrompt = it },
                        label = { Text(if (isArabic) "وصف الصورة أو التعديل المطلوب" else "Prompt") },
                        placeholder = { Text(if (isArabic) "مثال: روبوت مستقبلي يشرب چاي في بغداد" else "Futuristic robot in Baghdad") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    when (imageGenState) {
                        is ImageGenState.Loading -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(if (isArabic) "جاري الرسم / التعديل..." else "Generating...")
                            }
                        }
                        is ImageGenState.Success -> {
                            Image(
                                bitmap = imageGenState.bitmap.asImageBitmap(),
                                contentDescription = imageGenState.prompt,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clip(RoundedCornerShape(14.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                        is ImageGenState.Error -> {
                            Text(imageGenState.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                        else -> Unit
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (hasAttachedImage) {
                        OutlinedButton(
                            onClick = { onEditAttachedImage(imagePrompt) },
                            enabled = imagePrompt.isNotBlank() && imageGenState !is ImageGenState.Loading
                        ) {
                            Text(if (isArabic) "تعديل المرفقة" else "Edit Attached")
                        }
                    }
                    Button(
                        onClick = { onGenerateImage(imagePrompt) },
                        enabled = imagePrompt.isNotBlank() && imageGenState !is ImageGenState.Loading
                    ) {
                        Text(if (isArabic) "توليد" else "Generate")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { showImageGenDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close")
                }
            }
        )
    }

    if (showWeatherDialog) {
        BackHandler { onDismissWeatherDialog() }
        AlertDialog(
            onDismissRequest = onDismissWeatherDialog,
            title = { Text(if (isArabic) "حالة الطقس المباشرة" else "Live Weather") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    weather?.let { w ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(w.cityName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text(
                                    "${w.temperatureC}°C • ${if (isArabic) w.conditionAr else w.conditionEn}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    if (isArabic) "سرعة الرياح: ${w.windSpeedKmh} كم/س" else "Wind: ${w.windSpeedKmh} km/h",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    Text(if (isArabic) "اختر المدينة:" else "Choose city:", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WeatherPresets.cities.forEach { city ->
                            OutlinedButton(onClick = { onSelectCity(city) }) {
                                Text(if (isArabic) city.nameAr else city.nameEn)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = onDismissWeatherDialog) {
                    Text(if (isArabic) "تم" else "Done")
                }
            }
        )
    }
}

@Composable
private fun EmptyChatWelcomeCard(
    robotName: String,
    isArabic: Boolean,
    onQuickPrompt: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = if (isArabic) "هلا بيك! أني $robotName 🌟" else "Hello! I'm $robotName 🌟",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isArabic) {
                    "جرب قول «أوكي يا $robotName» لفتح النافذة النصف-شاشة، أرسل بصمة صوتية أوفلاين، شغّل مراقبة الشاشة، أو اكتب أي طلب!"
                } else {
                    "Say 'ok $robotName', send offline voice notes, start live screen observation, or ask anything!"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val samples = if (isArabic) {
                    listOf("شغل ضوء الفلاش", "طفي ضوء الفلاش", "شنو خطة نجاح ليوم واحد؟", "طير الشخصية على الشاشة")
                } else {
                    listOf("Turn on flashlight", "Turn off flashlight", "Give me a daily productivity plan")
                }
                samples.forEach { sample ->
                    AssistChip(onClick = { onQuickPrompt(sample) }, label = { Text(sample) })
                }
            }
        }
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessageRecord,
    robotName: String,
    onSpeak: () -> Unit,
    onStopSpeak: () -> Unit,
    onPlayVoiceNote: () -> Unit
) {
    val isUser = message.senderEnum() == ChatSender.USER
    val align = if (isUser) Alignment.End else Alignment.Start
    val bubbleColor = if (isUser) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant
    }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            color = bubbleColor,
            modifier = Modifier.padding(
                start = if (isUser) 42.dp else 0.dp,
                end = if (isUser) 0.dp else 42.dp
            )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isUser) "أنت" else robotName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        if (!message.voiceNotePath.isNullOrBlank()) {
                            IconButton(onClick = onPlayVoiceNote) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "تشغيل البصمة الصوتية", modifier = Modifier.size(18.dp))
                            }
                        }
                        if (!isUser) {
                            IconButton(onClick = onSpeak) {
                                Icon(Icons.Filled.VolumeUp, contentDescription = "استماع", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = onStopSpeak) {
                                Icon(Icons.Filled.Stop, contentDescription = "إيقاف الصوت", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (!message.attachmentName.isNullOrBlank()) {
                    Text(text = "📎 ${message.attachmentName}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                    Spacer(modifier = Modifier.height(4.dp))
                }
                Text(text = message.text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}
