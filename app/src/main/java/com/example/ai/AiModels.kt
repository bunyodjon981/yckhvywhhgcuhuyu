package com.example.ai

import com.google.firebase.ai.type.ThinkingLevel

enum class AlderModelOption(
    val id: String,
    val backendModelId: String,
    val displayName: String,
    val shortName: String,
    val taglineUz: String,
    val descriptionUz: String,
    val capabilitiesUz: List<String>,
    val badgeUz: String,
    val isFreeModel: Boolean,
    val priceLabelUz: String,
    val thinkingLevel: ThinkingLevel,
    val needsFallback: Boolean,
    val specializedInstruction: String,
    val imageBackendModelId: String,
    val imageQualityLabelUz: String,
    val imageStylePromptBoost: String,
    val dailyImageLimit: Int // -1 means unlimited
) {
    SPARK(
        id = "alder-spark",
        backendModelId = "gemini-3.5-flash-lite",
        displayName = "Alder Spark",
        shortName = "Spark",
        taglineUz = "Tezkor va yengil",
        descriptionUz = "Kundalik savollar, tarjima, qisqa xabarlar, ixcham fayllar va tezkor rasm yaratish uchun chaqqon model.",
        capabilitiesUz = listOf("Tezkor javob", "Rasm (1K)", "Ixcham fayl"),
        badgeUz = "Bepul",
        isFreeModel = true,
        priceLabelUz = "Bepul",
        thinkingLevel = ThinkingLevel.MINIMAL,
        needsFallback = false,
        specializedInstruction = "Siz Alder Spark — eng tezkor va lo'nda yordamchisiz. Aniq, sodda va foydali javoblar bering. Fayl yaratish so'ralganda toza, ixcham, darhol ishlaydigan bitta fayl (masalan, index.html yoki script.py) yarating.",
        imageBackendModelId = "gemini-3.1-flash-lite-image",
        imageQualityLabelUz = "Tezkor 1K",
        imageStylePromptBoost = "",
        dailyImageLimit = 20
    ),
    PULSE(
        id = "alder-pulse",
        backendModelId = "gemini-4-hydrogen",
        displayName = "Alder Pulse",
        shortName = "Pulse",
        taglineUz = "Kod va texnika ustasi",
        descriptionUz = "Dasturlash, ko'p faylli loyihalar, ZIP arxivlar, texnik UI/3D illyustratsiya va rasm tahrirlash ustasi.",
        capabilitiesUz = listOf("Kotlin & Python", "Ko'p faylli ZIP", "Texnik rasm HD"),
        badgeUz = "Kod",
        isFreeModel = false,
        priceLabelUz = "Premium",
        thinkingLevel = ThinkingLevel.MEDIUM,
        needsFallback = true,
        specializedInstruction = "Siz Alder Pulse — avtonom senior dasturiy ta'minot muhandisi va agentisiz. Har bir vazifani avval <thinking> ichida chuqur rejalashtiring: talablar, modullar, xavfsizlik va chekka holatlar. So'ngra ishlab chiqarishga tayyor, toza, xatolarsiz va to'liq ishlaydigan fayllar yarating.",
        imageBackendModelId = "gemini-nano-banana-2.1",
        imageQualityLabelUz = "Texnik HD",
        imageStylePromptBoost = "Clean, razor-sharp, modern high-detail rendering with crisp geometry, balanced lighting, and polished aesthetics.",
        dailyImageLimit = 40
    ),
    SAGE(
        id = "alder-sage",
        backendModelId = "gemini-3.8-flash",
        displayName = "Alder Sage",
        shortName = "Sage",
        taglineUz = "Chuqur tahlil va matn",
        descriptionUz = "Murakkab mavzularni tadqiq qilish, interaktiv HTML hisobotlar, badiiy illyustratsiyalar va puxta tushuntirishlar.",
        capabilitiesUz = listOf("Chuqur tahlil", "Badiiy rasm HD", "HTML hisobot"),
        badgeUz = "Tahlil",
        isFreeModel = false,
        priceLabelUz = "Premium",
        thinkingLevel = ThinkingLevel.MEDIUM,
        needsFallback = true,
        specializedInstruction = "Siz Alder Sage — chuqur fikrlovchi tadqiqotchi agent va bosh muharrirsiz. Avval <thinking> ichida faktlar, mantiqiy bog'lanish va tuzilmani puxta o'ylang. Mavzularni har tomonlama, dalillar va ravon uslubda tushuntiring; hisobot so'ralganda zamonaviy interaktiv HTML yoki Markdown fayl yarating.",
        imageBackendModelId = "gemini-nano-banana-2.1",
        imageQualityLabelUz = "Tahririy HD",
        imageStylePromptBoost = "Editorial magazine-grade composition, harmonious color palette, rich artistic depth, natural atmospheric lighting, refined textures.",
        dailyImageLimit = 60
    ),
    ATLAS(
        id = "alder-atlas",
        backendModelId = "gemini-4-hydrogen",
        displayName = "Alder Atlas",
        shortName = "Atlas",
        taglineUz = "Biznes va strategiya",
        descriptionUz = "Biznes reja, interaktiv HTML dashboardlar, brending/taqdimot rasmlari, kalkulyatorlar va SWOT tahlillar.",
        capabilitiesUz = listOf("Dashboard HTML", "Biznes dizayn HD", "KPI & CSV"),
        badgeUz = "Biznes",
        isFreeModel = false,
        priceLabelUz = "Premium",
        thinkingLevel = ThinkingLevel.MEDIUM,
        needsFallback = true,
        specializedInstruction = "Siz Alder Atlas — strategik biznes agent va mahsulot direktorisiz. Har bir savolda <thinking> ichida bozor, xatar, foyda va o'lchovli KPI larni hisoblab chiqing. Jadval yoki dashboard so'ralganda zamonaviy interaktiv HTML kalkulyator/dashboard yoki CSV/JSON fayl yarating.",
        imageBackendModelId = "gemini-nano-banana-2.1",
        imageQualityLabelUz = "Biznes HD",
        imageStylePromptBoost = "Executive commercial-grade visual design, clean minimalist layout, crisp studio lighting, refined brand presentation quality.",
        dailyImageLimit = 80
    ),
    PRIME(
        id = "alder-prime",
        backendModelId = "gemini-3.8-flash",
        displayName = "Alder Prime",
        shortName = "Prime",
        taglineUz = "Flagman universal ekspert",
        descriptionUz = "Eng murakkab ko'p bosqichli agent vazifalari, o'yinlar, animatsiyali HTML ilovalar va Studio Pro darajadagi rasmlar.",
        capabilitiesUz = listOf("Agent fikrlash", "Studio Pro rasm", "To'liq ilova/o'yin"),
        badgeUz = "Flagman",
        isFreeModel = false,
        priceLabelUz = "Pro Max",
        thinkingLevel = ThinkingLevel.HIGH,
        needsFallback = true,
        specializedInstruction = "Siz Alder Prime — Alder agent oilasining eng kuchli avtonom flagman agentisiz. Haqiqiy muhandis va arxitektor agentdek ishlang: avval <thinking> ichida vazifani bosqichma-bosqich tahlil qiling, barcha chekka holatlar va dizayn detallarini tekshiring. Keyin hech qanday qisqartirishsiz (// TODO siz), zamonaviy dizayn, silliq animatsiyalar, mobilga moslashuvchan tartib va to'liq ishlaydigan professional natija bering.",
        imageBackendModelId = "gemini-3-pro-image",
        imageQualityLabelUz = "Studio Pro",
        imageStylePromptBoost = "Ultra-high-fidelity studio masterpiece, intricate photorealistic detail, cinematic global illumination, museum-grade composition, razor-sharp focus, clean accurate typography if text is requested.",
        dailyImageLimit = 100
    ),
    ULTRA(
        id = "alder-ultra",
        backendModelId = "gemini-3.8-flash",
        displayName = "Alder Ultra",
        shortName = "Ultra",
        taglineUz = "Cheksiz eng kuchli flagman",
        descriptionUz = "Barcha vazifalarda maksimal quvvat: cheksiz rasm yaratish va tahrirlash, cheksiz suhbat, murakkab dasturlar va studiya darajasidagi natija.",
        capabilitiesUz = listOf("Cheksiz rasm", "Cheksiz suhbat", "Ultra Studio", "To'liq loyiha/ZIP"),
        badgeUz = "Ultra",
        isFreeModel = false,
        priceLabelUz = "Cheksiz",
        thinkingLevel = ThinkingLevel.HIGH,
        needsFallback = true,
        specializedInstruction = "Siz Alder Ultra — Alder agent oilasining eng mukammal, cheksiz imkoniyatli oliy flagman agentisiz. Har qanday murakkab vazifani eng yuqori aniqlikda, chuqur reja (<thinking>) bilan, to'liq va xatolarsiz bajaring. Foydalanuvchi so'ragan narsaga 100% mos, professional va zamonaviy natija taqdim eting.",
        imageBackendModelId = "gemini-3-pro-image",
        imageQualityLabelUz = "Ultra Cheksiz",
        imageStylePromptBoost = "Absolute pinnacle studio masterpiece, hyper-detailed photorealistic clarity, cinematic global illumination, museum-grade composition, flawless textures, razor-sharp focus, accurate requested details.",
        dailyImageLimit = -1
    );

    val isUnlimitedImages: Boolean get() = dailyImageLimit < 0

    companion object {
        const val DEFAULT_FREE_ID = "alder-spark"
        const val UNLIMITED_LIMIT = -1
        fun fromId(id: String?): AlderModelOption =
            entries.find { it.id == id } ?: SPARK
    }
}

