package com.example.parent.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.ChildSummary
import com.example.parent.model.ParentInstitutionMode
import com.example.parent.model.ParentInstitutionModeResolver
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.theme.StatusTone

/**
 * Adaptive School vs Coaching Mode & Student/Batch Grouping Hub for the Parent app.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentInstitutionModeSelectorCard(
    children: List<ChildSummary>,
    isHindi: Boolean,
    showGroupingSummary: Boolean = true,
    onOpenResultsOrTests: (() -> Unit)? = null,
    onOpenFees: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val overrideState = ParentSuiteLocalPrefs.rememberInstitutionModeOverride(context)
    val resolvedMode = remember(overrideState.value, children) {
        ParentInstitutionModeResolver.resolve(overrideState.value, children)
    }
    val groups = remember(children, isHindi) {
        ParentInstitutionModeResolver.groupChildrenByBatchOrClass(children, isHindi)
    }

    InfoCard(
        elevated = false,
        modifier = modifier.testTag("parent_institution_mode_card")
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                Icon(
                    imageVector = when (resolvedMode) {
                        ParentInstitutionMode.COACHING -> Icons.Rounded.AutoAwesome
                        ParentInstitutionMode.ACADEMY -> Icons.Rounded.Groups
                        ParentInstitutionMode.SCHOOL -> Icons.Rounded.School
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isHindi) {
                        when (resolvedMode) {
                            ParentInstitutionMode.COACHING -> "कोचिंग व बैच मोड"
                            ParentInstitutionMode.ACADEMY -> "एकेडमिक संस्थान मोड"
                            ParentInstitutionMode.SCHOOL -> "स्कूल मोड"
                        }
                    } else {
                        when (resolvedMode) {
                            ParentInstitutionMode.COACHING -> "Coaching & Batch Mode"
                            ParentInstitutionMode.ACADEMY -> "Academic Institute Mode"
                            ParentInstitutionMode.SCHOOL -> "School Mode"
                        }
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    softWrap = true,
                    overflow = TextOverflow.Ellipsis
                )
            }
            DesignStatusChip(
                text = if (isHindi) resolvedMode.labelHi else resolvedMode.labelEn,
                tone = when (resolvedMode) {
                    ParentInstitutionMode.COACHING -> StatusTone.INFO
                    ParentInstitutionMode.ACADEMY -> StatusTone.WARNING
                    ParentInstitutionMode.SCHOOL -> StatusTone.SUCCESS
                },
                testTag = "parent_institution_mode_badge"
            )
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            ParentInstitutionMode.entries.forEach { mode ->
                val selected = resolvedMode == mode
                FilterChip(
                    selected = selected,
                    onClick = { ParentSuiteLocalPrefs.setInstitutionModeOverride(context, mode) },
                    label = {
                        Text(
                            text = if (isHindi) mode.labelHi else mode.labelEn,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .widthIn(max = 260.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("parent_mode_chip_${mode.wireValue}")
                )
            }
        }

        AnimatedContent(
            targetState = resolvedMode,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "parent_institution_mode_details"
        ) { mode ->
            Column(verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)) {
                Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
                Text(
                    text = when (mode) {
                        ParentInstitutionMode.COACHING -> if (isHindi) {
                            "टेस्ट सीरीज़, बैच शेड्यूल और कोचिंग प्रोग्रेस कार्ड के अनुसार लेआउट सक्रिय है।"
                        } else {
                            "Organised around coaching batches, test-series ranks, and batch fee slips."
                        }
                        ParentInstitutionMode.ACADEMY -> if (isHindi) {
                            "प्रोग्राम, सेमेस्टर, विंग और एकेडमिक ट्रांसक्रिप्ट के अनुसार लेआउट सक्रिय है।"
                        } else {
                            "Organised around academic programs, semesters, study wings, and transcripts."
                        }
                        ParentInstitutionMode.SCHOOL -> if (isHindi) {
                            "कक्षा, सेक्शन, होमवर्क और वार्षिक रिपोर्ट कार्ड लेआउट सक्रिय है।"
                        } else {
                            "Organised around classes, sections, daily diary, and report cards."
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (showGroupingSummary && groups.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                    ) {
                        groups.forEach { grp ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Column(
                                    modifier = Modifier.padding(
                                        horizontal = DesignTokens.Spacing.sm,
                                        vertical = DesignTokens.Spacing.xs
                                    )
                                ) {
                                    Text(
                                        text = grp.trackName,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = grp.childNames.joinToString(", "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (onOpenResultsOrTests != null || onOpenFees != null) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                        verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
                    ) {
                        onOpenResultsOrTests?.let { openTests ->
                            FilterChip(
                                selected = false,
                                onClick = openTests,
                                label = {
                                    Text(
                                        text = when (mode) {
                                            ParentInstitutionMode.COACHING -> if (isHindi) "टेस्ट सीरीज़" else "Test Series"
                                            ParentInstitutionMode.ACADEMY -> if (isHindi) "सेमेस्टर परिणाम" else "Semester Grades"
                                            ParentInstitutionMode.SCHOOL -> if (isHindi) "परिणाम" else "Results"
                                        },
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Quiz, contentDescription = null)
                                },
                                modifier = Modifier.widthIn(max = 260.dp).minimumInteractiveComponentSize()
                            )
                        }
                        onOpenFees?.let { openFees ->
                            FilterChip(
                                selected = false,
                                onClick = openFees,
                                label = {
                                    Text(
                                        text = when (mode) {
                                            ParentInstitutionMode.COACHING -> if (isHindi) "बैच फ़ीस" else "Batch Fees"
                                            ParentInstitutionMode.ACADEMY -> if (isHindi) "सेमेस्टर शुल्क" else "Term Tuition"
                                            ParentInstitutionMode.SCHOOL -> if (isHindi) "फ़ीस विवरण" else "Fee Summary"
                                        },
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Groups, contentDescription = null)
                                },
                                modifier = Modifier.widthIn(max = 260.dp).minimumInteractiveComponentSize()
                            )
                        }
                    }
                }
            }
        }
    }
}
