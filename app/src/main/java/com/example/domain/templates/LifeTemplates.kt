package com.example.domain.templates

import com.example.data.local.NodePriority
import com.example.data.local.NodeShape
import com.example.domain.layout.MapLayoutType

internal object LifeTemplates {

    val all: List<MindFlowTemplate> by lazy {
        listOf(
            budget503020(),
            wheelOfLife(),
            weeklyPlanner(),
            careerSkillRoadmap(),
        )
    }

    private fun budget503020() = MindFlowTemplate(
        id = "life_budget_50_30_20",
        title = t("50/30/20 Budget Rule", "৫০/৩০/২০ বাজেট নিয়ম", "50/30/20 बजट नियम"),
        emoji = "💰",
        category = TemplateCategory.LIFE,
        description = t(
            "Balance Needs (50%), Wants (30%) & Savings/Debt (20%).",
            "প্রয়োজন (৫০%), চাহিদা (৩০%) ও সঞ্চয়/ঋণ (২০%) সাজান।",
            "ज़रूरतें (50%), इच्छाएँ (30%) और बचत/कर्ज़ (20%) संतुलित करें।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "bg_root",
            en = "50/30/20 Budget Rule", bn = "৫০/৩০/২০ বাজেট নিয়ম", hi = "50/30/20 बजट नियम",
            emoji = "💰", colorHex = "#EC4899", shape = NodeShape.PILL,
            children = listOf(
                node("bg_needs", "Needs (50%)", "প্রয়োজন (৫০%)", "ज़रूरतें (50%)", emoji = "🏠", colorHex = "#0EA5E9",
                    children = listOf(
                        node("bg_n1", "Rent", "বাড়ি ভাড়া", "किराया"),
                        node("bg_n2", "Groceries", "বাজার ও খাদ্য", "राशन"),
                        node("bg_n3", "Utilities", "ইউটিলিটি বিল", "बिजली-पानी बिल"),
                        node("bg_n4", "Transport", "যাতায়াত", "यातायात"),
                        node("bg_n5", "Min Debt", "ন্যূনতম ঋণ পরিশোধ", "न्यूनतम ऋण भुगतान"),
                    )),
                node("bg_wants", "Wants (30%)", "চাহিদা (৩০%)", "इच्छाएँ (30%)", emoji = "✨", colorHex = "#F59E0B",
                    children = listOf(
                        node("bg_w1", "Dining", "বাইরে খাওয়া", "बाहर खाना"),
                        node("bg_w2", "Travel", "ভ্রমণ", "यात्रा"),
                        node("bg_w3", "Subscriptions", "সাবস্ক্রিপশন", "सब्सक्रिप्शन"),
                        node("bg_w4", "Shopping", "কেনাকাটা", "खरीदारी"),
                    )),
                node("bg_save", "Savings & Debt (20%)", "সঞ্চয় ও ঋণ (২০%)", "बचत और कर्ज़ (20%)", emoji = "🏦", colorHex = "#10B981",
                    priority = NodePriority.HIGH,
                    children = listOf(
                        node("bg_s1", "Emergency Fund", "জরুরি তহবিল", "आपातकालीन निधि"),
                        node("bg_s2", "Investments", "বিনিয়োগ", "निवेश"),
                        node("bg_s3", "Extra Debt", "অতিরিক্ত ঋণ পরিশোধ", "अतिरिक्त ऋण भुगतान"),
                    )),
            ),
        ),
    )

    private fun wheelOfLife() = MindFlowTemplate(
        id = "life_wheel_of_life",
        title = t("Wheel of Life", "হুইল অফ লাইফ", "व्हील ऑफ़ लाइफ़"),
        emoji = "🎡",
        category = TemplateCategory.LIFE,
        description = t(
            "Check balance across 8 core areas of life & well-being.",
            "জীবনের ৮টি মূল ক্ষেত্রে ভারসাম্য ও সন্তুষ্টি যাচাই করুন।",
            "जीवन के 8 मुख्य क्षेत्रों में संतुलन की समीक्षा करें।",
        ),
        layout = MapLayoutType.RADIAL,
        root = node(
            id = "wl_root",
            en = "Wheel of Life", bn = "হুইল অফ লাইফ", hi = "व्हील ऑफ़ लाइफ़",
            emoji = "🎡", colorHex = "#EC4899", shape = NodeShape.PILL,
            children = listOf(
                node("wl_car", "Career", "ক্যারিয়ার", "करियर", emoji = "💼", colorHex = "#6366F1"),
                node("wl_fin", "Finance", "অর্থনীতি", "वित्त", emoji = "💰", colorHex = "#10B981"),
                node("wl_hlt", "Health", "স্বাস্থ্য", "स्वास्थ्य", emoji = "🏃", colorHex = "#22C55E"),
                node("wl_fam", "Family", "পরিবার", "परिवार", emoji = "🏡", colorHex = "#F59E0B"),
                node("wl_rel", "Relationships", "সম্পর্ক", "रिश्ते", emoji = "❤️", colorHex = "#EC4899"),
                node("wl_gro", "Personal Growth", "আত্মউন্নয়ন", "व्यक्तिगत विकास", emoji = "🌱", colorHex = "#0EA5E9"),
                node("wl_fun", "Fun & Recreation", "আনন্দ ও বিনোদন", "मनोरंजन", emoji = "🎉", colorHex = "#8B5CF6"),
                node("wl_env", "Environment", "পরিবেশ", "वातावरण", emoji = "🌿", colorHex = "#14B8A6"),
            ),
        ),
    )

