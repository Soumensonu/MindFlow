package com.example.domain.templates

import com.example.data.local.LinkLineStyle
import com.example.data.local.NodeEntity
import com.example.data.local.NodeShape
import com.example.domain.ai.ParsedMindLink
import com.example.domain.ai.ParsedMindMapDocument
import com.example.domain.ai.ParsedMindNode
import com.example.domain.content.NodeTagsCodec
import com.example.domain.layout.MapLayoutType
import com.example.domain.layout.NodePalette
import com.example.domain.layout.TreeLayoutEngine

data class MindFlowTemplate(
    val id: String,
    val title: String,
    val emoji: String,
    val category: String,
    val description: String,
    val layout: MapLayoutType,
    val root: ParsedMindNode,
    val links: List<ParsedMindLink> = emptyList(),
) {
    val nodeCount: Int by lazy { countNodes(root) }
    val checklistCount: Int by lazy { countChecklists(root) }

    /** Pre-arranged miniature preview nodes ready for [MiniMapPreviewCanvas]. */
    val previewNodes: List<NodeEntity> by lazy {
        val list = mutableListOf<NodeEntity>()
        var nextId = 1L
        fun flatten(node: ParsedMindNode, parentId: Long?, orderIndex: Int, inheritedColor: String?) {
            val id = nextId++
            val colorHex = when {
                parentId == null -> node.colorHex ?: NodePalette.ROOT_DEFAULT_HEX
                node.colorHex != null -> node.colorHex
                inheritedColor != null -> inheritedColor
                else -> NodePalette.nextBranchColor(orderIndex).first
            }
            list.add(
                NodeEntity(
                    id = id,
                    mapId = 0L,
                    parentId = parentId,
                    text = node.text,
                    iconEmoji = node.emoji,
                    note = node.note,
                    tagsJson = NodeTagsCodec.encode(node.tags),
                    colorHex = colorHex,
                    textColorHex = NodePalette.readableTextHex(colorHex),
                    shape = node.shape.storageKey,
                    orderIndex = orderIndex,
                )
            )
            node.children.forEachIndexed { idx, child ->
                val childInherited = if (parentId == null) {
                    child.colorHex ?: NodePalette.nextBranchColor(idx).first
                } else {
                    colorHex
                }
                flatten(child, id, idx, childInherited)
            }
        }
        flatten(root, parentId = null, orderIndex = 0, inheritedColor = null)
        TreeLayoutEngine.arrange(list, layout)
    }

    fun toDocument(): ParsedMindMapDocument = ParsedMindMapDocument(
        title = title,
        layout = layout,
        root = root,
        links = links,
        nodeCount = nodeCount,
        checklistCount = checklistCount,
        linkCount = links.size,
        maxDepth = computeMaxDepth(root),
    )

    private fun countNodes(node: ParsedMindNode): Int =
        1 + node.children.sumOf { countNodes(it) }

    private fun countChecklists(node: ParsedMindNode): Int =
        node.checklist.size + node.children.sumOf { countChecklists(it) }

    private fun computeMaxDepth(node: ParsedMindNode): Int =
        if (node.children.isEmpty()) 1 else 1 + node.children.maxOf { computeMaxDepth(it) }
}

object MindFlowTemplates {
    val all: List<MindFlowTemplate> by lazy {
        listOf(
            businessPlan(),
            dailyPlanner(),
            studyExamNotes(),
            eventProjectChecklist(),
            appFeatureRoadmap(),
            prosConsDecisionMaker(),
        )
    }

