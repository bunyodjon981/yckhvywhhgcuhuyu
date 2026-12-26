package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Message
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AlderModelOption
import com.example.data.AnnouncementDoc
import com.example.data.ModelPricingDoc
import com.example.data.ModelRequestDoc
import com.example.data.UserProfileDoc
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily

private enum class AdminTab(val labelUz: String) {
    STATS("Statistika"),
    USERS("Foydalanuvchilar"),
    REQUESTS("So'rovlar"),
    PRICING("Narxlar"),
    BROADCAST("E'lonlar")
}

@Composable
fun AdminPanelScreen(
    allUsers: List<UserProfileDoc>,
    allRequests: List<ModelRequestDoc>,
    announcements: List<AnnouncementDoc>,
    modelPricing: Map<String, ModelPricingDoc>,
    currentTimeMs: Long,
    onGrantUserModel: (user: UserProfileDoc, model: AlderModelOption, durationDays: Int) -> Unit,
    onGrantModelByEmail: (email: String, model: AlderModelOption, durationDays: Int) -> Unit,
    onToggleUserActive: (user: UserProfileDoc) -> Unit,
    onResetUserDailyImages: (user: UserProfileDoc) -> Unit = {},
    onResolveRequest: (request: ModelRequestDoc, approve: Boolean, reply: String, durationDays: Int) -> Unit,
    onSaveModelPricing: (modelId: String, price30Days: Long, price60Days: Long, price90Days: Long, telegramHandle: String) -> Unit,
    onPublishAnnouncement: (title: String, body: String, kind: String) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableStateOf(AdminTab.STATS) }
    val ext = KlaudThemeTokens.colors
    val pendingCount = allRequests.count { it.status == "pending" }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AdminPanelSettings,
                        contentDescription = "Boshqaruv paneli",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Boshqaruv paneli",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = NewsreaderFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Muddatli modellar, email bo'yicha berish, narxlar va e'lonlar",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkMuted
                    )
                }
            }

            // Tab pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AdminTab.entries.forEach { tab ->
                    val selected = tab == activeTab
                    val label = if (tab == AdminTab.REQUESTS && pendingCount > 0) {
                        "${tab.labelUz} ($pendingCount)"
                    } else {
                        tab.labelUz
                    }
                    Surface(
                        onClick = { activeTab = tab },
                        shape = RoundedCornerShape(20.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary else ext.composerBackground,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else ext.borderSubtle
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("admin_tab_${tab.name.lowercase()}")
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            when (activeTab) {
                AdminTab.STATS -> AdminStatsSection(
                    allUsers = allUsers,
                    allRequests = allRequests,
                    announcements = announcements,
                    currentTimeMs = currentTimeMs
                )

                AdminTab.USERS -> AdminUsersSection(
                    allUsers = allUsers,
                    currentTimeMs = currentTimeMs,
                    onGrantUserModel = onGrantUserModel,
                    onGrantModelByEmail = onGrantModelByEmail,
                    onToggleUserActive = onToggleUserActive,
                    onResetUserDailyImages = onResetUserDailyImages
                )

                AdminTab.REQUESTS -> AdminRequestsSection(
                    allRequests = allRequests,
                    onResolveRequest = onResolveRequest
                )

                AdminTab.PRICING -> AdminPricingSection(
                    modelPricing = modelPricing,
                    onSaveModelPricing = onSaveModelPricing
                )

                AdminTab.BROADCAST -> AdminBroadcastSection(
                    announcements = announcements,
                    onPublish = onPublishAnnouncement,
                    onDelete = onDeleteAnnouncement
                )
            }
        }
    }
}