    private fun weeklyPlanner() = MindFlowTemplate(
        id = "life_weekly_planner",
        title = t("Weekly Planner", "সাপ্তাহিক পরিকল্পনা", "साप्ताहिक प्लानर"),
        emoji = "📅",
        category = TemplateCategory.LIFE,
        description = t(
            "Focus on Top 3 weekly goals across Mon–Sun + review.",
            "শীর্ষ ৩টি লক্ষ্য নিয়ে সোম–রবি ও সপ্তাহান্তের পর্যালোচনা সাজান।",
            "शीर्ष 3 लक्ष्यों के साथ सोम–रवि और सप्ताहांत समीक्षा।",
        ),
        layout = MapLayoutType.TIMELINE,
        root = node(
            id = "wk_root",
            en = "Weekly Planner", bn = "সাপ্তাহিক পরিকল্পনা", hi = "साप्ताहिक प्लानर",
            emoji = "📅", colorHex = "#EC4899", shape = NodeShape.PILL,
            children = listOf(
                node("wk_top3", "Top 3 Goals", "শীর্ষ ৩টি লক্ষ্য", "शीर्ष 3 लक्ष्य", emoji = "🎯", colorHex = "#F43F5E",
                    priority = NodePriority.URGENT,
                    checklist = listOf(
                        t("Goal 1", "লক্ষ্য ১", "लक्ष्य 1"),
                        t("Goal 2", "লক্ষ্য ২", "लक्ष्य 2"),
                        t("Goal 3", "লক্ষ্য ৩", "लक्ष्य 3"),
                    )),
                node("wk_days", "Mon–Sun Blocks", "সোম–রবি ব্লক", "सोम–रवि ब्लॉक", emoji = "🗓️", colorHex = "#0EA5E9",
                    children = listOf(
                        node("wk_mon", "Mon", "সোম", "सोम"),
                        node("wk_tue", "Tue", "মঙ্গল", "मंगल"),
                        node("wk_wed", "Wed", "বুধ", "बुध"),
                        node("wk_thu", "Thu", "বৃহঃ", "गुरु"),
                        node("wk_fri", "Fri", "শুক্র", "शुक्र"),
                        node("wk_sat", "Sat", "শনি", "शनि"),
                        node("wk_sun", "Sun", "রবি", "रवि"),
                    )),
                node("wk_rev", "Weekend Review", "সপ্তাহান্তের পর্যালোচনা", "सप्ताहांत समीक्षा", emoji = "🌙", colorHex = "#8B5CF6",
                    checklist = listOf(
                        t("Celebrate 3 wins", "৩টি সাফল্য উদযাপন", "3 उपलब्धियाँ लिखें"),
                        t("Plan next Monday", "আগামী সোমবারের পরিকল্পনা", "अगले सोमवार की योजना"),
                    )),
            ),
        ),
    )

    private fun careerSkillRoadmap() = MindFlowTemplate(
        id = "life_career_roadmap",
        title = t("Career & Skill Roadmap", "ক্যারিয়ার ও দক্ষতার রোডম্যাপ", "करियर और कौशल रोडमैप"),
        emoji = "🗺️",
        category = TemplateCategory.LIFE,
        description = t(
            "Bridge current skills to your target role and milestones.",
            "বর্তমান অবস্থা থেকে লক্ষ্য পদ, দক্ষতা ও মাইলফলকের পথনকশা।",
            "वर्तमान स्थिति से लक्ष्य भूमिका, कौशल और माइलस्टोन का रोडमैप।",
        ),
        layout = MapLayoutType.TIMELINE,
        root = node(
            id = "cr_root",
            en = "Career & Skill Roadmap", bn = "ক্যারিয়ার ও দক্ষতার রোডম্যাপ", hi = "करियर और कौशल रोडमैप",
            emoji = "🗺️", colorHex = "#EC4899", shape = NodeShape.PILL,
            children = listOf(
                node("cr_now", "Current State", "বর্তমান অবস্থা", "वर्तमान स्थिति", emoji = "📍", colorHex = "#64748B"),
                node("cr_role", "Target Role", "লক্ষ্য পদ", "लक्ष्य भूमिका", emoji = "🎯", colorHex = "#6366F1"),
                node("cr_skills", "Core Skills to Learn", "শেখার মূল দক্ষতা", "सीखने योग्य कौशल", emoji = "📚", colorHex = "#0EA5E9",
                    priority = NodePriority.HIGH),
                node("cr_port", "Projects / Portfolio", "প্রজেক্ট ও পোর্টফোলিও", "प्रोजेक्ट्स / पोर्टफोलियो", emoji = "🛠️", colorHex = "#10B981"),
                node("cr_mile", "Milestones", "মাইলফলক", "माइलस्टोन", emoji = "🏁", colorHex = "#F59E0B",
                    checklist = listOf(
                        t("90-day skill check-in", "৯০ দিনের অগ্রগতি যাচাই", "90-दिन प्रगति समीक्षा"),
                        t("Publish portfolio piece", "পোর্টফোলিও কাজ প্রকাশ", "पोर्टफोलियो प्रोजेक्ट साझा करें"),
                    )),
            ),
        ),
    )
}
