package com.example.parent.ui.screens

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.parent.ui.theme.LiquidGlassBackground
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.rememberSafeDrawingWindowInsets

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
    val activity = context as? Activity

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
                .padding(horizontal = 20.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            LiquidGlassCard(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .testTag("app_lock_card"),
                elevated = true,
                cornerRadius = 30.dp,
                contentPadding = PaddingValues(24.dp),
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
                                .clip(RoundedCornerShape(22.dp)),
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
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_lock_status_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = statusHint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    val unlockCd = stringResource(R.string.app_lock_unlock_button)
                    Button(
                        onClick = onUnlockClick,
                        enabled = !lockState.isPrompting,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .semantics { contentDescription = unlockCd }
                            .testTag("app_lock_unlock_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.app_lock_unlock_button),
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    if (lockState.canRetryWithDeviceCredential) {
                        val pinCd = stringResource(R.string.app_lock_device_credential_button)
                        OutlinedButton(
                            onClick = onDeviceCredentialClick,
                            enabled = !lockState.isPrompting,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = pinCd }
                                .testTag("app_lock_device_credential_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Pin,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.app_lock_device_credential_button),
                                style = MaterialTheme.typography.labelLarge,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    val signOutCd = stringResource(R.string.app_lock_sign_out_button)
                    TextButton(
                        onClick = onSignOutClick,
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