@Composable
private fun AdminStatsSection(
    allUsers: List<UserProfileDoc>,
    allRequests: List<ModelRequestDoc>,
    announcements: List<AnnouncementDoc>,
    currentTimeMs: Long
) {
    val ext = KlaudThemeTokens.colors
    val totalMessages = allUsers.sumOf { it.totalMessages }
    val pendingRequests = allRequests.count { it.status == "pending" }
    val proUsers = allUsers.count { it.activeUnlockedModelsCount(currentTimeMs) > 1 }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    icon = Icons.Outlined.Group,
                    label = "Foydalanuvchilar",
                    value = allUsers.size.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    icon = Icons.Outlined.Message,
                    label = "Jami xabarlar",
                    value = totalMessages.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatCard(
                    icon = Icons.Outlined.HourglassTop,
                    label = "Kutilayotgan so'rov",
                    value = pendingRequests.toString(),
                    accent = pendingRequests > 0,
                    modifier = Modifier.weight(1f)
                )
                StatCard(
                    icon = Icons.Outlined.AutoAwesome,
                    label = "Faol Premium",
                    value = proUsers.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ext.composerBackground,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Faol modellar bo'yicha taqsimot",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = NewsreaderFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    val maxCount = allUsers.size.coerceAtLeast(1)
                    AlderModelOption.entries.forEach { model ->
                        val count = allUsers.count { it.isModelUnlocked(model.id, currentTimeMs) }
                        val ratio = (count.toFloat() / maxCount.toFloat()).coerceIn(0.05f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = model.displayName,
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$count ta faol",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.inkMuted
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .height(8.dp)
                                        .background(
                                            if (model.isFreeModel) MaterialTheme.colorScheme.tertiary
                                            else MaterialTheme.colorScheme.primary,
                                            RoundedCornerShape(4.dp)
                                        )
                                )
                            }
                        }
                    }
                }
            }
        }
        item {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, ext.terracottaBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Campaign,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Jami yuborilgan umumiy e'lonlar: ${announcements.size} ta",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
    }
}

