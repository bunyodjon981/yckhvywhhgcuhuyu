package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.ceil

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val planLabel: String = "free",
    val unlockedModels: List<String> = listOf("alder-spark"),
    val modelExpiries: Map<String, Long> = emptyMap(),
    val role: String = "user",
    val responseStyle: String = "NORMAL",
    val extendedThinking: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val customInstructions: String = "",
    val totalMessages: Long = 0L,
    val dailyImageCount: Long = 0L,
    val dailyImageResetKey: String = "",
    val accountActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun hasAdminAccess(): Boolean = role == "admin"

    fun isModelUnlocked(modelId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (modelId == "alder-spark") return true
        if (!unlockedModels.contains(modelId)) return false
        val expiry = modelExpiries[modelId] ?: 0L
        return expiry == 0L || expiry > nowMs
    }

    fun isModelExpired(modelId: String, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (modelId == "alder-spark") return false
        if (!unlockedModels.contains(modelId)) return false
        val expiry = modelExpiries[modelId] ?: 0L
        return expiry in 1L..nowMs
    }

    fun remainingDays(modelId: String, nowMs: Long = System.currentTimeMillis()): Int? {
        if (modelId == "alder-spark") return null
        if (!unlockedModels.contains(modelId)) return null
        val expiry = modelExpiries[modelId] ?: 0L
        if (expiry == 0L) return null
        val diff = expiry - nowMs
        if (diff <= 0L) return 0
        return ceil(diff.toDouble() / (24.0 * 60.0 * 60.0 * 1000.0)).toInt().coerceAtLeast(1)
    }

    fun activeUnlockedModelsCount(nowMs: Long = System.currentTimeMillis()): Int {
        if (hasAdminAccess()) return 6
        val list = (unlockedModels + "alder-spark").distinct()
        return list.count { isModelUnlocked(it, nowMs) }
    }

    fun effectiveDailyImageLimit(nowMs: Long = System.currentTimeMillis()): Int {
        if (hasAdminAccess()) return -1
        if (isModelUnlocked("alder-ultra", nowMs)) return -1
        return when {
            isModelUnlocked("alder-prime", nowMs) -> 100
            isModelUnlocked("alder-atlas", nowMs) -> 80
            isModelUnlocked("alder-sage", nowMs) -> 60
            isModelUnlocked("alder-pulse", nowMs) -> 40
            else -> 20
        }
    }

    fun currentCycleImageCount(cycleKey: String = currentSixAmCycleKey()): Int {
        return if (dailyImageResetKey == cycleKey) dailyImageCount.toInt().coerceAtLeast(0) else 0
    }

    companion object {
        /**
         * Returns the daily quota cycle key that resets every morning at 06:00 local time.
         * Example: 2026-12-26 05:59 belongs to cycle "2026-12-25"; 06:00 starts "2026-12-26".
         */
        fun currentSixAmCycleKey(nowMs: Long = System.currentTimeMillis()): String {
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = nowMs
                add(java.util.Calendar.HOUR_OF_DAY, -6)
            }
            val y = cal.get(java.util.Calendar.YEAR)
            val m = cal.get(java.util.Calendar.MONTH) + 1
            val d = cal.get(java.util.Calendar.DAY_OF_MONTH)
            return "%04d-%02d-%02d".format(y, m, d)
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ModelPricingDoc(
    @DocumentId val id: String = "",
    val modelId: String = "",
    val price30Days: Long = 0L,
    val price60Days: Long = 0L,
    val price90Days: Long = 0L,
    val telegramHandle: String = DEFAULT_TELEGRAM_HANDLE,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun priceForDuration(days: Int): Long = when (days) {
        60 -> price60Days
        90 -> price90Days
        else -> price30Days
    }

    companion object {
        const val DEFAULT_TELEGRAM_HANDLE = "bunyodjon09"

        val DEFAULTS: Map<String, ModelPricingDoc> = mapOf(
            "alder-spark" to ModelPricingDoc(
                id = "alder-spark",
                modelId = "alder-spark",
                price30Days = 0L,
                price60Days = 0L,
                price90Days = 0L,
                telegramHandle = DEFAULT_TELEGRAM_HANDLE
            ),
            "alder-pulse" to ModelPricingDoc(
                id = "alder-pulse",
                modelId = "alder-pulse",
                price30Days = 29_000L,
                price60Days = 52_000L,
                price90Days = 72_000L,
                telegramHandle = DEFAULT_TELEGRAM_HANDLE
            ),
            "alder-sage" to ModelPricingDoc(
                id = "alder-sage",
                modelId = "alder-sage",
                price30Days = 39_000L,
                price60Days = 70_000L,
                price90Days = 98_000L,
                telegramHandle = DEFAULT_TELEGRAM_HANDLE
            ),
            "alder-atlas" to ModelPricingDoc(
                id = "alder-atlas",
                modelId = "alder-atlas",
                price30Days = 49_000L,
                price60Days = 88_000L,
                price90Days = 120_000L,
                telegramHandle = DEFAULT_TELEGRAM_HANDLE
            ),
            "alder-prime" to ModelPricingDoc(
                id = "alder-prime",
                modelId = "alder-prime",
                price30Days = 79_000L,
                price60Days = 145_000L,
                price90Days = 199_000L,
                telegramHandle = DEFAULT_TELEGRAM_HANDLE
            ),
            "alder-ultra" to ModelPricingDoc(
                id = "alder-ultra",
                modelId = "alder-ultra",
                price30Days = 129_000L,
                price60Days = 239_000L,
                price90Days = 329_000L,
                telegramHandle = DEFAULT_TELEGRAM_HANDLE
            )
        )

        fun formatSom(amount: Long): String {
            if (amount <= 0L) return "Bepul"
            val str = amount.toString()
            val formatted = str.reversed().chunked(3).joinToString(" ").reversed()
            return "$formatted so'm"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class ProjectDoc(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val instructions: String = "",
    val colorIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ConversationDoc(
    @DocumentId val id: String = "",
    val title: String = "Yangi suhbat",
    val modelId: String = "alder-spark",
    val projectId: String? = null,
    val pinned: Boolean = false,
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MessageDoc(
    @DocumentId val id: String = "",
    val role: String = "user",
    val content: String = "",
    val modelName: String = "",
    val imagePath: String? = null,
    val feedback: Long = 0L,
    val errorFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val kind: String = "system",
    val readFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ModelRequestDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val userDisplayName: String = "",
    val modelId: String = "alder-pulse",
    val modelName: String = "Alder Pulse",
    val note: String = "",
    val durationDays: Long = 30L,
    val status: String = "pending",
    val adminReply: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AnnouncementDoc(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val kind: String = "info",
    val authorEmail: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
