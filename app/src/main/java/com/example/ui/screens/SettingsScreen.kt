package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.AlderModelOption
import com.example.ai.ResponseStyleOption
import com.example.data.AppPreferences
import com.example.data.UserProfileDoc
import com.example.ui.components.ClaudeSparkLogo
import com.example.ui.theme.AppThemeMode
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily

/**
 * Full Claude-style Settings screen for Alder agent.
 * Contains NO clear-chats option and NO backend/API technical labels.
 */
@Composable
fun SettingsScreen(
    profile: UserProfileDoc?,
    preferences: AppPreferences,
    isAdmin: Boolean,
    unreadNotificationsCount: Int,
    onSetTheme: (AppThemeMode) -> Unit,
    onSetStyle: (ResponseStyleOption) -> Unit,
    onSetThinking: (Boolean) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSaveProfile: (displayName: String, username: String, customInstructions: String) -> Unit,
    onOpenModelStore: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenAdminPanel: () -> Unit,
    onOpenAccountSheet: () -> Unit,
    onOpenWidgets: () -> Unit = {},
    onOpenAppLock: () -> Unit = {},
    appLockSummary: String = "O'chirilgan",
    onSignOutRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = KlaudThemeTokens.colors
    var displayNameDraft by remember(profile?.displayName, preferences.userName) {
        mutableStateOf(profile?.displayName?.ifBlank { preferences.userName } ?: preferences.userName)
    }
    var usernameDraft by remember(profile?.username) {
        mutableStateOf(profile?.username.orEmpty())
    }
    var instructionsDraft by remember(profile?.customInstructions, preferences.customInstructions) {
        mutableStateOf(profile?.customInstructions ?: preferences.customInstructions)
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onSetNotifications(granted)
    }

    val unlockedCount = profile?.let { p ->
        AlderModelOption.entries.count { p.isModelUnlocked(it.id) }
    } ?: 1

    val planDisplay = when {
        isAdmin -> "Administrator"
        profile?.planLabel == "enterprise" -> "Pro Max"
        profile?.planLabel == "pro" -> "Premium"
        else -> "Bepul rejimi"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .padding(bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column {
                Text(
                    text = "Sozlamalar",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = NewsreaderFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Hisob, ko'rinish, modellar va shaxsiy moslashuv",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.inkMuted
                )
            }

            // Account Header Card (tap opens account popup with Sign Out!)
            Surface(
                onClick = onOpenAccountSheet,
                shape = RoundedCornerShape(18.dp),
                color = ext.composerBackground,
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_account_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    val initials = (profile?.displayName?.firstOrNull()
                        ?: profile?.email?.firstOrNull()
                        ?: 'A').uppercaseChar().toString()
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .background(MaterialTheme.colorScheme.primary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile?.displayName?.ifBlank { "Foydalanuvchi" } ?: "Foydalanuvchi",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "@${profile?.username?.ifBlank { "alder" } ?: "alder"} • ${profile?.email.orEmpty()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "$planDisplay • ${profile?.totalMessages ?: 0} ta xabar",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Hisobni ochish",
                        tint = ext.inkMuted
                    )
                }
            }

            // Quick Links Section (Models, Notifications, Admin if authorized)
            SettingsGroupCard(title = "Bo'limlar") {
                SettingsLinkRow(
                    icon = Icons.Outlined.AutoAwesome,
                    title = "Modellar va obuna",
                    subtitle = "$unlockedCount / 6 ta model faol",
                    onClick = onOpenModelStore,
                    testTag = "settings_models_row"
                )
                HorizontalDivider(color = ext.borderSubtle)
                SettingsLinkRow(
                    icon = Icons.Outlined.Notifications,
                    title = "Bildirishnomalar",
                    subtitle = if (unreadNotificationsCount > 0) {
                        "$unreadNotificationsCount ta o'qilmagan xabar"
                    } else {
                        "Barcha yangiliklar va ruxsat xabarlari"
                    },
                    onClick = onOpenNotifications,
                    badge = unreadNotificationsCount.takeIf { it > 0 }?.toString(),
                    testTag = "settings_notifications_row"
                )
                if (isAdmin) {
                    HorizontalDivider(color = ext.borderSubtle)
                    SettingsLinkRow(
                        icon = Icons.Outlined.AdminPanelSettings,
                        title = "Boshqaruv paneli",
                        subtitle = "Statistika, foydalanuvchilar va modellar berish",
                        onClick = onOpenAdminPanel,
                        accent = true,
                        testTag = "settings_admin_row"
                    )
                }
                HorizontalDivider(color = ext.borderSubtle)
                SettingsLinkRow(
                    icon = Icons.Outlined.AddToHomeScreen,
                    title = "Vidjetlar",
                    subtitle = "Bosh ekranga chat va ovozli tugma qo'shish",
                    onClick = onOpenWidgets,
                    testTag = "settings_widgets_row"
                )
                HorizontalDivider(color = ext.borderSubtle)
                SettingsLinkRow(
                    icon = Icons.Outlined.Lock,
                    title = "Ilova qulfi (PIN / Parol)",
                    subtitle = "Holat: $appLockSummary • Yuz va barmoq izi",
                    onClick = onOpenAppLock,
                    testTag = "settings_app_lock_row"
                )
            }

            // Appearance Section
            SettingsGroupCard(title = "Ko'rinish") {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Mavzu rejimi",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppThemeMode.entries.forEach { mode ->
                        val selected = mode == preferences.themeMode
                        Surface(
                            onClick = { onSetTheme(mode) },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.labelUz,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Preferences Section
            SettingsGroupCard(title = "Aqlli sozlamalar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Psychology,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Chuqur fikrlash rejimi",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Murakkab savollarda tahlil bosqichini ko'rsatadi",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted
                        )
                    }
                    Switch(
                        checked = preferences.extendedThinking,
                        onCheckedChange = onSetThinking,
                        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                    )
                }

                HorizontalDivider(color = ext.borderSubtle)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tizim bildirishnomalari",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Yangi xabarlar va model ruxsatlari haqida ogohlantirish",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted
                        )
                    }
                    Switch(
                        checked = preferences.notificationsEnabled,
                        onCheckedChange = { enabled ->
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onSetNotifications(enabled)
                            }
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = MaterialTheme.colorScheme.primary)
                    )
                }

                HorizontalDivider(color = ext.borderSubtle)

                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Asosiy javob uslubi",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ResponseStyleOption.entries.forEach { style ->
                            val selected = style == preferences.responseStyle
                            Surface(
                                onClick = { onSetStyle(style) },
                                shape = RoundedCornerShape(20.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                            ) {
                                Text(
                                    text = style.labelUz,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Personalization Section
            SettingsGroupCard(title = "Shaxsiy moslashuv") {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = displayNameDraft,
                        onValueChange = { displayNameDraft = it },
                        label = { Text("Ismingiz") },
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = usernameDraft,
                        onValueChange = { usernameDraft = it },
                        label = { Text("Username") },
                        prefix = { Text("@") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = instructionsDraft,
                        onValueChange = { instructionsDraft = it },
                        label = { Text("Alder uchun shaxsiy ko'rsatmalar") },
                        placeholder = { Text("Masalan: Har doim misollar bilan tushuntir…") },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onSaveProfile(displayNameDraft, usernameDraft, instructionsDraft)
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_save_profile_button")
                    ) {
                        Text("O'zgarishlarni saqlash")
                    }
                }
            }

            // About Section (no technical backend/API details)
            SettingsGroupCard(title = "Ilova haqida") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ClaudeSparkLogo(size = 28.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Alder agent",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Versiya 2.0 • Barcha suhbatlaringiz xavfsiz bulutda saqlanadi",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = ext.inkMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Sign Out Button (NO Clear Chats button anywhere!)
            Surface(
                onClick = onSignOutRequest,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_sign_out_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ExitToApp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Hisobdan chiqish",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    val ext = KlaudThemeTokens.colors
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = ext.inkMuted,
            modifier = Modifier.padding(start = 6.dp)
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ext.composerBackground,
            border = BorderStroke(1.dp, ext.borderSubtle),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsLinkRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    badge: String? = null,
    accent: Boolean = false,
    testTag: String
) {
    val ext = KlaudThemeTokens.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(
                    if (accent) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (accent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkMuted
            )
        }
        if (!badge.isNullOrBlank()) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = ext.inkMuted
        )
    }
}
