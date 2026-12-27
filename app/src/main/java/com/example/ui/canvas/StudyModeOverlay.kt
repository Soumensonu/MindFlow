package com.example.ui.canvas

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NodeChecklistItemEntity
import com.example.data.local.NodeEntity
import com.example.data.network.GeminiApiClient
import com.example.domain.layout.NodePalette
import com.example.domain.study.FlashcardStatus
import com.example.domain.study.StudyCardGenerator
import com.example.domain.study.StudyFlashcard
import com.example.ui.theme.MindFlowTheme

private enum class StudyTab {
    FLASHCARDS,
    QUIZ,
}

/**
 * Full-screen Study Mode overlay offering two tabs:
 * - Flashcards: auto-generated flip cards with 3D flip animation, swipe navigation, and Know / Review tracking.
 * - Quiz: structured AI MCQ quiz powered by the user's dynamic Gemini model in [GeminiApiClient].
 */
@Composable
fun StudyModeOverlay(
    mapTitle: String,
    nodes: List<NodeEntity>,
    checklistItems: List<NodeChecklistItemEntity>,
    geminiClient: GeminiApiClient,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    var activeTab by remember { mutableStateOf(StudyTab.FLASHCARDS) }

    val allFlashcards = remember(nodes, checklistItems) {
        StudyCardGenerator.buildFlashcards(nodes, checklistItems)
    }
    val mapOutline = remember(mapTitle, nodes, checklistItems) {
        StudyCardGenerator.buildQuizOutline(mapTitle, nodes, checklistItems)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(extras.canvasBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("study_mode_overlay"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .align(Alignment.TopCenter),
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onExit,
                    modifier = Modifier.testTag("study_mode_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_exit_mode),
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.study_mode_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = mapTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // 2-Tab Bar
            SecondaryTabRow(
                selectedTabIndex = activeTab.ordinal,
                containerColor = Color.Transparent,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Tab(
                    selected = activeTab == StudyTab.FLASHCARDS,
                    onClick = { activeTab = StudyTab.FLASHCARDS },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.Style, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(stringResource(R.string.study_tab_flashcards))
                        }
                    },
                    modifier = Modifier.testTag("study_tab_flashcards"),
                )
                Tab(
                    selected = activeTab == StudyTab.QUIZ,
                    onClick = { activeTab = StudyTab.QUIZ },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(stringResource(R.string.study_tab_quiz))
                        }
                    },
                    modifier = Modifier.testTag("study_tab_quiz"),
                )
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                label = "study_tab_content",
                modifier = Modifier.weight(1f),
            ) { tab ->
                when (tab) {
                    StudyTab.FLASHCARDS -> FlashcardsTabContent(allCards = allFlashcards)
                    StudyTab.QUIZ -> StudyQuizTabContent(
                        mapTitle = mapTitle,
                        mapOutline = mapOutline,
                        geminiClient = geminiClient,
                        onExit = onExit,
                    )
                }
            }
        }
    }
}

