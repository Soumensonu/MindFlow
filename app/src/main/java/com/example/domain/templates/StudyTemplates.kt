package com.example.domain.templates

import com.example.data.local.LinkLineStyle
import com.example.data.local.NodePriority
import com.example.data.local.NodeShape
import com.example.domain.layout.MapLayoutType

internal object StudyTemplates {

    val all: List<MindFlowTemplate> by lazy {
        listOf(
            cornellNotes(),
            conceptMap(),
            bookReadingNotes(),
            examRevisionPlan(),
        )
    }

    private fun cornellNotes() = MindFlowTemplate(
        id = "study_cornell_notes",
        title = t("Cornell Notes", "কর্নেল নোটস", "कॉर्नेल नोट्स"),
        emoji = "📓",
        category = TemplateCategory.STUDY,
        description = t(
            "Active recall layout: Topic, Cues, Notes & Summary.",
            "সক্রিয় স্মরণ পদ্ধতি: বিষয়, সূত্র, নোট ও সারসংক্ষেপ।",
            "सक्रिय स्मरण संरचना: विषय, संकेत, नोट्स और सारांश।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "cn_root",
            en = "Cornell Notes", bn = "কর্নেল নোটস", hi = "कॉर्नेल नोट्स",
            emoji = "📓", colorHex = "#10B981", shape = NodeShape.PILL,
            children = listOf(
                node("cn_topic", "Topic", "বিষয় / অধ্যায়", "विषय", emoji = "📌", colorHex = "#6366F1"),
                node("cn_cues", "Cues / Questions", "সূত্র ও প্রশ্ন", "संकेत / प्रश्न", emoji = "❓", colorHex = "#F59E0B",
                    children = listOf(
                        node("cn_q1", "Key question 1", "মূল প্রশ্ন ১", "मुख्य प्रश्न 1"),
                        node("cn_q2", "Key term recall", "মূল পরিভাষা", "मुख्य शब्द स्मरण"),
                    )),
                node("cn_notes", "Notes / Examples", "নোট ও উদাহরণ", "नोट्स / उदाहरण", emoji = "📝", colorHex = "#0EA5E9",
                    children = listOf(
                        node("cn_n1", "Core idea", "মূল ধারণা", "मुख्य विचार"),
                        node("cn_n2", "Worked example", "উদাহরণ", "उदाहरण"),
                    )),
                node("cn_sum", "Summary", "সারসংক্ষেপ", "सारांश", emoji = "✨", colorHex = "#10B981"),
            ),
        ),
        links = listOf(
            TemplateLinkSpec(
                fromRef = "cn_cues",
                toRef = "cn_sum",
                label = t("Verify recall", "স্মরণ যাচাই", "याद जाँचें"),
                lineStyle = LinkLineStyle.DASHED,
                colorHex = "#10B981",
            ),
        ),
    )

    private fun conceptMap() = MindFlowTemplate(
        id = "study_concept_map",
        title = t("Concept Map", "কনসেপ্ট ম্যাপ", "कॉन्सेप्ट मैप"),
        emoji = "🧠",
        category = TemplateCategory.STUDY,
        description = t(
            "Link definitions, causes, components & related ideas.",
            "সংজ্ঞা, কারণ, উপাদান ও সম্পর্কিত বিষয়গুলো যুক্ত করুন।",
            "परिभाषा, कारण, घटक और संबंधित विषय जोड़ें।",
        ),
        layout = MapLayoutType.RADIAL,
        root = node(
            id = "cm_root",
            en = "Core Concept", bn = "মূল ধারণা", hi = "मुख्य अवधारणा",
            emoji = "🧠", colorHex = "#10B981", shape = NodeShape.PILL,
            children = listOf(
                node("cm_def", "Definitions", "সংজ্ঞা", "परिभाषाएँ", emoji = "📖", colorHex = "#6366F1"),
                node("cm_cause", "Causes / Effects", "কারণ ও ফলাফল", "कारण और प्रभाव", emoji = "⚡", colorHex = "#F59E0B"),
                node("cm_comp", "Components", "উপাদানসমূহ", "घटक", emoji = "🧩", colorHex = "#0EA5E9"),
                node("cm_ex", "Examples", "উদাহরণ", "उदाहरण", emoji = "💡", colorHex = "#14B8A6"),
                node("cm_rel", "Related Topics", "সম্পর্কিত বিষয়", "संबंधित विषय", emoji = "🔗", colorHex = "#8B5CF6"),
            ),
        ),
    )

