package com.example.domain.templates

import com.example.data.local.LinkLineStyle
import com.example.data.local.NodePriority
import com.example.data.local.NodeShape
import com.example.domain.layout.MapLayoutType

internal object ProjectTemplates {

    val all: List<MindFlowTemplate> by lazy {
        listOf(
            productLaunchPlan(),
            okrPlanning(),
            raciMatrix(),
            sprintRetrospective(),
            meetingNotesDecisions(),
            eisenhowerMatrix(),
        )
    }

    private fun productLaunchPlan() = MindFlowTemplate(
        id = "project_product_launch",
        title = t("Product Launch Plan", "প্রোডাক্ট লঞ্চ পরিকল্পনা", "प्रोडक्ट लॉन्च प्लान"),
        emoji = "🚀",
        category = TemplateCategory.PROJECT,
        description = t(
            "Launch timeline with starter task progress & priorities.",
            "টাস্ক অগ্রগতি ও অগ্রাধিকারসহ সম্পূর্ণ লঞ্চ টাইমলাইন।",
            "टास्क प्रगति और प्राथमिकता के साथ लॉन्च टाइमलाइन।",
        ),
        layout = MapLayoutType.TIMELINE,
        root = node(
            id = "pl_root",
            en = "Product Launch Plan", bn = "প্রোডাক্ট লঞ্চ পরিকল্পনা", hi = "प्रोडक्ट लॉन्च प्लान",
            emoji = "🚀", colorHex = "#0EA5E9", shape = NodeShape.PILL,
            children = listOf(
                node("pl_aud", "Audience", "দর্শক / গ্রাহক", "लक्षित दर्शक", emoji = "🎯", colorHex = "#6366F1",
                    priority = NodePriority.HIGH, manualProgress = 100, isTaskDone = true,
                    children = listOf(
                        node("pl_aud1", "Ideal persona", "আদর্শ গ্রাহক প্রোফাইল", "आदर्श ग्राहक प्रोफ़ाइल", isTaskDone = true),
                        node("pl_aud2", "Beta waitlist", "বিটা ওয়েটলিস্ট", "बीटा वेटलिस्ट", isTaskDone = true),
                    )),
                node("pl_price", "Pricing", "মূল্য নির্ধারণ", "मूल्य निर्धारण", emoji = "💳", colorHex = "#10B981",
                    priority = NodePriority.HIGH, manualProgress = 75,
                    children = listOf(
                        node("pl_p1", "Tier structure", "প্যাকেজ কাঠামো", "प्लान स्तर"),
                        node("pl_p2", "Launch discount", "লঞ্চ ছাড়", "लॉन्च छूट"),
                    )),
                node("pl_ch", "Channels", "চ্যানেল", "प्रचार चैनल", emoji = "📣", colorHex = "#8B5CF6",
                    priority = NodePriority.MEDIUM, manualProgress = 50,
                    children = listOf(
                        node("pl_c1", "Landing page", "ল্যান্ডিং পেজ", "लैंडिंग पेज"),
                        node("pl_c2", "Social & email", "সোশ্যাল ও ইমেইল", "सोशल और ईमेल"),
                    )),
                node("pl_day", "Launch Day", "লঞ্চ দিবস", "लॉन्च दिवस", emoji = "🎉", colorHex = "#F43F5E",
                    priority = NodePriority.URGENT, manualProgress = 25,
                    checklist = listOf(
                        t("Final QA smoke test", "চূড়ান্ত QA পরীক্ষা", "अंतिम QA जांच"),
                        t("Publish release announcement", "ঘোষণা প্রকাশ করুন", "लॉन्च घोषणा प्रकाशित करें"),
                        t("Monitor live feedback", "লাইভ ফিডব্যাক দেখুন", "लाइव फीडबैक ट्रैक करें"),
                    )),
                node("pl_risk", "Risks", "ঝুঁকি", "जोखिम", emoji = "🛡️", colorHex = "#F59E0B",
                    priority = NodePriority.HIGH, manualProgress = 40,
                    children = listOf(node("pl_r1", "Fallback rollback", "বিকল্প রোলব্যাক", "रोलबैक योजना"))),
                node("pl_post", "Post-Launch", "লঞ্চ পরবর্তী", "लॉन्च के बाद", emoji = "📈", colorHex = "#14B8A6",
                    priority = NodePriority.LOW, manualProgress = 0,
                    children = listOf(node("pl_po1", "User interviews", "ব্যবহারকারীর মতামত", "यूज़र इंटरव्यू"))),
            ),
        ),
        links = listOf(
            TemplateLinkSpec(
                fromRef = "pl_risk",
                toRef = "pl_day",
                label = t("Mitigate before", "আগে সমাধান করুন", "पहले कम करें"),
                lineStyle = LinkLineStyle.DASHED,
                colorHex = "#F59E0B",
            ),
        ),
    )

