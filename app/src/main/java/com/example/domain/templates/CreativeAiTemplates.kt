package com.example.domain.templates

import com.example.data.local.NodeGroupStyle
import com.example.data.local.NodeGroupType
import com.example.data.local.NodePriority
import com.example.data.local.NodeShape
import com.example.domain.layout.MapLayoutType

internal object CreativeAiTemplates {

    val all: List<MindFlowTemplate> by lazy {
        listOf(
            threeActStoryStructure(),
            herosJourney(),
            contentCalendar(),
            aiWorkflowPrompts(),
        )
    }

    private fun threeActStoryStructure() = MindFlowTemplate(
        id = "creative_three_act",
        title = t("Three-Act Story Structure", "তিন-অঙ্কের গল্পের কাঠামো", "तीन-अंक कहानी संरचना"),
        emoji = "🎬",
        category = TemplateCategory.CREATIVE_AI,
        description = t(
            "Plot Setup, Confrontation & Resolution with starter arcs.",
            "সূচনা, দ্বন্দ্ব ও সমাধান—তিন অঙ্কে গল্পের প্লট সাজান।",
            "शुरुआत, संघर्ष और समाधान के तीन अंकों में कहानी बनाएं।",
        ),
        layout = MapLayoutType.TIMELINE,
        root = node(
            id = "act_root",
            en = "Three-Act Story", bn = "তিন-অঙ্কের গল্প", hi = "तीन-अंक कहानी",
            emoji = "🎬", colorHex = "#8B5CF6", shape = NodeShape.PILL,
            children = listOf(
                node("act_1", "Act I: Setup", "অঙ্ক ১: সূচনা", "अंक 1: शुरुआत", emoji = "🌅", colorHex = "#0EA5E9",
                    children = listOf(
                        node("act_1a", "Setup", "প্রেক্ষাপট", "परिचय"),
                        node("act_1b", "Inciting Incident", "উদ্দীপক ঘটনা", "प्रमुख मोड़"),
                        node("act_1c", "Plot Point I", "প্লট পয়েন্ট ১", "प्लॉट पॉइंट 1"),
                    )),
                node("act_2", "Act II: Confrontation", "অঙ্ক ২: দ্বন্দ্ব", "अंक 2: संघर्ष", emoji = "⚡", colorHex = "#F59E0B",
                    children = listOf(
                        node("act_2a", "Obstacles", "বাধা ও পরীক্ষা", "बाधाएँ"),
                        node("act_2b", "Midpoint", "মধ্যবিন্দু", "मध्य बिंदु"),
                        node("act_2c", "Plot Point II", "প্লট পয়েন্ট ২", "प्लॉट पॉइंट 2"),
                    )),
                node("act_3", "Act III: Resolution", "অঙ্ক ৩: সমাধান", "अंक 3: समाधान", emoji = "🏁", colorHex = "#10B981",
                    children = listOf(
                        node("act_3a", "Climax", "চূড়ান্ত মুহূর্ত (Climax)", "चरम बिंदु (Climax)"),
                        node("act_3b", "Falling Action", "পরবর্তী পরিণতি", "उतार"),
                        node("act_3c", "Resolution", "উপসংহার", "समाधान"),
                    )),
            ),
        ),
        groups = listOf(
            TemplateGroupSpec(
                type = NodeGroupType.SUMMARY,
                memberTempIds = listOf("act_1", "act_2", "act_3"),
                label = t("Core Story Arc", "মূল গল্পের ধারা", "मुख्य कहानी आर्क"),
                colorHex = "#8B5CF6",
                style = NodeGroupStyle.BRACE,
            ),
        ),
    )

    private fun herosJourney() = MindFlowTemplate(
        id = "creative_heros_journey",
        title = t("The Hero's Journey", "নায়কের যাত্রা (Hero's Journey)", "हीरो की यात्रा"),
        emoji = "⚔️",
        category = TemplateCategory.CREATIVE_AI,
        description = t(
            "Classic 12-stage mythic narrative structure for fiction.",
            "কল্পকাহিনি লেখার জন্য ১২ ধাপের ক্লাসিক আখ্যান কাঠামো।",
            "कथा लेखन के लिए 12 चरणों की क्लासिक कहानी संरचना।",
        ),
        layout = MapLayoutType.TIMELINE,
        root = node(
            id = "hj_root",
            en = "The Hero's Journey", bn = "নায়কের যাত্রা", hi = "हीरो की यात्रा",
            emoji = "⚔️", colorHex = "#8B5CF6", shape = NodeShape.PILL,
            children = listOf(
                node("hj_1", "Ordinary World", "সাধারণ জগৎ", "सामान्य दुनिया", colorHex = "#6366F1"),
                node("hj_2", "Call to Adventure", "অভিযানের ডাক", "रोमांच का बुलावा", colorHex = "#0EA5E9"),
                node("hj_3", "Refusal", "প্রত্যাখ্যান", "अस्वीकार", colorHex = "#64748B"),
                node("hj_4", "Mentor", "গুরু / পথপ্রদর্শক", "मार्गदर्शक", colorHex = "#14B8A6"),
                node("hj_5", "Crossing Threshold", "সীমানা পার হওয়া", "सीमा पार करना", colorHex = "#10B981"),
                node("hj_6", "Tests & Allies", "পরীক্ষা ও মিত্র", "परीक्षा और सहयोगी", colorHex = "#22C55E"),
                node("hj_7", "Approach", "গুহার কাছাকাছি", "समीप पहुंचना", colorHex = "#EAB308"),
                node("hj_8", "Ordeal", "কঠিনতম পরীক্ষা", "सबसे कठिन परीक्षा", colorHex = "#F43F5E"),
                node("hj_9", "Reward", "পুরস্কার", "पुरस्कार", colorHex = "#F59E0B"),
                node("hj_10", "Road Back", "ফেরার পথ", "वापसी की राह", colorHex = "#EC4899"),
                node("hj_11", "Resurrection", "পুনরুত্থান", "पुनर्जागरण", colorHex = "#8B5CF6"),
                node("hj_12", "Return with Elixir", "অভিজ্ঞতা নিয়ে ফেরা", "अमृत लेकर वापसी", colorHex = "#3B82F6"),
            ),
        ),
    )

