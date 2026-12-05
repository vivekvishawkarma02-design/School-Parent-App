package com.example.parent.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.parent.BuildConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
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
    data object Cancelled : SignInResult
    data class Error(val message: String?) : SignInResult
}

class AuthManager(private val context: Context) {

    fun isFirebaseConfigured(): Boolean {
        val hasFirebaseApp = runCatching {
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(context) != null
            } else {
                true
            }
        }.getOrDefault(false)

        return hasFirebaseApp && BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()
    }

    fun currentSignedInUser(): AuthUser? {
        if (!isFirebaseConfigured()) return null
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull() ?: return null
        return AuthUser(
            uid = user.uid,
            displayName = user.displayName ?: "Parent",
            email = user.email ?: "",
            isDemoMode = false,
        )
    }

    suspend fun signInWithGoogle(activityContext: Context): SignInResult {
        if (!isFirebaseConfigured()) {
            return SignInResult.NotConfigured
        }

        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val googleOption = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext,
            )

            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential =
                    GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                signInFirebaseWithCredential(firebaseCredential)
            } else {
                SignInResult.Error(null)
            }
        } catch (_: GetCredentialCancellationException) {
            SignInResult.Cancelled
        } catch (t: Throwable) {
            SignInResult.Error(t.localizedMessage)
        }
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
                                displayName = fbUser.displayName ?: "Parent",
                                email = fbUser.email ?: "",
                                isDemoMode = false,
                            ),
                        ),
                    )
                } else {
                    continuation.resume(SignInResult.Error(null))
                }
            }
            .addOnFailureListener { error ->
                continuation.resume(SignInResult.Error(error.localizedMessage))
            }
    }

    fun signOut() {
        if (runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)) {
            runCatching { FirebaseAuth.getInstance().signOut() }
        }
    }
}
