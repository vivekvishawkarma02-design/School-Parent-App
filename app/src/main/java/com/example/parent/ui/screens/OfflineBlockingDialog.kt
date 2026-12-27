package com.example.parent.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.parent.R
import com.example.parent.data.ParentFirestoreProvider
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.design.ShortDialogSurface
import com.example.parent.ui.theme.rememberSafeDrawingWindowInsets

/**
 * Non-dismissible blocking dialog shown whenever the device is offline.
 */
@Composable
fun OfflineBlockingDialog(
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    var showChessSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ParentFirestoreProvider.pauseNetwork(context)
    }

    Dialog(
        onDismissRequest = { /* Strictly non-dismissible while offline */ },
        properties = DialogProperties(
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(DesignTokens.Semantic.dialogScrim)
                .windowInsetsPadding(rememberSafeDrawingWindowInsets())
                .padding(
                    horizontal = DesignTokens.Touch.dialogSideMargin,
                    vertical = DesignTokens.Spacing.lg,
                ),
            contentAlignment = Alignment.Center,
        ) {
            ShortDialogSurface(
                title = null,
                testTag = "offline_blocking_dialog",
                actions = {
                    SecondaryButton(
                        text = "Play Offline Chess",
                        onClick = { showChessSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "offline_play_chess_button",
                    )
                    PrimaryButton(
                        text = stringResource(R.string.offline_retry_button),
                        onClick = {
                            ParentFirestoreProvider.resumeNetwork(context)
                            onRetry()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "offline_retry_button",
                    )
                },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.sm),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = stringResource(R.string.offline_dialog_title),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(44.dp),
                    )
                    Text(
                        text = stringResource(R.string.offline_dialog_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.offline_dialog_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                }
            }
        }
    }

    if (showChessSheet) {
        OfflineChessModalSheet(
            isOffline = true,
            isHindi = false,
            onDismiss = { showChessSheet = false },
        )
    }
}