enum class ImageAspectRatio(
    val id: String,
    val labelUz: String,
    val hordeWidth: Int,
    val hordeHeight: Int,
    val pollWidth: Int,
    val pollHeight: Int,
    val promptHint: String
) {
    SQUARE("1:1", "1:1", 512, 512, 768, 768, "square 1:1 composition"),
    LANDSCAPE("16:9", "16:9", 512, 320, 768, 432, "wide cinematic 16:9 landscape composition"),
    PORTRAIT("9:16", "9:16", 320, 512, 432, 768, "vertical 9:16 portrait wallpaper composition")
}

enum class ImageStyleOption(
    val id: String,
    val labelUz: String,
    val promptSuffix: String,
    val preferAnime: Boolean = false
) {
    AUTO("auto", "Standart", "", false),
    REALISTIC("realistic", "Realistik", "photorealistic photograph, natural lighting, DSLR lens, rich real textures, sharp focus", false),
    THREE_D("3d", "3D", "3D octane render, Pixar-grade volumetric lighting, smooth materials, high detail CGI", false),
    ANIME("anime", "Anime", "high quality anime illustration, crisp cel shading, vibrant harmonious colors, studio art", true),
    LOGO("logo", "Logo", "clean minimalist vector logo design, crisp geometric shapes, centered composition, solid clean background, brand mark", false)
}