    private fun okrPlanning() = MindFlowTemplate(
        id = "project_okr_planning",
        title = t("OKR Planning", "OKR পরিকল্পনা", "OKR प्लानिंग"),
        emoji = "🎯",
        category = TemplateCategory.PROJECT,
        description = t(
            "Align Objectives, measurable Key Results & Initiatives.",
            "উদ্দেশ্য, পরিমাপযোগ্য ফলাফল ও উদ্যোগগুলো সাজিয়ে নিন।",
            "उद्देश्य, मापने योग्य परिणाम और पहल को जोड़ें।",
        ),
        layout = MapLayoutType.ORG_CHART,
        root = node(
            id = "okr_root",
            en = "Objective", bn = "মূল উদ্দেশ্য (Objective)", hi = "मुख्य उद्देश्य (Objective)",
            emoji = "🎯", colorHex = "#0EA5E9", shape = NodeShape.PILL,
            children = listOf(
                node("okr_kr1", "Key Result 1", "মূল ফলাফল ১", "मुख्य परिणाम 1", emoji = "📊", colorHex = "#10B981",
                    priority = NodePriority.HIGH, manualProgress = 60,
                    children = listOf(
                        node("okr_i1a", "Initiative 1A", "উদ্যোগ ১ক", "पहल 1A"),
                        node("okr_i1b", "Initiative 1B", "উদ্যোগ ১খ", "पहल 1B"),
                    )),
                node("okr_kr2", "Key Result 2", "মূল ফলাফল ২", "मुख्य परिणाम 2", emoji = "📈", colorHex = "#8B5CF6",
                    priority = NodePriority.MEDIUM, manualProgress = 40,
                    children = listOf(
                        node("okr_i2a", "Initiative 2A", "উদ্যোগ ২ক", "पहल 2A"),
                        node("okr_i2b", "Initiative 2B", "উদ্যোগ ২খ", "पहल 2B"),
                    )),
                node("okr_kr3", "Key Result 3", "মূল ফলাফল ৩", "मुख्य परिणाम 3", emoji = "🏆", colorHex = "#F59E0B",
                    priority = NodePriority.MEDIUM, manualProgress = 20,
                    children = listOf(
                        node("okr_i3a", "Initiative 3A", "উদ্যোগ ৩ক", "पहल 3A"),
                    )),
            ),
        ),
    )

    private fun raciMatrix() = MindFlowTemplate(
        id = "project_raci_matrix",
        title = t("RACI Matrix", "RACI ম্যাট্রিক্স", "RACI मैट्रिक्स"),
        emoji = "👥",
        category = TemplateCategory.PROJECT,
        description = t(
            "Clarify who is Responsible, Accountable, Consulted & Informed.",
            "কে দায়িত্বশীল, জবাবদিহি, পরামর্শক ও অবহিত তা স্পষ্ট করুন।",
            "स्पष्ट करें कि कौन ज़िम्मेदार, जवाबदेह, सलाहकार और सूचित है।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "raci_root",
            en = "RACI Matrix", bn = "RACI ম্যাট্রিক্স", hi = "RACI मैट्रिक्स",
            emoji = "👥", colorHex = "#0EA5E9", shape = NodeShape.PILL,
            children = listOf(
                node("raci_r", "Responsible", "দায়িত্বশীল (R)", "ज़िम्मेदार (R)", emoji = "🛠️", colorHex = "#10B981",
                    children = listOf(node("raci_r1", "Executes the work", "কাজটি সম্পন্ন করে", "कार्य पूरा करता है"))),
                node("raci_a", "Accountable", "জবাবদিহি (A)", "जवाबदेह (A)", emoji = "👑", colorHex = "#6366F1",
                    children = listOf(node("raci_a1", "Final decision owner", "চূড়ান্ত সিদ্ধান্তদাতা", "अंतिम निर्णयकर्ता"))),
                node("raci_c", "Consulted", "পরামর্শকৃত (C)", "सलाहकार (C)", emoji = "💬", colorHex = "#F59E0B",
                    children = listOf(node("raci_c1", "Provides input", "মতামত ও পরামর্শ দেয়", "सलाह व इनपुट देता है"))),
                node("raci_i", "Informed", "অবহিত (I)", "सूचित (I)", emoji = "📣", colorHex = "#8B5CF6",
                    children = listOf(node("raci_i1", "Receives progress updates", "অগ্রগতির আপডেট পায়", "प्रगति अपडेट पाता है"))),
            ),
        ),
    )

