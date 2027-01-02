package com.example.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.graphics.Bitmap
import com.example.R
import com.example.ui.theme.MindFlowTheme

enum class SettingsPage {
    HUB,
    ACCOUNT_SYNC,
    APPEARANCE,
    LANGUAGE,
    GEMINI_AI,
    DATA_SECURITY,
    ABOUT,
}

@Composable
fun ElevatedSettingsHubCard(
    icon: ImageVector,
    iconTint: Color,
    iconContainerColor: Color,
    title: String,
    subtitle: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val shape = RoundedCornerShape(20.dp)
    val rimBrush = Brush.verticalGradient(
        colors = if (extras.isDark) {
            listOf(
                Color.White.copy(alpha = 0.16f),
                extras.subtleBorder.copy(alpha = 0.72f),
                Color.Black.copy(alpha = 0.35f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.95f),
                extras.subtleBorder.copy(alpha = 0.85f),
                Color(0xFF0F172A).copy(alpha = 0.08f),
            )
        },
    )

    Surface(
        onClick = onClick,
        shape = shape,
        color = if (extras.isDark) {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = if (extras.isDark) 4.dp else 2.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (extras.isDark) 10.dp else 6.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (extras.isDark) 0.45f else 0.10f),
                spotColor = Color.Black.copy(alpha = if (extras.isDark) 0.55f else 0.14f),
            )
            .border(width = 1.dp, brush = rimBrush, shape = shape)
            .heightIn(min = 72.dp)
            .testTag(testTag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 13.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(iconContainerColor)
                    .border(
                        width = 1.dp,
                        color = iconTint.copy(alpha = if (extras.isDark) 0.28f else 0.18f),
                        shape = RoundedCornerShape(14.dp),
                    ),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun GoogleAccountMiniHeaderCard(
    displayName: String,
    email: String,
    isSignedIn: Boolean,
    isSyncing: Boolean,
    isConnectedToDrive: Boolean,
    needsOAuthSetup: Boolean,
    isOnline: Boolean,
    avatarBitmap: Bitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val shape = RoundedCornerShape(22.dp)
    val surfaceBrush = Brush.linearGradient(
        colors = if (extras.isDark) {
            listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
                MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            )
        } else {
            listOf(
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                MaterialTheme.colorScheme.surface,
            )
        },
    )
    val rimColor = if (isSignedIn && isConnectedToDrive) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
    } else if (extras.isDark) {
        Color.White.copy(alpha = 0.14f)
    } else {
        extras.subtleBorder
    }

    val pillPositive = isSignedIn && isConnectedToDrive
    val pillWarning = needsOAuthSetup && !isSignedIn
    val pillText = when {
        isSyncing -> stringResource(R.string.settings_hub_sync_pill_syncing)
        isSignedIn && isConnectedToDrive -> stringResource(R.string.settings_hub_sync_pill_synced)
        isSignedIn -> stringResource(R.string.settings_hub_sync_pill_ready)
        !isOnline -> stringResource(R.string.settings_hub_sync_pill_offline)
        needsOAuthSetup -> stringResource(R.string.settings_hub_sync_pill_setup)
        else -> stringResource(R.string.settings_hub_sync_pill_connect)
    }
    val pillBg = when {
        isSyncing || pillPositive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.8f)
        pillWarning -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val pillFg = when {
        isSyncing || pillPositive -> MaterialTheme.colorScheme.onPrimaryContainer
        pillWarning -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onClick,
        shape = shape,
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (extras.isDark) 12.dp else 7.dp,
                shape = shape,
                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = if (extras.isDark) 0.25f else 0.10f),
                spotColor = Color.Black.copy(alpha = if (extras.isDark) 0.55f else 0.14f),
            )
            .background(brush = surfaceBrush, shape = shape)
            .border(width = 1.dp, color = rimColor, shape = shape)
            .heightIn(min = 76.dp)
            .testTag("settings_hub_account_header"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        if (isSignedIn) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    )
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = if (isSignedIn) 0.4f else 0.15f),
                        shape = CircleShape,
                    ),
            ) {
                when {
                    avatarBitmap != null -> Image(
                        bitmap = avatarBitmap.asImageBitmap(),
                        contentDescription = stringResource(R.string.google_account_avatar_cd),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    isSignedIn -> Text(
                        text = buildAccountInitials(displayName, email),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    else -> Icon(
                        imageVector = Icons.Outlined.PersonOutline,
                        contentDescription = stringResource(R.string.google_account_avatar_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = when {
                        displayName.isNotBlank() -> displayName
                        email.isNotBlank() -> email
                        else -> stringResource(R.string.google_account_title)
                    },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isSignedIn && email.isNotBlank()) {
                        email
                    } else {
                        stringResource(R.string.settings_hub_mini_header_tap_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
                shape = CircleShape,
                color = pillBg,
                border = BorderStroke(1.dp, pillFg.copy(alpha = 0.22f)),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(12.dp),
                            strokeWidth = 1.8.dp,
                            color = pillFg,
                        )
                    } else {
                        Icon(
                            imageVector = when {
                                pillPositive -> Icons.Outlined.CloudDone
                                pillWarning -> Icons.Outlined.WarningAmber
                                !isOnline -> Icons.Outlined.CloudOff
                                else -> Icons.Outlined.Sync
                            },
                            contentDescription = null,
                            tint = pillFg,
                            modifier = Modifier.size(13.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = pillText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = pillFg,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsSubPageHeader(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 2.dp),
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("settings_subpage_back_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.settings_hub_back_cd),
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SettingsSectionCard(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val extras = MindFlowTheme.extras
    val shape = RoundedCornerShape(20.dp)
    val rimBrush = Brush.verticalGradient(
        colors = if (extras.isDark) {
            listOf(
                Color.White.copy(alpha = 0.14f),
                extras.subtleBorder.copy(alpha = 0.72f),
                Color.Black.copy(alpha = 0.28f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.90f),
                extras.subtleBorder.copy(alpha = 0.85f),
                Color(0xFF0F172A).copy(alpha = 0.06f),
            )
        },
    )

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (extras.isDark) 3.dp else 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (extras.isDark) 8.dp else 4.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = if (extras.isDark) 0.40f else 0.08f),
                spotColor = Color.Black.copy(alpha = if (extras.isDark) 0.50f else 0.10f),
            )
            .border(width = 1.dp, brush = rimBrush, shape = shape),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(32.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(17.dp),
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .testTag(testTag),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

internal fun buildAccountInitials(displayName: String, email: String): String {
    val source = displayName.trim().ifBlank { email.substringBefore("@") }
    val parts = source.split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
        parts.isNotEmpty() -> parts[0].take(2).uppercase()
        else -> "M"
    }
}