enum class QuickImageEditAction(
    val id: String,
    val labelUz: String,
    val englishPrompt: String,
    val denoisingStrength: Double,
    val preferAnime: Boolean = false
) {
    ENHANCE(
        id = "enhance",
        labelUz = "Tiniqlashtirish",
        englishPrompt = "enhance sharpness, clarity, natural lighting, fine textures, ultra clean crisp high resolution version while keeping exact same subject and composition",
        denoisingStrength = 0.42
    ),
    CHANGE_BG(
        id = "change_bg",
        labelUz = "Fonini o'zgartirish",
        englishPrompt = "keep the exact main subject unchanged, replace the background with a stunning golden hour scenic modern backdrop, realistic lighting match",
        denoisingStrength = 0.62
    ),
    BW(
        id = "bw",
        labelUz = "Oq-qora qilish",
        englishPrompt = "classic dramatic black and white monochrome photography, rich contrast, silver gelatin film tones, exact same subject and composition",
        denoisingStrength = 0.48
    ),
    ANIME(
        id = "anime",
        labelUz = "Anime uslub",
        englishPrompt = "transform into vibrant high-detail Japanese anime illustration style, crisp lineart, cel shading, keeping exact same subject and pose",
        denoisingStrength = 0.70,
        preferAnime = true
    )
}

