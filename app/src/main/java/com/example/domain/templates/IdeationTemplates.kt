package com.example.domain.templates

import com.example.data.local.NodePriority
import com.example.data.local.NodeShape
import com.example.domain.layout.MapLayoutType

internal object IdeationTemplates {

    val all: List<MindFlowTemplate> by lazy {
        listOf(
            sixThinkingHats(),
            scamper(),
            fiveWhys(),
            fishboneDiagram(),
            starbursting(),
        )
    }

    private fun sixThinkingHats() = MindFlowTemplate(
        id = "ideation_six_hats",
        title = t("Six Thinking Hats", "ছয় চিন্তার টুপি", "सिक्स थिंकिंग हैट्स"),
        emoji = "🎩",
        category = TemplateCategory.IDEATION,
        description = t(
            "Inspect any decision from 6 balanced thinking lenses.",
            "যেকোনো সিদ্ধান্তকে ৬টি ভিন্ন দৃষ্টিকোণ থেকে বিশ্লেষণ করুন।",
            "किसी भी निर्णय को 6 संतुलित दृष्टिकोणों से परखें।",
        ),
        layout = MapLayoutType.RADIAL,
        root = node(
            id = "hats_root",
            en = "Six Thinking Hats", bn = "ছয় চিন্তার টুপি", hi = "सिक्स थिंकिंग हैट्स",
            emoji = "🎩", colorHex = "#F59E0B", shape = NodeShape.PILL,
            children = listOf(
                node("hat_w", "White (Facts)", "সাদা (তথ্য ও উপাত্ত)", "सफ़ेद (तथ्य)", emoji = "⚪", colorHex = "#64748B"),
                node("hat_r", "Red (Feelings)", "লাল (অনুভূতি)", "लाल (भावनाएँ)", emoji = "🔴", colorHex = "#EF4444"),
                node("hat_bk", "Black (Risks)", "কালো (ঝুঁকি ও সতর্কতা)", "काला (जोखिम)", emoji = "⚫", colorHex = "#334155"),
                node("hat_y", "Yellow (Benefits)", "হলুদ (সুবিধা ও আশা)", "पीला (लाभ)", emoji = "🟡", colorHex = "#EAB308"),
                node("hat_g", "Green (Creativity)", "সবুজ (সৃজনশীলতা)", "हरा (रचनात्मकता)", emoji = "🟢", colorHex = "#10B981"),
                node("hat_bl", "Blue (Process)", "নীল (প্রক্রিয়া ও সারসংক্ষেপ)", "नीला (प्रक्रिया)", emoji = "🔵", colorHex = "#3B82F6"),
            ),
        ),
    )

    private fun scamper() = MindFlowTemplate(
        id = "ideation_scamper",
        title = t("SCAMPER", "SCAMPER", "SCAMPER"),
        emoji = "💡",
        category = TemplateCategory.IDEATION,
        description = t(
            "Spark product innovation using 7 creative prompts.",
            "৭টি সৃজনশীল প্রশ্নে নতুন আইডিয়া ও উদ্ভাবন তৈরি করুন।",
            "7 रचनात्मक संकेतों से नए आइडिया और नवाचार खोजें।",
        ),
        layout = MapLayoutType.RADIAL,
        root = node(
            id = "sc_root",
            en = "SCAMPER", bn = "SCAMPER", hi = "SCAMPER",
            emoji = "💡", colorHex = "#F59E0B", shape = NodeShape.PILL,
            children = listOf(
                node("sc_s", "Substitute", "বদলে দিন (Substitute)", "बदलें (Substitute)", emoji = "🔁", colorHex = "#6366F1"),
                node("sc_c", "Combine", "একত্র করুন (Combine)", "जोड़ें (Combine)", emoji = "🔗", colorHex = "#0EA5E9"),
                node("sc_a", "Adapt", "মানিয়ে নিন (Adapt)", "अनुकूलित करें (Adapt)", emoji = "🧩", colorHex = "#10B981"),
                node("sc_m", "Modify", "পরিবর্তন করুন (Modify)", "संशोधित करें (Modify)", emoji = "✨", colorHex = "#F59E0B"),
                node("sc_p", "Put to Another Use", "অন্য কাজে ব্যবহার", "अन्य उपयोग", emoji = "♻️", colorHex = "#14B8A6"),
                node("sc_e", "Eliminate", "বাদ দিন (Eliminate)", "हटा दें (Eliminate)", emoji = "✂️", colorHex = "#F43F5E"),
                node("sc_r", "Reverse", "উল্টে ভাবুন (Reverse)", "उलट दें (Reverse)", emoji = "🔄", colorHex = "#8B5CF6"),
            ),
        ),
    )

