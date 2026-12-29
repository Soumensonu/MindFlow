package com.example.domain.templates

import com.example.data.local.LinkLineStyle
import com.example.data.local.NodeGroupStyle
import com.example.data.local.NodeGroupType
import com.example.data.local.NodePriority
import com.example.data.local.NodeShape
import com.example.domain.layout.MapLayoutType

internal object WorkTemplates {

    val all: List<MindFlowTemplate> by lazy {
        listOf(
            swotAnalysis(),
            businessModelCanvas(),
            leanCanvas(),
            businessPlan(),
            pestleAnalysis(),
        )
    }

    private fun swotAnalysis() = MindFlowTemplate(
        id = "work_swot_analysis",
        title = t("SWOT Analysis", "SWOT বিশ্লেষণ", "SWOT विश्लेषण"),
        emoji = "🧭",
        category = TemplateCategory.WORK,
        description = t(
            "Evaluate strengths, weaknesses, opportunities & threats.",
            "শক্তি, দুর্বলতা, সুযোগ ও হুমকি মূল্যায়ন করুন।",
            "ताकत, कमज़ोरियाँ, अवसर और चुनौतियों का विश्लेषण करें।",
        ),
        layout = MapLayoutType.MATRIX,
        root = node(
            id = "swot_root",
            en = "SWOT Analysis", bn = "SWOT বিশ্লেষণ", hi = "SWOT विश्लेषण",
            emoji = "🧭", colorHex = "#6366F1", shape = NodeShape.PILL,
            children = listOf(
                node(
                    id = "swot_s", en = "Strengths", bn = "শক্তি", hi = "ताकत (Strengths)",
                    emoji = "💪", colorHex = "#10B981",
                    children = listOf(
                        node("swot_s1", "Unique expertise", "অনন্য দক্ষতা", "विशिष्ट विशेषज्ञता"),
                        node("swot_s2", "Loyal customers", "বিশ্বস্ত গ্রাহক", "वफादार ग्राहक"),
                        node("swot_s3", "Strong brand trust", "শক্তিশালী ব্র্যান্ড আস্থা", "मज़बूत ब्रांड भरोसा"),
                    ),
                ),
                node(
                    id = "swot_w", en = "Weaknesses", bn = "দুর্বলতা", hi = "कमज़ोरियाँ (Weaknesses)",
                    emoji = "⚠️", colorHex = "#F59E0B",
                    children = listOf(
                        node("swot_w1", "Limited budget", "সীমিত বাজেট", "सीमित बजट"),
                        node("swot_w2", "Resource gaps", "রিসোর্সের ঘাটতি", "संसाधनों की कमी"),
                    ),
                ),
                node(
                    id = "swot_o", en = "Opportunities", bn = "সুযোগ", hi = "अवसर (Opportunities)",
                    emoji = "🌱", colorHex = "#0EA5E9",
                    children = listOf(
                        node("swot_o1", "New market segments", "নতুন বাজার বিভাগ", "नए बाज़ार क्षेत्र"),
                        node("swot_o2", "Strategic partnerships", "কৌশলগত অংশীদারিত্ব", "रणनीतिक साझेदारी"),
                        node("swot_o3", "Emerging tech trends", "নতুন প্রযুক্তির ধারা", "उभरती तकनीकें"),
                    ),
                ),
                node(
                    id = "swot_t", en = "Threats", bn = "হুমকি", hi = "चुनौतियाँ (Threats)",
                    emoji = "🛡️", colorHex = "#F43F5E", priority = NodePriority.HIGH,
                    children = listOf(
                        node("swot_t1", "Rising competition", "বর্ধিত প্রতিযোগিতা", "बढ़ती प्रतिस्पर्धा"),
                        node("swot_t2", "Policy / market shifts", "নীতি বা বাজারের পরিবর্তন", "नीति या बाज़ार बदलाव"),
                    ),
                ),
            ),
        ),
        groups = listOf(
            TemplateGroupSpec(
                type = NodeGroupType.BOUNDARY,
                memberTempIds = listOf("swot_s", "swot_w"),
                label = t("Internal", "অভ্যন্তরীণ", "आंतरिक"),
                colorHex = "#10B981",
                style = NodeGroupStyle.DASHED,
            ),
            TemplateGroupSpec(
                type = NodeGroupType.BOUNDARY,
                memberTempIds = listOf("swot_o", "swot_t"),
                label = t("External", "বাহ্যিক", "बाहरी"),
                colorHex = "#0EA5E9",
                style = NodeGroupStyle.DASHED,
            ),
        ),
    )

