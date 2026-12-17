package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.AttachmentPayload
import com.example.model.ChatMessageRecord
import com.example.model.ChatSender
import com.example.model.TaskCategory
import com.example.model.TaskItem
import com.example.model.TaskPriority
import com.example.viewmodel.AiUiState
import com.example.viewmodel.FocusTimerState

@Composable
fun TasksScreen(
    settings: AppSettings,
    tasks: List<TaskItem>,
    focusTimer: FocusTimerState,
    onAddTask: (String, String, TaskCategory, TaskPriority, Long) -> Unit,
    onToggleComplete: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onStartTimer: (TaskItem) -> Unit,
    onStopTimer: () -> Unit
) {
    val isArabic = settings.useArabicUi
    var filterCat by remember { mutableStateOf<TaskCategory?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(tasks, filterCat) {
        if (filterCat == null) tasks else tasks.filter { it.categoryEnum() == filterCat }
    }

    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Focus Timer Active Banner
            if (focusTimer.isRunning || focusTimer.remainingSeconds > 0) {
                val mins = focusTimer.remainingSeconds / 60
                val secs = focusTimer.remainingSeconds % 60
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Filled.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(focusTimer.activeTaskTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    String.format("%02d:%02d", mins, secs),
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        IconButton(onClick = onStopTimer) {
                            Icon(Icons.Filled.Stop, contentDescription = "إيقاف المؤقت", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterCat == null,
                    onClick = { filterCat = null },
                    label = { Text(if (isArabic) "الكل (${tasks.size})" else "All (${tasks.size})") }
                )
                TaskCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = filterCat == cat,
                        onClick = { filterCat = cat },
                        label = { Text(if (isArabic) cat.labelAr else cat.labelEn) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { task ->
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (task.completed) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = task.completed,
                                onCheckedChange = { onToggleComplete(task.id) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None
                                )
                                if (task.details.isNotBlank()) {
                                    Text(
                                        text = task.details,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = if (isArabic) task.categoryEnum().labelAr else task.categoryEnum().labelEn,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "• ${if (isArabic) task.priorityEnum().labelAr else task.priorityEnum().labelEn}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    Text(
                                        text = "• ${task.timerMinutes}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(onClick = { onStartTimer(task) }) {
                                Icon(Icons.Filled.Timer, contentDescription = "بدء المؤقت", tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { onDeleteTask(task.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "حذف المهمة", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp)
                .testTag("add_task_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = if (isArabic) "إضافة مهمة" else "Add Task")
        }
    }

    if (showAddDialog) {
        BackHandler { showAddDialog = false }
        var title by remember { mutableStateOf("") }
        var details by remember { mutableStateOf("") }
        var cat by remember { mutableStateOf(TaskCategory.DAILY) }
        var prio by remember { mutableStateOf(TaskPriority.MEDIUM) }
        var mins by remember { mutableStateOf("25") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(if (isArabic) "إضافة مهمة جديدة" else "New Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(if (isArabic) "عنوان المهمة" else "Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it },
                        label = { Text(if (isArabic) "تفاصيل وخطوات" else "Details") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = mins,
                        onValueChange = { mins = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text(if (isArabic) "مدة المؤقت (دقائق)" else "Timer (min)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TaskCategory.entries.forEach { c ->
                            FilterChip(
                                selected = cat == c,
                                onClick = { cat = c },
                                label = { Text(if (isArabic) c.labelAr else c.labelEn) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(
                                selected = prio == p,
                                onClick = { prio = p },
                                label = { Text(if (isArabic) p.labelAr else p.labelEn) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddTask(title, details, cat, prio, mins.toLongOrNull() ?: 25L)
                        showAddDialog = false
                    },
                    enabled = title.isNotBlank()
                ) {
                    Text(if (isArabic) "حفظ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }
}

@Composable
fun HeavyTasksScreen(
    settings: AppSettings,
    heavyMessages: List<ChatMessageRecord>,
    aiState: AiUiState,
    pendingAttachments: List<AttachmentPayload>,
    onSendHeavyTask: (String) -> Unit,
    onAttachUri: (Uri) -> Unit,
    onExportToUri: (Uri) -> Unit,
    onClearHeavy: () -> Unit
) {
    val isArabic = settings.useArabicUi
    var prompt by remember { mutableStateOf("") }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(onAttachUri)
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        uri?.let(onExportToUri)
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (isArabic) "وضع المهام الصعبة جداً (Deep Reasoning)" else "Hard / Heavy Tasks Mode",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isArabic) "تحليل عميق، برمجة متقدمة، وحل مسائل معقدة خطوة بخطوة." else "Multi-step reasoning, architecture, and hard problems.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = { exportLauncher.launch("aya_heavy_report.txt") }) {
                    Icon(Icons.Filled.SaveAlt, contentDescription = "تصدير التقرير")
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(
                onClick = { docPicker.launch(arrayOf("*/*")) },
                label = { Text(if (isArabic) "إرفاق ملف / كود" else "Attach Code/File") },
                leadingIcon = { Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            listOf(
                "حلل هذه المشكلة البرمجية بعمق واكتب الحل",
                "صمم خطة هندسية كاملة لمشروع متكامل",
                "حل مسألة رياضيات/منطق خطوة بخطوة"
            ).forEach { tpl ->
                AssistChip(
                    onClick = { prompt = tpl },
                    label = { Text(tpl) },
                    leadingIcon = { Icon(Icons.Filled.Bolt, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            if (heavyMessages.isNotEmpty()) {
                AssistChip(
                    onClick = onClearHeavy,
                    label = { Text(if (isArabic) "مسح" else "Clear") },
                    leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(heavyMessages, key = { it.id }) { msg ->
                val isUser = msg.senderEnum() == ChatSender.USER
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (isUser) (if (isArabic) "التحدي / المهمة الصعبة" else "Heavy Prompt") else "${settings.robotName} — تحليل عميق",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = msg.text, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
            if (aiState is AiUiState.Loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isArabic) "جاري التفكير العميق..." else "Deep reasoning in progress...")
                    }
                }
            } else if (aiState is AiUiState.Streaming) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(aiState.text, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }

        if (pendingAttachments.isNotEmpty()) {
            Text(
                text = "📎 ${pendingAttachments.joinToString { it.name }}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it },
                placeholder = { Text(if (isArabic) "اكتب المهمة الصعبة جداً هنا..." else "Describe the hard task...") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("heavy_task_input"),
                maxLines = 4,
                shape = RoundedCornerShape(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val q = prompt
                    prompt = ""
                    onSendHeavyTask(q)
                },
                enabled = prompt.isNotBlank() || pendingAttachments.isNotEmpty(),
                modifier = Modifier.testTag("send_heavy_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "تحليل")
            }
        }
    }
}
