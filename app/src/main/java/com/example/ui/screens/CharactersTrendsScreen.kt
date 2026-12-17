package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TheaterComedy
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.AppSettings
import com.example.model.DialectOption
import com.example.model.LivingCharacter
import com.example.model.RobotGender
import com.example.model.TrendSkitLine

@Composable
fun CharactersTrendsScreen(
    settings: AppSettings,
    characters: List<LivingCharacter>,
    trendSkit: List<TrendSkitLine>,
    trendLoading: Boolean,
    floatingActive: Boolean,
    floatingFlying: Boolean,
    onCreateCharacter: (String, String, String, RobotGender, DialectOption, Boolean) -> Unit,
    onCareCharacter: (String, String) -> Unit,
    onActivateFloating: (Boolean, LivingCharacter?) -> Unit,
    onToggleFloatingFly: () -> Unit,
    onHideFloating: () -> Unit,
    onGenerateTrend: (LivingCharacter, LivingCharacter, String) -> Unit,
    onSpeakLine: (String) -> Unit
) {
    val context = LocalContext.current
    val isArabic = settings.useArabicUi
    var showCreateDialog by remember { mutableStateOf(false) }
    var createAsSelf by remember { mutableStateOf(false) }
    var trendTopic by remember { mutableStateOf("ترند تحدي الضحك والقهوة في بغداد") }

    val aiChar = characters.firstOrNull { !it.userSelf } ?: characters.firstOrNull()
    val userChar = characters.firstOrNull { it.userSelf } ?: aiChar

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        onActivateFloating(false, aiChar)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Floating Screen Companion Control Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "الشخصية العائمة على الشاشة (قاعدة بالشاشة)" else "Floating Screen Companion",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isArabic) {
                                    "تگدر تحركها، تطيرها، وتأكلها وتخفيها بأي لحظة بأمان."
                                } else {
                                    "Drag, fly, feed, or dismiss your companion smoothly."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.Filled.PictureInPictureAlt,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!Settings.canDrawOverlays(context)) {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    context.startActivity(intent)
                                    onActivateFloating(false, aiChar)
                                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onActivateFloating(false, aiChar)
                                }
                            },
                            modifier = Modifier.testTag("launch_floating_btn")
                        ) {
                            Icon(Icons.Filled.PictureInPictureAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isArabic) "شغّلها بالشاشة" else "Show on Screen")
                        }

                        OutlinedButton(onClick = {
                            if (floatingActive) onToggleFloatingFly() else onActivateFloating(true, aiChar)
                        }) {
                            Icon(Icons.Filled.FlightTakeoff, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (floatingFlying) {
                                    if (isArabic) "إيقاف الطيران" else "Stop Fly"
                                } else {
                                    if (isArabic) "طيرها 🕊️" else "Fly"
                                }
                            )
                        }

                        if (floatingActive) {
                            OutlinedButton(onClick = onHideFloating) {
                                Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isArabic) "إخفاء" else "Hide")
                            }
                        }
                    }
                }
            }
        }

        // Room Trends & Virtual Stage ("سوي نفسك شخصية" + AI character)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(145.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_aya_stage_bg),
                            contentDescription = "Room Stage",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            aiChar?.let { ch ->
                                StageCharacterStandingBadge(character = ch, isUser = false)
                            }
                            Text(
                                text = "VS / 🎬",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            userChar?.let { ch ->
                                StageCharacterStandingBadge(character = ch, isUser = true)
                            }
                        }
                    }

                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (isArabic) "غرفة الترندات والمشاهد التمثيلية 🎬" else "Room Trends & Stage Skits 🎬",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedTextField(
                            value = trendTopic,
                            onValueChange = { trendTopic = it },
                            label = { Text(if (isArabic) "فكرة الترند أو التحدي" else "Trend topic") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "مقابلة كوميدية باللهجة العراقية",
                                "تحدي الطبخ بيننا بالغرفة",
                                "مقلب طريف بالذكاء الاصطناعي"
                            ).forEach { preset ->
                                AssistChip(onClick = { trendTopic = preset }, label = { Text(preset) })
                            }
                        }
                        Button(
                            onClick = {
                                if (aiChar != null && userChar != null) {
                                    onGenerateTrend(aiChar, userChar, trendTopic)
                                }
                            },
                            enabled = !trendLoading && aiChar != null && userChar != null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("run_trend_button")
                        ) {
                            if (trendLoading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(modifier = Modifier.width(8.dp))
                            } else {
                                Icon(Icons.Filled.TheaterComedy, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(if (isArabic) "ابدأ مشهد الترند بالغرفة" else "Act Out Room Trend")
                        }

                        if (trendSkit.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                trendSkit.forEach { line ->
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (line.isUserCharacter) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${line.speakerName} (${line.actionNote})",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(text = line.line, style = MaterialTheme.typography.bodyMedium)
                                            }
                                            IconButton(onClick = { onSpeakLine(line.line) }) {
                                                Icon(Icons.Filled.VolumeUp, contentDescription = "تشغيل الصوت")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Header + Create Character / Create Yourself ("سوي نفسك شخصية")
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "الشخصيات الحية (تأكلهم وتشربهم)" else "Living Characters",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            createAsSelf = true
                            showCreateDialog = true
                        },
                        modifier = Modifier.testTag("create_self_character_btn")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isArabic) "سوي نفسك" else "You")
                    }
                    Button(
                        onClick = {
                            createAsSelf = false
                            showCreateDialog = true
                        },
                        modifier = Modifier.testTag("create_character_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isArabic) "شخصية" else "New")
                    }
                }
            }
        }

        items(characters, key = { it.id }) { ch ->
            LivingCharacterCard(
                character = ch,
                isArabic = isArabic,
                onCare = { action -> onCareCharacter(ch.id, action) },
                onPutOnScreen = { onActivateFloating(false, ch) }
            )
        }
    }

    if (showCreateDialog) {
        BackHandler { showCreateDialog = false }
        CreateCharacterDialog(
            isArabic = isArabic,
            defaultSelf = createAsSelf,
            onDismiss = { showCreateDialog = false },
            onConfirm = { name, role, personality, gender, dialect, isSelf ->
                onCreateCharacter(name, role, personality, gender, dialect, isSelf)
                showCreateDialog = false
            }
        )
    }
}

