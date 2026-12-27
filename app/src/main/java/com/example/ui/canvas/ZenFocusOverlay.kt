package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.MindFlowTheme
import kotlinx.coroutines.delay

/**
 * Minimal distraction-free floating toolbar for Zen Focus Mode with a built-in Pomodoro timer
 * (15 / 25 / 45 min presets, Start / Pause / Reset).
 */
@Composable
fun ZenFocusFloatingBar(
    onTimerComplete: () -> Unit,
    onExitZenMode: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val presetsMinutes = remember { listOf(15, 25, 45) }
    var selectedMinutes by remember { mutableIntStateOf(25) }
    var remainingSeconds by remember { mutableIntStateOf(25 * 60) }
    var isRunning by remember { mutableStateOf(false) }

    LaunchedEffect(isRunning) {
        if (!isRunning) return@LaunchedEffect
        while (isRunning && remainingSeconds > 0) {
            delay(1_000L)
            remainingSeconds = (remainingSeconds - 1).coerceAtLeast(0)
            if (remainingSeconds == 0) {
                isRunning = false
                onTimerComplete()
            }
        }
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60
    val timeLabel = remember(mins, secs) { "%02d:%02d".format(mins, secs) }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = extras.toolbarSurface.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, extras.subtleBorder),
        shadowElevation = 8.dp,
        modifier = modifier
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("zen_focus_bar"),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.SelfImprovement,
                contentDescription = stringResource(R.string.mode_zen),
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(2.dp))
            presetsMinutes.forEach { preset ->
                val isSelected = selectedMinutes == preset && !isRunning
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        selectedMinutes = preset
                        remainingSeconds = preset * 60
                        isRunning = false
                    },
                    label = {
                        Text(
                            text = "${preset}m",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    shape = CircleShape,
                )
            }
            Text(
                text = timeLabel,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
                color = if (remainingSeconds == 0) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 6.dp),
            )
            IconButton(
                onClick = {
                    if (remainingSeconds == 0) remainingSeconds = selectedMinutes * 60
                    isRunning = !isRunning
                },
                modifier = Modifier.testTag("zen_timer_toggle"),
            ) {
                Icon(
                    imageVector = if (isRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = stringResource(
                        if (isRunning) R.string.action_pause else R.string.action_start
                    ),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(
                onClick = {
                    isRunning = false
                    remainingSeconds = selectedMinutes * 60
                },
                modifier = Modifier.testTag("zen_timer_reset"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Replay,
                    contentDescription = stringResource(R.string.action_reset),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = onExitZenMode,
                modifier = Modifier.testTag("zen_exit_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_exit_mode),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
