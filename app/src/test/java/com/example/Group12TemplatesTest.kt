package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MindFlowDatabase
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.ThemePreferences
import com.example.data.repository.MindFlowRepository
import com.example.domain.content.NodeGroupIdsCodec
import com.example.domain.templates.MindFlowTemplates
import com.example.domain.templates.TemplateCategory
import com.example.domain.templates.TemplateNodeSpec
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Group12TemplatesTest {

    @Test
    fun `all 28 templates have unique IDs, valid 3-language labels, and valid references`() {
        val all = MindFlowTemplates.all
        assertEquals(28, all.size)

        val uniqueIds = all.map { it.id }.toSet()
        assertEquals("Template IDs must be unique", all.size, uniqueIds.size)

        TemplateCategory.entries.forEach { cat ->
            val count = all.count { it.category == cat }
            assertTrue("Category ${cat.id} should contain at least 4 templates", count >= 4)
        }

        all.forEach { tmpl ->
            AppLanguage.entries.forEach { lang ->
                assertTrue("${tmpl.id} title blank in $lang", tmpl.localizedTitle(lang).isNotBlank())
                assertTrue("${tmpl.id} desc blank in $lang", tmpl.localizedDescription(lang).isNotBlank())
                assertTrue("${tmpl.id} root blank in $lang", tmpl.root.text.resolve(lang).isNotBlank())
            }

            val tempIds = mutableListOf<String>()
            fun collect(node: TemplateNodeSpec) {
                tempIds.add(node.tempId)
                AppLanguage.entries.forEach { lang ->
                    assertTrue(
                        "${tmpl.id}/${node.tempId} blank in $lang",
                        node.text.resolve(lang).isNotBlank(),
                    )
                }
                node.children.forEach(::collect)
            }
            collect(tmpl.root)

            val tempIdSet = tempIds.toSet()
            assertEquals("Duplicate tempIds inside ${tmpl.id}", tempIds.size, tempIdSet.size)

            tmpl.links.forEach { link ->
                assertTrue("${tmpl.id} link fromRef invalid: ${link.fromRef}", link.fromRef in tempIdSet)
                assertTrue("${tmpl.id} link toRef invalid: ${link.toRef}", link.toRef in tempIdSet)
            }

            tmpl.groups.forEach { group ->
                assertTrue("${tmpl.id} group has no members", group.memberTempIds.isNotEmpty())
                group.memberTempIds.forEach { id ->
                    assertTrue("${tmpl.id} group member invalid: $id", id in tempIdSet)
                }
            }
        }
    }

    @Test
    fun `instantiating template twice creates unique node IDs, valid parent links, folder, and groups`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, MindFlowDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val prefs = ThemePreferences(context)
            val repo = MindFlowRepository(db, prefs)

            val folderId = repo.createFolder("Work Projects", "#6366F1", "work")
            val swot = MindFlowTemplates.all.first { it.id == "work_swot_analysis" }

            val mapId1 = repo.createMapFromTemplate(
                template = swot,
                titleOverride = "SWOT Q1",
                folderId = folderId,
                language = AppLanguage.ENGLISH,
            )
            val mapId2 = repo.createMapFromTemplate(
                template = swot,
                titleOverride = "SWOT Q2 (BN)",
                folderId = folderId,
                language = AppLanguage.BENGALI,
            )

            assertTrue(mapId1 != mapId2)
            assertEquals(folderId, db.mindMapDao().getMapById(mapId1)?.folderId)
            assertEquals(folderId, db.mindMapDao().getMapById(mapId2)?.folderId)

            val nodes1 = db.nodeDao().getNodesForMap(mapId1)
            val nodes2 = db.nodeDao().getNodesForMap(mapId2)
            assertEquals(swot.nodeCount, nodes1.size)
            assertEquals(swot.nodeCount, nodes2.size)

            val ids1 = nodes1.map { it.id }.toSet()
            val ids2 = nodes2.map { it.id }.toSet()
            assertTrue("Node IDs must not collide across instances", ids1.intersect(ids2).isEmpty())

            // Verify zero orphan nodes in both maps
            assertEquals(1, nodes1.count { it.parentId == null })
            assertTrue(nodes1.filter { it.parentId != null }.all { it.parentId in ids1 })
            assertEquals(1, nodes2.count { it.parentId == null })
            assertTrue(nodes2.filter { it.parentId != null }.all { it.parentId in ids2 })

            // Verify starter Boundary groups were instantiated with valid newly generated node IDs
            val groups1 = db.nodeGroupDao().getGroupsForMap(mapId1)
            val groups2 = db.nodeGroupDao().getGroupsForMap(mapId2)
            assertEquals(2, groups1.size)
            assertEquals(2, groups2.size)
            groups1.forEach { grp ->
                val members = NodeGroupIdsCodec.decode(grp.memberNodeIdsJson)
                assertTrue(members.isNotEmpty() && members.all { it in ids1 })
            }
            groups2.forEach { grp ->
                val members = NodeGroupIdsCodec.decode(grp.memberNodeIdsJson)
                assertTrue(members.isNotEmpty() && members.all { it in ids2 })
            }

            // Verify Bengali localization applied to instantiated nodes and group labels
            assertTrue(nodes2.any { it.text.contains("শক্তি") })
            assertTrue(groups2.any { it.label == "অভ্যন্তরীণ" })
        } finally {
            db.close()
        }
    }

    @Test
    fun `search and category filters work across English, Bengali, and Hindi`() {
        assertEquals(
            5,
            MindFlowTemplates.filter(category = TemplateCategory.WORK).size,
        )
        assertEquals(
            6,
            MindFlowTemplates.filter(category = TemplateCategory.PROJECT).size,
        )
        assertTrue(
            MindFlowTemplates.filter(query = "Fishbone", language = AppLanguage.ENGLISH)
                .any { it.id == "ideation_fishbone" },
        )
        assertTrue(
            MindFlowTemplates.filter(query = "বাজেট", language = AppLanguage.BENGALI)
                .any { it.id == "life_budget_50_30_20" },
        )
        assertTrue(
            MindFlowTemplates.filter(query = "कॉर्नेल", language = AppLanguage.HINDI)
                .any { it.id == "study_cornell_notes" },
        )
    }
}
