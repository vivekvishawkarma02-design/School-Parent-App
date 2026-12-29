package com.example.parent.ui.screens

import android.app.Activity
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.security.AppLockStatusKind
import com.example.parent.security.AppLockUiState
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.theme.LiquidGlassBackground
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberSafeDrawingWindowInsets
import com.example.parent.ui.theme.rememberScrollBottomPadding

@Composable
fun AppLockScreen(
    lockState: AppLockUiState,
    onUnlockClick: () -> Unit,
    onDeviceCredentialClick: () -> Unit,
    onSignOutClick: () -> Unit,
    onAutoPrompt: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val activity = androidx.compose.runtime.remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }
            .firstOrNull { it is Activity } as? Activity
    }

    // Pressing Back on the lock screen moves the app to background instead of bypassing lock
    BackHandler {
        activity?.moveTaskToBack(true)
    }

    LaunchedEffect(lockState.autoPromptToken, lockState.isLocked) {
        if (lockState.isLocked && lockState.autoPromptToken > 0) {
            onAutoPrompt()
        }
    }

    val statusHint: String? = when (lockState.statusKind) {
        AppLockStatusKind.NONE -> null
        AppLockStatusKind.CANCELLED -> stringResource(R.string.app_lock_cancelled_hint)
        AppLockStatusKind.LOCKOUT -> stringResource(R.string.app_lock_lockout_hint)
        AppLockStatusKind.HARDWARE_ERROR -> lockState.systemMessage?.takeIf { it.isNotBlank() }
            ?: stringResource(R.string.app_lock_hardware_hint)
        AppLockStatusKind.NO_CREDENTIAL -> stringResource(R.string.app_lock_no_credential_message)
    }

    LiquidGlassBackground(
        modifier = modifier
            .fillMaxSize()
            .testTag("app_lock_screen"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(rememberSafeDrawingWindowInsets())
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    top = 20.dp,
                    bottom = rememberScrollBottomPadding(extraGap = 20.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            InfoCard(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth(),
                elevated = true,
                contentPadding = PaddingValues(DesignTokens.Spacing.lg),
                testTag = "app_lock_card",
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        Image(
                            painter = painterResource(id = R.drawable.school_parent_icon_fg_1796470800955),
                            contentDescription = stringResource(R.string.app_name),
                            modifier = Modifier
                                .size(82.dp)
                                .clip(RoundedCornerShape(DesignTokens.Radius.indicator)),
                            contentScale = ContentScale.Crop,
                        )
                        val shieldCd = stringResource(R.string.cd_app_lock_shield)
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .size(30.dp)
                                .semantics { contentDescription = shieldCd },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )

                    Text(
                        text = stringResource(R.string.app_lock_screen_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .semantics { heading() }
                            .testTag("app_lock_title"),
                    )

                    Text(
                        text = stringResource(R.string.app_lock_screen_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )

                    if (statusHint != null) {
                        val statusTone = when (lockState.statusKind) {
                            AppLockStatusKind.LOCKOUT,
                            AppLockStatusKind.HARDWARE_ERROR,
                            -> StatusTone.DANGER
                            AppLockStatusKind.NO_CREDENTIAL -> StatusTone.WARNING
                            AppLockStatusKind.CANCELLED,
                            AppLockStatusKind.NONE,
                            -> StatusTone.INFO
                        }
                        StatusMessageBox(
                            tone = statusTone,
                            message = statusHint,
                            icon = Icons.Rounded.Info,
                            iconContentDescription = null,
                            cornerRadius = DesignTokens.Radius.card,
                            contentPadding = PaddingValues(12.dp),
                            testTag = "app_lock_status_banner",
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    val unlockCd = stringResource(R.string.app_lock_unlock_button)
                    PrimaryButton(
                        text = stringResource(R.string.app_lock_unlock_button),
                        onClick = onUnlockClick,
                        enabled = !lockState.isPrompting,
                        icon = Icons.Rounded.LockOpen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .semantics { contentDescription = unlockCd },
                        testTag = "app_lock_unlock_button",
                    )

                    if (lockState.canRetryWithDeviceCredential) {
                        val pinCd = stringResource(R.string.app_lock_device_credential_button)
                        SecondaryButton(
                            text = stringResource(R.string.app_lock_device_credential_button),
                            onClick = onDeviceCredentialClick,
                            enabled = !lockState.isPrompting,
                            icon = Icons.Rounded.Pin,
                            modifier = Modifier
                                .fillMaxWidth()
                                .semantics { contentDescription = pinCd },
                            testTag = "app_lock_device_credential_button",
                        )
                    }

                    val signOutCd = stringResource(R.string.app_lock_sign_out_button)
                    TextButton(
                        onClick = onSignOutClick,
                        shape = RoundedCornerShape(DesignTokens.Radius.button),
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .semantics { contentDescription = signOutCd }
                            .testTag("app_lock_sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.app_lock_sign_out_button),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}