@Composable
private fun StatCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    accent: Boolean = false,
    modifier: Modifier = Modifier
) {
    val ext = KlaudThemeTokens.colors
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (accent) MaterialTheme.colorScheme.primaryContainer else ext.composerBackground,
        border = BorderStroke(1.dp, if (accent) ext.terracottaBorder else ext.borderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = NewsreaderFontFamily,
                    fontWeight = FontWeight.SemiBold
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkMuted
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminUsersSection(
    allUsers: List<UserProfileDoc>,
    currentTimeMs: Long,
    onGrantUserModel: (UserProfileDoc, AlderModelOption, Int) -> Unit,
    onGrantModelByEmail: (String, AlderModelOption, Int) -> Unit,
    onToggleUserActive: (UserProfileDoc) -> Unit,
    onResetUserDailyImages: (UserProfileDoc) -> Unit
) {
    val ext = KlaudThemeTokens.colors
    var search by remember { mutableStateOf("") }
    var directEmail by remember { mutableStateOf("") }
    var directModel by remember { mutableStateOf(AlderModelOption.PULSE) }
    var directDuration by remember { mutableIntStateOf(30) }
    var durationDialogTarget by remember { mutableStateOf<Pair<UserProfileDoc, AlderModelOption>?>(null) }

    val paidModels = remember { AlderModelOption.entries.filter { !it.isFreeModel } }
    val matchedDirectUser = remember(allUsers, directEmail) {
        val q = directEmail.trim().lowercase()
        if (q.isEmpty()) null else allUsers.firstOrNull { it.email.trim().lowercase() == q }
    }

    val filtered = remember(allUsers, search) {
        if (search.isBlank()) allUsers else {
            val q = search.trim().lowercase()
            allUsers.filter {
                it.displayName.lowercase().contains(q) ||
                    it.email.lowercase().contains(q) ||
                    it.username.lowercase().contains(q)
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Direct Grant by Email Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PersonAdd,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Email bo'yicha model ochish",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    OutlinedTextField(
                        value = directEmail,
                        onValueChange = { directEmail = it },
                        label = { Text("Foydalanuvchi emaili") },
                        placeholder = { Text("misol@gmail.com") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_direct_email_input")
                    )

                    if (directEmail.isNotBlank()) {
                        Text(
                            text = matchedDirectUser?.let {
                                "Topildi: ${it.displayName} (@${it.username})"
                            } ?: "Ushbu email ro'yxatdan topilmadi",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (matchedDirectUser != null) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
                        )
                    }

                    Text(
                        text = "Modelni tanlang:",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        paidModels.forEach { m ->
                            val sel = m == directModel
                            Surface(
                                onClick = { directModel = m },
                                shape = RoundedCornerShape(10.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary else ext.composerBackground,
                                border = BorderStroke(1.dp, if (sel) MaterialTheme.colorScheme.primary else ext.borderSubtle),
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = m.shortName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = "Muddatni tanlang:",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted
                    )
                    DurationPickerRow(
                        selectedDays = directDuration,
                        onSelect = { directDuration = it }
                    )

                    Button(
                        onClick = {
                            onGrantModelByEmail(directEmail.trim(), directModel, directDuration)
                            if (matchedDirectUser != null) directEmail = ""
                        },
                        enabled = directEmail.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("admin_direct_grant_button")
                    ) {
                        val durLabel = if (directDuration == 0) "Cheksiz" else "$directDuration kun"
                        Text("${directModel.shortName} modelini ochish ($durLabel)")
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                label = { Text("Ro'yxatdan qidirish (ism, @username, email)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        items(filtered, key = { it.id }) { user ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.composerBackground,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${user.displayName} (@${user.username})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${user.email} • ${user.totalMessages} xabar",
                                style = MaterialTheme.typography.bodySmall,
                                color = ext.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            onClick = { onToggleUserActive(user) },
                            shape = RoundedCornerShape(8.dp),
                            color = if (user.accountActive) {
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = if (user.accountActive) "Faol" else "Bloklangan",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (user.accountActive) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    val cycleKey = remember(currentTimeMs) { UserProfileDoc.currentSixAmCycleKey(currentTimeMs) }
                    val usedToday = user.currentCycleImageCount(cycleKey)
                    val limitToday = user.effectiveDailyImageLimit(currentTimeMs)
                    val quotaLabel = if (limitToday < 0) {
                        "Bugungi rasm: $usedToday (Cheksiz)"
                    } else {
                        "Bugungi rasm: $usedToday / $limitToday"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = quotaLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = if (limitToday >= 0 && usedToday >= limitToday) ext.orange else ext.blue
                        )
                        if (usedToday > 0) {
                            TextButton(
                                onClick = { onResetUserDailyImages(user) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = "Limitni tozalash",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.blue
                                )
                            }
                        }
                    }

                    Text(
                        text = "Modellar (muddat belgilash uchun ustiga bosing):",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AlderModelOption.entries.forEach { model ->
                            val hasActive = user.isModelUnlocked(model.id, currentTimeMs)
                            val expired = user.isModelExpired(model.id, currentTimeMs)
                            val remDays = user.remainingDays(model.id, currentTimeMs)
                            val badge = when {
                                model.isFreeModel -> "✓ ${model.shortName}"
                                expired -> "${model.shortName} (tugagan)"
                                hasActive && remDays != null -> "✓ ${model.shortName} • ${remDays}k"
                                hasActive -> "✓ ${model.shortName} • ∞"
                                else -> model.shortName
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        when {
                                            expired -> MaterialTheme.colorScheme.errorContainer
                                            hasActive -> MaterialTheme.colorScheme.primaryContainer
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    )
                                    .clickable(enabled = !model.isFreeModel) {
                                        durationDialogTarget = user to model
                                    }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = when {
                                        expired -> MaterialTheme.colorScheme.error
                                        hasActive -> MaterialTheme.colorScheme.primary
                                        else -> ext.inkMuted
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    durationDialogTarget?.let { (user, model) ->
        val isActive = user.isModelUnlocked(model.id, currentTimeMs)
        AlertDialog(
            onDismissRequest = { durationDialogTarget = null },
            title = {
                Text(
                    "${model.displayName} — ${user.displayName}",
                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = NewsreaderFontFamily)
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Muddat tugagach model foydalanuvchida avtomatik yopiladi:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    listOf(
                        30 to "30 kun faollashtirish",
                        60 to "60 kun faollashtirish",
                        90 to "90 kun faollashtirish",
                        0 to "Cheksiz muddatga ochish"
                    ).forEach { (days, label) ->
                        Button(
                            onClick = {
                                onGrantUserModel(user, model, days)
                                durationDialogTarget = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (days == 30) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = if (days == 30) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSecondaryContainer
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Text(label)
                        }
                    }
                    if (isActive || user.isModelExpired(model.id, currentTimeMs)) {
                        OutlinedButton(
                            onClick = {
                                onGrantUserModel(user, model, -1)
                                durationDialogTarget = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Text("Ruxsatni olib tashlash", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { durationDialogTarget = null }) {
                    Text("Yopish")
                }
            }
        )
    }
}

@Composable
private fun DurationPickerRow(
    selectedDays: Int,
    onSelect: (Int) -> Unit
) {
    val ext = KlaudThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        listOf(
            30 to "30 kun",
            60 to "60 kun",
            90 to "90 kun",
            0 to "Cheksiz"
        ).forEach { (days, label) ->
            val sel = selectedDays == days
            Surface(
                onClick = { onSelect(days) },
                shape = RoundedCornerShape(10.dp),
                color = if (sel) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.2f)
                else ext.composerBackground,
                border = BorderStroke(
                    1.dp,
                    if (sel) MaterialTheme.colorScheme.tertiary else ext.borderSubtle
                ),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = if (sel) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun AdminRequestsSection(
    allRequests: List<ModelRequestDoc>,
    onResolveRequest: (ModelRequestDoc, Boolean, String, Int) -> Unit
) {
    val ext = KlaudThemeTokens.colors
    if (allRequests.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = "Hozircha model so'rovlari yo'q",
                style = MaterialTheme.typography.bodyMedium,
                color = ext.inkMuted
            )
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(allRequests, key = { it.id }) { req ->
            val isPending = req.status == "pending"
            var reply by remember(req.id) { mutableStateOf("") }
            var approveDays by remember(req.id) {
                mutableIntStateOf(req.durationDays.toInt().takeIf { it in listOf(0, 30, 60, 90) } ?: 30)
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ext.composerBackground,
                border = BorderStroke(
                    1.dp,
                    if (isPending) ext.terracottaBorder else ext.borderSubtle
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${req.userDisplayName} → ${req.modelName}",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            val durText = if (req.durationDays == 0L) "Cheksiz" else "${req.durationDays} kun"
                            Text(
                                text = "${req.userEmail} • $durText",
                                style = MaterialTheme.typography.labelSmall,
                                color = ext.inkMuted
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = when (req.status) {
                                "approved" -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f)
                                "rejected" -> MaterialTheme.colorScheme.errorContainer
                                else -> MaterialTheme.colorScheme.primaryContainer
                            }
                        ) {
                            Text(
                                text = when (req.status) {
                                    "approved" -> "Tasdiqlangan"
                                    "rejected" -> "Rad etilgan"
                                    else -> "Kutilmoqda"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when (req.status) {
                                    "approved" -> MaterialTheme.colorScheme.tertiary
                                    "rejected" -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = req.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (isPending) {
                        Text(
                            text = "Tasdiqlash muddati:",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkMuted
                        )
                        DurationPickerRow(
                            selectedDays = approveDays,
                            onSelect = { approveDays = it }
                        )
                        OutlinedTextField(
                            value = reply,
                            onValueChange = { reply = it },
                            label = { Text("Javob xabari (ixtiyoriy)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onResolveRequest(req, false, reply, approveDays) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Rad etish")
                            }
                            Button(
                                onClick = { onResolveRequest(req, true, reply, approveDays) },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (approveDays == 0) "Cheksiz ochish" else "Ochish (${approveDays}k)")
                            }
                        }
                    } else if (!req.adminReply.isNullOrBlank()) {
                        Text(
                            text = "Javob: ${req.adminReply}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminPricingSection(
    modelPricing: Map<String, ModelPricingDoc>,
    onSaveModelPricing: (modelId: String, price30Days: Long, price60Days: Long, price90Days: Long, telegramHandle: String) -> Unit
) {
    val ext = KlaudThemeTokens.colors
    val paidModels = remember { AlderModelOption.entries.filter { !it.isFreeModel } }
    val initialHandle = modelPricing[AlderModelOption.PULSE.id]?.telegramHandle
        ?: ModelPricingDoc.DEFAULT_TELEGRAM_HANDLE
    var telegramHandle by remember { mutableStateOf(initialHandle.removePrefix("@")) }

    LaunchedEffect(initialHandle) {
        if (telegramHandle.isBlank()) telegramHandle = initialHandle.removePrefix("@")
    }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ext.composerBackground,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Payments,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Buyurtma Telegram manzili",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    OutlinedTextField(
                        value = telegramHandle,
                        onValueChange = { telegramHandle = it.trim().removePrefix("@") },
                        label = { Text("Telegram username (@ belgisisiz)") },
                        prefix = { Text("@") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Har bir narx o'zgarishi barcha foydalanuvchilarda darhol yangilanadi.",
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted
                    )
                }
            }
        }

        items(paidModels, key = { it.id }) { model ->
            val current = modelPricing[model.id]
                ?: ModelPricingDoc.DEFAULTS[model.id]
                ?: ModelPricingDoc(id = model.id, modelId = model.id)

            var p30 by remember(model.id, current.price30Days) { mutableStateOf(current.price30Days.toString()) }
            var p60 by remember(model.id, current.price60Days) { mutableStateOf(current.price60Days.toString()) }
            var p90 by remember(model.id, current.price90Days) { mutableStateOf(current.price90Days.toString()) }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ext.composerBackground,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = model.displayName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = NewsreaderFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = p30,
                            onValueChange = { v -> p30 = v.filter { it.isDigit() } },
                            label = { Text("30 kun") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = p60,
                            onValueChange = { v -> p60 = v.filter { it.isDigit() } },
                            label = { Text("60 kun") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = p90,
                            onValueChange = { v -> p90 = v.filter { it.isDigit() } },
                            label = { Text("90 kun") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Button(
                        onClick = {
                            onSaveModelPricing(
                                model.id,
                                p30.toLongOrNull() ?: current.price30Days,
                                p60.toLongOrNull() ?: current.price60Days,
                                p90.toLongOrNull() ?: current.price90Days,
                                telegramHandle.ifBlank { ModelPricingDoc.DEFAULT_TELEGRAM_HANDLE }
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("save_price_${model.id}")
                    ) {
                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Saqlash (${ModelPricingDoc.formatSom(p30.toLongOrNull() ?: 0L)} / 30k)")
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminBroadcastSection(
    announcements: List<AnnouncementDoc>,
    onPublish: (title: String, body: String, kind: String) -> Unit,
    onDelete: (String) -> Unit
) {
    val ext = KlaudThemeTokens.colors
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("info") }
    val kinds = listOf("info" to "Yangilik", "model" to "Model", "update" to "Yangilanish", "promo" to "Taklif")

    LazyColumn(
        contentPadding = PaddingValues(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ext.composerBackground,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Barcha foydalanuvchilarga xabar yuborish",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Sarlavha") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Xabar matni") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        kinds.forEach { (key, label) ->
                            val selected = key == kind
                            Surface(
                                onClick = { kind = key },
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                    Button(
                        onClick = {
                            if (title.isNotBlank() && body.isNotBlank()) {
                                onPublish(title, body, kind)
                                title = ""
                                body = ""
                            }
                        },
                        enabled = title.isNotBlank() && body.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.Outlined.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Yuborish")
                    }
                }
            }
        }

        items(announcements, key = { it.id }) { ann ->
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ext.composerBackground,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = ann.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = ann.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { onDelete(ann.id) }) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "E'lonni o'chirish",
                            tint = ext.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
