package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.FolderIcon
import com.example.data.local.MindFlowDatabase
import com.example.data.local.NodeEntity
import com.example.data.local.NodePriority
import com.example.domain.content.NodeProgressCalculator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RoomMigration5To6Test {

    @Test
    fun `migration 5 to 6 preserves all existing rows and applies safe defaults`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_5_6.db"
        context.deleteDatabase(dbName)
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create authentic v5 SQLite schema and populate sample rows
        val rawDb = SQLiteDatabase.openOrCreateDatabase(dbFile, null)
        rawDb.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `folders` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `colorHex` TEXT NOT NULL,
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

        rawDb.execSQL("INSERT INTO `folders` (`id`, `name`, `colorHex`, `createdAt`) VALUES (1, 'Product', '#5B7CFA', 1000)")
        rawDb.execSQL(
            "INSERT INTO `mind_maps` (`id`, `title`, `layoutType`, `isPinned`, `createdAt`, `updatedAt`, `folderId`) " +
                "VALUES (10, 'Launch Plan', 'TREE_RIGHT', 1, 2000, 3000, 1)"
        )
        rawDb.execSQL(
            "INSERT INTO `nodes` (`id`, `mapId`, `parentId`, `isFloating`, `text`, `note`, `posX`, `posY`, " +
                "`colorHex`, `textColorHex`, `shape`, `isCollapsed`, `orderIndex`) " +
                "VALUES (100, 10, NULL, 0, 'Launch', 'Root note', 0.0, 0.0, '#5B7CFA', '#FFFFFF', 'ROUNDED', 0, 0)"
        )
        rawDb.execSQL(
            "INSERT INTO `nodes` (`id`, `mapId`, `parentId`, `isFloating`, `text`, `note`, `posX`, `posY`, " +
                "`colorHex`, `textColorHex`, `shape`, `isCollapsed`, `orderIndex`) " +
                "VALUES (101, 10, 100, 0, 'Design QA', '', 200.0, 0.0, '#2DD4BF', '#0F172A', 'ROUNDED', 0, 0)"
        )
        rawDb.execSQL(
            "INSERT INTO `node_checklist_items` (`id`, `nodeId`, `text`, `isDone`, `orderIndex`) " +
                "VALUES (200, 101, 'Check dark mode', 1, 0)"
        )
        rawDb.execSQL(
            "INSERT INTO `node_links` (`id`, `mapId`, `fromNodeId`, `toNodeId`, `label`, `lineStyle`, `colorHex`) " +
                "VALUES (300, 10, 100, 101, 'tracks', 'DASHED', '#38BDF8')"
        )
        rawDb.execSQL(
            "INSERT INTO `node_groups` (`id`, `mapId`, `type`, `memberNodeIdsJson`, `label`, `colorHex`, `style`) " +
                "VALUES (400, 10, 'BOUNDARY', '[100,101]', 'Phase 1', '#6366F1', 'DASHED')"
        )
        rawDb.execSQL("PRAGMA user_version = 5")
        rawDb.close()

        // Open with Room v6 and MIGRATION_5_6 (validates schema integrity automatically)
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
            val folders = roomDb.folderDao().getAllFolders()
            assertEquals(1, folders.size)
            assertEquals("Product", folders[0].name)
            assertEquals(FolderIcon.FOLDER.storageKey, folders[0].iconKey)

            val map = roomDb.mindMapDao().getMapById(10L)
            assertEquals("Launch Plan", map?.title)
            assertEquals(1L, map?.folderId)
            assertTrue(map?.isPinned == true)

            val nodes = roomDb.nodeDao().getNodesForMap(10L)
            assertEquals(2, nodes.size)
            val root = nodes.first { it.id == 100L }
            assertEquals("Launch", root.text)
            assertEquals("Root note", root.note)
            assertEquals(NodePriority.NONE.storageKey, root.priority)
            assertNull(root.manualProgress)
            assertNull(root.dueDateMs)
            assertFalse(root.isTaskDone)
            assertTrue(root.showSubtaskRollup)

            val checklist = roomDb.nodeChecklistDao().getChecklistItemsForMap(10L)
            assertEquals(1, checklist.size)
            assertEquals("Check dark mode", checklist[0].text)
            assertTrue(checklist[0].isDone)

            val links = roomDb.nodeLinkDao().observeLinksForMap(10L).first()
            assertEquals(1, links.size)
            assertEquals("tracks", links[0].label)

            val groups = roomDb.nodeGroupDao().getGroupsForMap(10L)
            assertEquals(1, groups.size)
            assertEquals("Phase 1", groups[0].label)
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `progress calculator supports manual override done flag and subtask rollup`() {
        val parent = NodeEntity(
            id = 1L,
            mapId = 10L,
            parentId = null,
            text = "Sprint",
            colorHex = "#5B7CFA",
            textColorHex = "#FFFFFF",
        )
        val c1 = NodeEntity(11L, 10L, 1L, text = "Done task", colorHex = "#10B981", textColorHex = "#FFFFFF", isTaskDone = true)
        val c2 = NodeEntity(12L, 10L, 1L, text = "Manual 100", colorHex = "#10B981", textColorHex = "#FFFFFF", manualProgress = 100)
        val c3 = NodeEntity(13L, 10L, 1L, text = "Manual 50", colorHex = "#F59E0B", textColorHex = "#0F172A", manualProgress = 50)
        val c4 = NodeEntity(14L, 10L, 1L, text = "High prio", colorHex = "#EF4444", textColorHex = "#FFFFFF", priority = "HIGH")

        val progress = NodeProgressCalculator.compute(
            nodes = listOf(parent, c1, c2, c3, c4),
            checklistByNodeId = emptyMap(),
        )
        assertEquals(100, progress[11L]?.percent)
        assertEquals(50, progress[13L]?.percent)
        assertEquals(2, progress[1L]?.childDoneCount)
        assertEquals(4, progress[1L]?.childTotalCount)
        assertTrue(progress[1L]?.hasSubtaskRollup == true)
    }
}
