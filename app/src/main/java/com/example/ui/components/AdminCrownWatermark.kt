package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.model.AdminControlState
import com.example.model.FriendMember
import kotlin.math.roundToInt

/**
 * Draggable Circular Watermark for Admin ("المسؤول"):
 * White circular outline, solid yellow fill, crown icon inside.
 * Can be dragged anywhere on screen and clicked to open the Admin Control Panel.
 */
@Composable
fun AdminCrownWatermark(
    visible: Boolean,
    onClick: () -> Unit
) {
    if (!visible) return

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val badgeSizePx = with(density) { 58.dp.toPx() }
        val maxW = (with(density) { maxWidth.toPx() } - badgeSizePx).coerceAtLeast(40f)
        val maxH = (with(density) { maxHeight.toPx() } - badgeSizePx - 80f).coerceAtLeast(80f)

        var x by remember { mutableFloatStateOf(24f) }
        var y by remember { mutableFloatStateOf(140f) }

        Box(
            modifier = Modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .size(56.dp)
                .shadow(10.dp, CircleShape)
                .clip(CircleShape)
                .background(Color(0xFFFFD600)) // Solid yellow fill
                .border(2.5.dp, Color.White, CircleShape) // White circular outline
                .pointerInput(maxW, maxH) {
                    detectDragGestures { change, drag ->
                        change.consume()
                        x = (x + drag.x).coerceIn(0f, maxW)
                        y = (y + drag.y).coerceIn(48f, maxH)
                    }
                }
                .clickable(onClick = onClick)
                .testTag("admin_crown_watermark"),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(28.dp)) {
                val w = size.width
                val h = size.height
                val crown = Path().apply {
                    moveTo(w * 0.12f, h * 0.78f)
                    lineTo(w * 0.08f, h * 0.30f)
                    lineTo(w * 0.32f, h * 0.52f)
                    lineTo(w * 0.50f, h * 0.18f)
                    lineTo(w * 0.68f, h * 0.52f)
                    lineTo(w * 0.92f, h * 0.30f)
                    lineTo(w * 0.88f, h * 0.78f)
                    close()
                }
                drawPath(crown, color = Color(0xFF1A1200))
                drawRect(
                    color = Color(0xFF1A1200),
                    topLeft = androidx.compose.ui.geometry.Offset(w * 0.12f, h * 0.82f),
                    size = androidx.compose.ui.geometry.Size(w * 0.76f, h * 0.10f)
                )
            }
        }
    }
}

@Composable
fun AdminControlPanelDialog(
    isArabic: Boolean,
    adminState: AdminControlState,
    friends: List<FriendMember>,
    onDismiss: () -> Unit,
    onSendBroadcast: (String) -> Unit,
    onTriggerEvent: (String) -> Unit,
    onToggleGlobalUnlock: (Boolean) -> Unit,
    onAddUserOrBot: (String, String, Boolean) -> Unit,
    onToggleBanUser: (String) -> Unit,
    onKickAllUsers: () -> Unit,
    onOpenVisualBuilder: () -> Unit
) {
    BackHandler { onDismiss() }
    var broadcastDraft by remember { mutableStateOf(adminState.broadcastBanner) }
    var eventDraft by remember { mutableStateOf("احتفالية التحديث الجديد") }
    var newEntityName by remember { mutableStateOf("") }
    var newEntityEmail by remember { mutableStateOf("") }
    var addAsBot by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFFFD600))
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("♛", color = Color.Black, fontWeight = FontWeight.Bold)
                }
                Text(if (isArabic) "لوحة تحكم المسؤول الكاملة" else "Admin Control Panel")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isArabic) {
                            "وضع المسؤول (AA): كل الأنماط والميزات مجانية ومفتوحة، باستثناء نشر وتوليد الفيديو الذي يتطلب توكن مدفوع."
                        } else {
                            "Admin (AA): All features unlocked free, except AI video publishing (requires paid token)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                // Visual Builder shortcut ("الصناعة")
                Button(
                    onClick = {
                        onDismiss()
                        onOpenVisualBuilder()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isArabic) "فتح استوديو «الصناعة» البصري" else "Open Visual Builder")
                }

                // Global Mode Unlock Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Filled.LockOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isArabic) "فتح جميع الأنماط لكل المستخدمين" else "Unlock all modes globally")
                    }
                    Switch(
                        checked = adminState.globalModesUnlocked,
                        onCheckedChange = onToggleGlobalUnlock
                    )
                }

                HorizontalDivider()

                // Send Broadcast on screen
                OutlinedTextField(
                    value = broadcastDraft,
                    onValueChange = { broadcastDraft = it },
                    label = { Text(if (isArabic) "إرسال رسالة / إعلان على الشاشة" else "Broadcast message") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onSendBroadcast(broadcastDraft.trim()) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isArabic) "إظهار الرسالة" else "Broadcast")
                    }
                    if (adminState.broadcastBanner.isNotBlank()) {
                        TextButton(onClick = {
                            broadcastDraft = ""
                            onSendBroadcast("")
                        }) {
                            Text(if (isArabic) "مسح" else "Clear")
                        }
                    }
                }

                // Trigger Event
                OutlinedTextField(
                    value = eventDraft,
                    onValueChange = { eventDraft = it },
                    label = { Text(if (isArabic) "إطلاق حدث في التطبيق" else "Trigger App Event") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { onTriggerEvent(eventDraft.trim()) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Celebration, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isArabic) "تفعيل الحدث الآن" else "Trigger Event")
                }

                HorizontalDivider()

                // Add User or Bot
                Text(
                    text = if (isArabic) "إضافة مستخدمين أو بوتات" else "Add Users or Bots",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedTextField(
                    value = newEntityName,
                    onValueChange = { newEntityName = it },
                    label = { Text(if (isArabic) "الاسم" else "Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newEntityEmail,
                    onValueChange = { newEntityEmail = it },
                    label = { Text(if (isArabic) "البريد أو المعرف" else "Email / ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isArabic) "إضافة كبوت ذكاء اصطناعي" else "Add as Bot")
                    Switch(checked = addAsBot, onCheckedChange = { addAsBot = it })
                }
                OutlinedButton(
                    onClick = {
                        if (newEntityName.isNotBlank()) {
                            onAddUserOrBot(newEntityName.trim(), newEntityEmail.trim(), addAsBot)
                            newEntityName = ""
                            newEntityEmail = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (addAsBot) Icons.Filled.SmartToy else Icons.Filled.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isArabic) "إضافة للنظام" else "Add to System")
                }

                // Ban / Unban Users
                if (friends.isNotEmpty()) {
                    Text(
                        text = if (isArabic) "حظر / فك حظر المستخدمين" else "Ban / Unban Users",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    friends.forEach { member ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text("${member.tier.labelAr} • ${member.id}", style = MaterialTheme.typography.labelSmall)
                                }
                                TextButton(onClick = { onToggleBanUser(member.id) }) {
                                    Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (member.isBanned) (if (isArabic) "فك الحظر" else "Unban") else (if (isArabic) "حظر" else "Ban"),
                                        color = if (member.isBanned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Kick / Exit all users
                Button(
                    onClick = onKickAllUsers,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.ExitToApp, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isArabic) "إخراج جميع المستخدمين من التطبيق" else "Exit All Users")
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
