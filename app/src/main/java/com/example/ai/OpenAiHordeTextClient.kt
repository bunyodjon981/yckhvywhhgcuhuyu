package com.example.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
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
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val HORDE_TEXT_BASE_URL = "https://stablehorde.net/api/v2/generate/text"
private const val HORDE_PUBLIC_ANON_KEY = "0000000000"
private const val HORDE_CLIENT_AGENT = "AlderAgent:1.0:alder-agent@example.com"
private const val HORDE_TEXT_TIMEOUT_MS = 65_000L
private const val HORDE_TEXT_POLL_INTERVAL_MS = 1_800L
private val TEXT_JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

/**
 * Free, zero-key open community LLM grid client (AI Horde) used strictly as a
 * graceful backup when Firebase AI Logic is unavailable on a sideloaded APK
 * (e.g., App Check 403 before console registration). Never uses private API keys.
 */
class OpenAiHordeTextClient {

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(35, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    suspend fun generateReply(
        modelOption: AlderModelOption,
        mergedTurns: List<Pair<String, String>>,
        userPrompt: String,
        hasAttachedBitmap: Boolean,
        customInstructions: String,
        projectInstructions: String
    ): String = withTimeout(HORDE_TEXT_TIMEOUT_MS) {
        val compactSystem = buildString {
            append("Siz ${modelOption.displayName} (Alder agent oilasi) sun'iy intellekt yordamchisisiz. ")
            append("Foydalanuvchi qaysi tilda yozsa, o'sha tilda (asosan o'zbek tilida) aniq, tabiiy va ravon javob bering. ")
            append("FAQAT foydalanuvchi aniq kod, HTML, sayt, o'yin yoki fayl so'raganda `<file name=\"nomi.ext\" lang=\"til\">...</file>` tegida bering; oddiy suhbatda HECH QACHON HTML yoki kod yozmang. ")
            append("Agar foydalanuvchi rasm chizish/yaratish yoki oldingi rasmni o'zgartirishni so'rasa, faqat `<generate_image>batafsil inglizcha tavsif</generate_image>` tegini qaytaring. ")
            if (hasAttachedBitmap) {
                append("Eslatma: ushbu zaxira matn rejimida biriktirilgan rasm piksellarini to'g'ridan-to'g'ri ko'rib bo'lmaydi; buni muloyimlik bilan qisqa ayting.")
            }
            if (projectInstructions.isNotBlank()) {
                append("\nLoyiha ko'rsatmasi: ${projectInstructions.trim().take(350)}")
            }
            if (customInstructions.isNotBlank()) {
                append("\nShaxsiy ko'rsatma: ${customInstructions.trim().take(350)}")
            }
        }

        val chatMlPrompt = buildString {
            append("<|im_start|>system\n")
            append(compactSystem)
            append("<|im_end|>\n")

            mergedTurns.takeLast(8).forEach { (role, body) ->
                val chatRole = if (role == "user") "user" else "assistant"
                val clipped = body.trim().take(1_200)
                if (clipped.isNotBlank()) {
                    append("<|im_start|>$chatRole\n")
                    append(clipped)
                    append("<|im_end|>\n")
                }
            }

            append("<|im_start|>user\n")
            append(userPrompt.trim().take(3_000))
            append("<|im_end|>\n")
            append("<|im_start|>assistant\n")
        }

        val maxLength = when (modelOption) {
            AlderModelOption.SPARK -> 420
            AlderModelOption.PULSE -> 500
            AlderModelOption.SAGE -> 560
            AlderModelOption.ATLAS -> 600
            AlderModelOption.PRIME -> 640
            AlderModelOption.ULTRA -> 760
        }

        val payload = JSONObject().apply {
            put("prompt", chatMlPrompt)
            put(
                "params",
                JSONObject().apply {
                    put("max_length", maxLength)
                    put("max_context_length", 4096)
                    put("temperature", 0.7)
                    put("top_p", 0.92)
                    put(
                        "stop_sequence",
                        JSONArray(listOf("<|im_end|>", "<|im_start|>user", "<|im_start|>system", "</s>"))
                    )
                }
            )
            put("trusted_workers", false)
            put("slow_workers", true)
        }

        val submitBody = executePost("$HORDE_TEXT_BASE_URL/async", payload.toString())
        val submitJson = JSONObject(submitBody)
        val requestId = submitJson.optString("id").trim()
        if (requestId.isBlank()) {
            val msg = submitJson.optString("message").ifBlank { "AI navbatiga qo'yib bo'lmadi." }
            throw IOException(msg)
        }

        while (true) {
            delay(HORDE_TEXT_POLL_INTERVAL_MS)
            currentCoroutineContext().ensureActive()
            val statusBody = executeGet("$HORDE_TEXT_BASE_URL/status/$requestId")
            val statusJson = JSONObject(statusBody)
            if (statusJson.optBoolean("faulted", false)) {
                throw IOException("AI serverida vaqtincha xatolik yuz berdi.")
            }
            if (statusJson.optBoolean("done", false)) {
                val generations = statusJson.optJSONArray("generations")
                    ?: throw IOException("AI bo'sh javob qaytardi.")
                if (generations.length() == 0) {
                    throw IOException("AI bo'sh javob qaytardi.")
                }
                val rawText = generations.getJSONObject(0).optString("text")
                return@withTimeout cleanOutput(rawText)
            }
        }
        @Suppress("UNREACHABLE_CODE")
        ""
    }

    private fun cleanOutput(raw: String): String {
        return raw
            .replace("<|im_end|>", "")
            .replace("<|im_start|>assistant", "")
            .replace("<|im_start|>user", "")
            .replace("<|im_start|>system", "")
            .replace("</s>", "")
            .trim()
            .ifBlank { throw IOException("AI bo'sh javob qaytardi.") }
    }

    private suspend fun executePost(url: String, jsonBody: String): String = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            val request = Request.Builder()
                .url(url)
                .header("Content-Type", "application/json")
                .header("apikey", HORDE_PUBLIC_ANON_KEY)
                .header("Client-Agent", HORDE_CLIENT_AGENT)
                .post(jsonBody.toRequestBody(TEXT_JSON_MEDIA_TYPE))
                .build()

            val call = httpClient.newCall(request)
            cont.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    if (cont.isActive) cont.resumeWithException(e)
                }

                override fun onResponse(call: Call, response: Response) {
                    response.use { res ->
                        val body = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            val msg = try {
                                JSONObject(body).optString("message").ifBlank { "HTTP ${res.code}" }
                            } catch (_: Exception) {
                                "HTTP ${res.code}"
                            }
                            if (cont.isActive) cont.resumeWithException(IOException(msg))
                            return
                        }
                        if (cont.isActive) cont.resume(body)
                    }
                }
            })
        }
    }

    private suspend fun executeGet(url: String): String = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { cont ->
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("Client-Agent", HORDE_CLIENT_AGENT)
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
                        val body = res.body?.string().orEmpty()
                        if (!res.isSuccessful) {
                            if (cont.isActive) cont.resumeWithException(IOException("HTTP ${res.code}"))
                            return
                        }
                        if (cont.isActive) cont.resume(body)
                    }
                }
            })
        }
    }
}
