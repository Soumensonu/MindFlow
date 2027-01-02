package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        MindMapEntity::class,
        NodeEntity::class,
        NodeChecklistItemEntity::class,
        NodeLinkEntity::class,
        FolderEntity::class,
        NodeGroupEntity::class,
    ],
    version = 7,
    exportSchema = false,
)
abstract class MindFlowDatabase : RoomDatabase() {
    abstract fun mindMapDao(): MindMapDao
    abstract fun nodeDao(): NodeDao
    abstract fun nodeChecklistDao(): NodeChecklistDao
    abstract fun nodeLinkDao(): NodeLinkDao
    abstract fun folderDao(): FolderDao
    abstract fun nodeGroupDao(): NodeGroupDao

    companion object {
        private const val DATABASE_NAME = "mindflow_database.db"

        /**
         * Non-destructive migration from Group 1/2 schema (v1) to Group 3 schema (v2).
         * Preserves all existing mind maps, nodes, notes, floating flags, and layouts intact.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `url` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `imagePath` TEXT")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `iconEmoji` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `tagsJson` TEXT NOT NULL DEFAULT '[]'")

                db.execSQL(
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
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_node_checklist_items_nodeId` ON `node_checklist_items` (`nodeId`)"
                )

                db.execSQL(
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
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_node_links_mapId` ON `node_links` (`mapId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_node_links_fromNodeId` ON `node_links` (`fromNodeId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_node_links_toNodeId` ON `node_links` (`toNodeId`)")
            }
        }

        /**
         * Non-destructive migration from Group 3 schema (v2) to Group 5 schema (v3).
         * Adds folders table and nullable indexed folderId column on mind_maps.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `folders` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `colorHex` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("ALTER TABLE `mind_maps` ADD COLUMN `folderId` INTEGER")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_mind_maps_folderId` ON `mind_maps` (`folderId`)"
                )
            }
        }

        /**
         * Non-destructive migration from Group 5 schema (v3) to Group 6 schema (v4).
         * Adds map visual toggles, node math/deep-link fields, and node_groups table.
         */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `mind_maps` ADD COLUMN `autoNumbering` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `mind_maps` ADD COLUMN `showSumRollup` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `mind_maps` ADD COLUMN `handDrawnStyle` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `mind_maps` ADD COLUMN `animatedConnectors` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `numericValue` REAL")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `numericUnit` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `linkedMapId` INTEGER")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `linkedNodeId` INTEGER")

                db.execSQL(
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
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_node_groups_mapId` ON `node_groups` (`mapId`)"
                )
            }
        }

        /**
         * Non-destructive migration from Group 6/7A schema (v4) to Group 7B schema (v5).
         * Adds voice note attachment and reminder timestamp columns to nodes.
         */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `voiceNotePath` TEXT")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `voiceNoteDurationMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `reminderAtMs` INTEGER")
            }
        }

        /**
         * Non-destructive migration from Group 7B–9 schema (v5) to Group 10 schema (v6).
         * Adds folder icon metadata and node task priority, manual progress, due date, done flag,
         * and parent subtask roll-up toggle while keeping all existing maps, nodes, groups, and folders intact.
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `folders` ADD COLUMN `iconKey` TEXT NOT NULL DEFAULT 'folder'")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `priority` TEXT NOT NULL DEFAULT 'NONE'")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `manualProgress` INTEGER")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `dueDateMs` INTEGER")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `isTaskDone` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `nodes` ADD COLUMN `showSubtaskRollup` INTEGER NOT NULL DEFAULT 1")
            }
        }

        /**
         * Non-destructive migration from Group 10–13 schema (v6) to Group 14 schema (v7).
         * Adds per-map branch connectorStyle and cross-link arrowMode while keeping all
         * existing maps, nodes, links, groups, checklists, and folders completely intact.
         */
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `mind_maps` ADD COLUMN `connectorStyle` TEXT NOT NULL DEFAULT 'CURVED'")
                db.execSQL("ALTER TABLE `node_links` ADD COLUMN `arrowMode` TEXT NOT NULL DEFAULT 'ONE_WAY'")
            }
        }

        @Volatile
        private var INSTANCE: MindFlowDatabase? = null

        fun getInstance(context: Context): MindFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MindFlowDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
