package com.example.domain.layout

import androidx.compose.ui.graphics.Color
import kotlin.math.pow

data class NodeColorSwatch(
    val name: String,
    val backgroundHex: String,
    val textHex: String,
)

object NodePalette {
    val ROOT_DEFAULT_HEX = "#5B7CFA"
    val ROOT_TEXT_HEX = "#FFFFFF"

    val swatches: List<NodeColorSwatch> = listOf(
        NodeColorSwatch("Indigo", "#5B7CFA", readableTextHex("#5B7CFA")),
        NodeColorSwatch("Sky", "#0EA5E9", readableTextHex("#0EA5E9")),
        NodeColorSwatch("Teal", "#14B8A6", readableTextHex("#14B8A6")),
        NodeColorSwatch("Emerald", "#10B981", readableTextHex("#10B981")),
        NodeColorSwatch("Amber", "#F59E0B", readableTextHex("#F59E0B")),
        NodeColorSwatch("Coral", "#F97316", readableTextHex("#F97316")),
        NodeColorSwatch("Rose", "#F43F5E", readableTextHex("#F43F5E")),
        NodeColorSwatch("Violet", "#8B5CF6", readableTextHex("#8B5CF6")),
        NodeColorSwatch("Slate", "#334155", readableTextHex("#334155")),
        NodeColorSwatch("Pearl", "#E2E8F0", readableTextHex("#E2E8F0")),
    )

    val branchCycleHexes: List<String> = listOf(
        "#0EA5E9",
        "#10B981",
        "#8B5CF6",
        "#F59E0B",
        "#F43F5E",
        "#14B8A6",
        "#F97316",
    )

    fun nextBranchColor(index: Int): Pair<String, String> {
        val hex = branchCycleHexes[index.mod(branchCycleHexes.size)]
        return hex to readableTextHex(hex)
    }

    fun readableTextHex(backgroundHex: String): String {
        val color = parseColor(backgroundHex, Color(0xFF5B7CFA))
        val lum = relativeLuminance(color)
        return if (lum > 0.42) "#0F172A" else "#F8FAFC"
    }

    fun parseColor(hex: String, fallback: Color = Color(0xFF5B7CFA)): Color {
        return try {
            val cleaned = hex.trim().removePrefix("#")
            val parsed = when (cleaned.length) {
                6 -> "FF$cleaned".toLong(16)
                8 -> cleaned.toLong(16)
                else -> return fallback
            }
            Color(parsed)
        } catch (_: IllegalArgumentException) {
            fallback
        }
    }

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble()
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }
}
