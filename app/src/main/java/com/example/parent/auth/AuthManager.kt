package com.example.parent.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.parent.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class AuthUser(
    val uid: String,
    val displayName: String,
    val email: String,
    val isDemoMode: Boolean,
)

sealed interface SignInResult {
    data class Success(val user: AuthUser) : SignInResult
    data object NotConfigured : SignInResult
    data object NoInternet : SignInResult
    data object Cancelled : SignInResult
    data object NoAccount : SignInResult
    data object ConfigOrSha1 : SignInResult
    data class Unknown(val message: String? = null) : SignInResult
}

sealed interface AuthDeleteResult {
    data object Success : AuthDeleteResult
    data object RequiresRecentLogin : AuthDeleteResult
    data object NoInternet : AuthDeleteResult
    data class Error(val message: String? = null) : AuthDeleteResult
}

interface AuthGateway {
    fun isFirebaseConfigured(): Boolean
    fun resolveWebClientId(): String
    fun currentSignedInUser(): AuthUser?
    suspend fun signInWithGoogle(activityContext: Context): SignInResult
    suspend fun signOut()
    suspend fun reauthenticateWithGoogle(activityContext: Context): SignInResult = signInWithGoogle(activityContext)
    suspend fun deleteCurrentUser(): AuthDeleteResult = AuthDeleteResult.Success
}

class AuthManager(private val context: Context) : AuthGateway {

    override fun resolveWebClientId(): String {
        val resId = runCatching {
            context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName,
            )
        }.getOrDefault(0)

