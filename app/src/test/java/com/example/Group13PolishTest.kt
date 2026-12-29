package com.example

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.sp
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeEntity
import com.example.data.preferences.AppLanguage
import com.example.domain.export.MindMapSvgExporter
import com.example.domain.layout.BezierAnchorHelper
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodeGeometry
import com.example.domain.layout.TreeLayoutEngine
import com.example.domain.layout.WorldPoint
import com.example.ui.theme.HindSiliguri
import com.example.ui.theme.NotoSansDevanagari
import com.example.ui.theme.PlusJakartaSans
import com.example.ui.theme.mindFlowTypographyFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot

class Group13PolishTest {

    @Test
    fun flowerLayout_isNinthOptionRightAfterRadial() {
        val entries = MapLayoutType.entries
        assertEquals(9, entries.size)
        val radialIdx = entries.indexOf(MapLayoutType.RADIAL)
        val flowerIdx = entries.indexOf(MapLayoutType.FLOWER)
        assertTrue(radialIdx >= 0)
        assertEquals(radialIdx + 1, flowerIdx)
        assertEquals(MapLayoutType.FLOWER, MapLayoutType.fromKey("FLOWER"))
    }

    private fun node(
        id: Long,
        mapId: Long,
        parentId: Long?,
        text: String,
        orderIndex: Int = 0,
    ) = NodeEntity(
        id = id,
        mapId = mapId,
        parentId = parentId,
        text = text,
        colorHex = "#3B5BDB",
        textColorHex = "#FFFFFF",
        orderIndex = orderIndex,
    )

    @Test
    fun flowerLayout_placesRootAtCenterAndDistributesPetals360DegreesWithoutOverlap() {
        val root = node(id = 1L, mapId = 10L, parentId = null, text = "Core Idea")
        val petals = (0 until 6).map { idx ->
            node(
                id = 10L + idx,
                mapId = 10L,
                parentId = 1L,
                text = "Petal ${idx + 1}",
                orderIndex = idx,
            )
        }
        val children = petals.flatMapIndexed { pIdx, petal ->
            listOf(
                node(
                    id = 100L + pIdx * 2,
                    mapId = 10L,
                    parentId = petal.id,
                    text = "Leaf ${pIdx + 1}A",
                    orderIndex = 0,
                ),
                node(
                    id = 101L + pIdx * 2,
                    mapId = 10L,
                    parentId = petal.id,
                    text = "Leaf ${pIdx + 1}B",
                    orderIndex = 1,
                ),
            )
        }

        val arranged = TreeLayoutEngine.arrange(
            nodes = listOf(root) + petals + children,
            layoutType = MapLayoutType.FLOWER,
        )
        val byId = arranged.associateBy { it.id }

        // Root must sit at exact origin (0, 0)
        val arrangedRoot = byId.getValue(1L)
        assertEquals(0f, arrangedRoot.posX, 0.01f)
        assertEquals(0f, arrangedRoot.posY, 0.01f)

        // All 6 petals should cover all 4 quadrants around the center roughly 60° apart
        val petalAngles = petals.map { p ->
            val node = byId.getValue(p.id)
            atan2(node.posY.toDouble(), node.posX.toDouble())
        }.sorted()
        assertTrue("Expected petals on left and right sides", arranged.any { it.posX < -80f } && arranged.any { it.posX > 80f })
        assertTrue("Expected petals above and below root", arranged.any { it.posY < -80f } && arranged.any { it.posY > 80f })

        for (i in petalAngles.indices) {
            val next = if (i == petalAngles.lastIndex) petalAngles.first() + 2.0 * PI else petalAngles[i + 1]
            val deltaDeg = Math.toDegrees(next - petalAngles[i])
            assertTrue("Expected ~60° spacing, got $deltaDeg°", deltaDeg in 40.0..85.0)
        }

        // Verify no two nodes overlap after layout
        for (i in arranged.indices) {
            val a = arranged[i]
            val sA = NodeGeometry.estimateNodeSizeDp(a)
            for (j in i + 1 until arranged.size) {
                val b = arranged[j]
                val sB = NodeGeometry.estimateNodeSizeDp(b)
                val overlapX = (sA.widthDp + sB.widthDp) / 2f - abs(b.posX - a.posX)
                val overlapY = (sA.heightDp + sB.heightDp) / 2f - abs(b.posY - a.posY)
                assertFalse(
                    "Nodes ${a.id} and ${b.id} overlap (ox=$overlapX, oy=$overlapY)",
                    overlapX > 2f && overlapY > 2f,
                )
            }
        }
    }

    @Test
    fun flowerBezierAndSvgExport_produceValidOutput() {
        val root = node(id = 1L, mapId = 7L, parentId = null, text = "Blossom")
        val p1 = node(id = 2L, mapId = 7L, parentId = 1L, text = "North", orderIndex = 0)
        val p2 = node(id = 3L, mapId = 7L, parentId = 1L, text = "South-East", orderIndex = 1)
        val p3 = node(id = 4L, mapId = 7L, parentId = 1L, text = "South-West", orderIndex = 2)
        val arranged = TreeLayoutEngine.arrange(listOf(root, p1, p2, p3), MapLayoutType.FLOWER)
        val byId = arranged.associateBy { it.id }
        val r = byId.getValue(1L)
        val c = byId.getValue(3L)

        val spec = BezierAnchorHelper.computeConnection(
            layoutType = MapLayoutType.FLOWER,
            parent = r,
            parentPos = WorldPoint(r.posX, r.posY),
            parentSizeDp = NodeGeometry.estimateNodeSizeDp(r),
            child = c,
            childPos = WorldPoint(c.posX, c.posY),
            childSizeDp = NodeGeometry.estimateNodeSizeDp(c),
            toScreen = { wx, wy -> Offset(wx, wy) },
            minHandlePx = 28f,
        )
        // Curve start should lie on root's outer border (not at its center 0,0)
        assertTrue(hypot(spec.start.x - r.posX, spec.start.y - r.posY) > 15f)
        // Curve end should lie on child's border
        assertTrue(hypot(spec.end.x - c.posX, spec.end.y - c.posY) > 15f)

        val svg = MindMapSvgExporter.export(
            map = MindMapEntity(id = 7L, title = "Flower Map", layoutType = MapLayoutType.FLOWER.storageKey),
            allNodes = arranged,
            links = emptyList(),
        )
        assertTrue(svg.contains("<svg"))
        assertTrue(svg.contains("viewBox="))
        assertTrue(svg.contains("Blossom"))
        assertTrue(svg.contains("South-East"))
    }

    @Test
    fun scriptAwareTypography_usesBundledFontsAndReadableSizes() {
        val en = mindFlowTypographyFor(AppLanguage.ENGLISH)
        val bn = mindFlowTypographyFor(AppLanguage.BENGALI)
        val hi = mindFlowTypographyFor(AppLanguage.HINDI)

        assertEquals(PlusJakartaSans, en.headlineSmall.fontFamily)
        assertEquals(HindSiliguri, bn.headlineSmall.fontFamily)
        assertEquals(NotoSansDevanagari, hi.headlineSmall.fontFamily)

        assertTrue(en.bodySmall.fontSize >= 12.5.sp)
        assertTrue(bn.bodySmall.fontSize >= 12.5.sp)
        assertTrue(hi.bodySmall.fontSize >= 12.5.sp)
        assertTrue(en.titleMedium.fontSize >= 16.sp)
    }
}