    private fun businessModelCanvas() = MindFlowTemplate(
        id = "work_business_model_canvas",
        title = t("Business Model Canvas", "বিজনেস মডেল ক্যানভাস", "बिज़नेस मॉडल कैनवास"),
        emoji = "🧩",
        category = TemplateCategory.WORK,
        description = t(
            "All 9 classic blocks to map value, channels & revenue.",
            "মূল্য, চ্যানেল ও আয় সাজানোর ৯টি ক্লাসিক ব্লক।",
            "वैल्यू, चैनल और राजस्व के लिए सभी 9 क्लासिक ब्लॉक।",
        ),
        layout = MapLayoutType.RADIAL,
        root = node(
            id = "bmc_root",
            en = "Business Model Canvas", bn = "বিজনেস মডেল ক্যানভাস", hi = "बिज़नेस मॉडल कैनवास",
            emoji = "🧩", colorHex = "#6366F1", shape = NodeShape.PILL,
            children = listOf(
                node("bmc_kp", "Key Partners", "মূল অংশীদার", "मुख्य भागीदार", emoji = "🤝", colorHex = "#8B5CF6",
                    children = listOf(node("bmc_kp1", "Suppliers & allies", "সরবরাহকারী ও সহযোগী", "आपूर्तिकर्ता और सहयोगी"))),
                node("bmc_ka", "Key Activities", "মূল কার্যক্রম", "मुख्य गतिविधियाँ", emoji = "⚙️", colorHex = "#0EA5E9",
                    children = listOf(node("bmc_ka1", "Build & deliver", "তৈরি ও সরবরাহ", "निर्माण और वितरण"))),
                node("bmc_kr", "Key Resources", "মূল সম্পদ", "मुख्य संसाधन", emoji = "🏗️", colorHex = "#14B8A6",
                    children = listOf(node("bmc_kr1", "Team & IP", "টিম ও মেধাস্বত্ব", "टीम और आईपी"))),
                node("bmc_vp", "Value Propositions", "মূল্য প্রস্তাবনা", "मूल्य प्रस्ताव", emoji = "💎", colorHex = "#10B981", priority = NodePriority.URGENT,
                    children = listOf(node("bmc_vp1", "Problem solved", "সমাধানকৃত সমস্যা", "हल की गई समस्या"))),
                node("bmc_cr", "Customer Relationships", "গ্রাহক সম্পর্ক", "ग्राहक संबंध", emoji = "💬", colorHex = "#EC4899",
                    children = listOf(node("bmc_cr1", "Self-serve / support", "সেলফ-সার্ভ ও সহায়তা", "सपोर्ट और जुड़ाव"))),
                node("bmc_ch", "Channels", "চ্যানেল", "चैनल", emoji = "📣", colorHex = "#F59E0B",
                    children = listOf(node("bmc_ch1", "Web, app & referrals", "ওয়েব, অ্যাপ ও রেফারেল", "वेब, ऐप और रेफ़रल"))),
                node("bmc_cs", "Customer Segments", "গ্রাহক বিভাগ", "ग्राहक वर्ग", emoji = "👥", colorHex = "#3B82F6",
                    children = listOf(node("bmc_cs1", "Primary persona", "মূল গ্রাহক শ্রেণি", "प्रमुख ग्राहक वर्ग"))),
                node("bmc_cost", "Cost Structure", "ব্যয় কাঠামো", "लागत संरचना", emoji = "🧾", colorHex = "#F43F5E",
                    children = listOf(node("bmc_cost1", "Fixed & variable", "স্থির ও পরিবর্তনশীল", "निश्चित और परिवर्ती"))),
                node("bmc_rev", "Revenue Streams", "আয়ের উৎস", "राजस्व स्रोत", emoji = "💰", colorHex = "#22C55E",
                    children = listOf(node("bmc_rev1", "Pricing & tiers", "মূল্য নির্ধারণ ও টিয়ার", "मूल्य निर्धारण"))),
            ),
        ),
    )

