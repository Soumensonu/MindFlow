package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.ui.geometry.Offset
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ConnectorStyle
import com.example.data.local.LinkArrowMode
import com.example.data.local.LinkLineStyle
import com.example.data.local.MindFlowDatabase
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeEntity
import com.example.data.local.NodeLinkEntity
import com.example.data.local.NodeShape
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.MindFlowRepository
import com.example.domain.export.MindMapSvgExporter
import com.example.domain.layout.CrossLinkGeometry
import com.example.domain.layout.NodeShapeGeometry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Group14StylesAndLinksTest {

    @Test
    fun `migration 6 to 7 preserves all existing rows and applies safe defaults`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_6_7.db"
        context.deleteDatabase(dbName)
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Authentic v6 SQLite schema before Group 14 columns
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `folders` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `iconKey` TEXT NOT NULL DEFAULT 'folder',
                `createdAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `mind_maps` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `title` TEXT NOT NULL,
                `layoutType` TEXT NOT NULL,
                `isPinned` INTEGER NOT NULL,
                `createdAt` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                `folderId` INTEGER,
                `autoNumbering` INTEGER NOT NULL DEFAULT 0,
                `showSumRollup` INTEGER NOT NULL DEFAULT 0,
                `handDrawnStyle` INTEGER NOT NULL DEFAULT 0,
                `animatedConnectors` INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_mind_maps_folderId` ON `mind_maps` (`folderId`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `nodes` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `mapId` INTEGER NOT NULL,
                `parentId` INTEGER,
                `isFloating` INTEGER NOT NULL,
                `text` TEXT NOT NULL,
                `note` TEXT NOT NULL,
                `posX` REAL NOT NULL,
                `posY` REAL NOT NULL,
                `colorHex` TEXT NOT NULL,
                `textColorHex` TEXT NOT NULL,
                `shape` TEXT NOT NULL,
                `isCollapsed` INTEGER NOT NULL,
                `orderIndex` INTEGER NOT NULL,
                `url` TEXT NOT NULL DEFAULT '',
                `imagePath` TEXT,
                `iconEmoji` TEXT NOT NULL DEFAULT '',
                `tagsJson` TEXT NOT NULL DEFAULT '[]',
                `numericValue` REAL,
                `numericUnit` TEXT NOT NULL DEFAULT '',
                `linkedMapId` INTEGER,
                `linkedNodeId` INTEGER,
                `voiceNotePath` TEXT,
                `voiceNoteDurationMs` INTEGER NOT NULL DEFAULT 0,
                `reminderAtMs` INTEGER,
                `priority` TEXT NOT NULL DEFAULT 'NONE',
                `manualProgress` INTEGER,
                `dueDateMs` INTEGER,
                `isTaskDone` INTEGER NOT NULL DEFAULT 0,
                `showSubtaskRollup` INTEGER NOT NULL DEFAULT 1,
                FOREIGN KEY(`mapId`) REFERENCES `mind_maps`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_nodes_mapId` ON `nodes` (`mapId`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_nodes_parentId` ON `nodes` (`parentId`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `node_checklist_items` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `nodeId` INTEGER NOT NULL,
                `text` TEXT NOT NULL,
                `isDone` INTEGER NOT NULL,
                `orderIndex` INTEGER NOT NULL,
                FOREIGN KEY(`nodeId`) REFERENCES `nodes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_node_checklist_items_nodeId` ON `node_checklist_items` (`nodeId`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `node_links` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `mapId` INTEGER NOT NULL,
                `fromNodeId` INTEGER NOT NULL,
                `toNodeId` INTEGER NOT NULL,
                `label` TEXT NOT NULL,
                `lineStyle` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                FOREIGN KEY(`mapId`) REFERENCES `mind_maps`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`fromNodeId`) REFERENCES `nodes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                FOREIGN KEY(`toNodeId`) REFERENCES `nodes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_node_links_mapId` ON `node_links` (`mapId`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_node_links_fromNodeId` ON `node_links` (`fromNodeId`)")
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_node_links_toNodeId` ON `node_links` (`toNodeId`)")
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `node_groups` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `mapId` INTEGER NOT NULL,
                `type` TEXT NOT NULL,
                `memberNodeIdsJson` TEXT NOT NULL,
                `label` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
                `style` TEXT NOT NULL,
                FOREIGN KEY(`mapId`) REFERENCES `mind_maps`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        rawDb.execSQL("CREATE INDEX IF NOT EXISTS `index_node_groups_mapId` ON `node_groups` (`mapId`)")

        rawDb.execSQL(
            "INSERT INTO `mind_maps` (`id`, `title`, `layoutType`, `isPinned`, `createdAt`, `updatedAt`) " +
                "VALUES (20, 'Strategy Map', 'FLOWER', 1, 1000, 2000)"
        )
        rawDb.execSQL(
            "INSERT INTO `nodes` (`id`, `mapId`, `parentId`, `isFloating`, `text`, `note`, `posX`, `posY`, " +
                "`colorHex`, `textColorHex`, `shape`, `isCollapsed`, `orderIndex`) " +
                "VALUES (200, 20, NULL, 0, 'Core Goal', 'Important note', 0.0, 0.0, '#5B7CFA', '#FFFFFF', 'ROUNDED', 0, 0)"
        )
        rawDb.execSQL(
            "INSERT INTO `nodes` (`id`, `mapId`, `parentId`, `isFloating`, `text`, `note`, `posX`, `posY`, " +
                "`colorHex`, `textColorHex`, `shape`, `isCollapsed`, `orderIndex`) " +
                "VALUES (201, 20, 200, 0, 'Branch A', '', 220.0, 0.0, '#10B981', '#FFFFFF', 'ROUNDED', 0, 0)"
        )
        rawDb.execSQL(
            "INSERT INTO `nodes` (`id`, `mapId`, `parentId`, `isFloating`, `text`, `note`, `posX`, `posY`, " +
                "`colorHex`, `textColorHex`, `shape`, `isCollapsed`, `orderIndex`) " +
                "VALUES (202, 20, 200, 0, 'Branch B', '', -220.0, 0.0, '#F59E0B', '#0F172A', 'ROUNDED', 0, 1)"
        )
        rawDb.execSQL(
            "INSERT INTO `node_links` (`id`, `mapId`, `fromNodeId`, `toNodeId`, `label`, `lineStyle`, `colorHex`) " +
                "VALUES (500, 20, 201, 202, 'depends on', 'DASHED', '#38BDF8')"
        )
        rawDb.execSQL("PRAGMA user_version = 6")
        rawDb.close()

        val roomDb = Room.databaseBuilder(context, MindFlowDatabase::class.java, dbName)
            .addMigrations(
                MindFlowDatabase.MIGRATION_1_2,
                MindFlowDatabase.MIGRATION_2_3,
                MindFlowDatabase.MIGRATION_3_4,
                MindFlowDatabase.MIGRATION_4_5,
                MindFlowDatabase.MIGRATION_5_6,
                MindFlowDatabase.MIGRATION_6_7,
            )
            .allowMainThreadQueries()
            .build()

        try {
            val map = roomDb.mindMapDao().getMapById(20L)
            assertNotNull(map)
            assertEquals("Strategy Map", map?.title)
            assertEquals("FLOWER", map?.layoutType)
            assertEquals(ConnectorStyle.CURVED.storageKey, map?.connectorStyle)

            val nodes = roomDb.nodeDao().getNodesForMap(20L)
            assertEquals(3, nodes.size)

            val links = roomDb.nodeLinkDao().observeLinksForMap(20L).first()
            assertEquals(1, links.size)
            assertEquals("depends on", links[0].label)
            assertEquals(LinkArrowMode.ONE_WAY.storageKey, links[0].arrowMode)
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `cross-link repository rejects self-links duplicates and persists arrowMode`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MindFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repository = MindFlowRepository(db, ThemePreferences(context))
        try {
            val mapId = db.mindMapDao().insertMap(
                MindMapEntity(title = "Links Test", layoutType = "TREE_RIGHT")
            )
            val n1 = db.nodeDao().insertNode(
                NodeEntity(mapId = mapId, parentId = null, text = "Root", colorHex = "#5B7CFA", textColorHex = "#FFFFFF")
            )
            val n2 = db.nodeDao().insertNode(
                NodeEntity(mapId = mapId, parentId = n1, text = "Child A", colorHex = "#10B981", textColorHex = "#FFFFFF")
            )
            val n3 = db.nodeDao().insertNode(
                NodeEntity(mapId = mapId, parentId = n1, text = "Child B", colorHex = "#F59E0B", textColorHex = "#0F172A")
            )

            // Reject self-link
            assertNull(repository.addLink(mapId, n2, n2, label = "self"))

            // Allow valid two-way link
            val linkId = repository.addLink(
                mapId = mapId,
                fromNodeId = n2,
                toNodeId = n3,
                label = "synergy",
                lineStyle = LinkLineStyle.DOTTED,
                arrowMode = LinkArrowMode.TWO_WAY,
            )
            assertNotNull(linkId)

            // Reject duplicate in both directions
            assertNull(repository.addLink(mapId, n2, n3, label = "dup"))
            assertNull(repository.addLink(mapId, n3, n2, label = "dup reverse"))

            val saved = db.nodeLinkDao().getLinksForMap(mapId)
            assertEquals(1, saved.size)
            assertEquals("synergy", saved[0].label)
            assertEquals(LinkArrowMode.TWO_WAY.storageKey, saved[0].arrowMode)
            assertEquals(LinkLineStyle.DOTTED.storageKey, saved[0].lineStyle)

            // Update to NONE arrow mode
            repository.updateLink(saved[0].copy(arrowMode = LinkArrowMode.NONE.storageKey))
            assertEquals(LinkArrowMode.NONE.storageKey, db.nodeLinkDao().getLinksForMap(mapId).first().arrowMode)

            // Delete cleanly
            repository.deleteLink(mapId, linkId!!)
            assertTrue(db.nodeLinkDao().getLinksForMap(mapId).isEmpty())

            // Update connector style
            repository.updateConnectorStyle(mapId, ConnectorStyle.ORTHOGONAL)
            assertEquals(ConnectorStyle.ORTHOGONAL.storageKey, db.mindMapDao().getMapById(mapId)?.connectorStyle)
        } finally {
            db.close()
        }
    }

    @Test
    fun `svg exporter renders new shapes connector styles and cross-link arrow modes safely`() {
        val nodes = listOf(
            NodeEntity(id = 1L, mapId = 1L, parentId = null, text = "Hub <A&B>", posX = 0f, posY = 0f, colorHex = "#5B7CFA", textColorHex = "#FFFFFF", shape = NodeShape.CIRCLE.storageKey),
            NodeEntity(id = 2L, mapId = 1L, parentId = 1L, text = "Hex Node", posX = 220f, posY = -80f, colorHex = "#8B5CF6", textColorHex = "#FFFFFF", shape = NodeShape.HEXAGON.storageKey),
            NodeEntity(id = 3L, mapId = 1L, parentId = 1L, text = "Leaf Note", posX = 220f, posY = 80f, colorHex = "#10B981", textColorHex = "#FFFFFF", shape = NodeShape.UNDERLINE_LEAF.storageKey),
        )
        val linkTwoWay = NodeLinkEntity(
            id = 10L, mapId = 1L, fromNodeId = 2L, toNodeId = 3L,
            label = "A < B & C", lineStyle = LinkLineStyle.DASHED.storageKey,
            colorHex = "#38BDF8", arrowMode = LinkArrowMode.TWO_WAY.storageKey,
        )
        val linkNone = NodeLinkEntity(
            id = 11L, mapId = 1L, fromNodeId = 2L, toNodeId = 3L,
            label = "plain", lineStyle = LinkLineStyle.SOLID.storageKey,
            colorHex = "#F59E0B", arrowMode = LinkArrowMode.NONE.storageKey,
        )

        val mapTapered = MindMapEntity(id = 1L, title = "Styles <1>", layoutType = "FLOWER", connectorStyle = ConnectorStyle.TAPERED.storageKey)
        val svgTapered = MindMapSvgExporter.export(mapTapered, nodes, listOf(linkTwoWay), lightBackground = true)
        assertTrue(svgTapered.contains("<circle "))
        assertTrue(svgTapered.contains("<polygon points="))
        assertTrue(svgTapered.contains("<line "))
        assertTrue(svgTapered.contains("fill-opacity=\"0.92\""))
        assertTrue(svgTapered.contains("Hub &lt;A&amp;B&gt;"))
        assertTrue(svgTapered.contains("A &lt; B &amp; C"))
        assertFalse(svgTapered.contains("Hub <A&B>"))
        // Two arrowheads on a TWO_WAY link + one hexagon polygon = 3 polygons total
        assertEquals(3, Regex("<polygon ").findAll(svgTapered).count())

        val mapOrth = mapTapered.copy(connectorStyle = ConnectorStyle.ORTHOGONAL.storageKey)
        val svgOrth = MindMapSvgExporter.export(mapOrth, nodes, listOf(linkNone))
        assertTrue(svgOrth.contains(" Q "))
        // Only the hexagon node polygon; zero arrowheads on NONE link
        assertEquals(1, Regex("<polygon ").findAll(svgOrth).count())

        val mapDashed = mapTapered.copy(connectorStyle = ConnectorStyle.DASHED.storageKey)
        val svgDashed = MindMapSvgExporter.export(mapDashed, nodes, emptyList())
        assertTrue(svgDashed.contains("stroke-dasharray=\"10 7\""))

        val mapDotted = mapTapered.copy(connectorStyle = ConnectorStyle.DOTTED.storageKey)
        val svgDotted = MindMapSvgExporter.export(mapDotted, nodes, emptyList())
        assertTrue(svgDotted.contains("stroke-dasharray=\"2 7\""))

        // Pure geometry checks
        assertEquals(6, NodeShapeGeometry.hexagonPoints(0f, 0f, 120f, 60f).size)
        val mid = CrossLinkGeometry.evalQuadratic(Offset(0f, 0f), Offset(50f, 100f), Offset(100f, 0f), 0.5f)
        assertTrue(CrossLinkGeometry.distanceToQuadratic(mid, Offset(0f, 0f), Offset(50f, 100f), Offset(100f, 0f)) < 2f)
    }
}