    private fun businessPlan() = MindFlowTemplate(
        id = "business_plan",
        title = "Business Plan",
        emoji = "🚀",
        category = "Strategy",
        description = "Market research, product value, marketing channels, budget & launch milestones.",
        layout = MapLayoutType.RADIAL,
        root = ParsedMindNode(
            tempId = "bp_root",
            text = "Business Plan",
            emoji = "🚀",
            note = "Core strategy connecting customer problem, solution, growth, and launch.",
            shape = NodeShape.PILL,
            colorHex = "#5B7CFA",
            tags = listOf("In Progress"),
            children = listOf(
                ParsedMindNode(
                    tempId = "bp_market",
                    text = "Market",
                    emoji = "🎯",
                    colorHex = "#0EA5E9",
                    note = "Who feels the problem most acutely and how big is the opportunity?",
                    tags = listOf("Done"),
                    children = listOf(
                        ParsedMindNode(
                            tempId = "bp_audience",
                            text = "Target Audience",
                            note = "Define ideal customer persona, habits, and pain points.",
                            checklist = listOf("Write primary persona", "Interview 5 potential users"),
                        ),
                        ParsedMindNode(
                            tempId = "bp_comp",
                            text = "Competitors",
                            note = "List top 3 alternatives and your unique edge.",
                        ),
                    ),
                ),
                ParsedMindNode(
                    tempId = "bp_product",
                    text = "Product",
                    emoji = "🛠️",
                    colorHex = "#10B981",
                    note = "Minimum lovable product solving one clear problem exceptionally well.",
                    tags = listOf("In Progress"),
                    children = listOf(
                        ParsedMindNode(
                            tempId = "bp_value",
                            text = "Value Proposition",
                            note = "One-sentence pitch explaining why customers switch.",
                        ),
                        ParsedMindNode(
                            tempId = "bp_mvp",
                            text = "Core MVP Scope",
                            tags = listOf("Urgent"),
                            checklist = listOf("List must-have features", "Cut nice-to-have items"),
                        ),
                    ),
                ),
                ParsedMindNode(
                    tempId = "bp_marketing",
                    text = "Marketing",
                    emoji = "📣",
                    colorHex = "#8B5CF6",
                    note = "Repeatable channels to acquire and retain early adopters.",
                    tags = listOf("Pending"),
                    children = listOf(
                        ParsedMindNode(
                            tempId = "bp_channels",
                            text = "Launch Channels",
                            checklist = listOf("Build landing page", "Prepare social posts", "Reach out to beta list"),
                        ),
                        ParsedMindNode(
                            tempId = "bp_pricing",
                            text = "Pricing Model",
                            note = "Decide between free tier, subscription, or one-time purchase.",
                        ),
                    ),
                ),
                ParsedMindNode(
                    tempId = "bp_budget",
                    text = "Budget & Launch",
                    emoji = "💰",
                    colorHex = "#F59E0B",
                    note = "Track startup costs, runway, and Go-Live date.",
                    tags = listOf("Pending"),
                    children = listOf(
                        ParsedMindNode(
                            tempId = "bp_costs",
                            text = "Monthly Costs",
                            checklist = listOf("Estimate tools & hosting", "Set marketing cap"),
                        ),
                        ParsedMindNode(
                            tempId = "bp_launch",
                            text = "Launch Day",
                            emoji = "🎉",
                            tags = listOf("Urgent"),
                            checklist = listOf("Final smoke test", "Send launch announcement"),
                        ),
                    ),
                ),
            ),
        ),
        links = listOf(
            ParsedMindLink(
                fromRef = "bp_value",
                toRef = "bp_channels",
                label = "Drives messaging",
                lineStyle = LinkLineStyle.DASHED,
                colorHex = "#A78BFA",
            ),
            ParsedMindLink(
                fromRef = "bp_mvp",
                toRef = "bp_launch",
                label = "Ready for",
                lineStyle = LinkLineStyle.SOLID,
                colorHex = "#10B981",
            ),
        ),
    )