    private fun sprintRetrospective() = MindFlowTemplate(
        id = "project_sprint_retro",
        title = t("Sprint Retrospective", "স্প্রিন্ট রেট্রোস্পেক্টিভ", "स्प्रिंट रेट्रोस्पेक्टिव"),
        emoji = "🔄",
        category = TemplateCategory.PROJECT,
        description = t(
            "Reflect on what to start, stop, continue & improve next.",
            "কী শুরু, বন্ধ ও চালিয়ে যেতে হবে তা নিয়ে দলের পর্যালোচনা।",
            "क्या शुरू, बंद और जारी रखना है — टीम समीक्षा।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "ret_root",
            en = "Sprint Retrospective", bn = "স্প্রিন্ট রেট্রোস্পেক্টিভ", hi = "स्प्रिंट रेट्रोस्पेक्टिव",
            emoji = "🔄", colorHex = "#0EA5E9", shape = NodeShape.PILL,
            children = listOf(
                node("ret_start", "Start Doing", "নতুন শুরু করব", "शुरू करें", emoji = "🟢", colorHex = "#10B981",
                    children = listOf(node("ret_s1", "New helpful habit", "নতুন কার্যকর অভ্যাস", "नई उपयोगी आदत"))),
                node("ret_stop", "Stop Doing", "বন্ধ করব", "बंद करें", emoji = "🔴", colorHex = "#F43F5E",
                    children = listOf(node("ret_st1", "Blocker / waste", "বাধা বা অপচয়", "रुकावट या दोहराव"))),
                node("ret_cont", "Continue Doing", "চালিয়ে যাব", "जारी रखें", emoji = "🔵", colorHex = "#0EA5E9",
                    children = listOf(node("ret_c1", "What went well", "যা ভালো কাজ করেছে", "जो अच्छा काम कर रहा है"))),
                node("ret_act", "Action Items", "পরবর্তী করণীয়", "एक्शन आइटम", emoji = "✅", colorHex = "#F59E0B",
                    priority = NodePriority.HIGH,
                    checklist = listOf(
                        t("Assign owner to top item", "মূল কাজে দায়িত্ব দিন", "मुख्य कार्य का मालिक तय करें"),
                        t("Review next sprint kickoff", "পরবর্তী স্প্রিন্টে পর্যালোচনা", "अगले स्प्रिंट में समीक्षा करें"),
                    )),
            ),
        ),
    )

