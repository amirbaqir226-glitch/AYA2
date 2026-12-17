package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AppSettings
import com.example.model.ChatMessageRecord
import com.example.model.LivingCharacter
import com.example.model.TaskItem
import com.example.model.UserProfileDoc
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeTasks(userId: String): Flow<List<TaskItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid/tasks"
        emitAll(
            db.collection("users").document(uid).collection("tasks")
                .snapshots()
                .map { snap ->
                    snap.toObjects(TaskItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCharacters(userId: String): Flow<List<LivingCharacter>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid/characters"
        emitAll(
            db.collection("users").document(uid).collection("characters")
                .snapshots()
                .map { snap ->
                    snap.toObjects(LivingCharacter::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(userId: String): Flow<List<ChatMessageRecord>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid/chat_messages"
        emitAll(
            db.collection("users").document(uid).collection("chat_messages")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .catch { error ->
                    val fsErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsErr == null && error is CancellationException) throw error
                    val toLog = fsErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun upsertUserProfile(displayName: String, email: String?, settings: AppSettings): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updates = mapOf(
                    "displayName" to displayName.take(80).ifBlank { "Aya User" },
                    "email" to email?.take(120),
                    "robotName" to settings.robotName.take(40).ifBlank { "آية" },
                    "robotGender" to settings.robotGender.name,
                    "userGender" to settings.userGender.name,
                    "dialect" to settings.dialect.name,
                    "customInstructions" to settings.customInstructions.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.take(80).ifBlank { "Aya User" },
                    "email" to email?.take(120),
                    "robotName" to settings.robotName.take(40).ifBlank { "آية" },
                    "robotGender" to settings.robotGender.name,
                    "userGender" to settings.userGender.name,
                    "dialect" to settings.dialect.name,
                    "customInstructions" to settings.customInstructions.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getUserProfile(): Result<UserProfileDoc?> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val snap = docRef.get().await()
            Result.success(snap.toObject(UserProfileDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun upsertTask(task: TaskItem): Result<String> {
        var path = "users/unknown/tasks"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(task.id.ifBlank { "task_${System.currentTimeMillis()}" })
            val docRef = db.collection("users").document(uid).collection("tasks").document(docId)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to task.title.take(160).ifBlank { "مهمة" },
                        "details" to task.details.take(2000),
                        "category" to task.category,
                        "priority" to task.priority,
                        "completed" to task.completed,
                        "timerMinutes" to task.timerMinutes.coerceIn(0L, 480L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to task.title.take(160).ifBlank { "مهمة" },
                        "details" to task.details.take(2000),
                        "category" to task.category,
                        "priority" to task.priority,
                        "completed" to task.completed,
                        "timerMinutes" to task.timerMinutes.coerceIn(0L, 480L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "users/unknown/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("tasks").document(sanitizeDocId(taskId))
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun upsertCharacter(character: LivingCharacter): Result<String> {
        var path = "users/unknown/characters"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(character.id.ifBlank { "char_${System.currentTimeMillis()}" })
            val docRef = db.collection("users").document(uid).collection("characters").document(docId)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "name" to character.name.take(50).ifBlank { "شخصية" },
                        "role" to character.role.take(120).ifBlank { "مرافق" },
                        "personality" to character.personality.take(500),
                        "dialect" to character.dialect.take(30),
                        "gender" to character.gender,
                        "userSelf" to character.userSelf,
                        "hunger" to character.hunger.coerceIn(0L, 100L),
                        "thirst" to character.thirst.coerceIn(0L, 100L),
                        "happiness" to character.happiness.coerceIn(0L, 100L),
                        "energy" to character.energy.coerceIn(0L, 100L),
                        "level" to character.level.coerceIn(1L, 999L),
                        "xp" to character.xp.coerceIn(0L, 1000000L),
                        "mood" to character.mood.take(40).ifBlank { "سعيد" },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to character.name.take(50).ifBlank { "شخصية" },
                        "role" to character.role.take(120).ifBlank { "مرافق" },
                        "personality" to character.personality.take(500),
                        "dialect" to character.dialect.take(30),
                        "gender" to character.gender,
                        "userSelf" to character.userSelf,
                        "hunger" to character.hunger.coerceIn(0L, 100L),
                        "thirst" to character.thirst.coerceIn(0L, 100L),
                        "happiness" to character.happiness.coerceIn(0L, 100L),
                        "energy" to character.energy.coerceIn(0L, 100L),
                        "level" to character.level.coerceIn(1L, 999L),
                        "xp" to character.xp.coerceIn(0L, 1000000L),
                        "mood" to character.mood.take(40).ifBlank { "سعيد" },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addMessage(message: ChatMessageRecord): Result<String> {
        var path = "users/unknown/chat_messages"
        return try {
            val uid = requireUserId()
            val docId = sanitizeDocId(message.id.ifBlank { "msg_${System.currentTimeMillis()}" })
            val docRef = db.collection("users").document(uid).collection("chat_messages").document(docId)
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "sender" to message.sender,
                "text" to message.text.take(12000).ifBlank { "..." },
                "mode" to message.mode,
                "attachmentName" to message.attachmentName?.take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun mergeLocalGuestDataToCloud(
        displayName: String,
        email: String?,
        settings: AppSettings,
        guestTasks: List<TaskItem>,
        guestCharacters: List<LivingCharacter>,
        guestMessages: List<ChatMessageRecord>
    ): Result<Unit> {
        return try {
            upsertUserProfile(displayName, email, settings)
            guestTasks.forEach { upsertTask(it) }
            guestCharacters.forEach { upsertCharacter(it) }
            guestMessages.takeLast(30).forEach { addMessage(it) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.take(100).ifBlank { "doc_${System.currentTimeMillis()}" }
    }
}
