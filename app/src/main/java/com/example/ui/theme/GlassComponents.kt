package com.example.ui.theme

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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared 2027 Spatial Obsidian Glass (Dark) / Frosted Alabaster Glass (Light) tokens & primitives.
 * All screens reuse these building blocks for crisp visual parity and zero duplicated styling.
 */
object GlassSpecs {
    val RimWidthThin: Dp = 0.75.dp
    val RimWidthStrong: Dp = 1.dp
    val CardShape = RoundedCornerShape(22.dp)
    val HeroCardShape = RoundedCornerShape(26.dp)
    val SearchShape = RoundedCornerShape(18.dp)
    val DockShape = RoundedCornerShape(30.dp)
    val PillShape = RoundedCornerShape(50)
    val IconWellShape = RoundedCornerShape(14.dp)
}

/**
 * Paints an ultra-subtle radial indigo + cyan spatial ambient wash over the base canvas color.
 */
fun Modifier.spatialAmbientBackdrop(): Modifier = composed {
    val extras = MindFlowTheme.extras
    val bg = extras.canvasBackground
    val indigo = extras.ambientIndigo
    val cyan = extras.ambientCyan

    drawBehind {
        drawRect(color = bg)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(indigo, Color.Transparent),
                center = Offset(size.width * 0.14f, size.height * 0.08f),
                radius = size.maxDimension * 0.62f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(cyan, Color.Transparent),
                center = Offset(size.width * 0.90f, size.height * 0.22f),
                radius = size.maxDimension * 0.56f,
            ),
        )
        if (extras.isDark) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(indigo.copy(alpha = indigo.alpha * 0.55f), Color.Transparent),
                    center = Offset(size.width * 0.55f, size.height * 0.94f),
                    radius = size.maxDimension * 0.52f,
                ),
            )
        }
    }
}

/**
 * Reusable frosted glass container modifier with specular gradient rim and diffused shadow.
 */
fun Modifier.glassSurface(
    shape: Shape = GlassSpecs.CardShape,
    strong: Boolean = false,
    accentColor: Color? = null,
    borderWidth: Dp = GlassSpecs.RimWidthStrong,
    elevation: Dp? = null,
): Modifier = composed {
    val extras = MindFlowTheme.extras
    val isDark = extras.isDark
    val resolvedElevation = elevation ?: if (isDark) 12.dp else 8.dp
    val baseFill = if (strong) extras.glassSurfaceStrong else extras.glassSurface

    val sheenBrush = Brush.verticalGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = if (strong) 0.09f else 0.06f),
                Color.Transparent,
                Color.Black.copy(alpha = 0.10f),
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.58f),
                Color.White.copy(alpha = 0.12f),
                Color(0xFF94A3B8).copy(alpha = 0.05f),
            )
        },
    )

    val rimBrush = if (accentColor != null) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = if (isDark) 0.62f else 0.45f),
                extras.glassRimTop.copy(alpha = if (isDark) 0.28f else 0.72f),
                accentColor.copy(alpha = if (isDark) 0.22f else 0.18f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                extras.glassRimTop,
                extras.subtleBorder.copy(alpha = if (isDark) 0.42f else 0.62f),
                extras.glassRimBottom,
            ),
        )
    }

    val ambientShadow = accentColor?.copy(alpha = if (isDark) 0.28f else 0.14f)
        ?: if (isDark) Color.Black.copy(alpha = 0.55f) else Color(0xFF334155).copy(alpha = 0.12f)
    val spotShadow = accentColor?.copy(alpha = if (isDark) 0.34f else 0.18f)
        ?: if (isDark) Color.Black.copy(alpha = 0.65f) else Color(0xFF0F172A).copy(alpha = 0.14f)

    this
        .shadow(
            elevation = resolvedElevation,
            shape = shape,
            ambientColor = ambientShadow,
            spotColor = spotShadow,
        )
        .clip(shape)
        .background(color = baseFill, shape = shape)
        .background(brush = sheenBrush, shape = shape)
        .border(width = borderWidth, brush = rimBrush, shape = shape)
}

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = GlassSpecs.CardShape,
    strong: Boolean = false,
    accentColor: Color? = null,
    borderWidth: Dp = GlassSpecs.RimWidthStrong,
    elevation: Dp? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.glassSurface(
            shape = shape,
            strong = strong,
            accentColor = accentColor,
            borderWidth = borderWidth,
            elevation = elevation,
        ),
        content = content,
    )
}

