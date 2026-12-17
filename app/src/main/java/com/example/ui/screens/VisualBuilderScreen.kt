package com.example.ui.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.BuilderWidgetItem
import com.example.model.BuilderWidgetType

/**
 * "الصناعة" (Visual Builder):
 * Place, arrange, and customize buttons/cards/toggles manually first,
 * then teach the AI what each button or element should do.
 */
@Composable
fun VisualBuilderScreen(
    settings: AppSettings,
    widgets: List<BuilderWidgetItem>,
    onAddWidget: (BuilderWidgetType, String, String) -> Unit,
    onMoveWidget: (Int, Int) -> Unit,
    onDeleteWidget: (String) -> Unit,
    onToggleWidgetState: (String) -> Unit,
    onRunWidgetWithAi: (BuilderWidgetItem) -> Unit
) {
    val isArabic = settings.useArabicUi
    var selectedType by remember { mutableStateOf(BuilderWidgetType.BUTTON) }
    var titleDraft by remember { mutableStateOf("") }
    var instructionDraft by remember { mutableStateOf("") }
    var previewRunMode by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Build, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isArabic) "استوديو «الصناعة» البصري" else "Visual Builder Studio",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(if (isArabic) "تشغيل حي" else "Live", style = MaterialTheme.typography.labelSmall)
                            Spacer(modifier = Modifier.width(4.dp))
                            Switch(checked = previewRunMode, onCheckedChange = { previewRunMode = it })
                        }
                    }

                    Text(
                        text = if (isArabic) {
                            "ضع الأزرار والمكونات بنفسك أولاً، رتبها، ثم أخبر الذكاء الاصطناعي ماذا يفعل كل زر عند الضغط عليه."
                        } else {
                            "Place UI components manually first, arrange them, and instruct the AI on each button's action."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (!previewRunMode) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BuilderWidgetType.entries.forEach { t ->
                                FilterChip(
                                    selected = selectedType == t,
                                    onClick = { selectedType = t },
                                    label = { Text(if (isArabic) t.labelAr else t.labelEn) }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = titleDraft,
                            onValueChange = { titleDraft = it },
                            label = { Text(if (isArabic) "عنوان الزر أو المكون" else "Component Title") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("builder_title_input")
                        )
                        OutlinedTextField(
                            value = instructionDraft,
                            onValueChange = { instructionDraft = it },
                            label = { Text(if (isArabic) "علّم الذكاء الاصطناعي ماذا يفعل هذا العنصر" else "AI instruction for this element") },
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("builder_instruction_input")
                        )
                        Button(
                            onClick = {
                                if (titleDraft.isNotBlank()) {
                                    onAddWidget(
                                        selectedType,
                                        titleDraft.trim(),
                                        instructionDraft.trim().ifBlank { "نفذ المهمة: ${titleDraft.trim()}" }
                                    )
                                    titleDraft = ""
                                    instructionDraft = ""
                                }
                            },
                            enabled = titleDraft.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("builder_add_btn")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isArabic) "إضافة المكون للواجهة" else "Place Component")
                        }
                    }
                }
            }
        }

        itemsIndexed(widgets, key = { _, w -> w.id }) { index, widget ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = widget.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${if (isArabic) widget.type.labelAr else widget.type.labelEn} • ${widget.aiInstruction}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!previewRunMode) {
                            Row {
                                IconButton(
                                    onClick = { if (index > 0) onMoveWidget(index, index - 1) },
                                    enabled = index > 0
                                ) {
                                    Icon(Icons.Filled.ArrowUpward, contentDescription = "تحريك للأعلى")
                                }
                                IconButton(
                                    onClick = { if (index < widgets.lastIndex) onMoveWidget(index, index + 1) },
                                    enabled = index < widgets.lastIndex
                                ) {
                                    Icon(Icons.Filled.ArrowDownward, contentDescription = "تحريك للأسفل")
                                }
                                IconButton(onClick = { onDeleteWidget(widget.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "حذف", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    when (widget.type) {
                        BuilderWidgetType.BUTTON -> {
                            Button(
                                onClick = { onRunWidgetWithAi(widget) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(widget.title)
                            }
                        }
                        BuilderWidgetType.TOGGLE -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(widget.title, fontWeight = FontWeight.Medium)
                                Switch(
                                    checked = widget.isToggled,
                                    onCheckedChange = {
                                        onToggleWidgetState(widget.id)
                                        onRunWidgetWithAi(widget)
                                    }
                                )
                            }
                        }
                        BuilderWidgetType.CARD, BuilderWidgetType.TEXT -> {
                            OutlinedButton(
                                onClick = { onRunWidgetWithAi(widget) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isArabic) "تشغيل وظيفة هذا العنصر بالذكاء الاصطناعي" else "Run AI Action")
                            }
                        }
                    }
                }
            }
        }
    }
}