    private fun bookReadingNotes() = MindFlowTemplate(
        id = "study_book_notes",
        title = t("Book / Reading Notes", "বই ও পড়ার নোট", "किताब / पठन नोट्स"),
        emoji = "📚",
        category = TemplateCategory.STUDY,
        description = t(
            "Summarize key takeaways, quotes, reflections & questions.",
            "মূল শিক্ষা, উদ্ধৃতি, নিজের ভাবনা ও প্রশ্ন গুছিয়ে রাখুন।",
            "मुख्य सीख, उद्धरण, विचार और प्रश्न सहेजें।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "bk_root",
            en = "Book / Reading Notes", bn = "বই ও পড়ার নোট", hi = "किताब / पठन नोट्स",
            emoji = "📚", colorHex = "#10B981", shape = NodeShape.PILL,
            children = listOf(
                node("bk_auth", "Author & Source", "লেখক ও উৎস", "लेखक और स्रोत", emoji = "✍️", colorHex = "#6366F1"),
                node("bk_purp", "Core Purpose", "মূল উদ্দেশ্য", "मुख्य उद्देश्य", emoji = "🎯", colorHex = "#0EA5E9"),
                node("bk_take", "Key Takeaways", "মূল শিক্ষা", "मुख्य सीख", emoji = "💎", colorHex = "#10B981",
                    children = listOf(
                        node("bk_t1", "Takeaway 1", "শিক্ষা ১", "सीख 1"),
                        node("bk_t2", "Takeaway 2", "শিক্ষা ২", "सीख 2"),
                    )),
                node("bk_quote", "Evidence / Quotes", "প্রমাণ ও উদ্ধৃতি", "प्रमाण / उद्धरण", emoji = "💬", colorHex = "#F59E0B"),
                node("bk_ref", "My Reflections", "আমার ভাবনা", "मेरे विचार", emoji = "🪞", colorHex = "#EC4899"),
                node("bk_q", "Questions", "প্রশ্নসমূহ", "प्रश्न", emoji = "❓", colorHex = "#8B5CF6"),
            ),
        ),
    )

    private fun examRevisionPlan() = MindFlowTemplate(
        id = "study_exam_revision",
        title = t("Exam Revision Plan", "পরীক্ষার প্রস্তুতি ও রিভিশন", "परीक्षा रिवीज़न प्लान"),
        emoji = "🎓",
        category = TemplateCategory.STUDY,
        description = t(
            "Track syllabus, formulas, practice papers & weekly revision.",
            "সিলেবাস, সূত্র, অনুশীলন পত্র ও সাপ্তাহিক রিভিশন ট্র্যাক করুন।",
            "सिलेबस, सूत्र, अभ्यास प्रश्नपत्र और साप्ताहिक रिवीज़न ट्रैक करें।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "ex_root",
            en = "Exam Revision Plan", bn = "পরীক্ষার প্রস্তুতি ও রিভিশন", hi = "परीक्षा रिवीज़न प्लान",
            emoji = "🎓", colorHex = "#10B981", shape = NodeShape.PILL,
            children = listOf(
                node("ex_syl", "Syllabus Overview", "সিলেবাস পরিচিতি", "सिलेबस अवलोकन", emoji = "📋", colorHex = "#6366F1",
                    priority = NodePriority.HIGH, manualProgress = 100, isTaskDone = true,
                    checklist = listOf(
                        t("List all chapters", "সব অধ্যায় তালিকাভুক্ত করুন", "सभी अध्याय लिखें"),
                        t("Mark high-weight topics", "গুরুত্বপূর্ণ বিষয় চিহ্নিত করুন", "महत्वपूर्ण विषय चिह्नित करें"),
                    ),
                    checklistDoneFlags = listOf(true, true)),
                node("ex_form", "Essential Formulas", "গুরুত্বপূর্ণ সূত্র", "आवश्यक सूत्र", emoji = "📐", colorHex = "#0EA5E9",
                    priority = NodePriority.HIGH, manualProgress = 60,
                    checklist = listOf(
                        t("Create formula sheet", "সূত্রের তালিকা তৈরি করুন", "सूत्र शीट बनाएं"),
                        t("Verify units & edge cases", "একক ও ব্যতিক্রম যাচাই করুন", "इकाइयाँ जाँचें"),
                    ),
                    checklistDoneFlags = listOf(true, false)),
                node("ex_key", "Key Concepts", "মূল ধারণা", "मुख्य अवधारणाएँ", emoji = "🧠", colorHex = "#10B981",
                    priority = NodePriority.MEDIUM, manualProgress = 50),
                node("ex_prac", "Practice Papers", "অনুশীলন প্রশ্নপত্র", "अभ्यास प्रश्नपत्र", emoji = "✅", colorHex = "#F43F5E",
                    priority = NodePriority.URGENT, manualProgress = 25,
                    checklist = listOf(
                        t("Solve past paper 1", "বিগত প্রশ্নপত্র ১ সমাধান", "पिछला पेपर 1 हल करें"),
                        t("Review mistakes", "ভুলগুলো পর্যালোচনা করুন", "गलतियाँ दोहराएं"),
                    ),
                    checklistDoneFlags = listOf(false, false)),
                node("ex_week", "Weekly Revision", "সাপ্তাহিক রিভিশন", "साप्ताहिक रिवीज़न", emoji = "⏳", colorHex = "#8B5CF6",
                    priority = NodePriority.MEDIUM, manualProgress = 0),
            ),
        ),
    )
}
