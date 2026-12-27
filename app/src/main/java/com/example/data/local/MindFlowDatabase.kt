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
    ],
    version = 3,
    exportSchema = false,
)
abstract class MindFlowDatabase : RoomDatabase() {
    abstract fun mindMapDao(): MindMapDao
    abstract fun nodeDao(): NodeDao
    abstract fun nodeChecklistDao(): NodeChecklistDao
    abstract fun nodeLinkDao(): NodeLinkDao
    abstract fun folderDao(): FolderDao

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

        @Volatile
        private var INSTANCE: MindFlowDatabase? = null

        fun getInstance(context: Context): MindFlowDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MindFlowDatabase::class.java,
                    DATABASE_NAME,
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