@Composable
fun GlassCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = GlassSpecs.CardShape,
    strong: Boolean = false,
    accentColor: Color? = null,
    borderWidth: Dp = GlassSpecs.RimWidthThin,
    elevation: Dp? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.72f),
        label = "glass_card_scale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .glassSurface(
                shape = shape,
                strong = strong,
                accentColor = accentColor,
                borderWidth = borderWidth,
                elevation = elevation,
            )
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            ),
        content = content,
    )
}

@Composable
fun GlassIconWell(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 21.dp,
    shape: Shape = GlassSpecs.IconWellShape,
    contentDescription: String? = null,
) {
    val isDark = MindFlowTheme.extras.isDark
    val fillBrush = Brush.linearGradient(
        colors = listOf(
            tint.copy(alpha = if (isDark) 0.24f else 0.16f),
            tint.copy(alpha = if (isDark) 0.10f else 0.08f),
        ),
    )
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            tint.copy(alpha = if (isDark) 0.50f else 0.34f),
            tint.copy(alpha = if (isDark) 0.14f else 0.10f),
        ),
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (isDark) 8.dp else 4.dp,
                shape = shape,
                ambientColor = tint.copy(alpha = if (isDark) 0.45f else 0.16f),
                spotColor = tint.copy(alpha = if (isDark) 0.52f else 0.20f),
            )
            .clip(shape)
            .background(brush = fillBrush, shape = shape)
            .border(width = 0.75.dp, brush = rimBrush, shape = shape),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize),
        )
    }
}

@Composable
fun GlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    clearContentDescription: String,
    modifier: Modifier = Modifier,
    testTag: String = "glass_search_input",
    clearTestTag: String = "glass_clear_search_button",
) {
    val extras = MindFlowTheme.extras
    var isFocused by remember { mutableStateOf(false) }
    val borderAccent = if (isFocused) MaterialTheme.colorScheme.primary else null

    GlassSurface(
        shape = GlassSpecs.SearchShape,
        strong = isFocused,
        accentColor = borderAccent,
        borderWidth = if (isFocused) 1.dp else GlassSpecs.RimWidthThin,
        elevation = if (extras.isDark) 10.dp else 5.dp,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = if (isFocused) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Box(
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 13.dp),
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface,
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isFocused = it.isFocused }
                        .testTag(testTag),
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.testTag(clearTestTag),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = clearContentDescription,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(10.dp))
            }
        }
    }
}

@Composable
fun GlassFilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    testTag: String? = null,
) {
    val extras = MindFlowTheme.extras
    val isDark = extras.isDark
    val containerColor by animateColorAsState(
        targetValue = if (selected) {
            accentColor.copy(alpha = if (isDark) 0.24f else 0.14f)
        } else {
            if (isDark) Color(0x99171E2E) else Color(0xCFFFFFFF)
        },
        label = "glass_pill_bg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) {
            if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "glass_pill_fg",
    )
    val rimBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(
                accentColor.copy(alpha = if (isDark) 0.85f else 0.65f),
                Color.White.copy(alpha = if (isDark) 0.35f else 0.55f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                extras.glassRimTop.copy(alpha = if (isDark) 0.20f else 0.85f),
                extras.subtleBorder.copy(alpha = if (isDark) 0.40f else 0.58f),
            ),
        )
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .semantics { this.selected = selected }
            .then(
                if (selected) {
                    Modifier.shadow(
                        elevation = if (isDark) 8.dp else 4.dp,
                        shape = GlassSpecs.PillShape,
                        ambientColor = accentColor.copy(alpha = if (isDark) 0.55f else 0.20f),
                        spotColor = accentColor.copy(alpha = if (isDark) 0.65f else 0.25f),
                    )
                } else {
                    Modifier
                },
            )
            .clip(GlassSpecs.PillShape)
            .background(color = containerColor, shape = GlassSpecs.PillShape)
            .border(width = GlassSpecs.RimWidthThin, brush = rimBrush, shape = GlassSpecs.PillShape)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            leadingContent?.invoke()
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.5.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            trailingContent?.invoke()
        }
    }
}

