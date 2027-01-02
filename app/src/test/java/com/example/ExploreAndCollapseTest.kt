package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MindFlowDatabase
import com.example.data.local.MindMapEntity
import com.example.data.local.NodeEntity
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.MindFlowRepository
import com.example.domain.layout.ExploreRevealHelper
import com.example.domain.layout.MapLayoutType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExploreAndCollapseTest {

    private data class SeededTree(
        val mapId: Long,
        val rootId: Long,
        val branchAId: Long,
        val childA1Id: Long,
        val childA2Id: Long,
        val branchBId: Long,
        val childB1Id: Long,
        val floatingId: Long,
    )

    private suspend fun seedTree(
        db: MindFlowDatabase,
        layoutType: MapLayoutType,
    ): SeededTree {
        val mapId = db.mindMapDao().insertMap(
            MindMapEntity(title = "Explore Test", layoutType = layoutType.name)
        )
        val rootId = db.nodeDao().insertNode(
            NodeEntity(
                mapId = mapId,
                parentId = null,
                isFloating = false,
                text = "Root",
                colorHex = "#5B7CFA",
                textColorHex = "#FFFFFF",
                orderIndex = 0,
            )
        )
        val branchAId = db.nodeDao().insertNode(
            NodeEntity(
                mapId = mapId,
                parentId = rootId,
                text = "Branch A",
                colorHex = "#10B981",
                textColorHex = "#FFFFFF",
                orderIndex = 0,
            )
        )
        val childA1Id = db.nodeDao().insertNode(
            NodeEntity(
                mapId = mapId,
                parentId = branchAId,
                text = "Child A1",
                colorHex = "#34D399",
                textColorHex = "#0F172A",
                orderIndex = 0,
            )
        )
        val childA2Id = db.nodeDao().insertNode(
            NodeEntity(
                mapId = mapId,
                parentId = branchAId,
                text = "Child A2",
                colorHex = "#34D399",
                textColorHex = "#0F172A",
                orderIndex = 1,
            )
        )
        val branchBId = db.nodeDao().insertNode(
            NodeEntity(
                mapId = mapId,
                parentId = rootId,
                text = "Branch B",
                colorHex = "#F59E0B",
                textColorHex = "#0F172A",
                orderIndex = 1,
            )
        )
        val childB1Id = db.nodeDao().insertNode(
            NodeEntity(
                mapId = mapId,
                parentId = branchBId,
                text = "Child B1",
                colorHex = "#FBBF24",
                textColorHex = "#0F172A",
                orderIndex = 0,
            )
        )
        val floatingId = db.nodeDao().insertNode(
            NodeEntity(
                mapId = mapId,
                parentId = null,
                isFloating = true,
                text = "Floating Note",
                colorHex = "#8B5CF6",
                textColorHex = "#FFFFFF",
                orderIndex = 0,
            )
        )
        return SeededTree(
            mapId = mapId,
            rootId = rootId,
            branchAId = branchAId,
            childA1Id = childA1Id,
            childA2Id = childA2Id,
            branchBId = branchBId,
            childB1Id = childB1Id,
            floatingId = floatingId,
        )
    }

    @Test
    fun `toggleNodeCollapsed preserves descendants and reflows TREE_RIGHT and FLOWER layouts`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MindFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repository = MindFlowRepository(db, ThemePreferences(context))
        try {
            // TREE_RIGHT reflow test
            val tree = seedTree(db, MapLayoutType.TREE_RIGHT)
            val initialNodes = db.nodeDao().getNodesForMap(tree.mapId)
            val branchABefore = initialNodes.first { it.id == tree.branchAId }
            val branchBBefore = initialNodes.first { it.id == tree.branchBId }

            // Establish laid-out positions before collapsing
            repository.applyLayout(tree.mapId, MapLayoutType.TREE_RIGHT, emptyMap())
            val laidOutBefore = db.nodeDao().getNodesForMap(tree.mapId)
            val branchBYBefore = laidOutBefore.first { it.id == tree.branchBId }.posY
            val childA1Before = laidOutBefore.first { it.id == tree.childA1Id }

            val collapsedNow = repository.toggleNodeCollapsed(
                mapId = tree.mapId,
                node = branchABefore,
                layoutType = MapLayoutType.TREE_RIGHT,
            )
            assertTrue(collapsedNow)

            val afterCollapse = db.nodeDao().getNodesForMap(tree.mapId)
            assertEquals(7, afterCollapse.size) // descendants preserved in Room
            assertTrue(afterCollapse.first { it.id == tree.branchAId }.isCollapsed)
            // Collapsed descendant rows remain intact and un-deleted
            val childA1After = afterCollapse.first { it.id == tree.childA1Id }
            assertEquals(childA1Before.posX, childA1After.posX, 0.001f)
            assertEquals(childA1Before.posY, childA1After.posY, 0.001f)
            // Sibling Branch B should reflow vertically when Branch A shrinks
            val branchBYAfter = afterCollapse.first { it.id == tree.branchBId }.posY
            assertNotEquals(branchBYBefore, branchBYAfter)

            // Expand back
            val collapsedAfterToggle = repository.toggleNodeCollapsed(
                mapId = tree.mapId,
                node = afterCollapse.first { it.id == tree.branchAId },
                layoutType = MapLayoutType.TREE_RIGHT,
            )
            assertFalse(collapsedAfterToggle)
            val afterExpand = db.nodeDao().getNodesForMap(tree.mapId)
            assertFalse(afterExpand.first { it.id == tree.branchAId }.isCollapsed)
            assertEquals(branchBYBefore, afterExpand.first { it.id == tree.branchBId }.posY, 0.5f)
            assertEquals(branchBBefore.text, afterExpand.first { it.id == tree.branchBId }.text)

            // FLOWER reflow test
            val flowerTree = seedTree(db, MapLayoutType.FLOWER)
            repository.applyLayout(flowerTree.mapId, MapLayoutType.FLOWER, emptyMap())
            val flowerInitial = db.nodeDao().getNodesForMap(flowerTree.mapId)
            val flowerBranchB = flowerInitial.first { it.id == flowerTree.branchBId }

            val flowerCollapsed = repository.toggleNodeCollapsed(
                mapId = flowerTree.mapId,
                node = flowerBranchB,
                layoutType = MapLayoutType.FLOWER,
            )
            assertTrue(flowerCollapsed)
            val flowerAfter = db.nodeDao().getNodesForMap(flowerTree.mapId)
            assertEquals(7, flowerAfter.size)
            assertTrue(flowerAfter.first { it.id == flowerTree.branchBId }.isCollapsed)
            assertTrue(flowerAfter.any { it.id == flowerTree.childB1Id })
        } finally {
            db.close()
        }
    }

    @Test
    fun `expandAllNodes bulk expands collapsed nodes and returns zero when already expanded`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MindFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val repository = MindFlowRepository(db, ThemePreferences(context))
        try {
            val tree = seedTree(db, MapLayoutType.TREE_RIGHT)
            // Initially nothing is collapsed
            assertEquals(0, repository.expandAllNodes(tree.mapId, MapLayoutType.TREE_RIGHT))

            db.nodeDao().updateCollapsed(tree.branchAId, true)
            db.nodeDao().updateCollapsed(tree.branchBId, true)

            val expandedCount = repository.expandAllNodes(tree.mapId, MapLayoutType.TREE_RIGHT)
            assertEquals(2, expandedCount)

            val nodesAfter = db.nodeDao().getNodesForMap(tree.mapId)
            assertTrue(nodesAfter.none { it.isCollapsed })

            // Subsequent call returns 0
            assertEquals(0, repository.expandAllNodes(tree.mapId, MapLayoutType.TREE_RIGHT))
        } finally {
            db.close()
        }
    }

    @Test
    fun `ExploreRevealHelper enforces deterministic DFS reveal order history toggle and projection`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MindFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val tree = seedTree(db, MapLayoutType.FLOWER)
            val nodes = db.nodeDao().getNodesForMap(tree.mapId)

            val expectedOrder = listOf(
                tree.rootId,
                tree.branchAId,
                tree.childA1Id,
                tree.childA2Id,
                tree.branchBId,
                tree.childB1Id,
                tree.floatingId,
            )
            val initial = ExploreRevealHelper.initialState(nodes)
            assertEquals(expectedOrder, initial.order)
            assertEquals(setOf(tree.rootId), initial.revealedIds)
            assertEquals(1, initial.revealedCount)
            assertEquals(7, initial.totalCount)
            assertFalse(initial.canStepPrev)
            assertTrue(initial.canRevealNext)

            // Projection at initial state shows only root with hidden count of 5 tree descendants (excludes floating)
            val initialProj = ExploreRevealHelper.project(nodes, initial.revealedIds, MapLayoutType.FLOWER, emptyMap())
            assertEquals(listOf(tree.rootId), initialProj.visibleNodes.map { it.id })
            assertTrue(initialProj.visibleNodes.first().isCollapsed)
            assertEquals(5, initialProj.hiddenCounts[tree.rootId])

            // Step forward DFS branch-by-branch
            val step1 = ExploreRevealHelper.revealNext(initial, nodes)
            assertEquals(setOf(tree.rootId, tree.branchAId), step1.revealedIds)
            assertEquals(tree.branchAId, step1.focusedNodeId)
            assertTrue(step1.canStepPrev)

            val step2 = ExploreRevealHelper.revealNext(step1, nodes)
            assertEquals(setOf(tree.rootId, tree.branchAId, tree.childA1Id), step2.revealedIds)

            // Step back restores prior snapshot cleanly
            val back1 = ExploreRevealHelper.stepPrevious(step2)
            assertEquals(step1.revealedIds, back1.revealedIds)
            val back0 = ExploreRevealHelper.stepPrevious(back1)
            assertEquals(initial.revealedIds, back0.revealedIds)
            assertFalse(back0.canStepPrev)

            // Toggle root direct children reveals Branch A & Branch B (not grandchildren)
            val toggledOpen = ExploreRevealHelper.toggleNodeChildren(initial, tree.rootId, nodes)
            assertEquals(setOf(tree.rootId, tree.branchAId, tree.branchBId), toggledOpen.revealedIds)
            val openProj = ExploreRevealHelper.project(nodes, toggledOpen.revealedIds, MapLayoutType.FLOWER, emptyMap())
            assertFalse(openProj.visibleNodes.first { it.id == tree.rootId }.isCollapsed)
            assertTrue(openProj.visibleNodes.first { it.id == tree.branchAId }.isCollapsed)
            assertEquals(2, openProj.hiddenCounts[tree.branchAId])
            assertEquals(1, openProj.hiddenCounts[tree.branchBId])

            // Toggle Branch A open then toggle Root closed hides entire subtree
            val branchAOpen = ExploreRevealHelper.toggleNodeChildren(toggledOpen, tree.branchAId, nodes)
            assertTrue(tree.childA1Id in branchAOpen.revealedIds)
            assertTrue(tree.childA2Id in branchAOpen.revealedIds)

            val toggledClosed = ExploreRevealHelper.toggleNodeChildren(branchAOpen, tree.rootId, nodes)
            assertEquals(setOf(tree.rootId), toggledClosed.revealedIds)

            // Reveal All shows every node including floating
            val all = ExploreRevealHelper.revealAll(toggledClosed, nodes)
            assertEquals(nodes.map { it.id }.toSet(), all.revealedIds)
            assertFalse(all.canRevealNext)
            val allProj = ExploreRevealHelper.project(nodes, all.revealedIds, MapLayoutType.FLOWER, emptyMap())
            assertEquals(7, allProj.visibleNodes.size)
            assertTrue(allProj.hiddenCounts.isEmpty())
            assertTrue(allProj.visibleNodes.none { it.isCollapsed })
        } finally {
            db.close()
        }
    }

    @Test
    fun `Explore Mode session does not mutate persisted Room isCollapsed flags`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MindFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val tree = seedTree(db, MapLayoutType.TREE_RIGHT)
            // Persist mixed collapsed states in Room before starting Explore Mode
            db.nodeDao().updateCollapsed(tree.branchAId, true)
            db.nodeDao().updateCollapsed(tree.branchBId, false)

            val nodesBefore = db.nodeDao().getNodesForMap(tree.mapId)
            val persistedFlagsBefore = nodesBefore.associate { it.id to it.isCollapsed }

            // Run full Explore Mode lifecycle in memory
            var session = ExploreRevealHelper.initialState(nodesBefore)
            ExploreRevealHelper.project(nodesBefore, session.revealedIds, MapLayoutType.TREE_RIGHT, emptyMap())
            session = ExploreRevealHelper.revealNext(session, nodesBefore)
            session = ExploreRevealHelper.toggleNodeChildren(session, tree.branchAId, nodesBefore)
            ExploreRevealHelper.project(nodesBefore, session.revealedIds, MapLayoutType.TREE_RIGHT, emptyMap())
            session = ExploreRevealHelper.revealAll(session, nodesBefore)
            val fullProj = ExploreRevealHelper.project(nodesBefore, session.revealedIds, MapLayoutType.TREE_RIGHT, emptyMap())
            // Transient Explore projection reports expanded badges
            assertFalse(fullProj.visibleNodes.first { it.id == tree.branchAId }.isCollapsed)

            // Persisted Room flags MUST remain untouched
            val nodesAfter = db.nodeDao().getNodesForMap(tree.mapId)
            val persistedFlagsAfter = nodesAfter.associate { it.id to it.isCollapsed }
            assertEquals(persistedFlagsBefore, persistedFlagsAfter)
            assertTrue(persistedFlagsAfter[tree.branchAId] == true)
            assertFalse(persistedFlagsAfter[tree.branchBId] == true)
        } finally {
            db.close()
        }
    }
}
