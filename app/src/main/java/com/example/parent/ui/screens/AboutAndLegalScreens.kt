package com.example.parent.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.ui.theme.AppTopHeader
import com.example.parent.ui.theme.LiquidGlassCard
import com.example.parent.ui.theme.StatusMessageBox
import com.example.parent.ui.theme.StatusTone
import com.example.parent.ui.theme.rememberScrollBottomPadding
import com.example.parent.ui.theme.systemBottomInsetPaddingIfNotConsumed
import com.example.parent.ui.theme.systemHorizontalCutoutPaddingIfNotConsumed

data class OpenSourceLibraryNotice(
    val name: String,
    val license: String,
    val purpose: String,
)

internal val BUNDLED_OPEN_SOURCE_LIBRARIES: List<OpenSourceLibraryNotice> = listOf(
    OpenSourceLibraryNotice(
        name = "AndroidX Jetpack Compose & Material 3",
        license = "Apache License 2.0",
        purpose = "Declarative UI, Material Design 3 components, Accessibility, Navigation",
    ),
    OpenSourceLibraryNotice(
        name = "AndroidX Activity, Lifecycle, Core KTX & DataStore",
        license = "Apache License 2.0",
        purpose = "Edge-to-edge display, state lifecycle, local preferences storage",
    ),
    OpenSourceLibraryNotice(
        name = "AndroidX Biometric & Credential Manager",
        license = "Apache License 2.0",
        purpose = "Optional device App Lock and Google Sign-In credential flow",
    ),
    OpenSourceLibraryNotice(
        name = "Kotlin Standard Library & Kotlinx Coroutines",
        license = "Apache License 2.0",
        purpose = "Asynchronous concurrency and reactive flows",
    ),
    OpenSourceLibraryNotice(
        name = "Firebase Android SDK (Auth, Firestore, Remote Config, Crashlytics, App Check)",
        license = "Apache License 2.0",
        purpose = "Authentication, read-only child summary sync, feature config, opt-out crash diagnostics",
    ),
    OpenSourceLibraryNotice(
        name = "Google Identity SDK, Google Mobile Ads & UMP",
        license = "Google APIs Terms of Service / Android SDK License",
        purpose = "Google Sign-In identity, limited banner/interstitial ads, and regional ad consent",
    ),
)

internal fun launchSafeExternalUrl(context: Context, url: String): Boolean {
    val clean = url.trim()
    val allowed = if (clean.startsWith("mailto:", ignoreCase = true)) {
        com.example.parent.data.LegalSupportConfig.sanitizeSupportEmail(clean.removePrefix("mailto:")).isNotBlank()
    } else {
        com.example.parent.data.LegalSupportConfig.sanitizeLegalUrl(clean).isNotBlank()
    }
    if (!allowed) {
        return false
    }
    return runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    }.getOrDefault(false)
}

@Composable
fun SupportContactRow(
    supportEmail: String,
    onLaunchFailed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val safeEmail = com.example.parent.data.LegalSupportConfig.sanitizeSupportEmail(supportEmail)
    val hasEmail = safeEmail.isNotBlank()
    TextButton(
        onClick = {
            if (hasEmail && !launchSafeExternalUrl(context, "mailto:$safeEmail")) {
                onLaunchFailed()
            }
        },
        enabled = hasEmail,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("support_contact_button"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Email,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.support_contact_label),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (hasEmail) {
                        safeEmail
                    } else {
                        stringResource(R.string.support_contact_not_set)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("support_contact_value"),
                )
            }
            if (hasEmail) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun OpenSourceLicensesRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TextButton(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("open_source_licenses_button"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Gavel,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(R.string.open_source_licenses_button),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.open_source_licenses_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun OpenSourceLicensesScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    isDemoSession: Boolean = true,
) {
    BackHandler(onBack = onBack)
    val bottomPadding = rememberScrollBottomPadding()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .systemHorizontalCutoutPaddingIfNotConsumed()
            .systemBottomInsetPaddingIfNotConsumed(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            AppTopHeader(
                title = stringResource(R.string.open_source_licenses_title),
                titleStyle = MaterialTheme.typography.titleLarge,
                onBackClick = onBack,
                backButtonTestTag = "licenses_back_button",
                showDemoBadge = isDemoSession,
                applySystemTopInsets = true,
                headerTestTag = "licenses_header",
                horizontalPadding = 0.dp,
                topSpacingAfterInset = 0.dp,
                bottomSpacing = 0.dp,
            )
        }

        item {
            StatusMessageBox(
                tone = StatusTone.INFO,
                message = stringResource(R.string.open_source_licenses_intro),
                icon = Icons.Rounded.Code,
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(12.dp),
                testTag = "licenses_intro_box",
            )
        }

        items(BUNDLED_OPEN_SOURCE_LIBRARIES, key = { it.name }) { lib ->
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
            ) {
                Text(
                    text = lib.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics { heading() },
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = lib.license,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = lib.purpose,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