@Composable
fun FloatingGlassDock(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    testTag: String? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val isDark = MindFlowTheme.extras.isDark
    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassSurface(
            shape = GlassSpecs.DockShape,
            strong = true,
            accentColor = accentColor,
            borderWidth = GlassSpecs.RimWidthStrong,
            elevation = if (isDark) 22.dp else 14.dp,
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
            content = content,
        )
    }
}

@Composable
fun GlowingAiPillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val isDark = MindFlowTheme.extras.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.65f),
        label = "ai_pill_scale",
    )

    val fillBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color(0xFF06B6D4).copy(alpha = 0.30f),
                Color(0xFF6366F1).copy(alpha = 0.34f),
                Color(0xFF8B5CF6).copy(alpha = 0.32f),
            )
        } else {
            listOf(
                Color(0xFF0891B2).copy(alpha = 0.14f),
                Color(0xFF4F46E5).copy(alpha = 0.16f),
                Color(0xFF7C3AED).copy(alpha = 0.15f),
            )
        },
    )
    val rimBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                GlassCyan.copy(alpha = 0.85f),
                GlassIndigo.copy(alpha = 0.70f),
                GlassViolet.copy(alpha = 0.85f),
            )
        } else {
            listOf(
                Color(0xFF0284C7).copy(alpha = 0.62f),
                Color(0xFF4F46E5).copy(alpha = 0.58f),
                Color(0xFF7C3AED).copy(alpha = 0.62f),
            )
        },
    )
    val fgColor = if (isDark) Color(0xFFE0F2FE) else Color(0xFF1E3A8A)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isDark) 12.dp else 6.dp,
                shape = CircleShape,
                ambientColor = GlassCyan.copy(alpha = if (isDark) 0.55f else 0.22f),
                spotColor = GlassViolet.copy(alpha = if (isDark) 0.60f else 0.25f),
            )
            .clip(CircleShape)
            .background(brush = fillBrush, shape = CircleShape)
            .border(width = 1.dp, brush = rimBrush, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick,
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (isDark) GlassCyan else Color(0xFF0284C7),
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = fgColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun GlassCapsuleFab(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null,
) {
    val isDark = MindFlowTheme.extras.isDark
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium, dampingRatio = 0.65f),
        label = "capsule_fab_scale",
    )

    val fillBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(Color(0xFF5A7CFF), Color(0xFF6366F1), Color(0xFF0EA5E9))
        } else {
            listOf(Color(0xFF3B5BDB), Color(0xFF4F46E5), Color(0xFF0284C7))
        },
    )
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.55f),
            Color.White.copy(alpha = 0.14f),
        ),
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (isDark) 18.dp else 12.dp,
                shape = CircleShape,
                ambientColor = GlassIndigo.copy(alpha = if (isDark) 0.72f else 0.32f),
                spotColor = GlassCyan.copy(alpha = if (isDark) 0.55f else 0.25f),
            )
            .clip(CircleShape)
            .background(brush = fillBrush, shape = CircleShape)
            .border(width = 1.dp, brush = rimBrush, shape = CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White),
                role = Role.Button,
                onClick = onClick,
            )
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .padding(horizontal = 20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.1.sp,
                ),
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}
