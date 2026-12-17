package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.model.AuthUserSession
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject

private const val TAG = "AyaAuth"

/**
 * Clean Integration Hook for the external login file/module that will be connected later.
 * Drop in your custom provider implementation and register it with ExternalAuthRegistry.register(...).
 */
interface ExternalAuthConnector {
    val connectorName: String
    suspend fun signInWithEmailAndCode(email: String, secretOrCode: String): Result<AuthUserSession>
    suspend fun signOutExternal(): Result<Unit>
}

object ExternalAuthRegistry {
    @Volatile
    private var registeredConnector: ExternalAuthConnector? = null

    fun register(connector: ExternalAuthConnector) {
        registeredConnector = connector
    }

    fun get(): ExternalAuthConnector = registeredConnector ?: DefaultExternalAuthHook
}

/**
 * Default hook supporting Email + Password/Code local-linked sessions and JSON config attachment
 * until the user's external login file is dropped in.
 */
object DefaultExternalAuthHook : ExternalAuthConnector {
    override val connectorName: String = "AYA External Login Hook (Ready)"

    private var importedEndpointConfig: JSONObject? = null

    fun importLoginHookJson(jsonText: String): Result<String> {
        return try {
            val obj = JSONObject(jsonText)
            importedEndpointConfig = obj
            val providerTitle = obj.optString("providerName", obj.optString("endpoint", "External Auth Config"))
            Result.success(providerTitle)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signInWithEmailAndCode(email: String, secretOrCode: String): Result<AuthUserSession> {
        val cleanEmail = email.trim()
        val cleanSecret = secretOrCode.trim()
        if (!cleanEmail.contains("@") || cleanSecret.length < 4) {
            return Result.failure(IllegalArgumentException("أدخل بريداً إلكترونياً صحيحاً وكلمة مرور أو رمز لا يقل عن 4 أحرف."))
        }
        val uid = "ext_${cleanEmail.lowercase().hashCode().toUInt()}"
        val display = cleanEmail.substringBefore("@").replaceFirstChar { it.uppercase() }
        return Result.success(
            AuthUserSession(
                uid = uid,
                displayName = display,
                email = cleanEmail,
                authSource = if (importedEndpointConfig != null) "EXTERNAL_HOOK_FILE" else "EXTERNAL_EMAIL_CODE"
            )
        )
    }

    override suspend fun signOutExternal(): Result<Unit> = Result.success(Unit)
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class AyaAuthManager(private val context: Context) {
    private val appContext = context.applicationContext
    private val credentialManager = CredentialManager.create(appContext)
    private val firebaseAuth = run {
        if (com.google.firebase.FirebaseApp.getApps(appContext).isEmpty()) {
            com.google.firebase.FirebaseApp.initializeApp(appContext)
        }
        Firebase.auth
    }

    private val _externalEmailSession = MutableStateFlow<AuthUserSession?>(null)
    private val _session = MutableStateFlow(currentSessionFromFirebase())
    val session: StateFlow<AuthUserSession> = _session.asStateFlow()

    private val authListener = com.google.firebase.auth.FirebaseAuth.AuthStateListener {
        _session.value = currentSessionFromFirebase()
    }

    init {
        firebaseAuth.addAuthStateListener(authListener)
    }

    fun release() {
        firebaseAuth.removeAuthStateListener(authListener)
    }

    private fun currentSessionFromFirebase(): AuthUserSession {
        val fbUser = firebaseAuth.currentUser
        if (fbUser != null) {
            return AuthUserSession(
                uid = fbUser.uid,
                displayName = fbUser.displayName ?: fbUser.email?.substringBefore("@") ?: "Google User",
                email = fbUser.email,
                authSource = "GOOGLE"
            )
        }
        val ext = _externalEmailSession.value
        if (ext != null) return ext
        return AuthUserSession(
            uid = "guest",
            displayName = "ضيف",
            email = null,
            authSource = "GUEST"
        )
    }

    fun attemptAutoSignIn(
        activityContext: Context,
        scope: CoroutineScope,
        onSignedIn: (AuthUserSession) -> Unit = {}
    ) {
        if (firebaseAuth.currentUser != null) {
            onSignedIn(currentSessionFromFirebase())
            return
        }
        val activity = activityContext.findActivity() ?: return
        val clientId = try {
            activityContext.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val active = currentSessionFromFirebase()
                    _session.value = active
                    onSignedIn(active)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Stay silently in Guest Mode when no authorized credential exists
            }
        }
    }

    fun signInWithGoogle(
        activityContext: Context,
        scope: CoroutineScope,
        onSuccess: (AuthUserSession) -> Unit,
        onCancelled: () -> Unit,
        onError: (String) -> Unit
    ) {
        val activity = activityContext.findActivity() ?: run {
            onError("تعذر العثور على Activity لتشغيل تسجيل الدخول عبر Google.")
            return
        }
        val clientId = try {
            activityContext.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onError("إعدادات Google Sign-In غير مكتملة (default_web_client_id).")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    firebaseAuth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val active = currentSessionFromFirebase()
                    _session.value = active
                    onSuccess(active)
                } else {
                    onError("نوع بيانات الاعتماد غير متوقع.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onError(e.localizedMessage ?: "فشل تسجيل الدخول عبر Google.")
            }
        }
    }

    fun signInWithAdminCredentials(usernameOrEmail: String, password: String): Result<AuthUserSession> {
        val userClean = usernameOrEmail.trim()
        val passClean = password.trim()
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest("aya_admin_salt_2025:$passClean".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val expectedDigest = "a36aeadabfa4a0e5599e706f2e746601386076862df4ae6d3c84aa663800178b"
        return if (userClean == "AA" && digest == expectedDigest) {
            val adminSession = AuthUserSession(
                uid = "admin_aa",
                displayName = "المسؤول (AA)",
                email = "AA",
                authSource = "ADMIN_AA",
                tier = com.example.model.UserTier.ADMIN,
                isAdmin = true
            )
            _externalEmailSession.value = adminSession
            _session.value = adminSession
            Result.success(adminSession)
        } else {
            Result.failure(IllegalArgumentException("بيانات حساب المسؤول غير صحيحة."))
        }
    }

    suspend fun signInViaExternalEmailHook(email: String, passwordOrCode: String): Result<AuthUserSession> {
        if (email.trim() == "AA") {
            return signInWithAdminCredentials(email, passwordOrCode)
        }
        val res = ExternalAuthRegistry.get().signInWithEmailAndCode(email, passwordOrCode)
        res.onSuccess { extSession ->
            _externalEmailSession.value = extSession
            _session.value = extSession
        }
        return res
    }

    fun signOutToGuestMode(scope: CoroutineScope, onComplete: () -> Unit = {}) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    _externalEmailSession.value = null
                    ExternalAuthRegistry.get().signOutExternal()
                    firebaseAuth.signOut()
                    _session.value = currentSessionFromFirebase()
                    onComplete()
                }
            }
        }
    }
}
