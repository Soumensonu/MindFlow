package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.NodeEntity
import com.example.domain.content.LatexMathHelper
import com.example.ui.theme.MindFlowTheme

/**
 * Fullscreen Pitch / Presentation HUD layered cleanly over the animated CanvasViewport.
 * Steps Root → main branches → sub-branches while dimming non-active nodes.
 */
@Composable
fun PresentationModeTopBar(
    slideIndex: Int,
    slideCount: Int,
    activeNode: NodeEntity?,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val progress = if (slideCount > 0) (slideIndex + 1).toFloat() / slideCount.toFloat() else 0f

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = extras.toolbarSurface.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, extras.subtleBorder),
        shadowElevation = 8.dp,
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .fillMaxWidth()
            .testTag("presentation_top_bar"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Slideshow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = activeNode?.let {
                        val cleanTitle = LatexMathHelper.toPlainDisplayString(it.text)
                        listOf(it.iconEmoji, cleanTitle).filter { s -> s.isNotBlank() }.joinToString(" ")
                    } ?: stringResource(R.string.mode_presentation),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "${(slideIndex + 1).coerceAtLeast(1)} / ${slideCount.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                    )
                }
                IconButton(
                    onClick = onExit,
                    modifier = Modifier.testTag("presentation_exit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_exit_mode),
                        tint = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            LinearProgressIndicator(
                progress = { progress },
                strokeCap = StrokeCap.Round,
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape),
            )
        }
    }
}

@Composable
fun PresentationModeBottomControls(
    slideIndex: Int,
    slideCount: Int,
    activeNote: String?,
    onPrev: () -> Unit,
    onFitAll: () -> Unit,
    onNext: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val isFirst = slideIndex <= 0
    val isLast = slideIndex >= slideCount - 1

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = extras.toolbarSurface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, extras.subtleBorder),
        shadowElevation = 10.dp,
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 14.dp)
            .fillMaxWidth()
            .testTag("presentation_bottom_bar"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!activeNote.isNullOrBlank()) {
                Text(
                    text = LatexMathHelper.toPlainDisplayString(activeNote.trim()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = onPrev,
                    enabled = !isFirst,
                    modifier = Modifier.testTag("presentation_prev_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.action_prev))
                }

                IconButton(
                    onClick = onFitAll,
                    modifier = Modifier.testTag("presentation_fit_all_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CenterFocusStrong,
                        contentDescription = stringResource(R.string.action_fit_screen),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Button(
                    onClick = if (isLast) onExit else onNext,
                    modifier = Modifier.testTag("presentation_next_button"),
                ) {
                    Text(
                        stringResource(
                            if (isLast) R.string.action_finish else R.string.action_next
                        )
                    )
                    if (!isLast) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
