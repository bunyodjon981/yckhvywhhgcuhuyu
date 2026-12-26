package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ConversationDoc
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily
import java.util.Calendar

enum class KlaudDestination {
    CHAT,
    GALLERY,
    PROJECTS,
    ARTIFACTS,
    MODELS,
    NOTIFICATIONS,
    SETTINGS,
    ADMIN
}

private data class ConversationGroup(
    val label: String,
    val items: List<ConversationDoc>
)

@Composable
fun ClaudeDrawerContent(
    conversations: List<ConversationDoc>,
    activeConversationId: String?,
    currentDestination: KlaudDestination,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    userName: String,
    usernameHandle: String,
    planLabelUz: String,
    unlockedModelsCount: Int,
    unreadNotificationsCount: Int,
    isAdmin: Boolean,
    artifactCount: Int,
    galleryCount: Int = 0,
    projectCount: Int,
    onNewChat: () -> Unit,
    onSelectConversation: (String) -> Unit,
    onSelectDestination: (KlaudDestination) -> Unit,
    onPinToggle: (ConversationDoc) -> Unit,
    onRenameRequest: (ConversationDoc) -> Unit,
    onDeleteRequest: (ConversationDoc) -> Unit,
    onToggleTheme: () -> Unit,
    onOpenAccountSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = KlaudThemeTokens.colors
    val grouped = remember(conversations, searchQuery) {
        val filtered = if (searchQuery.isBlank()) {
            conversations
        } else {
            val q = searchQuery.trim().lowercase()
            conversations.filter { it.title.lowercase().contains(q) }
        }
        groupConversations(filtered)
    }

    ModalDrawerSheet(
        modifier = modifier.width(308.dp),
        drawerContainerColor = ext.drawerBackground,
        drawerTonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp)
        ) {
            // Top Branding Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 12.dp, start = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ClaudeSparkLogo(size = 24.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Alder agent",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = NewsreaderFontFamily,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onSelectDestination(KlaudDestination.SETTINGS) },
                    modifier = Modifier.testTag("drawer_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Sozlamalar",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Signature "+ Yangi suhbat" Button
            Surface(
                onClick = onNewChat,
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, ext.terracottaBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_new_chat_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "Yangi suhbat",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary navigation shortcuts
            DrawerNavRow(
                icon = Icons.Outlined.ChatBubbleOutline,
                label = "Suhbatlar",
                badge = conversations.size.takeIf { it > 0 }?.toString(),
                selected = currentDestination == KlaudDestination.CHAT,
                onClick = { onSelectDestination(KlaudDestination.CHAT) },
                testTag = "nav_chats"
            )
            DrawerNavRow(
                icon = Icons.Outlined.PhotoLibrary,
                label = "Mening rasmlarim",
                badge = galleryCount.takeIf { it > 0 }?.toString(),
                selected = currentDestination == KlaudDestination.GALLERY,
                onClick = { onSelectDestination(KlaudDestination.GALLERY) },
                testTag = "nav_gallery"
            )
            DrawerNavRow(
                icon = Icons.Outlined.FolderOpen,
                label = "Loyihalar",
                badge = projectCount.takeIf { it > 0 }?.toString(),
                selected = currentDestination == KlaudDestination.PROJECTS,
                onClick = { onSelectDestination(KlaudDestination.PROJECTS) },
                testTag = "nav_projects"
            )
            DrawerNavRow(
                icon = Icons.Outlined.Code,
                label = "Artefaktlar",
                badge = artifactCount.takeIf { it > 0 }?.toString(),
                selected = currentDestination == KlaudDestination.ARTIFACTS,
                onClick = { onSelectDestination(KlaudDestination.ARTIFACTS) },
                testTag = "nav_artifacts"
            )
            DrawerNavRow(
                icon = Icons.Outlined.AutoAwesome,
                label = "Modellar",
                badge = "$unlockedModelsCount/6",
                selected = currentDestination == KlaudDestination.MODELS,
                onClick = { onSelectDestination(KlaudDestination.MODELS) },
                testTag = "nav_models"
            )
            DrawerNavRow(
                icon = Icons.Outlined.Notifications,
                label = "Bildirishnomalar",
                badge = unreadNotificationsCount.takeIf { it > 0 }?.toString(),
                highlightBadge = unreadNotificationsCount > 0,
                selected = currentDestination == KlaudDestination.NOTIFICATIONS,
                onClick = { onSelectDestination(KlaudDestination.NOTIFICATIONS) },
                testTag = "nav_notifications"
            )
            DrawerNavRow(
                icon = Icons.Outlined.Settings,
                label = "Sozlamalar",
                badge = null,
                selected = currentDestination == KlaudDestination.SETTINGS,
                onClick = { onSelectDestination(KlaudDestination.SETTINGS) },
                testTag = "nav_settings"
            )
            if (isAdmin) {
                DrawerNavRow(
                    icon = Icons.Outlined.AdminPanelSettings,
                    label = "Admin panel",
                    badge = "Admin",
                    highlightBadge = true,
                    selected = currentDestination == KlaudDestination.ADMIN,
                    onClick = { onSelectDestination(KlaudDestination.ADMIN) },
                    testTag = "nav_admin"
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Search input
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ext.composerBackground.copy(alpha = if (ext.isDark) 0.7f else 0.9f))
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(12.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = ext.inkMuted,
                    modifier = Modifier.size(17.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = "Suhbatlarni qidirish…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = ext.inkMuted
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_search_input")
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(20.dp)
                            .clickable { onSearchChange("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Qidiruvni tozalash",
                            tint = ext.inkMuted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Scrollable grouped chat history
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (grouped.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp, horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (searchQuery.isNotBlank()) {
                                    "Mos suhbat topilmadi"
                                } else {
                                    "Suhbatlar shu yerda saqlanadi"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.inkMuted
                            )
                        }
                    }
                } else {
                    grouped.forEach { group ->
                        item(key = "hdr_${group.label}") {
                            Text(
                                text = group.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.5.sp
                                ),
                                color = ext.inkMuted,
                                modifier = Modifier.padding(
                                    start = 10.dp,
                                    top = 10.dp,
                                    bottom = 4.dp
                                )
                            )
                        }
                        items(group.items, key = { it.id }) { convo ->
                            ConversationRow(
                                conversation = convo,
                                isSelected = currentDestination == KlaudDestination.CHAT &&
                                    convo.id == activeConversationId,
                                onSelect = { onSelectConversation(convo.id) },
                                onPinToggle = { onPinToggle(convo) },
                                onRename = { onRenameRequest(convo) },
                                onDelete = { onDeleteRequest(convo) }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = ext.borderSubtle,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            // Bottom User Account Card (clickable -> opens AccountSheet with Sign Out) + Theme toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp, top = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val displayName = userName.ifBlank { "Foydalanuvchi" }
                val initial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "A"
                val subText = buildString {
                    if (usernameHandle.isNotBlank()) {
                        append("@")
                        append(usernameHandle)
                        append(" • ")
                    }
                    append(planLabelUz)
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenAccountSheet)
                        .testTag("drawer_account_button")
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(MaterialTheme.colorScheme.onBackground, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initial,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.background
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subText,
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("drawer_theme_toggle")
                ) {
                    Icon(
                        imageVector = if (ext.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = if (ext.isDark) "Yorug' mavzu" else "Tungi mavzu",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerNavRow(
    icon: ImageVector,
    label: String,
    badge: String?,
    highlightBadge: Boolean = false,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val ext = KlaudThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(19.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) {
                MaterialTheme.colorScheme.onBackground
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.weight(1f)
        )
        if (!badge.isNullOrBlank()) {
            if (highlightBadge) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            } else {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted
                )
            }
        }
    }
}

@Composable
private fun ConversationRow(
    conversation: ConversationDoc,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onPinToggle: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (isSelected) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent
                )
                .clickable(onClick = onSelect)
                .padding(start = 10.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (conversation.pinned) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = "Mahkamlangan",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(13.dp)
                )
            }
            Text(
                text = conversation.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                ),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onBackground
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp)
            )

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "Suhbat amallari",
                        tint = KlaudThemeTokens.colors.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (conversation.pinned) "Mahkamlashdan olish" else "Mahkamlash") },
                        leadingIcon = {
                            Icon(Icons.Outlined.PushPin, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onPinToggle()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Qayta nomlash") },
                        leadingIcon = {
                            Icon(Icons.Outlined.Edit, contentDescription = null)
                        },
                        onClick = {
                            menuExpanded = false
                            onRename()
                        }
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                "O'chirish",
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

private fun groupConversations(items: List<ConversationDoc>): List<ConversationGroup> {
    if (items.isEmpty()) return emptyList()
    val pinned = items.filter { it.pinned }
    val unpinned = items.filter { !it.pinned }

    val nowCal = Calendar.getInstance()
    val startOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val startOfYesterday = startOfToday - 86_400_000L
    val startOfWeek = nowCal.timeInMillis - 7 * 86_400_000L

    fun ts(convo: ConversationDoc): Long = convo.updatedAt?.toDate()?.time ?: nowCal.timeInMillis

    val today = unpinned.filter { ts(it) >= startOfToday }
    val yesterday = unpinned.filter { ts(it) in startOfYesterday until startOfToday }
    val week = unpinned.filter { ts(it) in startOfWeek until startOfYesterday }
    val older = unpinned.filter { ts(it) < startOfWeek }

    return buildList {
        if (pinned.isNotEmpty()) add(ConversationGroup("Mahkamlangan", pinned))
        if (today.isNotEmpty()) add(ConversationGroup("Bugun", today))
        if (yesterday.isNotEmpty()) add(ConversationGroup("Kecha", yesterday))
        if (week.isNotEmpty()) add(ConversationGroup("Oxirgi 7 kun", week))
        if (older.isNotEmpty()) add(ConversationGroup("Eskiroq", older))
    }
}
