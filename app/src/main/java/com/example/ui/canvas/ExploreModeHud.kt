package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.OpenInFull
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MindFlowTheme

/**
 * Compact 3D floating top header shown while Interactive Explore Mode is active.
 */
@Composable
fun ExploreModeTopBanner(
    revealedCount: Int,
    totalCount: Int,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val isDark = extras.isDark
    val shape = RoundedCornerShape(20.dp)
    val rimBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(Color.White.copy(alpha = 0.22f), extras.subtleBorder.copy(alpha = 0.72f))
        } else {
            listOf(Color.White, Color(0xFFD0DBF0))
        },
    )
    val progress = if (totalCount > 0) revealedCount.toFloat() / totalCount.toFloat() else 0f

    Surface(
        shape = shape,
        color = extras.toolbarSurface.copy(alpha = 0.94f),
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .fillMaxWidth()
            .shadow(
                elevation = if (isDark) 14.dp else 9.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (isDark) 0.5f else 0.14f),
            )
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .testTag("explore_top_banner"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(30.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Explore,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.explore_mode_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = stringResource(R.string.explore_mode_tap_hint),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "$revealedCount / $totalCount",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    )
                }
                IconButton(
                    onClick = onExit,
                    modifier = Modifier.testTag("explore_top_exit_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.action_exit_explore),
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

/**
 * Elevated 3D floating bottom HUD for Explore Mode with Prev, Reveal Next, Full View, and Exit.
 */
@Composable
fun ExploreModeBottomHud(
    canStepPrev: Boolean,
    canRevealNext: Boolean,
    onPrev: () -> Unit,
    onRevealNext: () -> Unit,
    onFullView: () -> Unit,
    onExit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val isDark = extras.isDark
    val shape = RoundedCornerShape(26.dp)
    val containerBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(Color(0xF5252B3E), Color(0xF5171C29)),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color(0xFCFFFFFF), Color(0xFCF2F5FC)),
        )
    }
    val rimBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                extras.subtleBorder.copy(alpha = 0.75f),
                Color.Black.copy(alpha = 0.28f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(Color.White, Color(0xFFD8E0F0), Color(0xFFC5D0E8)),
        )
    }

    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 14.dp)
            .shadow(
                elevation = if (isDark) 20.dp else 14.dp,
                shape = shape,
                ambientColor = if (isDark) Color.Black else Color(0xFF334155),
                spotColor = if (isDark) Color.Black else Color(0xFF1E3A8A).copy(alpha = 0.25f),
            )
            .clip(shape)
            .background(containerBrush)
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .testTag("explore_bottom_hud"),
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onPrev,
                enabled = canStepPrev,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("explore_prev_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(2.dp))
                Text(stringResource(R.string.action_prev))
            }

            Button(
                onClick = onRevealNext,
                enabled = canRevealNext,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("explore_reveal_next_button"),
            ) {
                Text(stringResource(R.string.action_reveal_next))
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }

            OutlinedButton(
                onClick = onFullView,
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("explore_full_view_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.OpenInFull,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(stringResource(R.string.action_full_view))
            }

            Surface(
                onClick = onExit,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, extras.subtleBorder),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("explore_exit_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.action_exit_explore),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