    private fun dailyPlanner() = MindFlowTemplate(
        id = "daily_planner",
        title = "Daily Planner",
        emoji = "☀️",
        category = "Productivity",
        description = "Structure your morning, top 3 priorities, focused tasks, and evening reflection.",
        layout = MapLayoutType.TREE_RIGHT,
        root = ParsedMindNode(
            tempId = "dp_root",
            text = "Today's Plan",
            emoji = "☀️",
            note = "Keep focus sharp by finishing the Top 3 before afternoon check-ins.",
            shape = NodeShape.PILL,
            colorHex = "#5B7CFA",
            children = listOf(
                ParsedMindNode(
                    tempId = "dp_morning",
                    text = "Morning Routine",
                    emoji = "☕",
                    colorHex = "#F59E0B",
                    tags = listOf("Done"),
                    checklist = listOf("Hydrate & stretch", "Review calendar", "Set calm intention"),
                    checklistDoneFlags = listOf(true, true, false),
                ),
                ParsedMindNode(
                    tempId = "dp_top3",
                    text = "Top 3 Priorities",
                    emoji = "🎯",
                    colorHex = "#F43F5E",
                    note = "Non-negotiable outcomes that make today a win.",
                    tags = listOf("Urgent"),
                    children = listOf(
                        ParsedMindNode(
                            tempId = "dp_p1",
                            text = "Priority 1",
                            note = "Block 90 minutes of uninterrupted deep work.",
                            checklist = listOf("Complete core milestone"),
                        ),
                        ParsedMindNode(
                            tempId = "dp_p2",
                            text = "Priority 2",
                            checklist = listOf("Send key update"),
                        ),
                        ParsedMindNode(
                            tempId = "dp_p3",
                            text = "Priority 3",
                            checklist = listOf("Plan tomorrow's kickoff"),
                        ),
                    ),
                ),
                ParsedMindNode(
                    tempId = "dp_work",
                    text = "Work & Tasks",
                    emoji = "💼",
                    colorHex = "#0EA5E9",
                    tags = listOf("In Progress"),
                    children = listOf(
                        ParsedMindNode(
                            tempId = "dp_deep",
                            text = "Deep Work Block",
                            note = "Phone on Do Not Disturb.",
                        ),
                        ParsedMindNode(
                            tempId = "dp_admin",
                            text = "Messages & Admin",
                            checklist = listOf("Clear urgent inbox", "Quick follow-ups"),
                        ),
                    ),
                ),
                ParsedMindNode(
                    tempId = "dp_evening",
                    text = "Evening Review",
                    emoji = "🌙",
                    colorHex = "#8B5CF6",
                    tags = listOf("Pending"),
                    note = "Capture wins and carry forward only what still matters.",
                    checklist = listOf("Log 3 small wins", "Pick tomorrow's #1 priority", "Unplug 45 min before sleep"),
                ),
            ),
        ),
    )

    private fun studyExamNotes() = MindFlowTemplate(
        id = "study_exam",
        title = "Study & Exam Notes",
        emoji = "📚",
        category = "Learning",
        description = "Organize core concepts, definitions, practice drills, and spaced revision.",
        layout = MapLayoutType.ORG_CHART,
        root = ParsedMindNode(
            tempId = "se_root",
            text = "Exam Topic",
            emoji = "📚",
            note = "Master concepts actively instead of passively re-reading.",
            shape = NodeShape.PILL,
            colorHex = "#5B7CFA",
            children = listOf(
                ParsedMindNode(
                    tempId = "se_core",
                    text = "Core Concepts",
                    emoji = "🧠",
                    colorHex = "#0EA5E9",
                    tags = listOf("In Progress"),
                    children = listOf(
                        ParsedMindNode(tempId = "se_c1", text = "Main Framework", note = "Summarize in 2-3 own-word sentences."),
                        ParsedMindNode(tempId = "se_c2", text = "Cause & Effect", note = "Map how inputs change outputs."),
                    ),
                ),
                ParsedMindNode(
                    tempId = "se_defs",
                    text = "Key Definitions",
                    emoji = "📝",
                    colorHex = "#14B8A6",
                    tags = listOf("Pending"),
                    children = listOf(
                        ParsedMindNode(tempId = "se_d1", text = "Core Terms", checklist = listOf("Define term A", "Define term B", "Write contrast example")),
                        ParsedMindNode(tempId = "se_d2", text = "Formulas / Rules", note = "Keep units and edge cases highlighted."),
                    ),
                ),
                ParsedMindNode(
                    tempId = "se_practice",
                    text = "Practice Checklist",
                    emoji = "✅",
                    colorHex = "#10B981",
                    tags = listOf("Urgent"),
                    checklist = listOf("Solve past paper #1", "Review every wrong answer", "Timed 20-min quiz drill"),
                    checklistDoneFlags = listOf(true, false, false),
                ),
                ParsedMindNode(
                    tempId = "se_rev",
                    text = "Revision Plan",
                    emoji = "⏳",
                    colorHex = "#8B5CF6",
                    note = "Spaced repetition: Day 1, Day 3, Day 7.",
                    checklist = listOf("Day 1 active recall", "Day 3 flashcards", "Final evening summary"),
                ),
            ),
        ),
        links = listOf(
            ParsedMindLink(
                fromRef = "se_defs",
                toRef = "se_practice",
                label = "Test via",
                lineStyle = LinkLineStyle.DASHED,
                colorHex = "#10B981",
            ),
        ),
    )