@Composable
private fun FlashcardsTabContent(allCards: List<StudyFlashcard>) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current.density

    var deck by remember(allCards) { mutableStateOf(allCards) }
    var currentIndex by remember(allCards) { mutableIntStateOf(0) }
    var isFlipped by remember(allCards) { mutableStateOf(false) }
    var showingSummary by remember(allCards) { mutableStateOf(false) }
    val statusMap = remember(allCards) { mutableStateMapOf<Long, FlashcardStatus>() }

    if (deck.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Style,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    text = stringResource(R.string.study_empty_cards_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.study_empty_cards_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

    val knowCount = statusMap.values.count { it == FlashcardStatus.KNOW }
    val reviewCount = statusMap.values.count { it == FlashcardStatus.REVIEW_AGAIN }
    val knowColor = if (MindFlowTheme.extras.isDark) Color(0xFF34D399) else Color(0xFF059669)
    val reviewColor = if (MindFlowTheme.extras.isDark) Color(0xFFFBBF24) else Color(0xFFD97706)

    if (showingSummary) {
        val reviewAgainCards = allCards.filter { statusMap[it.nodeId] == FlashcardStatus.REVIEW_AGAIN }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = knowColor.copy(alpha = 0.16f),
                modifier = Modifier.size(72.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = knowColor,
                        modifier = Modifier.size(38.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.study_deck_complete_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StudyStatPill(
                    label = stringResource(R.string.study_stat_know, knowCount),
                    color = knowColor,
                )
                StudyStatPill(
                    label = stringResource(R.string.study_stat_review, reviewCount),
                    color = reviewColor,
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
            if (reviewAgainCards.isNotEmpty()) {
                Button(
                    onClick = {
                        deck = reviewAgainCards
                        currentIndex = 0
                        isFlipped = false
                        showingSummary = false
                        reviewAgainCards.forEach { statusMap.remove(it.nodeId) }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp),
                ) {
                    Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.study_review_missed_cta, reviewAgainCards.size))
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            OutlinedButton(
                onClick = {
                    deck = allCards
                    currentIndex = 0
                    isFlipped = false
                    showingSummary = false
                    statusMap.clear()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.study_restart_all))
            }
        }
        return
    }

    val safeIndex = currentIndex.coerceIn(0, deck.lastIndex)
    val card = deck[safeIndex]
    val cardAccent = NodePalette.parseColor(card.colorHex, MaterialTheme.colorScheme.primary)
    val rotationY by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f),
        label = "flashcard_flip",
    )
    var dragAccumX by remember(safeIndex) { mutableFloatStateOf(0f) }

    fun goPrev() {
        if (safeIndex > 0) {
            currentIndex = safeIndex - 1
            isFlipped = false
        }
    }

    fun goNextOrSummary() {
        if (safeIndex < deck.lastIndex) {
            currentIndex = safeIndex + 1
            isFlipped = false
        } else {
            showingSummary = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Progress header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(R.string.study_card_counter, safeIndex + 1, deck.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StudyStatPill(label = stringResource(R.string.study_stat_know, knowCount), color = knowColor)
                StudyStatPill(label = stringResource(R.string.study_stat_review, reviewCount), color = reviewColor)
            }
        }

        LinearProgressIndicator(
            progress = { (safeIndex + 1f) / deck.size.toFloat() },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape),
        )

        // Flip card area with horizontal swipe support
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pointerInput(safeIndex, deck.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragAccumX = 0f },
                        onHorizontalDrag = { _, dragAmount -> dragAccumX += dragAmount },
                        onDragEnd = {
                            if (dragAccumX < -90f) {
                                goNextOrSummary()
                            } else if (dragAccumX > 90f) {
                                goPrev()
                            }
                            dragAccumX = 0f
                        },
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.5.dp, cardAccent.copy(alpha = 0.6f)),
                tonalElevation = 4.dp,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 280.dp, max = 460.dp)
                    .graphicsLayer {
                        this.rotationY = rotationY
                        cameraDistance = 12f * density
                    }
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        isFlipped = !isFlipped
                    }
                    .testTag("study_flashcard_surface"),
            ) {
                if (rotationY <= 90f) {
                    // FRONT FACE
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        if (card.parentContext.isNotBlank()) {
                            Surface(
                                shape = CircleShape,
                                color = cardAccent.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = card.parentContext,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cardAccent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                        }
                        if (card.emoji.isNotBlank()) {
                            Text(
                                text = card.emoji,
                                style = MaterialTheme.typography.displaySmall,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                        Text(
                            text = card.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(22.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Flip,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = stringResource(R.string.study_tap_to_flip),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    // BACK FACE (mirrored so text reads cleanly after 180° rotation)
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { this.rotationY = 180f }
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = card.title,
                            style = MaterialTheme.typography.labelLarge,
                            color = cardAccent,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (card.noteText.isNotBlank()) {
                            Text(
                                text = card.noteText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (card.childBullets.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.study_back_subtopics),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            card.childBullets.forEach { bullet ->
                                Text(
                                    text = "• $bullet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (card.checklistBullets.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.sheet_details_checklist),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            card.checklistBullets.forEach { line ->
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (card.url.isNotBlank()) {
                            Text(
                                text = card.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (!card.hasBackContent) {
                            Text(
                                text = stringResource(R.string.study_back_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Know / Review Again buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    statusMap[card.nodeId] = FlashcardStatus.REVIEW_AGAIN
                    goNextOrSummary()
                },
                border = BorderStroke(1.2.dp, reviewColor),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = reviewColor),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("study_review_again_button"),
            ) {
                Icon(Icons.Outlined.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.study_action_review_again), maxLines = 1)
            }
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    statusMap[card.nodeId] = FlashcardStatus.KNOW
                    goNextOrSummary()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = knowColor,
                    contentColor = Color(0xFF06211A),
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("study_know_button"),
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.study_action_know), maxLines = 1)
            }
        }

        // Navigation row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = { goPrev() },
                enabled = safeIndex > 0,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_prev))
            }
            OutlinedButton(
                onClick = { isFlipped = !isFlipped },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.Outlined.Flip, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.study_action_flip))
            }
            OutlinedButton(
                onClick = { goNextOrSummary() },
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(
                    stringResource(
                        if (safeIndex == deck.lastIndex) R.string.action_finish else R.string.action_next
                    )
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun StudyStatPill(label: String, color: Color) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.4f)),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
