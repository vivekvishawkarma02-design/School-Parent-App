package com.example.parent.security

import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

enum class BiometricAvailability {
    AVAILABLE,
    NO_CREDENTIAL_ENROLLED,
    UNAVAILABLE,
}

sealed interface BiometricAuthResult {
    data object Success : BiometricAuthResult
    data object Cancelled : BiometricAuthResult
    data object NoCredentialEnrolled : BiometricAuthResult
    data class Lockout(val systemMessage: String?) : BiometricAuthResult
    data class HardwareError(
        val systemMessage: String?,
        val canRetryWithDeviceCredential: Boolean,
    ) : BiometricAuthResult
}

interface BiometricAuthenticator {
    fun checkAvailability(): BiometricAvailability
    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        allowDeviceCredentialOnly: Boolean = false,
        onResult: (BiometricAuthResult) -> Unit,
    )
}

/**
 * AndroidX BiometricPrompt wrapper supporting BIOMETRIC_WEAK | DEVICE_CREDENTIAL
 * across API 24-36 without ever storing a custom app PIN.
 */
class AndroidBiometricAuthenticator(
    private val context: Context,
) : BiometricAuthenticator {

    override fun checkAvailability(): BiometricAvailability {
        val manager = BiometricManager.from(context)
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }

        val status = runCatching { manager.canAuthenticate(authenticators) }.getOrElse {
            return if (isDeviceSecure()) BiometricAvailability.AVAILABLE else BiometricAvailability.NO_CREDENTIAL_ENROLLED
        }

        return when (status) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.AVAILABLE
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                if (isDeviceSecure()) BiometricAvailability.AVAILABLE else BiometricAvailability.NO_CREDENTIAL_ENROLLED
            }
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE,
            BiometricManager.BIOMETRIC_ERROR_SECURITY_UPDATE_REQUIRED,
            BiometricManager.BIOMETRIC_ERROR_UNSUPPORTED -> {
                if (isDeviceSecure()) BiometricAvailability.AVAILABLE else BiometricAvailability.UNAVAILABLE
            }
            else -> if (isDeviceSecure()) BiometricAvailability.AVAILABLE else BiometricAvailability.NO_CREDENTIAL_ENROLLED
        }
    }

    override fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        allowDeviceCredentialOnly: Boolean,
        onResult: (BiometricAuthResult) -> Unit,
    ) {
        if (checkAvailability() != BiometricAvailability.AVAILABLE) {
            onResult(BiometricAuthResult.NoCredentialEnrolled)
            return
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(BiometricAuthResult.Success)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    val rawMessage = errString.toString().takeIf { it.isNotBlank() }
                    when (errorCode) {
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_CANCELED -> {
                            onResult(BiometricAuthResult.Cancelled)
                        }

                        BiometricPrompt.ERROR_LOCKOUT,
                        BiometricPrompt.ERROR_LOCKOUT_PERMANENT -> {
                            onResult(BiometricAuthResult.Lockout(rawMessage))
                        }

                        BiometricPrompt.ERROR_NO_BIOMETRICS,
                        BiometricPrompt.ERROR_NO_DEVICE_CREDENTIAL -> {
                            if (isDeviceSecure()) {
                                onResult(
                                    BiometricAuthResult.HardwareError(
                                        systemMessage = rawMessage,
                                        canRetryWithDeviceCredential = true,
                                    ),
                                )
                            } else {
                                onResult(BiometricAuthResult.NoCredentialEnrolled)
                            }
                        }

                        else -> {
                            onResult(
                                BiometricAuthResult.HardwareError(
                                    systemMessage = rawMessage,
                                    canRetryWithDeviceCredential = isDeviceSecure() && !allowDeviceCredentialOnly,
                                ),
                            )
                        }
                    }
                }
            },
        )

        val promptInfo = buildPromptInfo(
            title = title,
            subtitle = subtitle,
            allowDeviceCredentialOnly = allowDeviceCredentialOnly,
        )

        runCatching {
            prompt.authenticate(promptInfo)
        }.onFailure { err ->
            onResult(
                BiometricAuthResult.HardwareError(
                    systemMessage = err.localizedMessage,
                    canRetryWithDeviceCredential = isDeviceSecure() && !allowDeviceCredentialOnly,
                ),
            )
        }
    }

    private fun buildPromptInfo(
        title: String,
        subtitle: String,
        allowDeviceCredentialOnly: Boolean,
    ): BiometricPrompt.PromptInfo {
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val authenticators = if (allowDeviceCredentialOnly) {
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            } else {
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            }
            builder.setAllowedAuthenticators(authenticators)
        } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }

        return builder.build()
    }

    private fun isDeviceSecure(): Boolean {
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return runCatching { keyguard.isDeviceSecure }.getOrDefault(false)
    }
}
