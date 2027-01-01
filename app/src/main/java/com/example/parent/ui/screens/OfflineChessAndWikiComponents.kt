package com.example.parent.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.parent.data.ParentSuiteLocalPrefs
import com.example.parent.model.ChessColor
import com.example.parent.model.ChessCoord
import com.example.parent.model.ChildSummary
import com.example.parent.model.OfflineChessEngine
import com.example.parent.model.ParentRegionalLanguageRegistry
import com.example.parent.ui.design.DesignStatusChip
import com.example.parent.ui.design.DesignTokens
import com.example.parent.ui.design.FormModalSheet
import com.example.parent.ui.design.InfoCard
import com.example.parent.ui.design.PrimaryButton
import com.example.parent.ui.design.SecondaryButton
import com.example.parent.ui.theme.StatusTone
import com.example.parent.model.i18n.parentUiStr
import com.example.parent.model.i18n.parentUiFmt

data class WikiArticleItem(
    val topic: String,
    val title: String,
    val summary: String,
    val studyTip: String
)

internal fun buildChildWikiArticles(summary: ChildSummary?, isHindi: Boolean): List<WikiArticleItem> {
    val className = summary?.child?.className?.ifBlank { "Class" } ?: "School"
    return listOf(
        WikiArticleItem(
            topic = parentUiStr(isHindi, "प्रोफ़ाइल व बैच", "Student Handbook"),
            title = parentUiFmt(isHindi, "{0} सीखने की मार्गदर्शिका", "{0} Learning Roadmap", className),
            summary = parentUiStr(isHindi, "दैनिक होमवर्क, उपस्थिति नियमितता और परीक्षा अभ्यास पर ध्यान केंद्रित करें।", "Focus areas for daily study: short revision blocks, handwritten formula notes, and weekly test review."),
            studyTip = parentUiStr(isHindi, "रोज़ 20 मिनट दोहराएँ।", "Active recall beats passive re-reading.")
        ),
        WikiArticleItem(
            topic = parentUiStr(isHindi, "विज्ञान विकि", "Science Wiki"),
            title = parentUiStr(isHindi, "प्रकाश संश्लेषण पृथ्वी को कैसे ऊर्जा देता है", "How Photosynthesis Powers Earth"),
            summary = parentUiStr(isHindi, "हरित पत्तियों में क्लोरोप्लास्ट सूर्य के प्रकाश की मदद से कार्बन डाइऑक्साइड और पानी को ग्लूकोज़ व ऑक्सीजन में बदलते हैं।", "Chloroplasts capture sunlight to turn carbon dioxide and water into glucose and oxygen inside green leaves."),
            studyTip = parentUiStr(isHindi, "समीकरण याद रखें: 6 CO2 + 6 H2O + प्रकाश → C6H12O6 + 6 O2.", "Remember equation inputs: 6 CO2 + 6 H2O + Light -> C6H12O6 + 6 O2.")
        ),
        WikiArticleItem(
            topic = parentUiStr(isHindi, "गणित शॉर्टकट", "Maths Shortcut"),
            title = parentUiStr(isHindi, "तेज़ मानसिक प्रतिशत ट्रिक", "Fast Mental Percentage Trick"),
            summary = parentUiStr(isHindi, "क्योंकि y का x%, x के y% के बराबर होता है — इसलिए 50 का 16% निकालना उतना ही आसान है जितना 16 का 50% = 8।", "Because x% of y equals y% of x, computing 16% of 50 is the same as 50% of 16 = 8."),
            studyTip = parentUiStr(isHindi, "जब दूसरी संख्या 50, 25 या 10 पर समाप्त हो तो संख्याएँ आपस में बदल कर तुरंत हल करें।", "Flip the numbers whenever the second number ends with 50, 25, or 10.")
        ),
        WikiArticleItem(
            topic = parentUiStr(isHindi, "भारत व अंतरिक्ष", "India & Space"),
            title = parentUiStr(isHindi, "इसरो चंद्रयान-3 की ऐतिहासिक उपलब्धि", "ISRO Chandrayaan-3 Milestone"),
            summary = parentUiStr(isHindi, "अगस्त 2023 में भारत चंद्रमा के दक्षिणी ध्रुवीय क्षेत्र के पास सॉफ्ट लैंडिंग करने वाला पहला देश बना।", "India became the first nation to achieve a soft landing near the Moon south polar region in August 2023."),
            studyTip = parentUiStr(isHindi, "प्रज्ञान रोवर ने शिव शक्ति पॉइंट के पास चंद्र मिट्टी की संरचना का अध्ययन किया।", "Pragyan rover explored lunar soil composition near Shiv Shakti Point.")
        )
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentRegionalLanguagePickerCard(
    isHindi: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedCode by remember { mutableStateOf(ParentSuiteLocalPrefs.getRegionalLanguageCode(context)) }
    val greeting = remember(selectedCode) { ParentRegionalLanguageRegistry.greetingFor(selectedCode) }

    InfoCard(
        elevated = false,
        modifier = modifier.testTag("parent_regional_language_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            Icon(
                imageVector = Icons.Rounded.Translate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = parentUiStr(isHindi, "13 प्रमुख भारतीय भाषाएँ", "Regional Greetings & 13 Indian Languages"),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xxs))
        Text(
            text = greeting,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            ParentRegionalLanguageRegistry.featuredLanguages.forEach { lang ->
                val active = selectedCode == lang.code
                FilterChip(
                    selected = active,
                    onClick = {
                        selectedCode = lang.code
                        ParentSuiteLocalPrefs.setRegionalLanguageCode(context, lang.code)
                    },
                    label = {
                        Text(
                            text = lang.nativeLabel,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = if (active) {
                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                    } else null,
                    modifier = Modifier
                        .widthIn(max = DesignTokens.Touch.contentMaxWidth)
                        .minimumInteractiveComponentSize()
                        .testTag("reg_lang_chip_${lang.code}")
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChildKnowledgeWikiAndOfflineChessCard(
    summary: ChildSummary?,
    isOffline: Boolean,
    isHindi: Boolean,
    onOpenChessGame: () -> Unit,
    onOpenCommunityHub: () -> Unit,
    modifier: Modifier = Modifier,
    showChessButton: Boolean = false,
    showAiLabel: Boolean = false,
) {
    val articles = remember(summary, isHindi) { buildChildWikiArticles(summary, isHindi) }
    var selectedTopicIdx by remember { mutableIntStateOf(0) }
    val activeArticle = articles[selectedTopicIdx.coerceIn(0, articles.lastIndex)]
    val childName = summary?.let { parentUiStr(isHindi, it.child.nameHi, it.child.nameEn) }
        ?: parentUiStr(isHindi, "छात्र", "Student")

    InfoCard(
        elevated = false,
        modifier = modifier.testTag("child_wiki_and_chess_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = parentUiFmt(isHindi, "{0} नॉलेज विकी व शतरंज", "{0} Knowledge Wiki & Offline Chess", childName),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isOffline) {
                DesignStatusChip(
                    text = parentUiStr(isHindi, "ऑफ़लाइन मोड", "Offline Safe"),
                    tone = StatusTone.INFO
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            articles.forEachIndexed { idx, article ->
                FilterChip(
                    selected = selectedTopicIdx == idx,
                    onClick = { selectedTopicIdx = idx },
                    label = {
                        Text(
                            text = article.topic,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier.minimumInteractiveComponentSize()
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(DesignTokens.Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
            ) {
                Text(
                    text = activeArticle.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = activeArticle.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = activeArticle.studyTip,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.sm))

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            if (showChessButton) {
                PrimaryButton(
                    text = parentUiStr(isHindi, "ऑफ़लाइन शतरंज खेलें", "Play Offline Chess"),
                    icon = Icons.Rounded.SportsEsports,
                    onClick = onOpenChessGame,
                    testTag = "home_open_chess_button"
                )
            }
            SecondaryButton(
                text = if (showAiLabel) {
                    parentUiStr(isHindi, "अभिभावक कम्युनिटी व AI", "Parent Community & AI")
                } else {
                    parentUiStr(isHindi, "अभिभावक कम्युनिटी व डेस्क", "Parent Community & Desk")
                },
                icon = Icons.Rounded.AutoAwesome,
                onClick = onOpenCommunityHub,
                testTag = "home_open_community_button"
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OfflineChessModalSheet(
    isOffline: Boolean,
    isHindi: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var gameState by remember { mutableStateOf(OfflineChessEngine.initialState()) }
    var selectedCoord by remember { mutableStateOf<ChessCoord?>(null) }
    var vsAi by remember { mutableStateOf(true) }
    var wins by remember { mutableIntStateOf(ParentSuiteLocalPrefs.getOfflineChessWins(context)) }

    val legalTargets = remember(gameState, selectedCoord) {
        val sel = selectedCoord ?: return@remember emptySet()
        OfflineChessEngine.legalTargetsFor(gameState, sel).toSet()
    }

    FormModalSheet(
        title = parentUiStr(isHindi, "ऑफ़लाइन शतरंज", "Offline Chess Studio"),
        subtitle = if (isOffline) {
            parentUiFmt(isHindi, "ऑफ़लाइन मोड — बिना इंटरनेट खेलें · जीत: {0}", "Cloud reads paused offline · Zero internet required · Wins: {0}", wins)
        } else {
            parentUiFmt(isHindi, "2 खिलाड़ी या बॉट के साथ खेलें · जीत: {0}", "Play Pass & Play or vs Bot · Wins: {0}", wins)
        },
        onDismissRequest = onDismiss,
        testTag = "offline_chess_sheet",
        actions = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
            ) {
                SecondaryButton(
                    text = parentUiStr(isHindi, "रीसेट", "New Game"),
                    icon = Icons.Rounded.Refresh,
                    onClick = {
                        gameState = OfflineChessEngine.initialState()
                        selectedCoord = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "chess_new_game_button"
                )
                PrimaryButton(
                    text = parentUiStr(isHindi, "बंद करें", "Done"),
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "chess_close_button"
                )
            }
        }
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xs)
        ) {
            FilterChip(
                selected = vsAi,
                onClick = { vsAi = !vsAi },
                label = {
                    Text(
                        text = when {
                            vsAi && isHindi -> "मोड: बॉट के साथ"
                            vsAi -> "Mode: Vs Bot"
                            isHindi -> "मोड: 2 खिलाड़ी"
                            else -> "Mode: 2 Players"
                        },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            )
            DesignStatusChip(
                text = gameState.lastMoveSummary,
                tone = if (gameState.winner != null) StatusTone.SUCCESS else StatusTone.INFO
            )
        }

        Spacer(modifier = Modifier.height(DesignTokens.Spacing.xs))

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
        ) {
            for (r in 0..7) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(DesignTokens.Spacing.xxs)
                ) {
                    for (c in 0..7) {
                        val coord = ChessCoord(r, c)
                        val piece = gameState.at(coord)
                        val isLightSquare = (r + c) % 2 == 0
                        val isSelected = selectedCoord == coord
                        val isLegal = coord in legalTargets
                        val bgColor = when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            isLegal -> MaterialTheme.colorScheme.tertiaryContainer
                            isLightSquare -> MaterialTheme.colorScheme.surface
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                        Surface(
                            color = bgColor,
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (isLegal) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .clickable {
                                    if (isLegal && selectedCoord != null) {
                                        val moved = OfflineChessEngine.applyMove(gameState, selectedCoord ?: coord, coord)
                                        if (moved != null) {
                                            var next = moved
                                            if (next.winner == ChessColor.WHITE) {
                                                ParentSuiteLocalPrefs.incrementOfflineChessWins(context)
                                                wins = ParentSuiteLocalPrefs.getOfflineChessWins(context)
                                            }
                                            if (vsAi && next.winner == null && next.turn == ChessColor.BLACK) {
                                                val bot = OfflineChessEngine.chooseBotMove(next)
                                                if (bot != null) {
                                                    next = OfflineChessEngine.applyMove(next, bot.from, bot.to) ?: next
                                                }
                                            }
                                            gameState = next
                                            selectedCoord = null
                                        }
                                    } else {
                                        selectedCoord = if (piece != null && piece.color == gameState.turn) coord else null
                                    }
                                }
                                .testTag("chess_cell_${r}_${c}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = piece?.type?.symbolFor(piece.color) ?: if (isLegal) "•" else "",
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center,
                                    color = when {
                                        piece?.color == ChessColor.WHITE -> MaterialTheme.colorScheme.primary
                                        piece?.color == ChessColor.BLACK -> MaterialTheme.colorScheme.onSurface
                                        else -> MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
