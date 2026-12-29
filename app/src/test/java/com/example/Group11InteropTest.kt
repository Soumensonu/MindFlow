package com.example

import com.example.data.local.LinkLineStyle
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeGroupEntity
import com.example.data.local.NodeGroupStyle
import com.example.data.local.NodeGroupType
import com.example.data.local.NodeLinkEntity
import com.example.data.local.NodePriority
import com.example.domain.export.MarkdownExportOptions
import com.example.domain.export.MarkdownExporter
import com.example.domain.export.MindMapCsvExporter
import com.example.domain.export.MindMapSvgExporter
import com.example.domain.export.XMindErrorReason
import com.example.domain.export.XMindImporter
import com.example.domain.export.XMindParseResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Group11InteropTest {

    private fun sampleMap() = MindMapEntity(
        id = 1L,
        title = "Launch Plan <2026> & Notes",
        createdAt = 1767225600000L, // 2026-01-01 00:00 UTC
        updatedAt = 1767312000000L, // 2026-01-02 00:00 UTC
    )

    private fun sampleNodes() = listOf(
        NodeEntity(
            id = 1L,
            mapId = 1L,
            parentId = null,
            text = "Launch Plan <2026> & Notes",
            note = "Root overview\nSecond line",
            posX = 0f,
            posY = 0f,
            colorHex = "#4F46E5",
            textColorHex = "#FFFFFF",
            orderIndex = 0,
        ),
        NodeEntity(
            id = 2L,
            mapId = 1L,
            parentId = 1L,
            text = "Design *bold* _it_ [v1]",
            note = "Check, \"quotes\" and\nবাংলা ও हिन्दी",
            posX = 240f,
            posY = -70f,
            colorHex = "#0EA5E9",
            textColorHex = "#FFFFFF",
            orderIndex = 0,
            priority = NodePriority.URGENT.storageKey,
            manualProgress = 100,
            isTaskDone = true,
            dueDateMs = 1767571200000L, // 2026-01-05 UTC
        ),
        NodeEntity(
            id = 3L,
            mapId = 1L,
            parentId = 2L,
            text = "Ship SVG & CSV",
            posX = 480f,
            posY = -70f,
            colorHex = "#10B981",
            textColorHex = "#FFFFFF",
            orderIndex = 0,
            priority = NodePriority.HIGH.storageKey,
            manualProgress = 50,
            isTaskDone = false,
        ),
    )

    @Test
    fun `markdown export supports headings mode, bullets mode, escaping, notes, and tasks`() {
        val map = sampleMap()
        val nodes = sampleNodes()

        val headingsMd = MarkdownExporter.export(
            map = map,
            nodes = nodes,
            checklistItems = emptyList(),
            links = emptyList(),
            options = MarkdownExportOptions(
                useHeadings = true,
                includeNotes = true,
                includeTaskMetadata = true,
            ),
        )
        assertTrue(headingsMd.startsWith("# Launch Plan &lt;2026&gt; & Notes"))
        assertTrue(headingsMd.contains("## Design \\*bold\\* \\_it\\_ \\[v1\\]"))
        assertTrue(headingsMd.contains("### Ship SVG & CSV"))
        assertTrue(headingsMd.contains("> Check, \"quotes\" and"))
        assertTrue(headingsMd.contains("- [x] Status: Done"))
        assertTrue(headingsMd.contains("`priority:urgent`"))
        assertTrue(headingsMd.contains("`100%`"))
        assertTrue(headingsMd.contains("`due:2026-01-05`"))

        val bulletsMd = MarkdownExporter.export(
            map = map,
            nodes = nodes,
            checklistItems = emptyList(),
            links = emptyList(),
            options = MarkdownExportOptions(
                useHeadings = false,
                includeNotes = false,
                includeTaskMetadata = false,
            ),
        )
        assertFalse(bulletsMd.contains("## Design"))
        assertTrue(bulletsMd.contains("- Design \\*bold\\* \\_it\\_ \\[v1\\]"))
        assertTrue(bulletsMd.contains("  - Ship SVG & CSV"))
        assertFalse(bulletsMd.contains("> Check"))
        assertFalse(bulletsMd.contains("priority:urgent"))
        assertFalse(bulletsMd.contains("- [x]"))
    }

    @Test
    fun `csv export writes UTF-8 BOM, 12 columns, RFC 4180 escaping, and Unicode scripts`() {
        val csv = MindMapCsvExporter.export(
            map = sampleMap(),
            nodes = sampleNodes(),
            folderName = "Work, \"Q1\"",
        )
        assertTrue(csv.startsWith(MindMapCsvExporter.UTF8_BOM))
        val afterBom = csv.removePrefix(MindMapCsvExporter.UTF8_BOM)
        val firstLine = afterBom.substringBefore("\r\n")
        assertEquals(
            "ID,Parent ID,Depth,Hierarchy Path,Title,Note,Priority,Progress (%),Due Date,Folder,Created At,Updated At",
            firstLine,
        )
        assertTrue(afterBom.contains("\"Check, \"\"quotes\"\" and\nবাংলা ও हिन्दी\""))
        assertTrue(afterBom.contains("\"Work, \"\"Q1\"\"\""))
        assertTrue(afterBom.contains("URGENT,100,2026-01-05"))
    }

    @Test
    fun `svg export escapes XML, respects background toggle, and renders Group 10 overlays`() {
        val map = sampleMap()
        val nodes = sampleNodes()
        val groups = listOf(
            NodeGroupEntity(
                id = 10L,
                mapId = 1L,
                type = NodeGroupType.BOUNDARY.storageKey,
                memberNodeIdsJson = "[2,3]",
                label = "Phase & \"1\"",
                colorHex = "#6366F1",
                style = NodeGroupStyle.DASHED.storageKey,
            ),
            NodeGroupEntity(
                id = 11L,
                mapId = 1L,
                type = NodeGroupType.SUMMARY.storageKey,
                memberNodeIdsJson = "[2,3]",
                label = "Summary <A>",
                colorHex = "#10B981",
                style = NodeGroupStyle.BRACE.storageKey,
            ),
            NodeGroupEntity(
                id = 12L,
                mapId = 1L,
                type = NodeGroupType.CALLOUT.storageKey,
                memberNodeIdsJson = "[2]",
                label = "Callout 'Note'",
                colorHex = "#F59E0B",
                style = NodeGroupStyle.SPEECH.storageKey,
            ),
        )
        val links = listOf(
            NodeLinkEntity(
                id = 20L,
                mapId = 1L,
                fromNodeId = 1L,
                toNodeId = 3L,
                label = "depends <on>",
                lineStyle = LinkLineStyle.DASHED.storageKey,
                colorHex = "#38BDF8",
            ),
        )

        val lightSvg = MindMapSvgExporter.export(
            map = map,
            allNodes = nodes,
            links = links,
            groups = groups,
            lightBackground = true,
        )
        assertTrue(lightSvg.contains("viewBox="))
        assertTrue(lightSvg.contains("fill=\"#FFFFFF\""))
        assertTrue(lightSvg.contains("Launch Plan &lt;2026&gt; &amp; Notes"))
        assertTrue(lightSvg.contains("Phase &amp; &quot;1&quot;"))
        assertTrue(lightSvg.contains("Summary &lt;A&gt;"))
        assertTrue(lightSvg.contains("Callout &apos;Note&apos;"))
        assertTrue(lightSvg.contains("depends &lt;on&gt;"))
        assertTrue(lightSvg.contains("stroke-dasharray=\"10 6\""))

        val darkSvg = MindMapSvgExporter.export(
            map = map,
            allNodes = nodes,
            links = links,
            groups = groups,
            lightBackground = false,
        )
        assertTrue(darkSvg.contains("fill=\"#0F1117\""))
    }

    @Test
    fun `xmind importer parses modern content json with multi-sheet, notes, labels, and markers`() {
        val contentJson = """
            [
              {
                "id": "sheet-1",
                "title": "Product Roadmap",
                "rootTopic": {
                  "id": "root-1",
                  "title": "Roadmap 2026",
                  "notes": { "plain": { "content": "Quarterly plan" } },
                  "labels": ["strategy", "core"],
                  "markers": [
                    { "markerId": "priority-1" },
                    { "markerId": "task-half" }
                  ],
                  "children": {
                    "attached": [
                      {
                        "id": "c-1",
                        "title": "Alpha Release",
                        "markers": [ { "markerId": "task-done" } ]
                      }
                    ],
                    "detached": [
                      { "id": "d-1", "title": "Parking Lot" }
                    ]
                  }
                }
              },
              {
                "id": "sheet-2",
                "title": "Hiring",
                "rootTopic": { "id": "root-2", "title": "Hiring Plan" }
              }
            ]
        """.trimIndent()

        val zipBytes = buildZip(mapOf("content.json" to contentJson))
        val result = XMindImporter.parseStream(ByteArrayInputStream(zipBytes), zipBytes.size.toLong())
        assertTrue(result is XMindParseResult.Success)
        val sheets = (result as XMindParseResult.Success).sheets
        assertEquals(2, sheets.size)

        val first = sheets[0]
        assertEquals("Product Roadmap", first.title)
        assertEquals("Roadmap 2026", first.document.root.text)
        assertEquals("Quarterly plan", first.document.root.note)
        assertEquals(listOf("strategy", "core"), first.document.root.tags)
        assertEquals(NodePriority.URGENT.storageKey, first.document.root.priority)
        assertEquals(50, first.document.root.manualProgress)
        assertEquals(1, first.document.root.children.size)
        assertTrue(first.document.root.children[0].isTaskDone)
        assertEquals(100, first.document.root.children[0].manualProgress)
        assertEquals(1, first.document.floatingRoots.size)
        assertEquals("Hiring", sheets[1].title)
    }

    @Test
    fun `xmind importer falls back to legacy content xml`() {
        val contentXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <xmap-content version="2.0">
              <sheet id="s1">
                <title>Legacy Sheet</title>
                <topic id="t0">
                  <title>Root Topic</title>
                  <notes><plain>Legacy note</plain></notes>
                  <labels><label>xmind8</label></labels>
                  <children>
                    <topics type="attached">
                      <topic id="t1"><title>Child Topic</title></topic>
                    </topics>
                  </children>
                </topic>
              </sheet>
            </xmap-content>
        """.trimIndent()

        val zipBytes = buildZip(mapOf("content.xml" to contentXml))
        val result = XMindImporter.parseStream(ByteArrayInputStream(zipBytes), zipBytes.size.toLong())
        assertTrue("Expected Success but got $result", result is XMindParseResult.Success)
        val sheets = (result as XMindParseResult.Success).sheets
        assertEquals(1, sheets.size)
        assertEquals("Legacy Sheet", sheets[0].title)
        assertEquals("Root Topic", sheets[0].document.root.text)
        assertEquals("Legacy note", sheets[0].document.root.note)
        assertEquals(listOf("xmind8"), sheets[0].document.root.tags)
        assertEquals(1, sheets[0].document.root.children.size)
        assertEquals("Child Topic", sheets[0].document.root.children[0].text)
    }

    @Test
    fun `xmind importer blocks zip slip, empty archives, and malformed content`() {
        assertTrue(XMindImporter.isUnsafeZipEntryName("../evil.json"))
        assertTrue(XMindImporter.isUnsafeZipEntryName("/etc/passwd"))
        assertTrue(XMindImporter.isUnsafeZipEntryName("dir\\file.json"))
        assertTrue(XMindImporter.isUnsafeZipEntryName("C:/windows/win.ini"))
        assertFalse(XMindImporter.isUnsafeZipEntryName("content.json"))

        val slipZip = buildZip(mapOf("../content.json" to "{}"))
        val slipRes = XMindImporter.parseStream(ByteArrayInputStream(slipZip))
        assertEquals(XMindErrorReason.UNSAFE_ENTRY, (slipRes as XMindParseResult.Error).reason)

        val emptyRes = XMindImporter.parseStream(ByteArrayInputStream(ByteArray(0)))
        assertEquals(XMindErrorReason.EMPTY_ARCHIVE, (emptyRes as XMindParseResult.Error).reason)

        val noContentZip = buildZip(mapOf("meta.json" to "{}"))
        val noContentRes = XMindImporter.parseStream(ByteArrayInputStream(noContentZip))
        assertEquals(XMindErrorReason.NO_CONTENT_FILE, (noContentRes as XMindParseResult.Error).reason)

        val badJsonZip = buildZip(mapOf("content.json" to "{not-json"))
        val badJsonRes = XMindImporter.parseStream(ByteArrayInputStream(badJsonZip))
        assertEquals(XMindErrorReason.MALFORMED_CONTENT, (badJsonRes as XMindParseResult.Error).reason)
    }

    private fun buildZip(entries: Map<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zos ->
            entries.forEach { (name, content) ->
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