    private fun eventProjectChecklist() = MindFlowTemplate(
        id = "event_checklist",
        title = "Event & Project Checklist",
        emoji = "🗓️",
        category = "Timeline",
        description = "Step-by-step timeline from planning & vendors through execution day and wrap-up.",
        layout = MapLayoutType.TIMELINE,
        root = ParsedMindNode(
            tempId = "ev_root",
            text = "Event Plan",
            emoji = "🗓️",
            note = "Timeline milestones from kickoff to post-event retrospective.",
            shape = NodeShape.PILL,
            colorHex = "#5B7CFA",
            children = listOf(
                ParsedMindNode(
                    tempId = "ev_plan",
                    text = "1. Planning",
                    emoji = "📋",
                    colorHex = "#0EA5E9",
                    tags = listOf("Done"),
                    checklist = listOf("Set goal & headcount", "Lock date & budget", "Create guest list"),
                    checklistDoneFlags = listOf(true, true, true),
                ),
                ParsedMindNode(
                    tempId = "ev_vendors",
                    text = "2. Vendors & Resources",
                    emoji = "📦",
                    colorHex = "#F59E0B",
                    tags = listOf("In Progress"),
                    children = listOf(
                        ParsedMindNode(
                            tempId = "ev_venue",
                            text = "Venue / Setup",
                            checklist = listOf("Confirm booking", "Check audio & lighting"),
                        ),
                        ParsedMindNode(
                            tempId = "ev_catering",
                            text = "Supplies & Food",
                            checklist = listOf("Finalize headcount", "Confirm delivery window"),
                        ),
                    ),
                ),
                ParsedMindNode(
                    tempId = "ev_exec",
                    text = "3. Execution Day",
                    emoji = "🎬",
                    colorHex = "#F43F5E",
                    tags = listOf("Urgent"),
                    note = "Share run-of-show sheet with all helpers 24 hours before.",
                    checklist = listOf("Doors open check", "Brief team roles", "Capture photos & notes"),
                ),
                ParsedMindNode(
                    tempId = "ev_wrap",
                    text = "4. Wrap-Up",
                    emoji = "🏁",
                    colorHex = "#10B981",
                    tags = listOf("Pending"),
                    checklist = listOf("Send thank-you messages", "Reconcile final expenses", "Write lessons learned"),
                ),
            ),
        ),
    )