        if (resId != 0) {
            val fromResource = runCatching { context.getString(resId) }.getOrNull().orEmpty().trim()
            if (fromResource.isNotBlank()) return fromResource
        }
        return BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
    }

    override fun isFirebaseConfigured(): Boolean {
        val hasFirebaseApp = runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context) != null
            } else {
                true
            }
        }.getOrDefault(false)

        return hasFirebaseApp && resolveWebClientId().isNotBlank()
    }

    override fun currentSignedInUser(): AuthUser? {
        val hasFirebaseApp = runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context) != null
            } else {
                true
            }
        }.getOrDefault(false)
        if (!hasFirebaseApp) return null

        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: return null
        return AuthUser(
            uid = user.uid,
            displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Parent",
            email = user.email.orEmpty(),
            isDemoMode = false,
        )
    }

    override suspend fun signInWithGoogle(activityContext: Context): SignInResult {
        if (!isFirebaseConfigured()) {
            return SignInResult.NotConfigured
        }

        val webClientId = resolveWebClientId()
        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val idToken = requestGoogleIdToken(
                credentialManager = credentialManager,
                activityContext = activityContext,
                webClientId = webClientId,
            )
            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
            signInFirebaseWithCredential(firebaseCredential)
        } catch (t: Throwable) {
            classifySignInError(t)
        }
    }

    private suspend fun requestGoogleIdToken(
        credentialManager: CredentialManager,
        activityContext: Context,
        webClientId: String,
    ): String {
        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()

        val response = try {
            credentialManager.getCredential(
                request = request,
                context = activityContext,
            )
        } catch (_: NoCredentialException) {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            credentialManager.getCredential(
                request = fallbackRequest,
                context = activityContext,
            )
        }

        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            return googleIdTokenCredential.idToken
        }
        throw IllegalStateException("Unexpected credential type: ${credential.type}")
    }

    private suspend fun signInFirebaseWithCredential(
        credential: com.google.firebase.auth.AuthCredential,
    ): SignInResult = suspendCancellableCoroutine { continuation ->
        FirebaseAuth.getInstance().signInWithCredential(credential)
            .addOnSuccessListener { authResult ->
                val fbUser = authResult.user
                if (fbUser != null) {
                    continuation.resume(
                        SignInResult.Success(
                            AuthUser(
                                uid = fbUser.uid,
                                displayName = fbUser.displayName?.takeIf { it.isNotBlank() } ?: "Parent",
                                email = fbUser.email.orEmpty(),
                                isDemoMode = false,
                            ),
                        ),
                    )
                } else {
                    continuation.resume(SignInResult.Unknown())
                }
            }
            .addOnFailureListener { error ->
                continuation.resume(classifySignInError(error))
            }
    }

    override suspend fun reauthenticateWithGoogle(activityContext: Context): SignInResult {
        if (!isFirebaseConfigured()) {
            return SignInResult.NotConfigured
        }
        val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            ?: return signInWithGoogle(activityContext)

        val webClientId = resolveWebClientId()
        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val idToken = requestGoogleIdToken(
                credentialManager = credentialManager,
                activityContext = activityContext,
                webClientId = webClientId,
            )
            val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
            reauthenticateFirebaseWithCredential(currentUser, firebaseCredential)
        } catch (t: Throwable) {
            classifySignInError(t)
        }
    }

    private suspend fun reauthenticateFirebaseWithCredential(
        currentUser: FirebaseUser,
        credential: com.google.firebase.auth.AuthCredential,
    ): SignInResult = suspendCancellableCoroutine { continuation ->
        currentUser.reauthenticate(credential)
            .addOnSuccessListener {
                continuation.resume(
                    SignInResult.Success(
                        AuthUser(
                            uid = currentUser.uid,
                            displayName = currentUser.displayName?.takeIf { it.isNotBlank() } ?: "Parent",
                            email = currentUser.email.orEmpty(),
                            isDemoMode = false,
                        ),
                    ),
                )
            }
            .addOnFailureListener { error ->
                continuation.resume(classifySignInError(error))
            }
    }

    override suspend fun deleteCurrentUser(): AuthDeleteResult {
        val hasFirebase = runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
        if (!hasFirebase) return AuthDeleteResult.Success
        val currentUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
            ?: return AuthDeleteResult.Success

        return suspendCancellableCoroutine { continuation ->
            val removeAuthUserTask: (FirebaseUser) -> com.google.android.gms.tasks.Task<Void> = FirebaseUser::delete
            removeAuthUserTask(currentUser)
                .addOnSuccessListener {
                    if (continuation.isActive) continuation.resume(AuthDeleteResult.Success)
                }
                .addOnFailureListener { error ->
                    if (!continuation.isActive) return@addOnFailureListener
                    val result = when {
                        error is FirebaseAuthRecentLoginRequiredException -> AuthDeleteResult.RequiresRecentLogin
                        error is FirebaseNetworkException -> AuthDeleteResult.NoInternet
                        error.message.orEmpty().contains("recent", ignoreCase = true) ->
                            AuthDeleteResult.RequiresRecentLogin
                        error.message.orEmpty().contains("network", ignoreCase = true) ->
                            AuthDeleteResult.NoInternet
                        else -> AuthDeleteResult.Error(error.localizedMessage)
                    }
                    continuation.resume(result)
                }
        }
    }

    override suspend fun signOut() {
        if (runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)) {
            runCatching { FirebaseAuth.getInstance().signOut() }
        }
        clearCredentialStateSafely(context = context)
    }

    internal suspend fun clearCredentialStateSafely(
        context: Context,
        clearAction: suspend () -> Unit = {
            CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
        },
    ): Boolean = runCatching {
        clearAction()
    }.isSuccess

    internal fun classifySignInError(t: Throwable): SignInResult {
        val message = t.message.orEmpty()
        return when {
            t is GetCredentialCancellationException -> SignInResult.Cancelled
            t is NoCredentialException -> SignInResult.NoAccount
            t is GetCredentialProviderConfigurationException -> SignInResult.ConfigOrSha1
            t is FirebaseNetworkException -> SignInResult.NoInternet
            message.contains("network", ignoreCase = true) ||
                message.contains("timeout", ignoreCase = true) ||
                message.contains("unable to resolve host", ignoreCase = true) ||
                message.contains("statusCode: 7", ignoreCase = true) -> SignInResult.NoInternet
            message.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                message.contains("statusCode: 10", ignoreCase = true) ||
                message.contains("error 10", ignoreCase = true) ||
                message.contains("[10]", ignoreCase = true) ||
                message.contains("SHA-1", ignoreCase = true) ||
                message.contains("SHA1", ignoreCase = true) ||
                message.contains("provider configuration", ignoreCase = true) -> SignInResult.ConfigOrSha1
            message.contains("cancel", ignoreCase = true) ||
                message.contains("statusCode: 16", ignoreCase = true) -> SignInResult.Cancelled
            message.contains("no account", ignoreCase = true) ||
                message.contains("no credential", ignoreCase = true) -> SignInResult.NoAccount
            else -> SignInResult.Unknown(t.localizedMessage)
        }
    }
}