    private fun meetingNotesDecisions() = MindFlowTemplate(
        id = "project_meeting_notes",
        title = t("Meeting Notes & Decisions", "মিটিং নোট ও সিদ্ধান্ত", "मीटिंग नोट्स और निर्णय"),
        emoji = "🗒️",
        category = TemplateCategory.PROJECT,
        description = t(
            "Capture agenda, notes, decisions, owners & open questions.",
            "আলোচ্যসূচি, মূল নোট, সিদ্ধান্ত, করণীয় ও প্রশ্ন লিপিবদ্ধ করুন।",
            "एजेंडा, नोट्स, निर्णय, कार्य और खुले प्रश्न दर्ज करें।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "mn_root",
            en = "Meeting Notes & Decisions", bn = "মিটিং নোট ও সিদ্ধান্ত", hi = "मीटिंग नोट्स और निर्णय",
            emoji = "🗒️", colorHex = "#0EA5E9", shape = NodeShape.PILL,
            children = listOf(
                node("mn_ag", "Agenda", "আলোচ্যসূচি", "एजेंडा", emoji = "📋", colorHex = "#6366F1",
                    children = listOf(node("mn_ag1", "Topic 1 • Topic 2", "বিষয় ১ • বিষয় ২", "विषय 1 • विषय 2"))),
                node("mn_notes", "Key Notes", "মূল নোট", "मुख्य नोट्स", emoji = "📝", colorHex = "#0EA5E9",
                    children = listOf(node("mn_n1", "Context & data points", "প্রেক্ষাপট ও তথ্য", "संदर्भ और मुख्य तथ्य"))),
                node("mn_dec", "Decisions", "সিদ্ধান্তসমূহ", "निर्णय", emoji = "⚖️", colorHex = "#10B981",
                    children = listOf(node("mn_d1", "Agreed path forward", "চূড়ান্ত সম্মত দিক", "सहमति वाला निर्णय"))),
                node("mn_act", "Action Items", "করণীয় কাজ", "एक्शन आइटम", emoji = "✅", colorHex = "#F43F5E",
                    priority = NodePriority.URGENT,
                    note = t(
                        "Tip: Set owner and due date in Task Tracking.",
                        "টিপস: টাস্ক ট্র্যাকিং থেকে শেষ তারিখ ও অগ্রাধিকার সেট করুন।",
                        "टिप: टास्क ट्रैकिंग से देय तिथि और प्राथमिकता सेट करें।",
                    ),
                    checklist = listOf(
                        t("Follow up with stakeholders", "সংশ্লিষ্টদের আপডেট দিন", "स्टेकहोल्डर्स को अपडेट भेजें"),
                        t("Share meeting summary", "মিটিং সারসংক্ষেপ পাঠান", "मीटिंग सारांश साझा करें"),
                    )),
                node("mn_q", "Open Questions", "অমীমাংসিত প্রশ্ন", "खुले प्रश्न", emoji = "❓", colorHex = "#F59E0B"),
            ),
        ),
    )

    private fun eisenhowerMatrix() = MindFlowTemplate(
        id = "project_eisenhower_matrix",
        title = t("Eisenhower Matrix", "আইজেনহাওয়ার ম্যাট্রিক্স", "आइजनहावर मैट्रिक्स"),
        emoji = "⚖️",
        category = TemplateCategory.PROJECT,
        description = t(
            "Prioritize tasks by urgency and long-term importance.",
            "জরুরিতা ও গুরুত্ব অনুযায়ী কাজগুলো ৪ ভাগে অগ্রাধিকার দিন।",
            "तात्कालिकता और महत्व के आधार पर कार्यों को प्राथमिकता दें।",
        ),
        layout = MapLayoutType.MATRIX,
        root = node(
            id = "eisen_root",
            en = "Eisenhower Matrix", bn = "আইজেনহাওয়ার ম্যাট্রিক্স", hi = "आइजनहावर मैट्रिक्स",
            emoji = "⚖️", colorHex = "#0EA5E9", shape = NodeShape.PILL,
            children = listOf(
                node("eisen_do", "Do (Urgent & Important)", "এখনই করুন (জরুরি ও গুরুত্বপূর্ণ)", "तुरंत करें (ज़रूरी और महत्वपूर्ण)",
                    emoji = "🔥", colorHex = "#F43F5E", priority = NodePriority.URGENT,
                    children = listOf(node("eisen_d1", "Deadlines & crises", "ডেডলাইন ও জরুরি কাজ", "डेडलाइन और संकट"))),
                node("eisen_sch", "Schedule (Important)", "সময়ে নির্ধারণ (গুরুত্বপূর্ণ)", "शेड्यूल करें (महत्वपूर्ण)",
                    emoji = "📅", colorHex = "#10B981", priority = NodePriority.HIGH,
                    children = listOf(node("eisen_s1", "Deep work & growth", "গভীর কাজ ও উন্নতি", "गहन कार्य और विकास"))),
                node("eisen_del", "Delegate (Urgent)", "অন্যকে দিন (জরুরি)", "सौंप दें (ज़रूरी)",
                    emoji = "🤝", colorHex = "#F59E0B", priority = NodePriority.MEDIUM,
                    children = listOf(node("eisen_de1", "Routine requests", "রুটিন অনুরোধ", "सामान्य अनुरोध"))),
                node("eisen_drop", "Drop (Neither)", "বাদ দিন (কোনোটিই নয়)", "हटा दें (कोई नहीं)",
                    emoji = "🗑️", colorHex = "#64748B", priority = NodePriority.LOW,
                    children = listOf(node("eisen_dr1", "Low-value distractions", "অপ্রয়োজনীয় বিভ্রান্তি", "कम महत्व के कार्य"))),
            ),
        ),
    )
}
