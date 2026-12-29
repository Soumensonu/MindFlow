package com.example.ui.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import com.example.ui.theme.MindFlowTheme
import com.example.ui.viewmodel.DashboardTab

private val NavBarShape = RoundedCornerShape(28.dp)
private val ActivePillShape = RoundedCornerShape(22.dp)

@Composable
fun Floating3DBottomBar(
    selectedTab: DashboardTab,
    onSelectTab: (DashboardTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extras = MindFlowTheme.extras
    val isDark = extras.isDark

    val containerBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF23293B),
                Color(0xFF171B27),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFFFFFFFF),
                Color(0xFFF3F6FC),
            ),
        )
    }

    val rimBrush = if (isDark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.22f),
                extras.subtleBorder.copy(alpha = 0.70f),
                Color.Black.copy(alpha = 0.30f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White,
                Color(0xFFD9E1F2),
                Color(0xFFC8D3EA),
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isDark) 20.dp else 14.dp,
                    shape = NavBarShape,
                    ambientColor = if (isDark) Color.Black else Color(0xFF334155),
                    spotColor = if (isDark) Color.Black else Color(0xFF1E3A8A).copy(alpha = 0.28f),
                )
                .clip(NavBarShape)
                .background(containerBrush)
                .border(width = 1.dp, brush = rimBrush, shape = NavBarShape)
                .padding(horizontal = 8.dp, vertical = 6.dp)
                .testTag("floating_3d_bottom_bar"),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Nav3DTabItem(
                    label = stringResource(R.string.nav_my_maps),
                    selectedIcon = Icons.Rounded.Hub,
                    unselectedIcon = Icons.Outlined.Hub,
                    selected = selectedTab == DashboardTab.MY_MAPS,
                    onClick = { onSelectTab(DashboardTab.MY_MAPS) },
                    testTag = "nav_tab_my_maps",
                    modifier = Modifier.weight(1f),
                )
                Nav3DTabItem(
                    label = stringResource(R.string.nav_templates),
                    selectedIcon = Icons.Rounded.DashboardCustomize,
                    unselectedIcon = Icons.Outlined.DashboardCustomize,
                    selected = selectedTab == DashboardTab.TEMPLATES,
                    onClick = { onSelectTab(DashboardTab.TEMPLATES) },
                    testTag = "nav_tab_templates",
                    modifier = Modifier.weight(1f),
                )
                Nav3DTabItem(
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
}

@Composable
private fun Nav3DTabItem(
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
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.65f),
        label = "nav_tab_scale",
    )
    val liftY by animateDpAsState(
        targetValue = if (selected) (-2.5).dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "nav_tab_lift",
    )
    val contentTint by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "nav_tab_tint",
    )

    val activePillBrush = if (isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF5A7CFF),
                Color(0xFF6366F1),
                Color(0xFF3B82F6),
            ),
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF3B5BDB),
                Color(0xFF4F46E5),
                Color(0xFF2563EB),
            ),
        )
    }

    val activeRimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.48f),
            Color.White.copy(alpha = 0.06f),
        ),
    )

    val pillGlowColor = if (isDark) Color(0xFF6366F1) else Color(0xFF3B5BDB)

    Box(
        modifier = modifier
            .offset(y = liftY)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (selected) {
                    Modifier
                        .shadow(
                            elevation = if (isDark) 14.dp else 10.dp,
                            shape = ActivePillShape,
                            ambientColor = pillGlowColor.copy(alpha = 0.75f),
                            spotColor = pillGlowColor.copy(alpha = 0.85f),
                        )
                        .background(activePillBrush, ActivePillShape)
                        .border(width = 1.dp, brush = activeRimBrush, shape = ActivePillShape)
                } else {
                    Modifier
                },
            )
            .clip(ActivePillShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics { this.selected = selected }
            .height(54.dp)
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
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = 0.sp,
                ),
                color = contentTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
