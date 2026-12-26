package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.MessageDoc
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "AlderAiService"
private const val PRIMARY_TIMEOUT_MS = 35_000L
private const val FALLBACK_TIMEOUT_MS = 45_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class ClaudeAiService {
    private val openTextFallback by lazy { OpenAiHordeTextClient() }

    private val titleModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AlderModelOption.SPARK.backendModelId,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
                maxOutputTokens = 64
            },
            systemInstruction = content {
                text("Foydalanuvchi xabari uchun 2–5 so'zli qisqa, aniq suhbat sarlavhasini xuddi shu tilda qaytaring. Qo'shtirnoq, nuqta yoki qo'shimcha izoh yozmang.")
            }
        )
    }

    private fun buildSystemPrompt(
        modelOption: AlderModelOption,
        style: ResponseStyleOption,
        extendedThinking: Boolean,
        customInstructions: String,
        projectInstructions: String
    ): String = buildString {
        appendLine(modelOption.specializedInstruction)
        appendLine("Sizning nomingiz: ${modelOption.displayName} (Alder agent oilasi).")
        appendLine("Foydalanuvchi qaysi tilda yozsa, o'sha tilda (asosan o'zbek tilida) tabiiy va ravon javob bering.")
        appendLine("Uslub ko'rsatmasi: ${style.instruction}")
        appendLine()
        appendLine("FAYLLAR VA ARTEFAKTLAR QOIDASI (JUDA MUHIM):")
        appendLine("1. FAQAT foydalanuvchi aniq kod, veb-sahifa, HTML, o'yin, skript, Python, Kotlin, JS, CSS, JSON, XML, SQL, Markdown, CSV yoki fayl yaratishni so'raganda `<file name=\"fayl_nomi.ext\" lang=\"til\">...</file>` tegida bering. Oddiy suhbat, savol-javob yoki rasmga oid so'rovlarda HECH QACHON HTML yoki kod yozmang!")
        appendLine("2. HTML sahifa, o'yin, animatsiya yoki veb-ilova so'ralganda (agar ko'p fayl/ZIP so'ramagan bo'lsa), CSS va JS ni bitta `index.html` fayli ichiga (<style> va <script> bilan) yozing — shunda foydalanuvchi ilova ichida darhol 'Ko'rish (Run)' tugmasi bilan ishlatib ko'ra oladi.")
        appendLine("3. Agar ko'p faylli loyiha yoki ZIP tuzilma so'ralsa, har bir faylni alohida `<file name=\"...\" lang=\"...\">...</file>` tegida bering.")
        appendLine("4. Hech qachon `// qolgan qismi shu tarzda` yoki `...` deb qisqartirmang — to'liq va ishlaydigan fayl yarating.")
        appendLine()
        appendLine("RASM CHIZISH, DAVOMIY TAHRIRLASH VA SUHBAT XOTIRASI QOIDASI (JUDA MUHIM):")
        appendLine("1. Siz ushbu suhbatdagi barcha oldingi xabarlar, yuborilgan fayllar, rasmlar va chizilgan rasmlarni eslab turasiz. Foydalanuvchi 'shuni', 'oq qilib ber', 'rangini o'zgartir', 'fonini tungi qil', 'daraxt qo'sh', 'chiroyliroq qil' kabi qisqa davomiy xabar yozsa, avvalgi xabar va rasm kontekstiga tayaning!")
        appendLine("2. Agar foydalanuvchi rasm/surat/logo/banner/poster/oboy/portret chizish/yaratish yoki OLDINGI rasmni o'zgartirishni so'rasa (va aniq HTML/SVG/CSS/JS/Python/kod/sayt/o'yin so'ramagan bo'lsa), HECH QACHON HTML, SVG yoki Canvas kodi yozmang!")
        appendLine("3. Buning o'rniga FAQAT bitta teg qaytaring:")
        appendLine("<generate_image>oldingi kontekstni inobatga olgan batafsil inglizcha rasm tavsifi</generate_image>")
        appendLine("Ilova ushbu tegni avtomatik tutib olib, foydalanuvchiga haqiqiy rasm chizib beradi.")
        appendLine()
        if (extendedThinking || modelOption != AlderModelOption.SPARK) {
            appendLine("FIKRLASH JARAYONI (CLAUDE USLUBIDA):")
            appendLine("Javobni boshlashdan oldin <thinking> va </thinking> teglari ichida muammoni bosqichma-bosqich qisqa va mantiqiy tahlil qiling: nima so'raldi, qanday fayl(lar) kerak, arxitektura va asosiy qarorlar. So'ngra </thinking> dan keyin foydalanuvchiga yakuniy javob va <file> kartochkalarini bering.")
        } else {
            appendLine("Fayl yaratish yoki murakkab savollarda javobdan oldin <thinking>...</thinking> tegida 2-3 jumla qisqa reja yozishingiz mumkin.")
        }
        if (projectInstructions.isNotBlank()) {
            appendLine()
            appendLine("Loyiha bo'yicha maxsus ko'rsatma:")
            appendLine(projectInstructions.trim())
        }
        if (customInstructions.isNotBlank()) {
            appendLine()
            appendLine("Foydalanuvchining shaxsiy ko'rsatmalari:")
            appendLine(customInstructions.trim())
        }
    }

    private fun createModel(
        backendModelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = backendModelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content {
            text(systemPrompt)
        }
    )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private fun shouldFallbackToOpenText(error: Throwable): Boolean {
        val raw = "${ImageGenService.unwrapErrorMessage(error)} ${error.message.orEmpty()}".lowercase()
        return "app check" in raw ||
            "403" in raw ||
            "permission_denied" in raw ||
            "quota" in raw ||
            "429" in raw ||
            "resource_exhausted" in raw ||
            "billing" in raw ||
            "blaze" in raw ||
            "unavailable" in raw ||
            "overloaded" in raw ||
            "503" in raw ||
            "504" in raw ||
            "something unexpected happened" in raw
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel?,
        block: suspend (GenerativeModel) -> T
    ): T {
        if (fallback == null) {
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(primary) }
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamReply(
        modelOption: AlderModelOption,
        historyMessages: List<MessageDoc>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        attachedFileContext: String? = null,
        style: ResponseStyleOption,
        extendedThinking: Boolean,
        customInstructions: String,
        projectInstructions: String,
        onChunk: (accumulatedText: String) -> Unit
    ): String {
        val systemPrompt = buildSystemPrompt(
            modelOption = modelOption,
            style = style,
            extendedThinking = extendedThinking,
            customInstructions = customInstructions,
            projectInstructions = projectInstructions
        )
        val primaryModel = createModel(
            backendModelName = modelOption.backendModelId,
            level = modelOption.thinkingLevel,
            systemPrompt = systemPrompt
        )
        val fallbackModel = if (modelOption.needsFallback) {
            createModel(
                backendModelName = AlderModelOption.SPARK.backendModelId,
                level = ThinkingLevel.MINIMAL,
                systemPrompt = systemPrompt
            )
        } else {
            null
        }

        val mergedTurns = mutableListOf<Pair<String, String>>()
        historyMessages
            .filter { !it.errorFlag && (it.content.isNotBlank() || it.imagePath != null) }
            .takeLast(24)
            .forEach { msg ->
                val role = if (msg.role == "user") "user" else "model"
                val textBody = when {
                    msg.imagePath != null && role == "model" ->
                        "[Bu javobda foydalanuvchiga haqiqiy rasm chizib/yaratib berilgan] ${msg.content}".trim()
                    msg.imagePath != null && role == "user" ->
                        "[Foydalanuvchi rasm biriktirdi] ${msg.content}".trim()
                    else -> msg.content.trim()
                }
                if (textBody.isBlank()) return@forEach
                if (mergedTurns.isEmpty() && role == "model") return@forEach
                val prev = mergedTurns.lastOrNull()
                if (prev != null && prev.first == role) {
                    mergedTurns[mergedTurns.lastIndex] = role to "${prev.second}\n$textBody"
                } else {
                    mergedTurns.add(role to textBody)
                }
            }
        // Live turn is always "user", so strip a trailing "user" from history to avoid consecutive user turns
        if (mergedTurns.lastOrNull()?.first == "user") {
            mergedTurns.removeAt(mergedTurns.lastIndex)
        }
        val chatHistory: List<Content> = mergedTurns.map { (role, textBody) ->
            content(role = role) { text(textBody) }
        }

        val combinedPrompt = buildString {
            if (!attachedFileContext.isNullOrBlank()) {
                appendLine(attachedFileContext)
                appendLine()
            }
            if (userPrompt.isNotBlank()) {
                append(userPrompt)
            } else if (attachedBitmap != null) {
                append("Ushbu rasmni tahlil qilib, batafsil tushuntirib ber.")
            } else if (!attachedFileContext.isNullOrBlank()) {
                append("Ushbu biriktirilgan fayl/arxivni tahlil qilib, tuzilmasini tushuntir va yaxshilash bo'yicha tavsiyalar ber.")
            }
        }

        val userContent = content("user") {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(combinedPrompt)
        }

        return try {
            runWithFallback(primaryModel, fallbackModel) { model ->
                val chat = model.startChat(history = chatHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(userContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Firebase AI timed out; trying open AI Horde text fallback", e)
                val openReply = openTextFallback.generateReply(
                    modelOption = modelOption,
                    mergedTurns = mergedTurns,
                    userPrompt = combinedPrompt,
                    hasAttachedBitmap = attachedBitmap != null,
                    customInstructions = customInstructions,
                    projectInstructions = projectInstructions
                )
                onChunk(openReply)
                openReply
            } else {
                throw e
            }
        } catch (e: Exception) {
            if (!shouldFallbackToOpenText(e)) throw e
            Log.w(TAG, "Firebase AI blocked/unavailable (${e.message}); trying open AI Horde text fallback", e)
            val openReply = try {
                openTextFallback.generateReply(
                    modelOption = modelOption,
                    mergedTurns = mergedTurns,
                    userPrompt = combinedPrompt,
                    hasAttachedBitmap = attachedBitmap != null,
                    customInstructions = customInstructions,
                    projectInstructions = projectInstructions
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (fe: Exception) {
                Log.w(TAG, "Open AI Horde text fallback also failed", fe)
                throw e
            }
            onChunk(openReply)
            openReply
        }
    }

    suspend fun generateTitle(firstUserMessage: String): String? {
        return try {
            withTimeout(10_000L) {
                val response = titleModel.generateContent(firstUserMessage.take(300))
                response.text
                    ?.replace("\"", "")
                    ?.replace("*", "")
                    ?.trim()
                    ?.take(48)
                    ?.takeIf { it.isNotBlank() }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Auto-title generation failed", e)
            null
        }
    }
}
