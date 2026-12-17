package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppSettings
import com.example.model.AuthUserSession
import com.example.model.FriendMember
import com.example.model.GroupCallSession
import com.example.model.UserTier

@Composable
fun FriendsAndCallsScreen(
    settings: AppSettings,
    session: AuthUserSession,
    friends: List<FriendMember>,
    groupCall: GroupCallSession,
    onAddFriend: (name: String, email: String, idInput: String) -> Unit,
    onInviteFriendToGame: (String) -> Unit,
    onStartGroupCall: (List<FriendMember>) -> Unit,
    onToggleMuteCall: () -> Unit,
    onToggleSpeakerCall: () -> Unit,
    onSendCallMessage: (String) -> Unit,
    onEndGroupCall: () -> Unit,
    onGrantOrRevokeRole: (friendId: String, newTier: UserTier) -> Unit,
    onPublishApp: (String) -> Unit
) {
    val context = LocalContext.current
    val isArabic = settings.useArabicUi

    var searchQuery by remember { mutableStateOf("") }
    var newName by remember { mutableStateOf("") }
    var newEmail by remember { mutableStateOf("") }
    var newId by remember { mutableStateOf("") }
    var showRoleDialog by remember { mutableStateOf(false) }
    var showPublishDialog by remember { mutableStateOf(false) }
    var publishAppTitle by remember { mutableStateOf("تطبيق آية المخصص") }
    var callLineDraft by remember { mutableStateOf("") }

    val canManageRoles = session.isAdmin || session.tier == UserTier.ADMIN || session.tier == UserTier.DEVELOPER
    val canPublishApps = session.isAdmin || session.tier == UserTier.DEVELOPER || session.tier == UserTier.ADMIN

    val filteredFriends = remember(friends, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) friends
        else friends.filter {
            it.name.lowercase().contains(q) ||
                it.email.lowercase().contains(q) ||
                it.id.lowercase().contains(q)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. User Tier Header + Role / Publish Controls
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "فئة حسابك الحالية" else "Current Tier",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (isArabic) session.tier.labelAr else session.tier.labelEn,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (canPublishApps) {
                            OutlinedButton(onClick = { showPublishDialog = true }) {
                                Icon(Icons.Filled.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isArabic) "نشر تطبيق" else "Publish App")
                            }
                        }
                    }

                    Button(
                        onClick = { showRoleDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manage_roles_button")
                    ) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (isArabic) "إضافة المشرفين أو المسؤولين أو المطورين" else "Add Moderators, Admins or Developers"
                        )
                    }
                }
            }
        }

        // 2. Active Group Call ("مكالمة جماعية")
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (groupCall.isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (groupCall.isActive) {
                                "${if (isArabic) "مكالمة جماعية نشطة" else "Live Group Call"} (${groupCall.participants.size + 1})"
                            } else {
                                if (isArabic) "مكالمة جماعية مع الأصدقاء و${settings.robotName}" else "Group Call with Friends & ${settings.robotName}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!groupCall.isActive) {
                            Button(
                                onClick = { onStartGroupCall(friends.filter { !it.isBanned }) },
                                modifier = Modifier.testTag("start_group_call_btn")
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isArabic) "بدء مكالمة جماعية" else "Start Call")
                            }
                        }
                    }

                    if (groupCall.isActive) {
                        Text(
                            text = if (isArabic) {
                                "المشاركون: أنت، ${settings.robotName}، ${groupCall.participants.joinToString("، ") { it.name }}"
                            } else {
                                "Participants: You, ${settings.robotName}, ${groupCall.participants.joinToString(", ") { it.name }}"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = onToggleMuteCall) {
                                Icon(if (groupCall.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (groupCall.isMuted) (if (isArabic) "مكتوم" else "Muted") else (if (isArabic) "مايك" else "Mic"))
                            }
                            OutlinedButton(onClick = onToggleSpeakerCall) {
                                Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (groupCall.isSpeakerOn) (if (isArabic) "سبيكر" else "Speaker") else (if (isArabic) "سماعة" else "Earpiece"))
                            }
                            Button(
                                onClick = onEndGroupCall,
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Filled.CallEnd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isArabic) "إنهاء" else "End")
                            }
                        }
                        if (groupCall.callTranscript.isNotEmpty()) {
                            groupCall.callTranscript.takeLast(4).forEach { line ->
                                Text("• $line", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedTextField(
                                value = callLineDraft,
                                onValueChange = { callLineDraft = it },
                                label = { Text(if (isArabic) "تحدث أو اكتب في المكالمة..." else "Speak in call...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(onClick = {
                                if (callLineDraft.isNotBlank()) {
                                    onSendCallMessage(callLineDraft.trim())
                                    callLineDraft = ""
                                }
                            }) {
                                Text(if (isArabic) "إرسال" else "Say")
                            }
                        }
                    }
                }
            }
        }

        // 3. Add & Search Friends by Name / Email / ID
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (isArabic) "إضافة صديق (بالاسم أو الإيميل أو المعرّف ID)" else "Add Friend (Name, Email, or ID)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text(if (isArabic) "الاسم" else "Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newEmail,
                            onValueChange = { newEmail = it },
                            label = { Text(if (isArabic) "الإيميل" else "Email") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = newId,
                            onValueChange = { newId = it },
                            label = { Text("ID") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Button(
                        onClick = {
                            if (newName.isNotBlank() || newEmail.isNotBlank() || newId.isNotBlank()) {
                                onAddFriend(newName.trim(), newEmail.trim(), newId.trim())
                                newName = ""
                                newEmail = ""
                                newId = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isArabic) "إضافة صديق" else "Add Friend")
                    }

                    HorizontalDivider()

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        label = { Text(if (isArabic) "ابحث عن صديق بالاسم أو الإيميل أو ID" else "Search friend...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        // 4. Friends List
        items(filteredFriends, key = { it.id }) { friend ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${friend.name}${if (friend.isBot) " 🤖" else ""}${if (friend.isBanned) " (محظور)" else ""}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${if (isArabic) friend.tier.labelAr else friend.tier.labelEn} • ID: ${friend.id}${if (friend.email.isNotBlank()) " • ${friend.email}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(onClick = { onInviteFriendToGame(friend.id) }) {
                            Icon(Icons.Filled.SportsEsports, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (friend.invitedToGame) (if (isArabic) "تمت الدعوة" else "Invited") else (if (isArabic) "دعوة للعب" else "Invite"))
                        }
                    }
                }
            }
        }
    }

    // Grant / Revoke Roles Modal ("إضافة المشرفين أو المسؤولين أو المطورين")
    if (showRoleDialog) {
        BackHandler { showRoleDialog = false }
        var roleSearch by remember { mutableStateOf("") }
        var selectedUserId by remember { mutableStateOf(friends.firstOrNull()?.id ?: "") }
        var selectedRole by remember { mutableStateOf(UserTier.MODERATOR) }

        val matches = remember(friends, roleSearch) {
            val q = roleSearch.trim().lowercase()
            if (q.isEmpty()) friends
            else friends.filter {
                it.name.lowercase().contains(q) || it.email.lowercase().contains(q) || it.id.lowercase().contains(q)
            }
        }

        AlertDialog(
            onDismissRequest = { showRoleDialog = false },
            title = { Text(if (isArabic) "إدارة صلاحيات المشرفين والمسؤولين والمطورين" else "Grant / Revoke Roles") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!canManageRoles) {
                        Text(
                            text = if (isArabic) "ملاحظة: منح أو سحب الصلاحيات متاح لفئة المسؤول أو المطور." else "Only Admin or Developer tier can grant/revoke roles.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    OutlinedTextField(
                        value = roleSearch,
                        onValueChange = { roleSearch = it },
                        label = { Text(if (isArabic) "ابحث بالاسم أو الإيميل أو المعرّف ID" else "Search Name, Email or ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        matches.forEach { u ->
                            FilterChip(
                                selected = selectedUserId == u.id,
                                onClick = { selectedUserId = u.id },
                                label = { Text("${u.name} (${u.tier.labelAr})") }
                            )
                        }
                    }

                    Text(if (isArabic) "اختر الصلاحية المراد إعطاؤها أو سحبها:" else "Select Role:", fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(UserTier.MODERATOR, UserTier.ADMIN, UserTier.DEVELOPER, UserTier.NORMAL).forEach { tier ->
                            FilterChip(
                                selected = selectedRole == tier,
                                onClick = { selectedRole = tier },
                                label = {
                                    Text(
                                        if (tier == UserTier.NORMAL) (if (isArabic) "سحب الصلاحية (عادي)" else "Revoke (Normal)")
                                        else tier.labelAr
                                    )
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = friends.firstOrNull { it.id == selectedUserId }
                        if (target != null && canManageRoles) {
                            onGrantOrRevokeRole(target.id, selectedRole)
                            // Open Gmail/Email notice if user has email and role was granted
                            if (target.email.contains("@") && selectedRole != UserTier.NORMAL) {
                                val notice = when (selectedRole) {
                                    UserTier.ADMIN -> "تمت إعطائك صلاحيات المسؤول"
                                    UserTier.MODERATOR -> "تمت إعطائك صلاحيات المشرف"
                                    UserTier.DEVELOPER -> "تمت إعطائك صلاحيات المطور"
                                    else -> ""
                                }
                                if (notice.isNotEmpty()) {
                                    val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                                        data = Uri.parse("mailto:${target.email}")
                                        putExtra(Intent.EXTRA_SUBJECT, "إشعار ترقية في تطبيق AYA")
                                        putExtra(Intent.EXTRA_TEXT, "$notice في تطبيق آية (AYA).")
                                    }
                                    try {
                                        context.startActivity(Intent.createChooser(emailIntent, "إرسال إشعار عبر البريد / Gmail"))
                                    } catch (_: Exception) { }
                                }
                            }
                            showRoleDialog = false
                        }
                    },
                    enabled = canManageRoles && selectedUserId.isNotBlank()
                ) {
                    Text(if (selectedRole == UserTier.NORMAL) (if (isArabic) "سحب الصلاحية" else "Revoke") else (if (isArabic) "منح وإرسال إشعار" else "Grant & Notify"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRoleDialog = false }) {
                    Text(if (isArabic) "إلغاء" else "Cancel")
                }
            }
        )
    }

    if (showPublishDialog) {
        BackHandler { showPublishDialog = false }
        AlertDialog(
            onDismissRequest = { showPublishDialog = false },
            title = { Text(if (isArabic) "نشر تطبيق (فئة المطور)" else "Publish App (Developer Tier)") },
            text = {
                OutlinedTextField(
                    value = publishAppTitle,
                    onValueChange = { publishAppTitle = it },
                    label = { Text(if (isArabic) "اسم الحزمة أو التطبيق" else "App package name") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onPublishApp(publishAppTitle.trim())
                    showPublishDialog = false
                }) {
                    Text(if (isArabic) "نشر الآن" else "Publish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPublishDialog = false }) {
                    Text(if (isArabic) "إغلاق" else "Close")
                }
            }
        )
    }
}