    private fun leanCanvas() = MindFlowTemplate(
        id = "work_lean_canvas",
        title = t("Lean Canvas", "লিন ক্যানভাস", "लीन कैनवास"),
        emoji = "⚡",
        category = TemplateCategory.WORK,
        description = t(
            "Fast 1-page startup blueprint focused on problem & fit.",
            "সমস্যা ও প্রোডাক্ট-ফিট কেন্দ্রিক ১ পাতার স্টার্টআপ ব্লুপ্রিন্ট।",
            "समस्या और फ़िट पर केंद्रित 1-पेज स्टार्टअप ब्लूप्रिंट।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "lc_root",
            en = "Lean Canvas", bn = "লিন ক্যানভাস", hi = "लीन कैनवास",
            emoji = "⚡", colorHex = "#6366F1", shape = NodeShape.PILL,
            children = listOf(
                node("lc_prob", "Problem", "সমস্যা", "समस्या", emoji = "🔥", colorHex = "#F43F5E",
                    children = listOf(node("lc_prob1", "Top 3 pain points", "শীর্ষ ৩টি সমস্যা", "शीर्ष 3 समस्याएँ"))),
                node("lc_sol", "Solution", "সমাধান", "समाधान", emoji = "🛠️", colorHex = "#10B981",
                    children = listOf(node("lc_sol1", "MVP feature set", "MVP ফিচারসমূহ", "MVP फ़ीचर्स"))),
                node("lc_uvp", "Unique Value Prop", "অনন্য মূল্য প্রস্তাব", "विशिष्ट मूल्य प्रस्ताव", emoji = "✨", colorHex = "#8B5CF6"),
                node("lc_ua", "Unfair Advantage", "অনন্য সুবিধা", "अनूठा लाभ", emoji = "🏆", colorHex = "#F59E0B"),
                node("lc_cs", "Customer Segments", "গ্রাহক বিভাগ", "ग्राहक वर्ग", emoji = "🎯", colorHex = "#0EA5E9"),
                node("lc_km", "Key Metrics", "মূল সূচক", "मुख्य मेट्रिक्स", emoji = "📊", colorHex = "#14B8A6"),
                node("lc_ch", "Channels", "চ্যানেল", "चैनल", emoji = "📣", colorHex = "#3B82F6"),
                node("lc_cost", "Cost Structure", "ব্যয় কাঠামো", "लागत संरचना", emoji = "🧾", colorHex = "#FB7185"),
                node("lc_rev", "Revenue Streams", "আয়ের উৎস", "राजस्व स्रोत", emoji = "💰", colorHex = "#22C55E"),
            ),
        ),
    )

    private fun businessPlan() = MindFlowTemplate(
        id = "business_plan",
        title = t("Business Plan", "ব্যবসায়িক পরিকল্পনা", "बिज़नेस प्लान"),
        emoji = "🚀",
        category = TemplateCategory.WORK,
        description = t(
            "Executive summary, market, marketing, operations & finance.",
            "সারসংক্ষেপ, বাজার, মার্কেটিং, অপারেশন ও অর্থায়ন পরিকল্পনা।",
            "सारांश, बाज़ार, मार्केटिंग, संचालन और वित्त योजना।",
        ),
        layout = MapLayoutType.TREE_RIGHT,
        root = node(
            id = "bp_root",
            en = "Business Plan", bn = "ব্যবসায়িক পরিকল্পনা", hi = "बिज़नेस प्लान",
            emoji = "🚀", colorHex = "#5B7CFA", shape = NodeShape.PILL,
            children = listOf(
                node("bp_exec", "Executive Summary", "নির্বাহী সারসংক্ষেপ", "कार्यकारी सारांश", emoji = "📝", colorHex = "#6366F1",
                    children = listOf(
                        node("bp_exec1", "Vision & mission", "ভিশন ও মিশন", "विज़न और मिशन"),
                        node("bp_exec2", "Core value pitch", "মূল প্রস্তাবনা", "मुख्य मूल्य प्रस्ताव"),
                    )),
                node("bp_mkt", "Market Analysis", "বাজার বিশ্লেষণ", "बाज़ार विश्लेषण", emoji = "🎯", colorHex = "#0EA5E9",
                    children = listOf(
                        node("bp_mkt1", "Target audience", "লক্ষ্য গ্রাহক", "लक्षित ग्राहक"),
                        node("bp_mkt2", "Competitors", "প্রতিযোগী বিশ্লেষণ", "प्रतिस्पर्धी"),
                    )),
                node("bp_swot", "SWOT", "SWOT", "SWOT", emoji = "🧭", colorHex = "#14B8A6"),
                node("bp_sales", "Marketing & Sales", "মার্কেটিং ও বিক্রয়", "मार्केटिंग और बिक्री", emoji = "📣", colorHex = "#8B5CF6",
                    children = listOf(
                        node("bp_s1", "Acquisition channels", "গ্রাহক সংগ্রহের চ্যানেল", "अधिग्रहण चैनल"),
                        node("bp_s2", "Pricing model", "মূল্য নির্ধারণ", "मूल्य मॉडल"),
                    )),
                node("bp_ops", "Operations", "অপারেশন", "संचालन", emoji = "⚙️", colorHex = "#10B981"),
                node("bp_fin", "Financials", "আর্থিক পরিকল্পনা", "वित्तीय योजना", emoji = "💰", colorHex = "#F59E0B",
                    children = listOf(
                        node("bp_f1", "Monthly costs", "মাসিক ব্যয়", "मासिक लागत"),
                        node("bp_f2", "Revenue forecast", "আয়ের পূর্বাভাস", "राजस्व पूर्वानुमान"),
                    )),
                node("bp_risk", "Risks & Contingencies", "ঝুঁকি ও বিকল্প ব্যবস্থা", "जोखिम और आकस्मिक योजना", emoji = "🛡️", colorHex = "#F43F5E"),
            ),
        ),
        links = listOf(
            TemplateLinkSpec(
                fromRef = "bp_exec2",
                toRef = "bp_s1",
                label = t("Drives pitch", "বার্তা নির্ধারণ", "संदेश दिशा"),
                lineStyle = LinkLineStyle.DASHED,
                colorHex = "#A78BFA",
            ),
        ),
    )

