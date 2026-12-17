package com.example.ui.modals

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.auth.ExternalAuthRegistry
import com.example.core.UpdateCheckResult
import com.example.model.AiProviderType
import com.example.model.AppSettings
import com.example.model.AuthUserSession
import com.example.model.DialectOption
import com.example.model.ProviderTokenEntry
import com.example.model.RobotGender
import com.example.model.SelfUpdateProgress
import com.example.model.UserGender
import com.example.voice.AvailableVoicePacks
import com.example.voice.VoicePackInfo
import java.util.UUID

@Composable
fun SettingsModal(
    settings: AppSettings,
    updateResult: UpdateCheckResult,
    selfUpdateProgress: SelfUpdateProgress,
    onDismiss: () -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onAddToken: (ProviderTokenEntry) -> Unit,
    onActivateToken: (String) -> Unit,
    onRemoveToken: (String) -> Unit,
    onDownloadVoicePack: (VoicePackInfo) -> Unit,
    onApplyAiSelfUpdate: (String) -> Unit,
    onExportApkToUri: (Uri) -> Unit,
    onShareApk: () -> Unit,
    onCheckUpdates: () -> Unit
) {
    BackHandler { onDismiss() }
    val isArabic = settings.useArabicUi
    var robotNameDraft by remember(settings.robotName) { mutableStateOf(settings.robotName) }
    var instructionsDraft by remember(settings.customInstructions) { mutableStateOf(settings.customInstructions) }
    var manifestUrlDraft by remember(settings.updateManifestUrl) { mutableStateOf(settings.updateManifestUrl) }

    var newTokenLabel by remember { mutableStateOf("Primary / Paid Gemini or OpenAI") }
    var newTokenSecret by remember { mutableStateOf("") }
    var newTokenUrl by remember { mutableStateOf("https://api.openai.com/v1/chat/completions") }
    var newTokenModel by remember { mutableStateOf("gpt-4o-mini") }
    var newTokenIsPaidVideo by remember { mutableStateOf(false) }

    var selfUpdateIdea by remember { mutableStateOf("") }

    val apkSaveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri -> uri?.let(onExportApkToUri) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isArabic) "إعدادات آية والتحديث والتوكن" else "AYA Settings, Tokens & Update") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Dynamic Robot Name
                Text(
                    text = if (isArabic) "اسم الروبوت الديناميكي" else "Dynamic Robot Name",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = robotNameDraft,
                        onValueChange = { robotNameDraft = it },
                        label = { Text(if (isArabic) "الاسم (مثال: آية، نور)" else "Robot name") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("robot_name_input")
                    )
                    Button(
                        onClick = {
                            val clean = robotNameDraft.trim().ifBlank { "آية" }
                            onUpdateSettings { it.copy(robotName = clean) }
                        },
                        modifier = Modifier.testTag("save_robot_name_btn")
                    ) {
                        Text(if (isArabic) "تغيير" else "Apply")
                    }
                }

                // 2. Voice Gender ("ولد" / "بنية") & User Gender
                Text(
                    text = if (isArabic) "جنس صوت الروبوت" else "Robot Voice Gender",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RobotGender.entries.forEach { g ->
                        FilterChip(
                            selected = settings.robotGender == g,
                            onClick = {
                                val defaultPitch = if (g == RobotGender.FEMALE) 1.08f else 0.88f
                                onUpdateSettings { it.copy(robotGender = g, speechPitch = defaultPitch) }
                            },
                            label = { Text(if (isArabic) g.labelAr else g.labelEn) },
                            modifier = Modifier.testTag("robot_gender_${g.name.lowercase()}")
                        )
                    }
                }

                Text(
                    text = if (isArabic) "جنس المستخدم (للرد على أوكي يا ${settings.robotName})" else "User Gender (Wake reply)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UserGender.entries.forEach { ug ->
                        FilterChip(
                            selected = settings.userGender == ug,
                            onClick = { onUpdateSettings { it.copy(userGender = ug) } },
                            label = {
                                Text(
                                    if (ug == UserGender.MALE) (if (isArabic) "ولد (نعم أستاذ)" else "Male")
                                    else (if (isArabic) "بنية (نعم أستاذة / فتاة)" else "Female")
                                )
                            }
                        )
                    }
                }

                // 3. Dialect & Custom Instructions
                Text(
                    text = if (isArabic) "اللهجة واللغة" else "Dialect & Language",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DialectOption.entries.forEach { d ->
                        FilterChip(
                            selected = settings.dialect == d,
                            onClick = { onUpdateSettings { it.copy(dialect = d) } },
                            label = { Text(if (isArabic) d.labelAr else d.labelEn) }
                        )
                    }
                }

                OutlinedTextField(
                    value = instructionsDraft,
                    onValueChange = {
                        instructionsDraft = it
                        onUpdateSettings { s -> s.copy(customInstructions = it) }
                    },
                    label = { Text(if (isArabic) "تعليمات مخصصة للروبوت" else "Custom instructions") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                // 4. Online / Offline, Background Wake, Speech & UI Toggles
                Text("${if (isArabic) "سرعة النطق" else "Speech Rate"}: ${String.format("%.2f", settings.speechRate)}")
                Slider(
                    value = settings.speechRate,
                    onValueChange = { v -> onUpdateSettings { it.copy(speechRate = v) } },
                    valueRange = 0.6f..1.6f
                )
                Text("${if (isArabic) "نبرة الصوت" else "Pitch"}: ${String.format("%.2f", settings.speechPitch)}")
                Slider(
                    value = settings.speechPitch,
                    onValueChange = { v -> onUpdateSettings { it.copy(speechPitch = v) } },
                    valueRange = 0.65f..1.45f
                )

                SettingToggleRow(
                    label = if (isArabic) "العمل بدون إنترنت (أوفلاين + بصمات صوتية)" else "Offline Mode & Voice Notes",
                    checked = settings.isOfflineMode,
                    onChecked = { c -> onUpdateSettings { it.copy(isOfflineMode = c) } }
                )
                SettingToggleRow(
                    label = if (isArabic) "الاستيقاظ بالخلفية وشاشة القفل («أوكي آية»)" else "Background & Lock-Screen Wake",
                    checked = settings.backgroundWakeEnabled,
                    onChecked = { c -> onUpdateSettings { it.copy(backgroundWakeEnabled = c) } }
                )
                SettingToggleRow(
                    label = if (isArabic) "نطق الردود تلقائياً" else "Auto-speak replies",
                    checked = settings.autoSpeakReplies,
                    onChecked = { c -> onUpdateSettings { it.copy(autoSpeakReplies = c) } }
                )
                SettingToggleRow(
                    label = if (isArabic) "تفعيل كلمة التنبيه (أوكي يا ${settings.robotName})" else "Enable wake word",
                    checked = settings.wakeWordEnabled,
                    onChecked = { c -> onUpdateSettings { it.copy(wakeWordEnabled = c) } }
                )
                SettingToggleRow(
                    label = if (isArabic) "الواجهة العربية (RTL)" else "Arabic RTL UI",
                    checked = settings.useArabicUi,
                    onChecked = { c -> onUpdateSettings { it.copy(useArabicUi = c) } }
                )
                SettingToggleRow(
                    label = if (isArabic) "الوضع الليلي الفخم" else "Dark Theme",
                    checked = settings.darkTheme,
                    onChecked = { c -> onUpdateSettings { it.copy(darkTheme = c) } }
                )

                HorizontalDivider()

                // 5. Offline Voice Packs Download
                Text(
                    text = if (isArabic) "حزم الصوت أوفلاين (للبصمات الصوتية بدون نت)" else "Offline Voice Packs",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                AvailableVoicePacks.packs.forEach { pack ->
                    val downloaded = pack.id in settings.downloadedVoicePacks
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isArabic) pack.titleAr else pack.titleEn, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodySmall)
                                Text(pack.sizeLabel, style = MaterialTheme.typography.labelSmall)
                            }
                            if (downloaded) {
                                Text(if (isArabic) "محفوظة ✓" else "Saved ✓", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                            } else {
                                OutlinedButton(onClick = { onDownloadVoicePack(pack) }) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isArabic) "تنزيل" else "Download")
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // 6. Token & Provider Configuration (Paid Video Token without Credit Card + Backup Tokens)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isArabic) "إدارة التوكنات (بدون بطاقة — توكن مدفوع للفيديو)" else "Tokens (Paid Video & Backup)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiProviderType.entries.forEach { pt ->
                        FilterChip(
                            selected = settings.providerType == pt,
                            onClick = { onUpdateSettings { it.copy(providerType = pt) } },
                            label = { Text(if (isArabic) pt.labelAr else pt.labelEn) }
                        )
                    }
                }

                SettingToggleRow(
                    label = if (isArabic) "تحويل تلقائي إلى Gemini عند تعطل التوكن" else "Auto-fallback to Gemini",
                    checked = settings.fallbackToGeminiOnTokenError,
                    onChecked = { c -> onUpdateSettings { it.copy(fallbackToGeminiOnTokenError = c) } }
                )

                if (settings.tokenPool.isNotEmpty()) {
                    settings.tokenPool.forEach { entry ->
                        val isActive = entry.id == settings.activeTokenId && settings.providerType == AiProviderType.OPENAI_COMPATIBLE
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${if (entry.isPaidVideoToken) "🎬 Video Paid • " else ""}${entry.modelName} • ••••${entry.token.takeLast(4)}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                TextButton(onClick = { onActivateToken(entry.id) }) {
                                    Text(if (isActive) (if (isArabic) "نشط" else "Active") else (if (isArabic) "تفعيل" else "Use"))
                                }
                                IconButton(onClick = { onRemoveToken(entry.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "حذف التوكن", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = newTokenLabel,
                    onValueChange = { newTokenLabel = it },
                    label = { Text(if (isArabic) "اسم المزوّد / التوكن" else "Provider label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newTokenSecret,
                    onValueChange = { newTokenSecret = it },
                    label = { Text(if (isArabic) "أدخل التوكن أو مفتاح API (الأساسي أو المدفوع)" else "Enter Token / API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SettingToggleRow(
                    label = if (isArabic) "هذا توكن Gemini مدفوع لتوليد ونشر الفيديو" else "Paid Gemini token for AI Video",
                    checked = newTokenIsPaidVideo,
                    onChecked = { newTokenIsPaidVideo = it }
                )
                OutlinedTextField(
                    value = newTokenUrl,
                    onValueChange = { newTokenUrl = it },
                    label = { Text("Endpoint URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newTokenModel,
                    onValueChange = { newTokenModel = it },
                    label = { Text("Model (e.g. gpt-4o-mini)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        if (newTokenSecret.isNotBlank()) {
                            onAddToken(
                                ProviderTokenEntry(
                                    id = "tok_${UUID.randomUUID()}",
                                    label = newTokenLabel.ifBlank { "Custom Token" },
                                    token = newTokenSecret.trim(),
                                    baseUrl = newTokenUrl.trim(),
                                    modelName = newTokenModel.trim(),
                                    isPaidVideoToken = newTokenIsPaidVideo
                                )
                            )
                            newTokenSecret = ""
                            newTokenIsPaidVideo = false
                        }
                    },
                    enabled = newTokenSecret.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isArabic) "إضافة وتفعيل التوكن" else "Add & Activate Token")
                }

                HorizontalDivider()

                // 7. Self-Update ("تحديث" بالذكاء الاصطناعي داخل التطبيق) & APK Export
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isArabic) "التحديث الذاتي (تحديث) وتصدير ملف APK" else "AI Self-Update & Export APK",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedTextField(
                    value = selfUpdateIdea,
                    onValueChange = { selfUpdateIdea = it },
                    label = { Text(if (isArabic) "اطلب من AI إضافة ميزة جديدة مباشرة بالتطبيق" else "Ask AI to add a feature in-app") },
                    placeholder = { Text(if (isArabic) "مثال: أضف زر ملخص يومي باللهجة العراقية" else "Add daily summary button") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (selfUpdateIdea.isNotBlank()) {
                            onApplyAiSelfUpdate(selfUpdateIdea)
                            selfUpdateIdea = ""
                        }
                    },
                    enabled = selfUpdateIdea.isNotBlank() && !selfUpdateProgress.isUpdating,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("self_update_btn")
                ) {
                    Text(if (selfUpdateProgress.isUpdating) (if (isArabic) "جاري التحديث..." else "Updating...") else (if (isArabic) "تحديث التطبيق تلقائياً الآن" else "Self-Update Now"))
                }
                if (selfUpdateProgress.isUpdating || selfUpdateProgress.stageLabel.isNotBlank()) {
                    LinearProgressIndicator(
                        progress = { selfUpdateProgress.progress },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(selfUpdateProgress.stageLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { apkSaveLauncher.launch("AYA-Assistant-v${selfUpdateProgress.lastUpdatedVersion}.apk") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Android, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isArabic) "حفظ APK" else "Save APK")
                    }
                    OutlinedButton(
                        onClick = onShareApk,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isArabic) "مشاركة APK" else "Share APK")
                    }
                }

                OutlinedTextField(
                    value = manifestUrlDraft,
                    onValueChange = {
                        manifestUrlDraft = it
                        onUpdateSettings { s -> s.copy(updateManifestUrl = it) }
                    },
                    label = { Text(if (isArabic) "رابط فحص التحديث الخارجي (اختياري)" else "Update Manifest URL (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(onClick = onCheckUpdates, modifier = Modifier.fillMaxWidth()) {
                    if (updateResult.isChecking) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                    Text(if (isArabic) "فحص التحديثات" else "Check for Updates")
                }
                if (updateResult.statusMessage.isNotBlank()) {
                    Text(updateResult.statusMessage, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.tertiary)
                }
                updateResult.error?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(if (isArabic) "تم" else "Done")
            }
        }
    )
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
fun AccountSignInModal(
    settings: AppSettings,
    session: AuthUserSession,
    onDismiss: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onEmailCodeSignIn: (String, String, (Boolean, String?) -> Unit) -> Unit,
    onImportExternalHookFile: (Uri) -> Unit,
    onSignOutToGuest: () -> Unit
) {
    BackHandler { onDismiss() }
    val isArabic = settings.useArabicUi
    var email by remember { mutableStateOf("") }
    var secretOrCode by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }

    val hookFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(onImportExternalHookFile) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isArabic) "الحساب، الفئة وتسجيل المسؤول" else "Account, Tier & Admin Login") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "${if (isArabic) "الجلسة" else "Session"}: ${session.displayName}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${if (isArabic) "الفئة" else "Tier"}: ${if (isArabic) session.tier.labelAr else session.tier.labelEn}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = when (session.authSource) {
                                "ADMIN_AA" -> if (isArabic) "وضع المسؤول الكامل — التاج الأصفر مفعل" else "Full Admin Mode"
                                "GOOGLE" -> if (isArabic) "متصل بحساب Google (${session.email ?: ""})" else "Google Connected"
                                "GUEST" -> if (isArabic) "وضع الضيف المحلي (الفئة العادية)" else "Guest Mode (Normal Tier)"
                                else -> if (isArabic) "متصل (${session.email ?: ""})" else "Connected"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                // 1. Google Sign-In
                Button(
                    onClick = onGoogleSignIn,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_signin_btn")
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isArabic) "تسجيل الدخول عبر Google" else "Sign in with Google")
                }

                HorizontalDivider()

                // 2. Email/Username + Password/Code (including Admin AA)
                Text(
                    text = if (isArabic) "الدخول بالبريد أو حساب المسؤول (AA)" else "Email / Admin (AA) Sign-In",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it; emailError = null },
                    label = { Text(if (isArabic) "البريد الإلكتروني أو اسم المسؤول" else "Email or Admin username") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_email_input")
                )
                OutlinedTextField(
                    value = secretOrCode,
                    onValueChange = { secretOrCode = it; emailError = null },
                    label = { Text(if (isArabic) "كلمة المرور أو رمز التحقق" else "Password or Code") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_password_input")
                )
                emailError?.let { err ->
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
                OutlinedButton(
                    onClick = {
                        onEmailCodeSignIn(email, secretOrCode) { ok, err ->
                            if (ok) onDismiss() else emailError = err
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_code_signin_btn")
                ) {
                    Text(if (isArabic) "دخول بالبريد / المسؤول" else "Sign in")
                }

                // 3. External Login File Integration Hook
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "${if (isArabic) "ربط ملف دخول خارجي" else "External Login Hook"}: ${ExternalAuthRegistry.get().connectorName}",
                            style = MaterialTheme.typography.labelSmall
                        )
                        OutlinedButton(
                            onClick = { hookFileLauncher.launch(arrayOf("application/json", "text/*")) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isArabic) "ربط ملف تسجيل الدخول الخارجي" else "Connect External Login File")
                        }
                    }
                }

                if (session.authSource != "GUEST") {
                    OutlinedButton(
                        onClick = {
                            onSignOutToGuest()
                            onDismiss()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_guest_btn")
                    ) {
                        Icon(Icons.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isArabic) "تسجيل الخروج والعودة لوضع الضيف" else "Sign Out to Guest Mode",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إغلاق" else "Close")
            }
        }
    )
}