    private fun contentCalendar() = MindFlowTemplate(
        id = "creative_content_calendar",
        title = t("Content Calendar", "কন্টেন্ট ক্যালেন্ডার", "कंटेंट कैलेंडर"),
        emoji = "🗓️",
        category = TemplateCategory.CREATIVE_AI,
        description = t(
            "Plan pillars, multi-channel formats, schedule & repurposing.",
            "কন্টেন্ট স্তম্ভ, ফরম্যাট, সময়সূচি ও পুনর্ব্যবহারের পরিকল্পনা।",
            "कंटेंट स्तंभ, फ़ॉर्मेट, शेड्यूल और रिपर्पज़िंग प्लान।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "cc_root",
            en = "Content Calendar", bn = "কন্টেন্ট ক্যালেন্ডার", hi = "कंटेंट कैलेंडर",
            emoji = "🗓️", colorHex = "#8B5CF6", shape = NodeShape.PILL,
            children = listOf(
                node("cc_pil", "Content Pillars", "কন্টেন্ট স্তম্ভ", "कंटेंट स्तंभ", emoji = "🏛️", colorHex = "#6366F1"),
                node("cc_fmt", "Formats", "ফরম্যাটসমূহ", "फ़ॉर्मेट", emoji = "🎨", colorHex = "#0EA5E9",
                    children = listOf(
                        node("cc_f1", "Blog", "ব্লগ", "ब्लॉग"),
                        node("cc_f2", "YouTube", "ইউটিউব", "यूट्यूब"),
                        node("cc_f3", "Podcast", "পডকাস্ট", "पॉडकास्ट"),
                        node("cc_f4", "Infographic", "ইনফোগ্রাফিক", "इन्फ़ोग्राफ़िक"),
                        node("cc_f5", "Email", "ইমেইল", "ईमेल"),
                        node("cc_f6", "Social", "সোশ্যাল মিডিয়া", "सोशल मीडिया"),
                    )),
                node("cc_sch", "Publishing Schedule", "প্রকাশনার সময়সূচি", "प्रकाशन शेड्यूल", emoji = "📅", colorHex = "#10B981",
                    priority = NodePriority.MEDIUM),
                node("cc_rep", "Repurposing Flow", "পুনর্ব্যবহারের ধাপ", "रिपर्पज़िंग फ़्लो", emoji = "♻️", colorHex = "#F59E0B"),
            ),
        ),
    )

    private fun aiWorkflowPrompts() = MindFlowTemplate(
        id = "creative_ai_workflow",
        title = t("AI Workflow & Prompts", "AI ওয়ার্কফ্লো ও প্রম্পট", "AI वर्कफ़्लो और प्रॉम्प्ट्स"),
        emoji = "🤖",
        category = TemplateCategory.CREATIVE_AI,
        description = t(
            "Design repeatable AI pipelines, context & prompt libraries.",
            "পুনরাবৃত্ত AI পাইপলাইন, ইনপুট ও প্রম্পট লাইব্রেরি সাজান।",
            "दोहराए जाने वाले AI वर्कफ़्लो और प्रॉम्प्ट लाइब्रेरी बनाएं।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "ai_root",
            en = "AI Workflow & Prompts", bn = "AI ওয়ার্কফ্লো ও প্রম্পট", hi = "AI वर्कफ़्लो और प्रॉम्प्ट्स",
            emoji = "🤖", colorHex = "#8B5CF6", shape = NodeShape.PILL,
            children = listOf(
                node("ai_goal", "Use Case / Goal", "ব্যবহারের ক্ষেত্র / লক্ষ্য", "उपयोग / लक्ष्य", emoji = "🎯", colorHex = "#6366F1"),
                node("ai_ctx", "Input Context", "ইনপুট তথ্য ও প্রসঙ্গ", "इनपुट संदर्भ", emoji = "📥", colorHex = "#0EA5E9"),
                node("ai_lib", "Prompt Library", "প্রম্পট লাইব্রেরি", "प्रॉम्प्ट लाइब्रेरी", emoji = "💬", colorHex = "#8B5CF6",
                    checklist = listOf(
                        t("System / role prompt", "সিস্টেম বা ভূমিকা প্রম্পট", "सिस्टम / भूमिका प्रॉम्प्ट"),
                        t("Few-shot examples", "উদাহরণসহ প্রম্পট", "उदाहरण सहित प्रॉम्प्ट"),
                    )),
                node("ai_tools", "Tools & Models", "টুলস ও মডেল", "टूल्स और मॉडल", emoji = "🧰", colorHex = "#14B8A6"),
                node("ai_rev", "Output Review", "ফলাফল যাচাই", "आउटपुट समीक्षा", emoji = "🔍", colorHex = "#F59E0B",
                    priority = NodePriority.HIGH),
                node("ai_auto", "Automation Steps", "অটোমেশন ধাপ", "ऑटोमेशन चरण", emoji = "⚡", colorHex = "#10B981"),
            ),
        ),
    )
}