    private fun pestleAnalysis() = MindFlowTemplate(
        id = "work_pestle_analysis",
        title = t("PESTLE Analysis", "PESTLE বিশ্লেষণ", "PESTLE विश्लेषण"),
        emoji = "🌍",
        category = TemplateCategory.WORK,
        description = t(
            "Scan macro factors shaping your strategy and market.",
            "কৌশল ও বাজারে প্রভাব ফেলা বাহ্যিক ৬টি দিক বিশ্লেষণ করুন।",
            "रणनीति को प्रभावित करने वाले 6 बाहरी कारकों को समझें।",
        ),
        layout = MapLayoutType.RADIAL,
        root = node(
            id = "pest_root",
            en = "PESTLE Analysis", bn = "PESTLE বিশ্লেষণ", hi = "PESTLE विश्लेषण",
            emoji = "🌍", colorHex = "#6366F1", shape = NodeShape.PILL,
            children = listOf(
                node("pest_p", "Political", "রাজনৈতিক", "राजनीतिक", emoji = "🏛️", colorHex = "#6366F1",
                    children = listOf(node("pest_p1", "Policies & taxes", "নীতি ও কর", "नीतियाँ और कर"))),
                node("pest_e", "Economic", "অর্থনৈতিক", "आर्थिक", emoji = "📈", colorHex = "#10B981",
                    children = listOf(node("pest_e1", "Growth & inflation", "প্রবৃদ্ধি ও মুদ্রাস্ফীতি", "वृद्धि और मुद्रास्फीति"))),
                node("pest_s", "Social", "সামাজিক", "सामाजिक", emoji = "👥", colorHex = "#EC4899",
                    children = listOf(node("pest_s1", "Demographics & culture", "জনসংখ্যা ও সংস্কৃতি", "जनसांख्यिकी और संस्कृति"))),
                node("pest_t", "Technological", "প্রযুক্তিগত", "तकनीकी", emoji = "💻", colorHex = "#0EA5E9",
                    children = listOf(node("pest_t1", "Automation & AI", "অটোমেশন ও AI", "ऑटोमेशन और AI"))),
                node("pest_l", "Legal", "আইনি", "कानूनी", emoji = "⚖️", colorHex = "#F59E0B",
                    children = listOf(node("pest_l1", "Privacy & compliance", "গোপনীয়তা ও আইন", "गोपनीयता और अनुपालन"))),
                node("pest_env", "Environmental", "পরিবেশগত", "पर्यावरणीय", emoji = "🌿", colorHex = "#22C55E",
                    children = listOf(node("pest_env1", "Sustainability", "স্থায়িত্ব ও পরিবেশ", "सतत विकास"))),
            ),
        ),
    )
}
