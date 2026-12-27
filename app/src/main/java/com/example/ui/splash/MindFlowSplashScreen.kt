package com.example.ui.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val BranchIndigo = Color(0xFF6366F1)
private val BranchTeal = Color(0xFF2DD4BF)
private val BranchAmber = Color(0xFFF59E0B)
private val CentralCore = Color(0xFFF8FAFC)

/**
 * Full-screen animated brand splash screen displayed on every cold launch for 2000ms.
 * Smoothly scales and fades in the glowing central node, draws the 3 Bezier branches
 * (Indigo, Teal, Amber) over ~1000ms, reveals "MindFlow" and "Think • Map • Flow",
 * then triggers [onFinished] so the root Crossfade reveals the Home Dashboard or App Lock.
 */
@Composable
fun AnimatedSplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val obsidianNavy = colorResource(R.color.obsidian_navy)

    val centerNodeScale = remember { Animatable(0.45f) }
    val centerNodeAlpha = remember { Animatable(0f) }
    val branchProgress = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }
    val textScale = remember { Animatable(0.92f) }
    val textOffsetY = remember { Animatable(22f) }

    val pulseTransition = rememberInfiniteTransition(label = "splash_pulse")
    val pulseFactor by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 760, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "central_node_pulse",
    )
    val glowAlpha by pulseTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.54f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 760, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "central_glow_alpha",
    )

    LaunchedEffect(Unit) {
        // 1. Fade & scale in glowing central node immediately
        launch {
            centerNodeAlpha.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
            )
        }
        launch {
            centerNodeScale.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            )
        }

        // 2. Smooth Bezier branch draw-in (0f -> 1f over ~1000ms)
        launch {
            delay(140)
            branchProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            )
        }

        // 3. Title & tagline fade + gentle scale/glide up
        launch {
            delay(360)
            launch {
                textAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing),
                )
            }
            launch {
                textScale.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
                )
            }
            launch {
                textOffsetY.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 540, easing = FastOutSlowInEasing),
                )
            }
        }

        // Keep the animated splash clearly visible for 2000ms total before crossfading out
        delay(2000)
        onFinished()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(obsidianNavy)
            .testTag("mindflow_splash_screen"),
    ) {
        // Ambient radial obsidian glow behind the logo mark
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.45f)
            val radius = size.minDimension * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BranchIndigo.copy(alpha = 0.22f * centerNodeAlpha.value),
                        BranchTeal.copy(alpha = 0.08f * centerNodeAlpha.value),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            MindFlowAnimatedLogoMark(
                centerScale = centerNodeScale.value,
                centerAlpha = centerNodeAlpha.value,
                branchProgress = branchProgress.value,
                pulseFactor = pulseFactor,
                glowAlpha = glowAlpha,
                modifier = Modifier.size(168.dp),
            )

            Spacer(modifier = Modifier.height(18.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha.value
                    scaleX = textScale.value
                    scaleY = textScale.value
                    translationY = textOffsetY.value
                },
            ) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp,
                    ),
                    color = CentralCore,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.splash_tagline),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        letterSpacing = 2.0.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = BranchTeal.copy(alpha = 0.92f),
                )
            }
        }
    }
}

@Composable
private fun MindFlowAnimatedLogoMark(
    centerScale: Float,
    centerAlpha: Float,
    branchProgress: Float,
    pulseFactor: Float,
    glowAlpha: Float,
    modifier: Modifier = Modifier,
) {
    val pathMeasure = remember { PathMeasure() }
    val segmentPath = remember { Path() }

    Canvas(modifier = modifier) {
        val sx = size.width / 108f
        val sy = size.height / 108f
        val unit = minOf(sx, sy)

        val origin = Offset(36f * sx, 54f * sy)
        val targets = listOf(
            Triple(Offset(71f * sx, 34f * sy), BranchIndigo, 0.00f),
            Triple(Offset(75f * sx, 54f * sy), BranchTeal, 0.14f),
            Triple(Offset(71f * sx, 74f * sy), BranchAmber, 0.28f),
        )

        // Central ambient pulsing radial glow
        if (centerAlpha > 0f) {
            val haloRadius = 24f * unit * pulseFactor * centerScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        BranchIndigo.copy(alpha = glowAlpha * centerAlpha),
                        BranchTeal.copy(alpha = glowAlpha * 0.42f * centerAlpha),
                        Color.Transparent,
                    ),
                    center = origin,
                    radius = haloRadius,
                ),
                radius = haloRadius,
                center = origin,
            )
        }

        // Animated smooth curved Bezier branches + satellite pop-ins
        targets.forEachIndexed { idx, (end, color, startFrac) ->
            val localT = ((branchProgress - startFrac) / (1f - 0.28f)).coerceIn(0f, 1f)
            if (localT > 0f) {
                val cp1 = if (idx == 1) Offset(50f * sx, 54f * sy) else Offset(53f * sx, 54f * sy)
                val cp2 = if (idx == 1) Offset(61f * sx, 54f * sy) else Offset(53f * sx, end.y)

                val fullPath = Path().apply {
                    moveTo(origin.x, origin.y)
                    cubicTo(cp1.x, cp1.y, cp2.x, cp2.y, end.x, end.y)
                }

                pathMeasure.setPath(fullPath, false)
                segmentPath.reset()
                pathMeasure.getSegment(0f, pathMeasure.length * localT, segmentPath, true)

                // Soft branch glow
                drawPath(
                    path = segmentPath,
                    color = color.copy(alpha = 0.30f),
                    style = Stroke(width = 7.6f * unit, cap = StrokeCap.Round),
                )
                // Crisp branch stroke
                drawPath(
                    path = segmentPath,
                    color = color,
                    style = Stroke(width = 3.9f * unit, cap = StrokeCap.Round),
                )
            }

            // Satellite node scales & fades in cleanly as its branch reaches the endpoint
            val nodeT = ((localT - 0.58f) / 0.42f).coerceIn(0f, 1f)
            if (nodeT > 0f) {
                val satRadius = (if (idx == 1) 5.9f else 6.3f) * unit * (0.4f + 0.6f * nodeT)
                val coreColor = when (idx) {
                    0 -> Color(0xFFE0E7FF)
                    1 -> Color(0xFFCCFBF1)
                    else -> Color(0xFFFEF3C7)
                }
                drawCircle(
                    color = color.copy(alpha = 0.26f * nodeT),
                    radius = satRadius * 1.68f,
                    center = end,
                )
                drawCircle(
                    color = color.copy(alpha = nodeT),
                    radius = satRadius,
                    center = end,
                )
                drawCircle(
                    color = coreColor.copy(alpha = nodeT),
                    radius = satRadius * 0.38f,
                    center = end,
                )
            }
        }

        // Glowing central node (fade + scale-in + subtle continuous pulse)
        if (centerAlpha > 0f) {
            drawCircle(
                color = Color.White.copy(alpha = 0.28f * centerAlpha),
                radius = 10.8f * unit * pulseFactor * centerScale,
                center = origin,
            )
            drawCircle(
                color = CentralCore.copy(alpha = centerAlpha),
                radius = 7.7f * unit * centerScale,
                center = origin,
            )
            drawCircle(
                color = BranchIndigo.copy(alpha = centerAlpha),
                radius = 7.7f * unit * centerScale,
                center = origin,
                style = Stroke(width = 2.0f * unit * centerScale),
            )
            drawCircle(
                color = BranchIndigo.copy(alpha = centerAlpha),
                radius = 2.9f * unit * centerScale,
                center = origin,
            )
        }
    }
}
