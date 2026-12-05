package com.example.parent.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.parent.R
import com.example.parent.ui.theme.DemoBadge
import com.example.parent.ui.theme.LiquidGlassCard

enum class InfoPlaceholderType {
    DELETE_ACCOUNT,
    PRIVACY_POLICY,
    TERMS_OF_SERVICE,
}

@Composable
fun InfoPlaceholderScreen(
    type: InfoPlaceholderType,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onBack)

    val titleRes = when (type) {
        InfoPlaceholderType.DELETE_ACCOUNT -> R.string.delete_request_title
        InfoPlaceholderType.PRIVACY_POLICY -> R.string.privacy_placeholder_title
        InfoPlaceholderType.TERMS_OF_SERVICE -> R.string.terms_placeholder_title
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("placeholder_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                    )
                }
                Text(
                    text = stringResource(titleRes),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
            }
            DemoBadge()
        }

        if (type == InfoPlaceholderType.DELETE_ACCOUNT) {
            DeletionRequestPlaceholderForm(onBack = onBack)
        } else {
            LegalDraftSkeletonCard(type = type, onBack = onBack)
        }
    }
}

@Composable
private fun LegalDraftSkeletonCard(
    type: InfoPlaceholderType,
    onBack: () -> Unit,
) {
    val introRes = if (type == InfoPlaceholderType.PRIVACY_POLICY) {
        R.string.privacy_placeholder_body
    } else {
        R.string.terms_placeholder_body
    }
    val sections = if (type == InfoPlaceholderType.PRIVACY_POLICY) {
        listOf(
            R.string.privacy_section_1_title to R.string.privacy_section_1_body,
            R.string.privacy_section_2_title to R.string.privacy_section_2_body,
            R.string.privacy_section_3_title to R.string.privacy_section_3_body,
            R.string.privacy_section_4_title to R.string.privacy_section_4_body,
        )
    } else {
        listOf(
            R.string.terms_section_1_title to R.string.terms_section_1_body,
            R.string.terms_section_2_title to R.string.terms_section_2_body,
            R.string.terms_section_3_title to R.string.terms_section_3_body,
        )
    }

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("placeholder_body_card"),
        elevated = true,
        cornerRadius = 26.dp,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.legal_draft_notice),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(12.dp),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.legal_last_updated),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(introRes),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()

        sections.forEach { (secTitleRes, secBodyRes) ->
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(secTitleRes),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(secBodyRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onBack,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("placeholder_ack_button"),
        ) {
            Text(text = stringResource(R.string.delete_request_ack_button))
        }
    }
}

@Composable
private fun DeletionRequestPlaceholderForm(
    onBack: () -> Unit,
) {
    var selectedReason by rememberSaveable { mutableIntStateOf(0) }
    var confirmed by rememberSaveable { mutableStateOf(false) }

    val reasons = listOf(
        R.string.delete_reason_no_longer_needed,
        R.string.delete_reason_switch_account,
        R.string.delete_reason_privacy,
    )

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("placeholder_body_card"),
        elevated = true,
        cornerRadius = 26.dp,
    ) {
        Text(
            text = stringResource(R.string.delete_request_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider()
        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.delete_reason_label),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))

        reasons.forEachIndexed { idx, reasonRes ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { selectedReason = idx }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = selectedReason == idx,
                    onClick = { selectedReason = idx },
                )
                Text(
                    text = stringResource(reasonRes),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clickable { confirmed = !confirmed }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = confirmed,
                onCheckedChange = { confirmed = it },
            )
            Text(
                text = stringResource(R.string.delete_confirm_checkbox),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        OutlinedButton(
            onClick = {},
            enabled = false,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("delete_submit_disabled_button"),
        ) {
            Text(text = stringResource(R.string.delete_submit_coming_soon))
        }
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onBack,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("placeholder_ack_button"),
        ) {
            Text(text = stringResource(R.string.delete_request_ack_button))
        }
    }
}
