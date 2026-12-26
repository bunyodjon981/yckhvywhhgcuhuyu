package com.example.ai

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.TextPart
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.random.Random

private const val TAG = "AlderImageGen"
private const val PRIMARY_GEMINI_TIMEOUT_MS = 25_000L
private const val PROMPT_HELPER_TIMEOUT_MS = 16_000L
private const val AI_HORDE_TOTAL_TIMEOUT_MS = 120_000L
private const val AI_HORDE_POLL_INTERVAL_MS = 3_000L
private const val POLLINATIONS_TIMEOUT_MS = 45_000L

private const val FALLBACK_GEMINI_IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val AI_HORDE_BASE_URL = "https://stablehorde.net/api/v2"
private const val AI_HORDE_PUBLIC_ANON_KEY = "0000000000"
private const val AI_HORDE_CLIENT_AGENT = "AlderAgent:1.0:alder-agent@example.com"
private const val POLLINATIONS_BASE_URL = "https://image.pollinations.ai/prompt/"

private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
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

data class GeneratedImageResult(
    val bitmap: Bitmap,
    val captionText: String,
    val usedModelId: String
)

class ImageGenService {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val promptTranslatorModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AlderModelOption.SPARK.backendModelId,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
                maxOutputTokens = 260
            },
            systemInstruction = content {
                text(
                    "You convert user image requests (often in Uzbek, Russian, or English) into ONE concise, vivid, faithful English image generation prompt. " +
                        "Preserve EVERY exact subject, object, color, count, pose, clothing, setting, and any requested text inside quotes. " +
                        "Do NOT invent unrelated objects or change what the user asked for. " +
                        "Output ONLY the plain English prompt (max 50 words), no quotes, no preamble, no markdown."
                )
            }
        )
    }

    private fun createImageModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )

    private val modelCache = mutableMapOf<String, GenerativeModel>()
    @Volatile
    private var cachedHordeModelsGeneral: List<String> = emptyList()
    @Volatile
    private var cachedHordeModelsAnime: List<String> = emptyList()
    @Volatile
    private var cachedHordeModelsAtMs: Long = 0L

    private fun getOrCreateModel(modelName: String): GenerativeModel =
        synchronized(modelCache) {
            modelCache.getOrPut(modelName) { createImageModel(modelName) }
        }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = "${e.message.orEmpty()} ${e.cause?.message.orEmpty()}".lowercase()
            if ("app check" in msg || "billing" in msg || "blaze" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun shouldFallbackToFreeGrid(error: Throwable): Boolean {
        if (error is QuotaExceededException || error is RequestTimeoutException) return true
        val raw = "${unwrapErrorMessage(error)} ${error.message.orEmpty()}".lowercase()
        if ("safety" in raw || "blocked" in raw || "prohibited" in raw) return false
        return "quota" in raw ||
            "429" in raw ||
            "402" in raw ||
            "resource_exhausted" in raw ||
            "billing" in raw ||
            "blaze" in raw ||
            "pay-as-you-go" in raw ||
            "not enabled" in raw ||
            "not found" in raw ||
            "404" in raw ||
            "unsupported" in raw ||
            "unavailable" in raw ||
            "overloaded" in raw ||
            "503" in raw ||
            "504" in raw ||
            "403" in raw ||
            "app check" in raw ||
            "permission_denied" in raw ||
            "something unexpected happened" in raw
    }

    suspend fun generateOrEditImage(
        modelOption: AlderModelOption,
        userPrompt: String,
        inputBitmap: Bitmap? = null,
        aspectRatio: ImageAspectRatio = ImageAspectRatio.SQUARE,
        styleOption: ImageStyleOption = ImageStyleOption.AUTO,
        quickEdit: QuickImageEditAction? = null
    ): GeneratedImageResult {
        val basePrompt = quickEdit?.englishPrompt ?: userPrompt.trim().ifBlank {
            if (inputBitmap != null) "Enhance lighting, sharpness, and overall visual quality while keeping the exact same subject."
            else "Beautiful modern scenic artwork, crisp lighting, harmonious colors"
        }
        val cleanPrompt = buildString {
            append(basePrompt)
            if (quickEdit == null && styleOption.promptSuffix.isNotBlank()) {
                append(", ")
                append(styleOption.promptSuffix)
            }
            if (inputBitmap == null && quickEdit == null && aspectRatio != ImageAspectRatio.SQUARE) {
                append(", ")
                append(aspectRatio.promptHint)
            }
        }

        // 1. Primary: Native Gemini image generation/editing (when Blaze plan is active)
        val geminiResult = tryGeminiImage(modelOption, cleanPrompt, inputBitmap)
        if (geminiResult != null) return geminiResult

        // Translate user request faithfully into English so community image models match exactly
        val englishPrompt = if (quickEdit != null) {
            quickEdit.englishPrompt
        } else {
            val translated = buildFaithfulEnglishPrompt(basePrompt, modelOption, inputBitmap)
            buildString {
                append(translated)
                if (styleOption.promptSuffix.isNotBlank()) {
                    append(", ")
                    append(styleOption.promptSuffix)
                }
                if (inputBitmap == null && aspectRatio != ImageAspectRatio.SQUARE) {
                    append(", ")
                    append(aspectRatio.promptHint)
                }
            }
        }

        // 2. Secondary: AI Horde open community GPU grid (supports both txt2img AND real img2img editing!)
        var lastError: Exception? = null
        try {
            return generateWithAiHorde(
                modelOption = modelOption,
                englishPrompt = englishPrompt,
                inputBitmap = inputBitmap,
                aspectRatio = aspectRatio,
                styleOption = styleOption,
                quickEdit = quickEdit
            )
        } catch (e: CancellationException) {
            if (e is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                Log.w(TAG, "AI Horde timed out; checking fallback", e)
            } else {
                throw e
            }
        } catch (e: Exception) {
            lastError = e
            Log.w(TAG, "AI Horde failed; checking fallback", e)
        }

        // 3. Tertiary: Pollinations bare public endpoint (only for new txt2img — never discard an edit source photo)
        if (inputBitmap == null) {
            try {
                return generateWithPollinations(
                    modelOption = modelOption,
                    englishPrompt = englishPrompt,
                    isEditing = false,
                    aspectRatio = aspectRatio
                )
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.w(TAG, "Pollinations fallback also failed", e)
                if (lastError == null) lastError = e
            }
        }

        throw (lastError ?: IOException("Hozircha rasm serverlari band. Birozdan so'ng qayta urinib ko'ring."))
    }

    private suspend fun tryGeminiImage(
        modelOption: AlderModelOption,
        cleanPrompt: String,
        inputBitmap: Bitmap?
    ): GeneratedImageResult? {
        val finalPrompt = buildString {
            append(cleanPrompt)
            if (modelOption.imageStylePromptBoost.isNotBlank()) {
                append("\nStyle & quality direction: ")
                append(modelOption.imageStylePromptBoost)
            }
        }

        val primaryId = modelOption.imageBackendModelId
        val fallbackId = if (primaryId != FALLBACK_GEMINI_IMAGE_MODEL) FALLBACK_GEMINI_IMAGE_MODEL else null

        suspend fun runAttempt(modelId: String): GeneratedImageResult {
            val model = getOrCreateModel(modelId)
            val response = if (inputBitmap != null) {
                model.generateContent(
                    content {
                        image(inputBitmap)
                        text(finalPrompt)
                    }
                )
            } else {
                model.generateContent(finalPrompt)
            }

            val parts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            val imagePart = parts.filterIsInstance<ImagePart>().firstOrNull()
            val bitmap = imagePart?.image
                ?: throw IllegalStateException("Model rasm qaytarmadi.")
            val extraCaption = parts.filterIsInstance<TextPart>()
                .mapNotNull { it.text.takeIf(String::isNotBlank) }
                .joinToString("\n")
                .trim()

            return GeneratedImageResult(
                bitmap = bitmap,
                captionText = extraCaption,
                usedModelId = modelId
            )
        }

        return try {
            withTimeout(PRIMARY_GEMINI_TIMEOUT_MS) { runAttempt(primaryId) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini image model timed out; trying free grid", e)
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (fallbackId != null && isTransientFailure(e)) {
                try {
                    return withTimeout(PRIMARY_GEMINI_TIMEOUT_MS) { runAttempt(fallbackId) }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (fe: Exception) {
                    if (shouldFallbackToFreeGrid(fe)) return null
                    throw fe
                }
            }
            if (shouldFallbackToFreeGrid(e)) null else throw e
        }
    }

    private suspend fun buildFaithfulEnglishPrompt(
        userPrompt: String,
        modelOption: AlderModelOption,
        inputBitmap: Bitmap?
    ): String {
        return try {
            withTimeout(PROMPT_HELPER_TIMEOUT_MS) {
                val response = if (inputBitmap != null) {
                    promptTranslatorModel.generateContent(
                        content {
                            image(inputBitmap)
                            text(
                                "Carefully describe this exact photo (subject, appearance, clothing, pose, objects, colors, background, framing), " +
                                    "and faithfully apply the user's requested change: \"$userPrompt\". " +
                                    "Output ONE single concise English image generation prompt describing the resulting edited image accurately."
                            )
                        }
                    )
                } else {
                    val qualityHint = when (modelOption) {
                        AlderModelOption.SPARK -> ""
                        AlderModelOption.PRIME, AlderModelOption.ULTRA -> " Add subtle photorealistic lighting and crisp focus cues without changing any requested object."
                        else -> " Keep the composition crisp and clean without changing any requested object."
                    }
                    promptTranslatorModel.generateContent("User request: $userPrompt.$qualityHint")
                }
                response.text
                    ?.replace("\n", " ")
                    ?.replace("\"", "")
                    ?.trim()
                    ?.take(400)
                    ?.takeIf { it.isNotBlank() }
                    ?: userPrompt.take(400)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Gemini prompt translation unavailable; trying free translation fallback", e)
            val normalizedUz = normalizeUzbekImageRequest(userPrompt)
            val translated = translateUzbekFallback(normalizedUz) ?: stripUzbekCommandWords(normalizedUz)
            stripCommandVerbPrefix(translated).ifBlank { normalizedUz }.take(380)
        }
    }

    private fun normalizeUzbekImageRequest(raw: String): String {
        return raw.trim()
            .replace(Regex("\\bmazara(si|ni|sini|lar)?\\b", RegexOption.IGNORE_CASE), "manzara")
            .replace(Regex("\\bmoshina(si|ni|sini|lar)?\\b", RegexOption.IGNORE_CASE), "mashina")
            .replace(Regex("\\brsm\\b", RegexOption.IGNORE_CASE), "rasm")
            .replace(Regex("\\bchizber\\b", RegexOption.IGNORE_CASE), "chizib ber")
            .replace(Regex("\\byasaber\\b", RegexOption.IGNORE_CASE), "yasab ber")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun stripUzbekCommandWords(text: String): String {
        return text
            .replace(
                Regex(
                    """\b(iltimos|menga|bizga|rasm|rasmi|rasmini|rasmni|rasmga|surat|surati|suratini|suratni|foto|tasvir|tasvirini|chiz|chizib|chizing|chizish|yasa|yasab|yasang|yarat|yaratib|yarating|yaratish|qil|qilib|qiling|ber|bering|tayyorla|tayyorlab|kerak|zo'r|zor|juda)\b""",
                    RegexOption.IGNORE_CASE
                ),
                " "
            )
            .replace(Regex("\\s+"), " ")
            .trim()
            .ifBlank { text }
    }

    private fun stripCommandVerbPrefix(prompt: String): String {
        var cleaned = prompt.trim()
            .trim('"', '\'', '.', '!', '?')
            .replace(Regex("\\s+"), " ")
        val leadingCommand = Regex(
            """^(?:please\s+)?(?:can you\s+|could you\s+)?(?:draw|paint|create|generate|make|render|design|sketch|illustrate|produce|show)(?:\s+me)?\s+(?:a|an|the)?\s*(?:very\s+|super\s+|nice\s+|good\s+|beautiful\s+)?(?:image|picture|photo|illustration|painting|drawing|artwork|portrait|graphic|pic)?\s*(?:of\s+)?""",
            RegexOption.IGNORE_CASE
        )
        val stripped = leadingCommand.replaceFirst(cleaned, "").trim()
        if (stripped.length >= 3) cleaned = stripped
        return cleaned.trim('.', ',', ' ', '"', '\'')
    }

    private suspend fun translateUzbekFallback(text: String): String? {
        val clean = text.trim().take(320)
        if (clean.isBlank()) return null
        return try {
            withTimeout(8_000L) {
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val body = executeGetText("https://api.mymemory.translated.net/get?q=$encoded&langpair=uz|en")
                val json = JSONObject(body)
                val translated = json.optJSONObject("responseData")
                    ?.optString("translatedText")
                    ?.trim()
                    ?.replace("\n", " ")
                    ?.take(380)
                    .orEmpty()
                if (translated.isNotBlank() && !translated.contains("MYMEMORY WARNING", ignoreCase = true)) {
                    translated
                } else {
                    null
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Free translation fallback failed", e)
            null
        }
    }

    private suspend fun fetchActiveHordeModels(preferAnime: Boolean): List<String> {
        val now = System.currentTimeMillis()
        if (now - cachedHordeModelsAtMs < 10 * 60_000L) {
            val hit = if (preferAnime) cachedHordeModelsAnime else cachedHordeModelsGeneral
            if (hit.isNotEmpty()) return hit
        }
        return try {
            val bodyStr = executeGetText("$AI_HORDE_BASE_URL/status/models?type=image&model_state=known")
            val array = JSONArray(bodyStr)
            val generalScored = mutableListOf<Triple<String, Int, Int>>() // name, priority, eta
            val animeScored = mutableListOf<Triple<String, Int, Int>>()

            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                val lower = name.lowercase()
                val workers = obj.optInt("count", 0)
                val eta = obj.optInt("eta", 999)
                if (name.isBlank() || workers < 1) continue

                // Always exclude inpainting, NSFW, furry, pony, and hyper-narrow niche models
                val isExcluded = listOf(
                    "inpainting", "nsfw", "hentai", "yiff", "furry", "pony",
                    "babes", "waifu", "explicit", "rpg", "pixel", "app icon",
                    "illustrious", "afterdark", "booru", "mature"
                ).any { it in lower }
                if (isExcluded) continue

                val isAnime = listOf("anime", "anima", "meinamix", "anything", "counterfeit", "orangemix", "526mix").any { it in lower }
                if (isAnime) {
                    val score = workers * 10 - (eta / 30).coerceAtMost(20)
                    animeScored.add(Triple(name, score, eta))
                } else {
                    val preferredBonus = when {
                        "realistic vision" in lower -> 100
                        "icbinp xl" in lower -> 95
                        "deliberate" in lower -> 92
                        "juggernaut xl" in lower -> 90
                        "absolutereality" in lower -> 88
                        "icbinp" in lower -> 86
                        "albedobase xl 3" in lower -> 84
                        "albedobase xl" in lower -> 82
                        "epicrealism" in lower -> 80
                        "dreamshaper" in lower -> 78
                        "project unreal" in lower -> 72
                        else -> 0
                    }
                    if (preferredBonus > 0 || workers >= 2) {
                        val score = preferredBonus + (workers * 6) - (eta / 25).coerceAtMost(35)
                        generalScored.add(Triple(name, score, eta))
                    }
                }
            }

            val topGeneral = generalScored
                .sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenBy { it.third })
                .map { it.first }
                .take(6)
            val topAnime = animeScored
                .sortedWith(compareByDescending<Triple<String, Int, Int>> { it.second }.thenBy { it.third })
                .map { it.first }
                .take(4)

            if (topGeneral.isNotEmpty() || topAnime.isNotEmpty()) {
                cachedHordeModelsGeneral = topGeneral
                cachedHordeModelsAnime = topAnime
                cachedHordeModelsAtMs = now
            }
            if (preferAnime && topAnime.isNotEmpty()) topAnime else topGeneral
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not fetch live AI Horde model list; using safe defaults", e)
            if (preferAnime) {
                listOf("Anything v5", "MeinaMix")
            } else {
                listOf("Realistic Vision", "Deliberate", "AbsoluteReality", "ICBINP XL", "Juggernaut XL")
            }
        }
    }

    private fun prepareSourceImageForHorde(bitmap: Bitmap): Triple<String, Int, Int> {
        val maxSide = 512
        val srcW = bitmap.width.coerceAtLeast(1)
        val srcH = bitmap.height.coerceAtLeast(1)
        val scale = minOf(maxSide.toFloat() / srcW, maxSide.toFloat() / srcH, 1f)
        // AI Horde requires width/height to be multiples of 64 within 64..512 for free anonymous img2img
        val outW = (((srcW * scale) / 64f).roundToInt() * 64).coerceIn(256, maxSide)
        val outH = (((srcH * scale) / 64f).roundToInt() * 64).coerceIn(256, maxSide)
        val resized = if (srcW != outW || srcH != outH) {
            Bitmap.createScaledBitmap(bitmap, outW, outH, true)
        } else {
            bitmap
        }
        val baos = ByteArrayOutputStream()
        resized.compress(Bitmap.CompressFormat.JPEG, 86, baos)
        if (resized !== bitmap) {
            resized.recycle()
        }
        val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
        return Triple(base64, outW, outH)
    }

    private fun chooseDenoisingStrength(promptLower: String): Double {
        return when {
            listOf("anime", "manga", "cartoon", "multfilm", "sketch", "oil painting", "watercolor", "3d", "cyberpunk").any { it in promptLower } -> 0.70
            listOf("add ", "add,", "with ", "put ", "place ", "wearing", "glasses", "hat", "tree", "dog", "cat", "replace", "remove", "background", "sky", "night", "snow", "rain", "qo'sh", "qosh", "olib tashla", "orqa fon", "fonini").any { it in promptLower } -> 0.62
            listOf("white", "black", "red", "blue", "green", "yellow", "gold", "silver", "recolor", "color", "brighter", "darker", "enhance", "sharp", "clean", "oq", "qora", "qizil", "rang").any { it in promptLower } -> 0.52
            else -> 0.58
        }
    }

    private suspend fun generateWithAiHorde(
        modelOption: AlderModelOption,
        englishPrompt: String,
        inputBitmap: Bitmap?,
        aspectRatio: ImageAspectRatio = ImageAspectRatio.SQUARE,
        styleOption: ImageStyleOption = ImageStyleOption.AUTO,
        quickEdit: QuickImageEditAction? = null
    ): GeneratedImageResult = withTimeout(AI_HORDE_TOTAL_TIMEOUT_MS) {
        val isEditing = inputBitmap != null
        val steps = when (modelOption) {
            AlderModelOption.SPARK -> if (isEditing) 24 else 20
            AlderModelOption.PRIME, AlderModelOption.ULTRA -> 26
            else -> 24
        }
        val cleanSubject = stripCommandVerbPrefix(englishPrompt).ifBlank { englishPrompt.trim() }
        val lowerSubject = cleanSubject.lowercase()
        val preferAnime = quickEdit?.preferAnime == true ||
            styleOption.preferAnime ||
            listOf("anime", "manga", "cartoon", "multfilm", "chibi").any { it in lowerSubject }
        val qualitySuffix = when {
            quickEdit != null -> "preserve exact subject and framing, seamless natural result, crisp detail"
            preferAnime -> "high detail, crisp linework, vibrant balanced colors"
            styleOption == ImageStyleOption.LOGO || "logo" in lowerSubject || "icon" in lowerSubject ->
                "clean vector design, sharp geometric lines, balanced composition, centered"
            isEditing -> "preserve original subject, pose, and composition, seamless natural edit, sharp focus, realistic lighting"
            else -> "highly detailed, sharp focus, rich natural lighting, realistic textures, masterpiece"
        }
        val negativePrompt = if (styleOption == ImageStyleOption.LOGO || "logo" in lowerSubject || "icon" in lowerSubject || "poster" in lowerSubject || "banner" in lowerSubject || "text" in lowerSubject) {
            "blurry, low quality, distorted, deformed, watermark, signature, ugly, bad anatomy, cropped"
        } else {
            "blurry, low quality, distorted, deformed, watermark, text, logo, signature, ugly, bad anatomy, cropped, extra limbs, out of frame"
        }
        val combinedPrompt = "$cleanSubject, $qualitySuffix ### $negativePrompt"
        val rawModels = fetchActiveHordeModels(preferAnime = preferAnime)
        val activeModels = if (isEditing && !preferAnime) {
            rawModels.filterNot { "xl" in it.lowercase() }.ifEmpty { rawModels }
        } else {
            rawModels
        }
        val encodedSource = inputBitmap?.let { prepareSourceImageForHorde(it) }
        val targetWidth = encodedSource?.second ?: aspectRatio.hordeWidth
        val targetHeight = encodedSource?.third ?: aspectRatio.hordeHeight

        val payload = JSONObject().apply {
            put("prompt", combinedPrompt)
            if (encodedSource != null) {
                put("source_image", encodedSource.first)
                put("source_processing", "img2img")
            }
            put(
                "params",
                JSONObject().apply {
                    // Stay strictly within AI Horde's free anonymous quota (<= 512px & steps <= 26, zero KudosUpfront errors)
                    put("width", targetWidth)
                    put("height", targetHeight)
                    put("steps", steps)
                    put("cfg_scale", if (isEditing) 8.0 else 7.5)
                    put("sampler_name", "k_euler_a")
                    put("n", 1)
                    if (encodedSource != null) {
                        put("denoising_strength", quickEdit?.denoisingStrength ?: chooseDenoisingStrength(lowerSubject))
                    }
                }
            )
            // Always route ALL Alder models (including SPARK) through curated general-purpose workers
            // so prompts never land on random NSFW/pony/anime finetunes that ignore natural language
            if (activeModels.isNotEmpty()) {
                put("models", JSONArray(activeModels))
            }
            put("nsfw", false)
            put("censor_nsfw", true)
            put("r2", true)
            put("shared", false)
        }

        val submitBody = try {
            executePostJson("$AI_HORDE_BASE_URL/generate/async", payload.toString())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (payload.has("models")) {
                payload.remove("models")
                Log.w(TAG, "AI Horde model pool rejected request; retrying with any free worker", e)
                executePostJson("$AI_HORDE_BASE_URL/generate/async", payload.toString())
            } else {
                throw e
            }
        }
        val submitJson = JSONObject(submitBody)
        val requestId = submitJson.optString("id").trim()
        if (requestId.isBlank()) {
            val msg = submitJson.optString("message").ifBlank { "Rasm navbatiga qo'yib bo'lmadi." }
            throw IOException(msg)
        }

        // Poll until the community worker finishes rendering
        while (true) {
            delay(AI_HORDE_POLL_INTERVAL_MS)
            currentCoroutineContext().ensureActive()
            val checkBody = executeGetText("$AI_HORDE_BASE_URL/generate/check/$requestId")
            val checkJson = JSONObject(checkBody)
            if (checkJson.optBoolean("faulted", false)) {
                throw IOException("Rasm yaratishda server xatoligi yuz berdi. Qayta urinib ko'ring.")
            }
            if (checkJson.optBoolean("done", false)) {
                break
            }
        }

        val statusBody = executeGetText("$AI_HORDE_BASE_URL/generate/status/$requestId")
        val statusJson = JSONObject(statusBody)
        val generations = statusJson.optJSONArray("generations")
            ?: throw IOException("Rasm natijasi bo'sh qaytdi.")
        if (generations.length() == 0) {
            throw IOException("Rasm yaratilmadi. So'rovni biroz boshqacha yozib ko'ring.")
        }

        val firstGen = generations.getJSONObject(0)
        if (firstGen.optBoolean("censored", false)) {
            throw IllegalStateException("Ushbu so'rov xavfsizlik filtri tufayli bloklandi. Tasvirni boshqacha yozib ko'ring.")
        }

        val imgField = firstGen.optString("img").trim()
        if (imgField.isBlank()) {
            throw IOException("Rasm ma'lumoti bo'sh qaytdi.")
        }

        val bitmap = if (imgField.startsWith("http://") || imgField.startsWith("https://")) {
            fetchImageBitmap(imgField)
        } else {
            val bytes = Base64.decode(imgField, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IOException("Olingan rasmni ochib bo'lmadi.")
        }

        val modelUsed = firstGen.optString("model").ifBlank { "Community AI" }
        val caption = if (isEditing) {
            "Rasm asosida yangilangan tasvir tayyor (${modelOption.displayName})."
        } else {
            "Rasm tayyor (${modelOption.displayName} • ${modelOption.imageQualityLabelUz})."
        }

        GeneratedImageResult(
            bitmap = bitmap,
            captionText = caption,
            usedModelId = "aihorde:$modelUsed"
        )
    }

    private suspend fun generateWithPollinations(
        modelOption: AlderModelOption,
        englishPrompt: String,
        isEditing: Boolean,
        aspectRatio: ImageAspectRatio = ImageAspectRatio.SQUARE
    ): GeneratedImageResult = withTimeout(POLLINATIONS_TIMEOUT_MS) {
        val sanitized = englishPrompt
            .replace("/", " ")
            .replace("\\", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(360)
        val encodedPrompt = URLEncoder.encode(sanitized, "UTF-8").replace("+", "%20")
        val width = if (modelOption == AlderModelOption.SPARK) aspectRatio.hordeWidth else aspectRatio.pollWidth
        val height = if (modelOption == AlderModelOption.SPARK) aspectRatio.hordeHeight else aspectRatio.pollHeight
        val seed = Random.nextInt(100_000, 999_999_999)
        // Omit paid model flags to use the bare public tier cleanly
        val url = "$POLLINATIONS_BASE_URL$encodedPrompt?width=$width&height=$height&seed=$seed&nologo=true"
        val bitmap = fetchImageBitmap(url)
        val caption = if (isEditing) {
            "Rasm asosida yangilangan tasvir tayyor (${modelOption.displayName})."
        } else {
            "Rasm tayyor (${modelOption.displayName} • ${modelOption.imageQualityLabelUz})."
        }
        GeneratedImageResult(
            bitmap = bitmap,
            captionText = caption,
            usedModelId = "pollinations-default"
        )
    }

    private suspend fun executePostJson(url: String, jsonBody: String): String = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            val request = Request.Builder()
                .url(url)
                .header("Content-Type", "application/json")
                .header("apikey", AI_HORDE_PUBLIC_ANON_KEY)
                .header("Client-Agent", AI_HORDE_CLIENT_AGENT)
                .post(jsonBody.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val text = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            val errMsg = try {
                                JSONObject(text).optString("message").ifBlank { "HTTP ${res.code}" }
                            } catch (_: Exception) {
                                "HTTP ${res.code}"
                            }
                            if (cont.isActive) cont.resumeWithException(IOException("Rasm navbati xatoligi: $errMsg"))
                            return
                        }
                        if (cont.isActive) cont.resume(text)
                    }
                }
            })
        }
    }

    private suspend fun executeGetText(url: String): String = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("Client-Agent", AI_HORDE_CLIENT_AGENT)
                .get()
                .build()

            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val text = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            if (cont.isActive) cont.resumeWithException(IOException("HTTP ${res.code}"))
                            return
                        }
                        if (cont.isActive) cont.resume(text)
                    }
                }
            })
        }
    }

    private suspend fun fetchImageBitmap(url: String): Bitmap = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            val request = Request.Builder()
                .url(url)
                .header("Accept", "image/*")
                .header("User-Agent", "AlderAgentAndroid/1.0")
                .get()
                .build()

            val call: Call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }

            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        if (!res.isSuccessful) {
                            val code = res.code
                            val msg = when (code) {
                                402 -> "Bepul rasm serveri hozircha band (402). Birozdan so'ng qayta urinib ko'ring."
                                429 -> "Rasm xizmati vaqtincha band (429). Birozdan so'ng qayta urinib ko'ring."
                                502, 503, 504 -> "Rasm serveri vaqtincha yuklama ostida ($code). Birozdan so'ng qayta urinib ko'ring."
                                else -> "Rasm yuklab olinmadi (HTTP $code)."
                            }
                            if (cont.isActive) cont.resumeWithException(IOException(msg))
                            return
                        }
                        val contentType = res.header("Content-Type").orEmpty().lowercase()
                        if (contentType.isNotEmpty() && !contentType.startsWith("image/") && contentType != "application/octet-stream") {
                            if (cont.isActive) {
                                cont.resumeWithException(IOException("Rasm o'rniga noto'g'ri format qaytdi. Qayta urinib ko'ring."))
                            }
                            return
                        }
                        val bytes = res.body?.bytes()
                        if (bytes == null || bytes.size < 1024) {
                            if (cont.isActive) {
                                cont.resumeWithException(IOException("Rasm fayli bo'sh qaytdi. Qayta urinib ko'ring."))
                            }
                            return
                        }
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bitmap == null || bitmap.width < 64 || bitmap.height < 64) {
                            if (cont.isActive) {
                                cont.resumeWithException(IOException("Olingan rasmni ochib bo'lmadi. Qayta urinib ko'ring."))
                            }
                            return
                        }
                        if (cont.isActive) cont.resume(bitmap)
                    }
                }
            })
        }
    }

    companion object {
        private val CODE_EXCLUDE_REGEX = Regex(
            """\b(html|htm|css|javascript|typescript|python|kotlin|java|c\+\+|php|sql|json|xml|csv|yaml|zip|script|skript|kod|kodini|kodni|sayt|veb|web|dashboard|landing|kalkulyator|calculator|bot|dastur|ilova|app|android|api|funksiya|function|class|o'yin|oyin|game|snake|tetris|svg|canvas|fayl|file|index\.html|main\.py)\b""",
            RegexOption.IGNORE_CASE
        )

        private val IMAGE_NOUN_REGEX = Regex(
            """\b(rasm|rasmi|rasmini|rasmga|rasmlar|rsm|surat|surati|suratini|suratlar|foto|fotografiya|tasvir|tasvirini|chizma|chizmasini|logo|logotip|logotipi|emblema|gerb|icon|ikonka|banner|poster|afisha|muqova|oblojka|oboy|wallpaper|fon|avatar|stiker|sticker|portret|peyzaj|manzara|illyustratsiya|ilustratsiya|illustration|image|img|picture|pic|photo|artwork|art|painting|sketch|karikatura|multfilm|anime|kartinka|изображение|картинк\w*|фото|рисунок|логотип|постер|баннер|аватар|обои)\b""",
            RegexOption.IGNORE_CASE
        )

        private val IMAGE_ACTION_REGEX = Regex(
            """\b(chiz|chizib|chizing|chizish|chizber|yasa|yasab|yasang|yarat|yaratib|yarating|yaratish|qil|qilib|qiling|ko'rsat|korsat|tayyorla|tayyorlab|ber|bering|kerak|draw|paint|generate|create|make|render|design|sketch|illustrate|нарисуй|сгенерируй|создай|сделай)\b""",
            RegexOption.IGNORE_CASE
        )

        private val EXPLICIT_DRAW_VERBS_REGEX = Regex(
            """\b(chiz|chizib|chizing|chizish|draw|paint|sketch|нарисуй|сгенерируй)\b""",
            RegexOption.IGNORE_CASE
        )

        private val IMAGE_ANALYSIS_ONLY_REGEX = Regex(
            """\b(nima bu|nimani ko'ryapsan|tahlil qil|tushuntir|o'qib ber|tarjima qil|matnini yoz|yozilgan|nechta|qanday rang|aniqlab ber|tanib ber|kim bu|what is|describe|explain|analyze|read text|ocr|что это|опиши|прочитай|объясни)\b""",
            RegexOption.IGNORE_CASE
        )

        private val IMAGE_EDIT_REGEX = Regex(
            """\b(qo'sh|qosh|olib tashla|o'chir|ochir|o'zgartir|ozgartir|almashtir|rangini|rang|rangi|orqa fon|fonini|fonni|kiyimini|stilda|anime|multfilm|yaxshila|tiniqlashtir|chiroyli qil|kesib|oq qil|oq qilib|qora qil|qora qilib|qizil qil|qizil qilib|ko'k qil|kok qil|yashil qil|sariq qil|pushti qil|jigarrang qil|oltin qil|kumush qil|tungi qil|kunduzgi qil|kattaroq qil|kichikroq qil|shuni|o'shani|oshani|add|remove|erase|replace|change|edit|modify|enhance|upscale|transform|turn into|make it|recolor|white|black|red|blue|green|yellow|darker|brighter|убери|добавь|измени|поменяй|улучши|удали|сделай белым|сделай черным|перекрась)\b""",
            RegexOption.IGNORE_CASE
        )

        private val FOLLOW_UP_COLOR_OR_STYLE_REGEX = Regex(
            """\b(oq|qora|qizil|ko'k|kok|yashil|sariq|olovrang|havorang|pushti|binafsha|kulrang|jigarrang|oltin|kumush|tungi|kunduzgi|qishki|yozgi|yomg'irli|quyoshli|neon|realistik|3d|minimalist|shuni|buni|o'shani|oshani|yana|boshqacha|chiroyliroq|kattaroq|rangini|fonini|fonni|orqasini)\b""",
            RegexOption.IGNORE_CASE
        )

        private val GENERATE_TAG_REGEX = Regex(
            """<generate_image>\s*(.*?)\s*</generate_image>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )

        fun extractGenerateImageTag(rawText: String): String? {
            val match = GENERATE_TAG_REGEX.find(rawText) ?: return null
            return match.groupValues.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
        }

        fun looksLikeFollowUpImageEdit(prompt: String, hasRecentChatImage: Boolean): Boolean {
            if (!hasRecentChatImage) return false
            val clean = prompt.trim()
            if (clean.isEmpty() || CODE_EXCLUDE_REGEX.containsMatchIn(clean)) return false
            if (IMAGE_ANALYSIS_ONLY_REGEX.containsMatchIn(clean) && !EXPLICIT_DRAW_VERBS_REGEX.containsMatchIn(clean)) {
                return false
            }
            if (IMAGE_EDIT_REGEX.containsMatchIn(clean)) return true
            if (IMAGE_NOUN_REGEX.containsMatchIn(clean) && (IMAGE_ACTION_REGEX.containsMatchIn(clean) || FOLLOW_UP_COLOR_OR_STYLE_REGEX.containsMatchIn(clean))) {
                return true
            }
            val words = clean.split(Regex("\\s+")).size
            return words <= 8 && FOLLOW_UP_COLOR_OR_STYLE_REGEX.containsMatchIn(clean) &&
                (clean.contains("qil", ignoreCase = true) || clean.contains("ber", ignoreCase = true) || clean.contains("qo'sh", ignoreCase = true) || clean.contains("qosh", ignoreCase = true))
        }

        fun shouldGenerateImage(
            prompt: String,
            hasAttachedImage: Boolean,
            forceImageMode: Boolean,
            hasRecentChatImage: Boolean = false
        ): Boolean {
            if (forceImageMode) return true
            val clean = prompt.trim()
            if (clean.isEmpty()) return false
            if (CODE_EXCLUDE_REGEX.containsMatchIn(clean)) return false

            return if (hasAttachedImage) {
                when {
                    IMAGE_EDIT_REGEX.containsMatchIn(clean) -> true
                    EXPLICIT_DRAW_VERBS_REGEX.containsMatchIn(clean) -> true
                    IMAGE_ANALYSIS_ONLY_REGEX.containsMatchIn(clean) -> false
                    IMAGE_NOUN_REGEX.containsMatchIn(clean) && IMAGE_ACTION_REGEX.containsMatchIn(clean) -> true
                    else -> false
                }
            } else {
                when {
                    IMAGE_ANALYSIS_ONLY_REGEX.containsMatchIn(clean) && !EXPLICIT_DRAW_VERBS_REGEX.containsMatchIn(clean) -> false
                    EXPLICIT_DRAW_VERBS_REGEX.containsMatchIn(clean) -> true
                    IMAGE_NOUN_REGEX.containsMatchIn(clean) && IMAGE_ACTION_REGEX.containsMatchIn(clean) -> true
                    clean.lowercase().startsWith("rasm:") || clean.lowercase().startsWith("/image") -> true
                    looksLikeFollowUpImageEdit(clean, hasRecentChatImage) -> true
                    else -> false
                }
            }
        }

        fun unwrapErrorMessage(error: Throwable): String {
            val messages = mutableListOf<String>()
            var cur: Throwable? = error
            var depth = 0
            while (cur != null && depth < 5) {
                val msg = cur.message?.trim().orEmpty()
                if (msg.isNotEmpty() && msg !in messages) {
                    messages.add(msg)
                }
                cur = cur.cause
                depth++
            }
            val specific = messages.firstOrNull { !it.equals("Something unexpected happened.", ignoreCase = true) }
            return specific ?: messages.firstOrNull().orEmpty()
        }

        fun friendlyErrorUz(error: Throwable): String {
            val unwrapped = unwrapErrorMessage(error)
            val raw = "$unwrapped ${error.message.orEmpty()}".lowercase()
            return when {
                error is TimeoutCancellationException ->
                    "Rasm yaratish navbati cho'zilib ketdi. Qayta urinib ko'ring."
                error is QuotaExceededException || "quota" in raw || "429" in raw || "resource_exhausted" in raw ->
                    "Bepul rasm serveri hozircha band (429). Birozdan so'ng qayta urinib ko'ring."
                "402" in raw ->
                    "Bepul rasm serveri vaqtincha band (402). Qayta urinib ko'ring."
                "billing" in raw || "blaze" in raw || "pay-as-you-go" in raw || "not enabled" in raw ->
                    "Rasm yaratish modeli uchun loyihada Blaze tarifi yoqilishi kerak."
                "app check" in raw || "403" in raw || "permission_denied" in raw ->
                    "Rasm yaratish xavfsizlik tekshiruvidan (403) o'tmadi. Release APK imzo kaliti yoki App Check sozlamasini tekshiring."
                "unable to resolve host" in raw || "network" in raw || "failed to connect" in raw ->
                    "Internet aloqasi mavjud emas. Tarmoqni tekshirib qayta urinib ko'ring."
                "safety" in raw || "blocked" in raw || "filtr" in raw ->
                    "Ushbu so'rov bo'yicha rasm yaratib bo'lmadi. Tasvirni boshqacha yozib ko'ring."
                unwrapped.isNotBlank() && !unwrapped.equals("Something unexpected happened.", ignoreCase = true) ->
                    unwrapped.take(220)
                else ->
                    "Rasm yaratishda xatolik yuz berdi (${error::class.java.simpleName}). Qayta urinib ko'ring."
            }
        }
    }
}
