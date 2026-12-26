package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.BuildConfig
import com.example.parent.R
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.state.SignInMessageType
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.LiquidGlassBackground
import com.example.parent.ui.theme.LogoLoadingInline
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberSafeDrawingWindowInsets
import com.example.parent.ui.theme.rememberScrollBottomPadding

@Composable
fun SplashScreen() {
    LiquidGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(rememberSafeDrawingWindowInsets())
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            InfoCard(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth(),
                elevated = true,
                contentPadding = PaddingValues(DesignTokens.Spacing.lg),
                testTag = "splash_card",
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.school_parent_icon_fg_1796470800955),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .size(88.dp)
                            .clip(RoundedCornerShape(DesignTokens.Radius.indicator)),
                        contentScale = ContentScale.Crop,
                    )
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.splash_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LogoLoadingInline(
                        size = 36.dp,
                        ringColor = MaterialTheme.colorScheme.primary,
                        contentDescription = stringResource(R.string.cd_loading),
                    )
                }
            }
        }
    }
}

@Composable
fun SignInScreen(
    isSigningIn: Boolean,
    isFirebaseConfigured: Boolean,
    signInMessage: SignInMessageType?,
    onGoogleSignInClick: () -> Unit,
    onEnterDemoClick: () -> Unit,
) {
    LiquidGlassBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(rememberSafeDrawingWindowInsets().union(WindowInsets.ime)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = 20.dp,
                        end = 20.dp,
                        top = 20.dp,
                        bottom = rememberScrollBottomPadding(extraGap = 20.dp),
                    ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                InfoCard(
                    modifier = Modifier.fillMaxWidth(),
                    elevated = true,
                    contentPadding = PaddingValues(DesignTokens.Spacing.md),
                    testTag = "sign_in_hero_card",
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.parent_hero_art_1796470801134),
                        contentDescription = stringResource(R.string.app_name),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp)
                            .clip(RoundedCornerShape(DesignTokens.Radius.card)),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                        if (BuildConfig.DEBUG || !isFirebaseConfigured) {
                            DemoBadge()
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.sign_in_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.sign_in_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(
                    visible = !isFirebaseConfigured || signInMessage != null,
                    enter = fadeIn(),
                ) {
                    val messageRes = when (signInMessage) {
                        SignInMessageType.NO_INTERNET -> R.string.sign_in_error_no_internet
                        SignInMessageType.CANCELLED -> R.string.sign_in_error_cancelled
                        SignInMessageType.NO_ACCOUNT -> R.string.sign_in_error_no_account
                        SignInMessageType.CONFIG_OR_SHA1 -> R.string.sign_in_error_config_sha1
                        SignInMessageType.UNKNOWN -> R.string.sign_in_error_unknown
                        SignInMessageType.NOT_CONFIGURED, null -> if (!BuildConfig.DEBUG) {
                            R.string.error_not_configured_body
                        } else {
                            R.string.firebase_not_configured_notice
                        }
                    }
                    val statusTone = if (!isFirebaseConfigured ||
                        signInMessage == null ||
                        signInMessage == SignInMessageType.NOT_CONFIGURED
                    ) {
                        StatusTone.INFO
                    } else {
                        StatusTone.DANGER
                    }
                    Box(
                        modifier = Modifier.semantics {
                            liveRegion = if (statusTone == StatusTone.DANGER) {
                                LiveRegionMode.Assertive
                            } else {
                                LiveRegionMode.Polite
                            }
                        },
                    ) {
                        StatusMessageBox(
                            tone = statusTone,
                            message = stringResource(messageRes),
                            icon = Icons.Rounded.Info,
                            iconContentDescription = null,
                            cornerRadius = DesignTokens.Radius.card,
                            contentPadding = PaddingValues(14.dp),
                            testTag = "sign_in_status_card",
                            action = {
                                SecondaryButton(
                                    text = stringResource(R.string.retry_button),
                                    onClick = onGoogleSignInClick,
                                    enabled = !isSigningIn,
                                    contentColor = LocalContentColor.current,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "sign_in_retry_button",
                                )
                            },
                        )
                    }
                }

                Button(
                    onClick = onGoogleSignInClick,
                    enabled = !isSigningIn,
                    shape = RoundedCornerShape(DesignTokens.Radius.button),
                    contentPadding = PaddingValues(
                        horizontal = DesignTokens.Spacing.md,
                        vertical = DesignTokens.Spacing.sm,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("google_sign_in_button"),
                ) {
                    if (isSigningIn) {
                        LogoLoadingInline(
                            size = 20.dp,
                            ringColor = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.sign_in_in_progress),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.sign_in_with_google),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                if (BuildConfig.DEBUG) {
                    SecondaryButton(
                        text = stringResource(R.string.continue_in_demo),
                        onClick = onEnterDemoClick,
                        enabled = !isSigningIn,
                        icon = Icons.Rounded.PlayArrow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        testTag = "enter_demo_button",
                    )
                }

                Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))
                ParentInstitutionModeSelectorCard(
                    children = emptyList(),
                    isHindi = false,
                    showGroupingSummary = false,
                )
            }
        }
    }
}
