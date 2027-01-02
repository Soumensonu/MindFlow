package com.example.ui.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.FloatingGlassDock
import com.example.ui.theme.GlassCyan
import com.example.ui.theme.GlassIndigo
import com.example.ui.theme.MindFlowTheme
import com.example.ui.viewmodel.DashboardTab

private val ActivePillShape = RoundedCornerShape(22.dp)

@Composable
fun Floating3DBottomBar(
    selectedTab: DashboardTab,
    onSelectTab: (DashboardTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    FloatingGlassDock(
        modifier = modifier.fillMaxWidth(),
        testTag = "floating_3d_bottom_bar",
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassNavTabItem(
                label = stringResource(R.string.nav_my_maps),
                selectedIcon = Icons.Rounded.Hub,
                unselectedIcon = Icons.Outlined.Hub,
                selected = selectedTab == DashboardTab.MY_MAPS,
                onClick = { onSelectTab(DashboardTab.MY_MAPS) },
                testTag = "nav_tab_my_maps",
                modifier = Modifier.weight(1f),
            )
            GlassNavTabItem(
                label = stringResource(R.string.nav_templates),
                selectedIcon = Icons.Rounded.DashboardCustomize,
                unselectedIcon = Icons.Outlined.DashboardCustomize,
                selected = selectedTab == DashboardTab.TEMPLATES,
                onClick = { onSelectTab(DashboardTab.TEMPLATES) },
                testTag = "nav_tab_templates",
                modifier = Modifier.weight(1f),
            )
            GlassNavTabItem(
                label = stringResource(R.string.nav_settings),
                selectedIcon = Icons.Rounded.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                selected = selectedTab == DashboardTab.SETTINGS,
                onClick = { onSelectTab(DashboardTab.SETTINGS) },
                testTag = "nav_tab_settings",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun GlassNavTabItem(
    label: String,
    selectedIcon: ImageVector,
    unselectedIcon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val isDark = MindFlowTheme.extras.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.68f),
        label = "nav_tab_scale",
    )
    val contentTint by animateColorAsState(
        targetValue = when {
            selected && isDark -> Color(0xFFF0F6FF)
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "nav_tab_tint",
    )

    val activePillBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                GlassIndigo.copy(alpha = 0.34f),
                GlassCyan.copy(alpha = 0.22f),
            ),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                Color(0xFF0284C7).copy(alpha = 0.11f),
            ),
        )
    }

    val activeRimBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                GlassCyan.copy(alpha = 0.62f),
                Color.White.copy(alpha = 0.32f),
                GlassIndigo.copy(alpha = 0.55f),
            )
        } else {
            listOf(
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                Color.White.copy(alpha = 0.85f),
                Color(0xFF0284C7).copy(alpha = 0.30f),
            )
        },
    )

    val glowColor = if (isDark) GlassIndigo else MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (selected) {
                    Modifier
                        .shadow(
                            elevation = if (isDark) 12.dp else 5.dp,
                            shape = ActivePillShape,
                            ambientColor = glowColor.copy(alpha = if (isDark) 0.50f else 0.18f),
                            spotColor = GlassCyan.copy(alpha = if (isDark) 0.40f else 0.16f),
                        )
                        .background(activePillBrush, ActivePillShape)
                        .border(width = 0.75.dp, brush = activeRimBrush, shape = ActivePillShape)
                } else {
                    Modifier
                },
            )
            .clip(ActivePillShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = glowColor),
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .height(52.dp)
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (selected) selectedIcon else unselectedIcon,
                contentDescription = label,
                tint = contentTint,
                modifier = Modifier.size(21.dp),
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    letterSpacing = 0.sp,
                ),
                color = contentTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
