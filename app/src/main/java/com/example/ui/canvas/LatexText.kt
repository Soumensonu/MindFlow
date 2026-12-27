package com.example.ui.canvas

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.content.LatexMathHelper
import com.example.domain.content.MathNode
import com.example.domain.content.TextSegment

/**
 * Lightweight, 100% offline native Jetpack Compose LaTeX renderer.
 * Renders plain text alongside inline ($...$) and block ($$...$$) equations cleanly
 * with crisp serif italic variables, stacked fractions, radical signs, and super/subscripts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LatexRichText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
    textAlign: TextAlign = TextAlign.Start,
    mathBlockBackground: Color = color.copy(alpha = 0.08f),
) {
    val segments = remember(text) { LatexMathHelper.splitIntoSegments(text) }
    val hasMath = remember(segments) {
        segments.any { it is TextSegment.InlineMath || it is TextSegment.BlockMath }
    }

    if (!hasMath) {
        Text(
            text = text,
            style = style,
            color = color,
            textAlign = textAlign,
            modifier = modifier,
        )
        return
    }

    val horizontalAlign = when (textAlign) {
        TextAlign.Center -> Alignment.CenterHorizontally
        TextAlign.End -> Alignment.End
        else -> Alignment.Start
    }
    val rowArrangement = when (textAlign) {
        TextAlign.Center -> Arrangement.Center
        TextAlign.End -> Arrangement.End
        else -> Arrangement.Start
    }

    // Group contiguous Plain + InlineMath segments into lines; render BlockMath centered on its own row
    val blocks = remember(segments) {
        val grouped = mutableListOf<Any>()
        val currentInline = mutableListOf<TextSegment>()
        for (seg in segments) {
            if (seg is TextSegment.BlockMath) {
                if (currentInline.isNotEmpty()) {
                    grouped.add(currentInline.toList())
                    currentInline.clear()
                }
                grouped.add(seg)
            } else {
                currentInline.add(seg)
            }
        }
        if (currentInline.isNotEmpty()) grouped.add(currentInline.toList())
        grouped
    }

    Column(
        modifier = modifier,
        horizontalAlignment = horizontalAlign,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for (block in blocks) {
            when (block) {
                is TextSegment.BlockMath -> {
                    val parsed = remember(block.latex) { LatexMathHelper.parseMath(block.latex) }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = mathBlockBackground,
                        modifier = Modifier.padding(vertical = 2.dp),
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            MathNodeView(
                                node = parsed,
                                fontSize = (style.fontSize.value * 1.12f).sp,
                                color = color,
                            )
                        }
                    }
                }
                is List<*> -> {
                    @Suppress("UNCHECKED_CAST")
                    val inlineSegments = block as List<TextSegment>
                    FlowRow(
                        horizontalArrangement = rowArrangement,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        for (seg in inlineSegments) {
                            when (seg) {
                                is TextSegment.Plain -> {
                                    Text(
                                        text = seg.text,
                                        style = style,
                                        color = color,
                                        textAlign = textAlign,
                                    )
                                }
                                is TextSegment.InlineMath -> {
                                    val parsed = remember(seg.latex) { LatexMathHelper.parseMath(seg.latex) }
                                    Box(
                                        modifier = Modifier.padding(horizontal = 2.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        MathNodeView(
                                            node = parsed,
                                            fontSize = style.fontSize,
                                            color = color,
                                        )
                                    }
                                }
                                is TextSegment.BlockMath -> Unit
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MathNodeView(
    node: MathNode,
    fontSize: TextUnit,
    color: Color,
) {
    when (node) {
        is MathNode.Run -> {
            if (node.text.isNotEmpty()) {
                Text(
                    text = node.text,
                    color = color,
                    fontSize = fontSize,
                    fontFamily = FontFamily.Serif,
                    fontStyle = if (node.italic) FontStyle.Italic else FontStyle.Normal,
                    fontWeight = if (node.bold) FontWeight.Bold else FontWeight.Medium,
                    lineHeight = fontSize * 1.15f,
                )
            }
        }
        is MathNode.Group -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                for (child in node.children) {
                    MathNodeView(node = child, fontSize = fontSize, color = color)
                }
            }
        }
        is MathNode.Fraction -> {
            val childSize = (fontSize.value * 0.78f).coerceAtLeast(8.5f).sp
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 2.dp),
            ) {
                MathNodeView(node = node.numerator, fontSize = childSize, color = color)
                Box(
                    modifier = Modifier
                        .padding(vertical = 1.dp)
                        .height(1.dp)
                        .width(24.dp)
                        .background(color.copy(alpha = 0.9f)),
                )
                MathNodeView(node = node.denominator, fontSize = childSize, color = color)
            }
        }
        is MathNode.Sqrt -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (node.index != null) {
                    val idxSize = (fontSize.value * 0.58f).coerceAtLeast(7f).sp
                    Box(modifier = Modifier.offset(y = (-fontSize.value * 0.25f).dp)) {
                        MathNodeView(node = node.index, fontSize = idxSize, color = color)
                    }
                }
                Box(
                    modifier = Modifier
                        .drawBehind {
                            val strokeW = (fontSize.value * 0.08f).dp.toPx().coerceIn(1f, 2.6f)
                            val w = size.width
                            val h = size.height
                            val radical = Path().apply {
                                moveTo(0f, h * 0.62f)
                                lineTo(3.dp.toPx(), h * 0.56f)
                                lineTo(6.dp.toPx(), h * 0.92f)
                                lineTo(10.dp.toPx(), 1.dp.toPx())
                                lineTo(w, 1.dp.toPx())
                            }
                            drawPath(
                                path = radical,
                                color = color,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round),
                            )
                        }
                        .padding(start = 12.dp, end = 2.dp, top = 2.dp),
                ) {
                    MathNodeView(node = node.radicand, fontSize = fontSize, color = color)
                }
            }
        }
        is MathNode.Script -> {
            val scriptSize = (fontSize.value * 0.68f).coerceAtLeast(7.5f).sp
            Row(verticalAlignment = Alignment.CenterVertically) {
                MathNodeView(node = node.base, fontSize = fontSize, color = color)
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.Start,
                ) {
                    if (node.sup != null) {
                        Box(modifier = Modifier.offset(y = (-fontSize.value * 0.14f).dp)) {
                            MathNodeView(node = node.sup, fontSize = scriptSize, color = color)
                        }
                    }
                    if (node.sub != null) {
                        Box(modifier = Modifier.offset(y = (fontSize.value * 0.12f).dp)) {
                            MathNodeView(node = node.sub, fontSize = scriptSize, color = color)
                        }
                    }
                }
            }
        }
        is MathNode.Accent -> {
            val markSize = (fontSize.value * 0.68f).coerceAtLeast(7.5f).sp
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = node.mark,
                    color = color,
                    fontSize = markSize,
                    lineHeight = markSize,
                    modifier = Modifier.offset(y = 3.dp),
                )
                MathNodeView(node = node.base, fontSize = fontSize, color = color)
            }
        }
    }
}

@Composable
fun LatexPreviewCard(
    text: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Spacer(modifier = Modifier.height(1.dp))
            LatexRichText(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                mathBlockBackground = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
            )
        }
    }
}