enum class ResponseStyleOption(
    val labelUz: String,
    val descriptionUz: String,
    val instruction: String
) {
    NORMAL(
        labelUz = "Oddiy",
        descriptionUz = "Muvozanatli, iliq va tushunarli javoblar",
        instruction = "Aniq, iliq, tabiiy va yaxshi tuzilgan javoblar bering."
    ),
    CONCISE(
        labelUz = "Ixcham",
        descriptionUz = "Qisqa, lo'nda va to'g'ridan-to'g'ri mohiyat",
        instruction = "Juda qisqa, lo'nda va faqat eng muhim fikrlarga asoslangan javob bering."
    ),
    EXPLANATORY(
        labelUz = "Tushuntiruvchi",
        descriptionUz = "Misollar bilan bosqichma-bosqich tushuntirish",
        instruction = "Mavzuni sodda tilda, hayotiy misollar va bosqichma-bosqich izohlar bilan chuqur tushuntiring."
    ),
    FORMAL(
        labelUz = "Rasmiy",
        descriptionUz = "Professional va ish uslubidagi ohang",
        instruction = "Professional, rasmiy va akademik uslubda aniq terminologiya bilan yozing."
    ),
    DEVELOPER(
        labelUz = "Dasturchi",
        descriptionUz = "Toza kod, arxitektura va texnik tafsilotlar",
        instruction = "Senior dasturchi sifatida toza, ishlaydigan fayllar, chekka holatlar va qisqa texnik tushuntirish bering."
    )
}

data class ArtifactItem(
    val id: String,
    val title: String,
    val language: String,
    val code: String,
    val conversationId: String = "",
    val conversationTitle: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val fileName: String = ""
) {
    val resolvedFileName: String
        get() = fileName.ifBlank { title }

    val lineCount: Int
        get() = if (code.isEmpty()) 0 else code.count { it == '\n' } + 1

    val isHtml: Boolean
        get() {
            val lang = language.lowercase().trim()
            val name = resolvedFileName.lowercase()
            return lang == "html" || lang == "htm" || lang == "xhtml" ||
                name.endsWith(".html") || name.endsWith(".htm")
        }

    val sizeLabel: String
        get() {
            val bytes = code.toByteArray(Charsets.UTF_8).size
            return when {
                bytes < 1024 -> "$bytes B"
                else -> String.format("%.1f KB", bytes / 1024.0)
            }
        }
}

data class QuickPromptCategory(
    val id: String,
    val labelUz: String,
    val prompts: List<String>
)

val DefaultQuickCategories = listOf(
    QuickPromptCategory(
        id = "image",
        labelUz = "Rasm yaratish",
        prompts = listOf(
            "Tungi Samarqand Registon maydonini futuristik neon uslubda chiroyli rasm qilib yarat",
            "Minimalist ko'k va olovrang ranglarda zamonaviy texnologik logo yasab ber",
            "Quyosh botishida tog'lar ustidagi shinam yog'och uyni realistik suratini yarat"
        )
    ),
    QuickPromptCategory(
        id = "code",
        labelUz = "Fayl yaratish",
        prompts = listOf(
            "Zamonaviy, animatsiyali interaktiv kalkulyator HTML faylini yarat",
            "Python'da Telegram bot uchun toza va tayyor main.py faylini yoz",
            "Ilon (Snake) o'yinini bitta chiroyli index.html faylida yasab ber"
        )
    ),
    QuickPromptCategory(
        id = "write",
        labelUz = "Yozish",
        prompts = listOf(
            "Ishga kirish uchun qisqa va ta'sirli cover letter yozib ber",
            "Yangi mobil ilova taqdimoti uchun jozibali HTML landing sahifa yarat",
            "Qisqa ilmiy-ommabop maqola rejasini ishlab chiq"
        )
    ),
    QuickPromptCategory(
        id = "learn",
        labelUz = "O'rganish",
        prompts = listOf(
            "Neyron tarmoqlar qanday ishlashini oddiy misol bilan tushuntir",
            "Ingliz tilida B2 dan C1 ga chiqish uchun 30 kunlik reja",
            "Kvant kompyuterlari haqida sodda va qiziqarli izoh"
        )
    ),
    QuickPromptCategory(
        id = "analyze",
        labelUz = "Tahlil qilish",
        prompts = listOf(
            "Kichik biznes uchun interaktiv SWOT dashboard HTML fayl yarat",
            "Kotlin va Flutter texnologiyalarini jadvalda solishtir",
            "Kunlik vaqtni samarali boshqarish tizimini taklif qil"
        )
    ),
    QuickPromptCategory(
        id = "ideas",
        labelUz = "G'oyalar",
        prompts = listOf(
            "Talabalar uchun 5 ta foydali mobil ilova g'oyasi",
            "Dam olish kunlari uchun ijodiy loyiha g'oyalari",
            "IT startup boshlash uchun dolzarb muammolar ro'yxati"
        )
    )
)