@Composable
private fun StageCharacterStandingBadge(character: LivingCharacter, isUser: Boolean) {
    val imgRes = if (character.genderEnum() == RobotGender.FEMALE) {
        R.drawable.img_aya_female_avatar
    } else {
        R.drawable.img_aya_male_avatar
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            painter = painterResource(id = imgRes),
            contentDescription = character.name,
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .border(
                    2.dp,
                    if (isUser) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    CircleShape
                ),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color.Black.copy(alpha = 0.65f)
        ) {
            Text(
                text = if (isUser) "أنت: ${character.name}" else character.name,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun LivingCharacterCard(
    character: LivingCharacter,
    isArabic: Boolean,
    onCare: (String) -> Unit,
    onPutOnScreen: () -> Unit
) {
    val imgRes = if (character.genderEnum() == RobotGender.FEMALE) {
        R.drawable.img_aya_female_avatar
    } else {
        R.drawable.img_aya_male_avatar
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Image(
                        painter = painterResource(id = imgRes),
                        contentDescription = character.name,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(character.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "Lv.${character.level}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${character.role} • ${character.mood}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onPutOnScreen) {
                    Text(if (isArabic) "بالشاشة" else "Float")
                }
            }

            // Vitals Bars
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                VitalBarRow(if (isArabic) "الأكل" else "Food", character.hunger, MaterialTheme.colorScheme.secondary)
                VitalBarRow(if (isArabic) "الشرب" else "Drink", character.thirst, MaterialTheme.colorScheme.primary)
                VitalBarRow(if (isArabic) "السعادة" else "Joy", character.happiness, MaterialTheme.colorScheme.tertiary)
                VitalBarRow(if (isArabic) "الطاقة" else "Energy", character.energy, Color(0xFF90CAF9))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CareActionButton(
                    icon = Icons.Filled.Fastfood,
                    label = if (isArabic) "أكل" else "Feed",
                    onClick = { onCare("FEED") },
                    modifier = Modifier.weight(1f)
                )
                CareActionButton(
                    icon = Icons.Filled.LocalCafe,
                    label = if (isArabic) "شرب" else "Drink",
                    onClick = { onCare("DRINK") },
                    modifier = Modifier.weight(1f)
                )
                CareActionButton(
                    icon = Icons.Filled.SportsEsports,
                    label = if (isArabic) "لعب" else "Play",
                    onClick = { onCare("PLAY") },
                    modifier = Modifier.weight(1f)
                )
                CareActionButton(
                    icon = Icons.Filled.Bedtime,
                    label = if (isArabic) "راحة" else "Rest",
                    onClick = { onCare("REST") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun VitalBarRow(label: String, value: Long, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.width(54.dp)
        )
        LinearProgressIndicator(
            progress = { (value / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = color
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("$value%", style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun CareActionButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
    ) {
        Icon(icon, contentDescription = label, modifier = Modifier.size(15.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun CreateCharacterDialog(
    isArabic: Boolean,
    defaultSelf: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, RobotGender, DialectOption, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(if (defaultSelf) "شخصيتي بالغرفة" else "") }
    var personality by remember { mutableStateOf("") }
    var gender by remember { mutableStateOf(RobotGender.FEMALE) }
    var dialect by remember { mutableStateOf(DialectOption.IRAQI) }
    var isSelf by remember { mutableStateOf(defaultSelf) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (isSelf) {
                    if (isArabic) "سوي نفسك شخصية" else "Create Your Character"
                } else {
                    if (isArabic) "إنشاء شخصية جديدة" else "Create New Character"
                }
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(if (isArabic) "الاسم" else "Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = role,
                    onValueChange = { role = it },
                    label = { Text(if (isArabic) "الدور" else "Role") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = personality,
                    onValueChange = { personality = it },
                    label = { Text(if (isArabic) "الشخصية والأسلوب" else "Personality") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = gender == RobotGender.FEMALE,
                        onClick = { gender = RobotGender.FEMALE },
                        label = { Text(if (isArabic) "بنية" else "Female") }
                    )
                    FilterChip(
                        selected = gender == RobotGender.MALE,
                        onClick = { gender = RobotGender.MALE },
                        label = { Text(if (isArabic) "ولد" else "Male") }
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isSelf, onCheckedChange = { isSelf = it })
                    Text(if (isArabic) "هذه شخصيتي أنا (أدخل بها الغرفة)" else "This is my own character")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, role, personality, gender, dialect, isSelf) },
                enabled = name.isNotBlank()
            ) {
                Text(if (isArabic) "حفظ" else "Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إلغاء" else "Cancel")
            }
        }
    )
}