    private fun fiveWhys() = MindFlowTemplate(
        id = "ideation_five_whys",
        title = t("5 Whys (Root Cause)", "৫ কেন (মূল কারণ)", "5 क्यों (मूल कारण)"),
        emoji = "🔍",
        category = TemplateCategory.IDEATION,
        description = t(
            "Drill past symptoms down to the true root cause & fix.",
            "উপসর্গ পেরিয়ে সমস্যার আসল কারণ ও সমাধান খুঁজে বের করুন।",
            "लक्षणों से आगे बढ़कर असली कारण और समाधान खोजें।",
        ),
        layout = MapLayoutType.TIMELINE,
        root = node(
            id = "w_prob",
            en = "Problem Statement", bn = "সমস্যার বিবরণ", hi = "समस्या विवरण",
            emoji = "⚠️", colorHex = "#F43F5E", shape = NodeShape.PILL, priority = NodePriority.HIGH,
            children = listOf(
                node("w_1", "Why 1", "কেন ১?", "क्यों 1?", colorHex = "#F59E0B",
                    children = listOf(
                        node("w_2", "Why 2", "কেন ২?", "क्यों 2?", colorHex = "#EAB308",
                            children = listOf(
                                node("w_3", "Why 3", "কেন ৩?", "क्यों 3?", colorHex = "#0EA5E9",
                                    children = listOf(
                                        node("w_4", "Why 4", "কেন ৪?", "क्यों 4?", colorHex = "#6366F1",
                                            children = listOf(
                                                node("w_5", "Why 5 (Root Cause)", "কেন ৫ (মূল কারণ)", "क्यों 5 (मूल कारण)", colorHex = "#8B5CF6",
                                                    children = listOf(
                                                        node("w_fix", "Fix", "স্থায়ী সমাধান", "स्थायी समाधान", emoji = "✅", colorHex = "#10B981"),
                                                    )),
                                            )),
                                    )),
                            )),
                    )),
            ),
        ),
    )

    private fun fishboneDiagram() = MindFlowTemplate(
        id = "ideation_fishbone",
        title = t("Fishbone / Ishikawa Diagram", "ফিশবোন / ইশিকাওয়া ডায়াগ্রাম", "फिशबोन / इशिकावा आरेख"),
        emoji = "🐟",
        category = TemplateCategory.IDEATION,
        description = t(
            "Group root causes into 6 classic Ishikawa categories.",
            "৬টি ক্লাসিক বিভাগে সমস্যার মূল কারণগুলো সাজান।",
            "समस्या के कारणों को 6 क्लासिक श्रेणियों में व्यवस्थित करें।",
        ),
        layout = MapLayoutType.FISHBONE,
        root = node(
            id = "fb_head",
            en = "Effect (Head)", bn = "মূল সমস্যা (Effect)", hi = "मुख्य प्रभाव (Effect)",
            emoji = "🐟", colorHex = "#F43F5E", shape = NodeShape.PILL,
            children = listOf(
                node("fb_ppl", "People", "মানুষ / দল", "लोग", emoji = "👥", colorHex = "#6366F1",
                    children = listOf(node("fb_ppl1", "Training & roles", "প্রশিক্ষণ ও ভূমিকা", "प्रशिक्षण और भूमिका"))),
                node("fb_proc", "Process", "প্রক্রিয়া", "प्रक्रिया", emoji = "🔄", colorHex = "#0EA5E9",
                    children = listOf(node("fb_proc1", "Handoff steps", "হ্যান্ডঅফ ধাপ", "हैंडऑफ़ चरण"))),
                node("fb_meth", "Methods", "পদ্ধতি", "विधि", emoji = "📐", colorHex = "#10B981",
                    children = listOf(node("fb_meth1", "Standards & rules", "মানদণ্ড ও নিয়ম", "मानक और नियम"))),
                node("fb_eq", "Equipment", "যন্ত্রপাতি / টুলস", "उपकरण", emoji = "🛠️", colorHex = "#F59E0B",
                    children = listOf(node("fb_eq1", "Tools & uptime", "টুলস ও নির্ভরযোগ্যতা", "टूल्स और उपलब्धता"))),
                node("fb_mat", "Materials", "উপকরণ / ইনপুট", "सामग्री", emoji = "📦", colorHex = "#8B5CF6",
                    children = listOf(node("fb_mat1", "Data & quality", "তথ্য ও গুণগত মান", "डेटा और गुणवत्ता"))),
                node("fb_env", "Environment", "পরিবেশ", "वातावरण", emoji = "🌍", colorHex = "#14B8A6",
                    children = listOf(node("fb_env1", "Workspace & context", "কর্মপরিবেশ ও পরিস্থিতি", "कार्यक्षेत्र और संदर्भ"))),
            ),
        ),
    )

    private fun starbursting() = MindFlowTemplate(
        id = "ideation_starbursting",
        title = t("Starbursting (5W1H)", "স্টারবাস্টিং (5W1H)", "स्टारबर्स्टिंग (5W1H)"),
        emoji = "🌟",
        category = TemplateCategory.IDEATION,
        description = t(
            "Brainstorm questions using Who, What, Where, When, Why & How.",
            "কে, কী, কোথায়, কখন, কেন ও কীভাবে—৬টি প্রশ্নে ভাবনা বিস্তার করুন।",
            "कौन, क्या, कहाँ, कब, क्यों और कैसे के 6 प्रश्नों से सोचें।",
        ),
        layout = MapLayoutType.RADIAL,
        root = node(
            id = "sb_root",
            en = "Starbursting (5W1H)", bn = "স্টারবাস্টিং (5W1H)", hi = "स्टारबर्स्टिंग (5W1H)",
            emoji = "🌟", colorHex = "#F59E0B", shape = NodeShape.PILL,
            children = listOf(
                node("sb_who", "Who", "কে?", "कौन?", emoji = "👤", colorHex = "#6366F1"),
                node("sb_what", "What", "কী?", "क्या?", emoji = "📦", colorHex = "#0EA5E9"),
                node("sb_where", "Where", "কোথায়?", "कहाँ?", emoji = "📍", colorHex = "#10B981"),
                node("sb_when", "When", "কখন?", "कब?", emoji = "⏰", colorHex = "#F59E0B"),
                node("sb_why", "Why", "কেন?", "क्यों?", emoji = "💡", colorHex = "#EC4899"),
                node("sb_how", "How", "কীভাবে?", "कैसे?", emoji = "⚙️", colorHex = "#8B5CF6"),
            ),
        ),
    )
}
