package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ai.AlderModelOption
import com.example.data.ModelPricingDoc
import com.example.data.ModelRequestDoc
import com.example.data.UserProfileDoc
import com.example.ui.components.ClaudeSparkLogo
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily
import java.net.URLEncoder

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModelStoreScreen(
    profile: UserProfileDoc?,
    selectedModel: AlderModelOption,
    modelPricing: Map<String, ModelPricingDoc>,
    currentTimeMs: Long,
    myRequests: List<ModelRequestDoc>,
    isAdmin: Boolean,
    onSelectAndUseModel: (AlderModelOption) -> Unit,
    onSubmitUnlockRequest: (AlderModelOption, String, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = KlaudThemeTokens.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var requestingModel by remember { mutableStateOf<AlderModelOption?>(null) }

    fun openTelegramOrder(
        model: AlderModelOption,
        pricing: ModelPricingDoc,
        durationDays: Int,
        note: String
    ) {
        val handle = pricing.telegramHandle
            .trim()
            .removePrefix("@")
            .ifBlank { ModelPricingDoc.DEFAULT_TELEGRAM_HANDLE }
        val amount = pricing.priceForDuration(durationDays)
        val priceText = ModelPricingDoc.formatSom(amount)
        val userName = profile?.displayName?.ifBlank { profile.username }.orEmpty().ifBlank { "Foydalanuvchi" }
        val userEmail = profile?.email.orEmpty().ifBlank { "—" }
        val userHandle = profile?.username.orEmpty().ifBlank { "—" }

        val orderText = buildString {
            appendLine("Assalomu alaykum! Alder agent modelini sotib olmoqchiman.")
            appendLine("Model: ${model.displayName}")
            appendLine("Muddat: $durationDays kun")
            appendLine("Narx: $priceText")
            appendLine("Ism: $userName (@$userHandle)")
            appendLine("Email: $userEmail")
            if (note.isNotBlank()) {
                appendLine("Izoh: ${note.trim()}")
            }
        }.trim()

        val encoded = try {
            URLEncoder.encode(orderText, "UTF-8")
        } catch (_: Exception) {
            ""
        }
        val url = "https://t.me/$handle?text=$encoded"
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            clipboard.setText(AnnotatedString(orderText))
            Toast.makeText(
                context,
                "Telegram topilmadi. Ariza matni nusxalandi: @$handle",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            Column(modifier = Modifier.padding(top = 8.dp, bottom = 14.dp)) {
                Text(
                    text = "Alder modellari",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = NewsreaderFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Narxlar jonli yangilanadi. 30, 60 yoki 90 kunga Telegram (@${
                        (modelPricing[AlderModelOption.PULSE.id]?.telegramHandle ?: ModelPricingDoc.DEFAULT_TELEGRAM_HANDLE)
                            .removePrefix("@")
                    }) orqali buyurtma bering.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkMuted
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(AlderModelOption.entries, key = { it.id }) { model ->
                    val pricing = modelPricing[model.id]
                        ?: ModelPricingDoc.DEFAULTS[model.id]
                        ?: ModelPricingDoc(id = model.id, modelId = model.id)
                    val unlocked = isAdmin || model.isFreeModel || (profile?.isModelUnlocked(model.id, currentTimeMs) == true)
                    val expired = !isAdmin && !model.isFreeModel && (profile?.isModelExpired(model.id, currentTimeMs) == true)
                    val remaining = if (isAdmin || model.isFreeModel) null else profile?.remainingDays(model.id, currentTimeMs)
                    val isCurrent = model == selectedModel
                    val pendingReq = myRequests.firstOrNull { it.modelId == model.id && it.status == "pending" }
                    val rejectedReq = myRequests.firstOrNull { it.modelId == model.id && it.status == "rejected" }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isCurrent && unlocked) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            ext.composerBackground
                        },
                        border = BorderStroke(
                            width = if (isCurrent && unlocked) 1.5.dp else 1.dp,
                            color = if (isCurrent && unlocked) MaterialTheme.colorScheme.primary else ext.borderSubtle
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("store_model_${model.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(
                                            if (unlocked) {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ClaudeSparkLogo(
                                        size = 24.dp,
                                        color = if (unlocked) MaterialTheme.colorScheme.primary else ext.inkMuted
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = model.displayName,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.SemiBold,
                                                fontFamily = NewsreaderFontFamily
                                            ),
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = when {
                                                model.isFreeModel -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                                                expired -> MaterialTheme.colorScheme.errorContainer
                                                unlocked && remaining != null -> MaterialTheme.colorScheme.secondaryContainer
                                                unlocked -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                                                else -> MaterialTheme.colorScheme.primaryContainer
                                            }
                                        ) {
                                            Text(
                                                text = when {
                                                    model.isFreeModel -> "Bepul"
                                                    expired -> "Muddati tugagan"
                                                    unlocked && remaining != null -> "$remaining kun qoldi"
                                                    unlocked -> "Cheksiz"
                                                    else -> "${ModelPricingDoc.formatSom(pricing.price30Days)} / 30k"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = when {
                                                    model.isFreeModel -> MaterialTheme.colorScheme.tertiary
                                                    expired -> MaterialTheme.colorScheme.error
                                                    unlocked && remaining != null -> MaterialTheme.colorScheme.onSecondaryContainer
                                                    unlocked -> MaterialTheme.colorScheme.tertiary
                                                    else -> MaterialTheme.colorScheme.primary
                                                },
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = model.taglineUz,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.inkMuted
                                    )
                                }
                                Icon(
                                    imageVector = when {
                                        unlocked -> Icons.Outlined.CheckCircle
                                        pendingReq != null -> Icons.Outlined.HourglassTop
                                        else -> Icons.Outlined.Lock
                                    },
                                    contentDescription = if (unlocked) "Faol model" else "Yopiq model",
                                    tint = when {
                                        unlocked -> MaterialTheme.colorScheme.tertiary
                                        pendingReq != null -> MaterialTheme.colorScheme.primary
                                        else -> ext.inkMuted
                                    },
                                    modifier = Modifier.size(22.dp)
                                )
                            }

                            Text(
                                text = model.descriptionUz,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (model.isUnlimitedImages) {
                                        ext.orange.copy(alpha = if (ext.isDark) 0.20f else 0.12f)
                                    } else {
                                        ext.blue.copy(alpha = if (ext.isDark) 0.18f else 0.10f)
                                    }
                                ) {
                                    Text(
                                        text = if (model.isUnlimitedImages) {
                                            "Kunlik rasm: Cheksiz"
                                        } else {
                                            "Kunlik rasm: ${model.dailyImageLimit} ta (06:00)"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (model.isUnlimitedImages) ext.orange else ext.blue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                model.capabilitiesUz.forEach { cap ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant
                                    ) {
                                        Text(
                                            text = cap,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            // Live 30/60/90 day pricing grid for paid models
                            if (!model.isFreeModel) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    listOf(
                                        30 to pricing.price30Days,
                                        60 to pricing.price60Days,
                                        90 to pricing.price90Days
                                    ).forEach { (days, amount) ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            border = BorderStroke(1.dp, ext.borderSubtle),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "$days kun",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ext.inkMuted
                                                )
                                                Text(
                                                    text = ModelPricingDoc.formatSom(amount),
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.onBackground,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!unlocked && rejectedReq?.adminReply != null) {
                                Text(
                                    text = "So'rov javobi: ${rejectedReq.adminReply}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            when {
                                unlocked && isCurrent -> {
                                    OutlinedButton(
                                        onClick = { onSelectAndUseModel(model) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Text("Hozir faol — suhbatga o'tish")
                                    }
                                }
                                unlocked -> {
                                    Button(
                                        onClick = { onSelectAndUseModel(model) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Text("Tanlash va ishlatish")
                                    }
                                }
                                else -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (pendingReq != null) {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.HourglassTop,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Text(
                                                        text = "Ariza yuborilgan (${pendingReq.durationDays} kun) — tasdiq kutilmoqda",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                        Button(
                                            onClick = { requestingModel = model },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.onBackground,
                                                contentColor = MaterialTheme.colorScheme.background
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                                .testTag("buy_model_${model.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Outlined.Send,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                if (expired) "Muddatni uzaytirish (Telegram)"
                                                else "Sotib olish (Telegram @${pricing.telegramHandle.removePrefix("@")})"
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    requestingModel?.let { model ->
        val pricing = modelPricing[model.id]
            ?: ModelPricingDoc.DEFAULTS[model.id]
            ?: ModelPricingDoc(id = model.id, modelId = model.id)
        var selectedDays by remember(model) { mutableIntStateOf(30) }
        var note by remember(model) { mutableStateOf("") }
        val selectedPrice = pricing.priceForDuration(selectedDays)
        val tgHandle = pricing.telegramHandle.removePrefix("@").ifBlank { ModelPricingDoc.DEFAULT_TELEGRAM_HANDLE }

        AlertDialog(
            onDismissRequest = { requestingModel = null },
            title = {
                Text(
                    "${model.displayName} sotib olish",
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NewsreaderFontFamily)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Muddatni tanlang. Ariza tizimda saqlanadi va to'g'ridan-to'g'ri @$tgHandle Telegram hisobiga tayyor xabar bilan ochiladi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(30, 60, 90).forEach { days ->
                            val isChosen = selectedDays == days
                            val p = pricing.priceForDuration(days)
                            Surface(
                                onClick = { selectedDays = days },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isChosen) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    width = if (isChosen) 1.5.dp else 1.dp,
                                    color = if (isChosen) MaterialTheme.colorScheme.primary else ext.borderSubtle
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("duration_chip_$days")
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Schedule,
                                            contentDescription = null,
                                            tint = if (isChosen) MaterialTheme.colorScheme.primary else ext.inkMuted,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "$days kun",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isChosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = ModelPricingDoc.formatSom(p),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isChosen) MaterialTheme.colorScheme.onPrimaryContainer else ext.inkMuted,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Tanlangan narx:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${ModelPricingDoc.formatSom(selectedPrice)} ($selectedDays kun)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Izoh (ixtiyoriy)") },
                        placeholder = { Text("Qo'shimcha xabar…") },
                        minLines = 2,
                        maxLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitUnlockRequest(model, note, selectedDays)
                        openTelegramOrder(model, pricing, selectedDays, note)
                        requestingModel = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier.testTag("confirm_telegram_order_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Telegramga o'tish", color = MaterialTheme.colorScheme.onPrimary)
                }
            },
            dismissButton = {
                TextButton(onClick = { requestingModel = null }) {
                    Text("Bekor qilish")
                }
            }
        )
    }
}