    private fun appFeatureRoadmap() = MindFlowTemplate(
        id = "app_roadmap",
        title = "App Feature Roadmap",
        emoji = "🗺️",
        category = "Product",
        description = "Plan Core MVP, UI/UX polish, upcoming feature groups, and testing & release.",
        layout = MapLayoutType.TREE_RIGHT,
        root = ParsedMindNode(
            tempId = "rm_root",
            text = "App Roadmap",
            emoji = "🗺️",
            note = "Ship incrementally while keeping every release rock-solid and offline-safe.",
            shape = NodeShape.PILL,
            colorHex = "#5B7CFA",
            children = listOf(
                ParsedMindNode(
                    tempId = "rm_mvp",
                    text = "Core MVP",
                    emoji = "⚙️",
                    colorHex = "#10B981",
                    tags = listOf("Done"),
                    checklist = listOf("Local storage schema", "Core user flows", "Error & empty states"),
                    checklistDoneFlags = listOf(true, true, true),
                ),
                ParsedMindNode(
                    tempId = "rm_ux",
                    text = "UI / UX Polish",
                    emoji = "✨",
                    colorHex = "#8B5CF6",
                    tags = listOf("In Progress"),
                    children = listOf(
                        ParsedMindNode(tempId = "rm_theme", text = "Dark & Light Themes", tags = listOf("Done")),
                        ParsedMindNode(tempId = "rm_access", text = "Accessibility Pass", checklist = listOf("48dp touch targets", "Clear contrast", "Screen reader labels")),
                    ),
                ),
                ParsedMindNode(
                    tempId = "rm_next",
                    text = "Upcoming Groups",
                    emoji = "🧩",
                    colorHex = "#0EA5E9",
                    tags = listOf("Idea"),
                    children = listOf(
                        ParsedMindNode(tempId = "rm_import", text = "Import / Export", note = "JSON round-tripping and templates."),
                        ParsedMindNode(tempId = "rm_settings", text = "Power Settings", tags = listOf("Pending")),
                    ),
                ),
                ParsedMindNode(
                    tempId = "rm_release",
                    text = "Testing & Release",
                    emoji = "🚀",
                    colorHex = "#F97316",
                    tags = listOf("Pending"),
                    checklist = listOf("Run unit & migration tests", "Verify performance on large data", "Prepare release notes"),
                ),
            ),
        ),
        links = listOf(
            ParsedMindLink(
                fromRef = "rm_ux",
                toRef = "rm_release",
                label = "Blocks",
                lineStyle = LinkLineStyle.DASHED,
                colorHex = "#F97316",
            ),
        ),
    )

    private fun prosConsDecisionMaker() = MindFlowTemplate(
        id = "pros_cons",
        title = "Pros & Cons Decision Maker",
        emoji = "⚖️",
        category = "Thinking",
        description = "Weigh goals, upsides, downsides, risks, and commit to a confident final decision.",
        layout = MapLayoutType.RADIAL,
        root = ParsedMindNode(
            tempId = "pc_root",
            text = "Key Decision",
            emoji = "⚖️",
            note = "Separate facts from assumptions before picking your next move.",
            shape = NodeShape.PILL,
            colorHex = "#5B7CFA",
            children = listOf(
                ParsedMindNode(
                    tempId = "pc_goal",
                    text = "Goal",
                    emoji = "🎯",
                    colorHex = "#0EA5E9",
                    note = "State what success looks like in 6 months.",
                    checklist = listOf("Define success metric", "Set decision deadline"),
                ),
                ParsedMindNode(
                    tempId = "pc_pros",
                    text = "Pros",
                    emoji = "✅",
                    colorHex = "#10B981",
                    children = listOf(
                        ParsedMindNode(tempId = "pc_pro1", text = "High Upside", note = "Long-term benefits and growth."),
                        ParsedMindNode(tempId = "pc_pro2", text = "Momentum", note = "Builds directly on existing strengths."),
                    ),
                ),
                ParsedMindNode(
                    tempId = "pc_cons",
                    text = "Cons",
                    emoji = "⚠️",
                    colorHex = "#F59E0B",
                    children = listOf(
                        ParsedMindNode(tempId = "pc_con1", text = "Time Cost", note = "What gets delayed if you say yes?"),
                        ParsedMindNode(tempId = "pc_con2", text = "Upfront Effort", note = "Learning curve or resource strain."),
                    ),
                ),
                ParsedMindNode(
                    tempId = "pc_risks",
                    text = "Risks & Mitigations",
                    emoji = "🛡️",
                    colorHex = "#F43F5E",
                    tags = listOf("Urgent"),
                    checklist = listOf("Identify worst-case scenario", "Design a cheap reversible test"),
                ),
                ParsedMindNode(
                    tempId = "pc_final",
                    text = "Final Decision",
                    emoji = "🏁",
                    colorHex = "#8B5CF6",
                    tags = listOf("Pending"),
                    note = "Write the chosen option and exact first step.",
                    checklist = listOf("Confirm decision", "Schedule first action"),
                ),
            ),
        ),
        links = listOf(
            ParsedMindLink(
                fromRef = "pc_risks",
                toRef = "pc_final",
                label = "Informs",
                lineStyle = LinkLineStyle.DOTTED,
                colorHex = "#F43F5E",
            ),
        ),
    )
}
