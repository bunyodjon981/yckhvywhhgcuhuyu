package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.AlderModelOption
import com.example.ai.ArtifactItem
import com.example.ai.ResponseStyleOption
import com.example.data.ModelPricingDoc
import com.example.data.UserProfileDoc
import com.example.ui.theme.ClaudeCodeBg
import com.example.ui.theme.ClaudeCodeHeader
import com.example.ui.theme.ClaudeCodeMuted
import com.example.ui.theme.ClaudeCodeStyle
import com.example.ui.theme.ClaudeCodeText
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily
import com.example.ui.theme.ProjectSwatches
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelSelectorSheet(
    selectedModel: AlderModelOption,
    profile: UserProfileDoc?,
    isAdmin: Boolean,
    modelPricing: Map<String, ModelPricingDoc> = ModelPricingDoc.DEFAULTS,
    currentTimeMs: Long = System.currentTimeMillis(),
    onSelectModel: (AlderModelOption) -> Unit,
    onOpenModelStore: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = KlaudThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Modelni tanlang",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NewsreaderFontFamily),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Har bir model o'z sohasi bo'yicha maxsus sozlangan",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkMuted
            )
            Spacer(modifier = Modifier.height(4.dp))

            AlderModelOption.entries.forEach { option ->
                val isSelected = option == selectedModel
                val isUnlocked = isAdmin || option.isFreeModel || profile?.isModelUnlocked(option.id, currentTimeMs) == true
                val remaining = if (isAdmin || option.isFreeModel) null else profile?.remainingDays(option.id, currentTimeMs)
                val pricing = modelPricing[option.id] ?: ModelPricingDoc.DEFAULTS[option.id]
                val chipLabel = when {
                    option.isFreeModel -> "Bepul"
                    isUnlocked && remaining != null -> "$remaining kun qoldi"
                    isUnlocked -> option.badgeUz
                    pricing != null -> "${ModelPricingDoc.formatSom(pricing.price30Days)} / 30k"
                    else -> option.priceLabelUz
                }

                Surface(
                    onClick = {
                        onDismiss()
                        if (isUnlocked) {
                            onSelectModel(option)
                        } else {
                            onOpenModelStore()
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        !isUnlocked -> ext.composerBackground.copy(alpha = 0.72f)
                        else -> ext.composerBackground
                    },
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else ext.borderSubtle
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("model_option_${option.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ClaudeSparkLogo(
                            size = 24.dp,
                            color = when {
                                isSelected -> MaterialTheme.colorScheme.primary
                                isUnlocked -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> ext.inkMuted
                            }
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = option.displayName,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = if (isUnlocked) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = when {
                                        option.isFreeModel -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                ) {
                                    Text(
                                        text = chipLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (option.isFreeModel || isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = option.taglineUz,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected && isUnlocked) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Tanlangan",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        } else if (!isUnlocked) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = "Yopiq model",
                                tint = ext.inkMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            TextButton(
                onClick = {
                    onDismiss()
                    onOpenModelStore()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag("open_model_store_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Barcha modellarni ko'rish va ochish")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSheet(
    displayName: String,
    usernameHandle: String,
    email: String,
    planLabelUz: String,
    unlockedModelsCount: Int,
    onOpenSettings: () -> Unit,
    onOpenModels: () -> Unit,
    onSignOutRequest: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = KlaudThemeTokens.colors
    val initial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "A"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(MaterialTheme.colorScheme.onBackground, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.background
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayName.ifBlank { "Foydalanuvchi" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (usernameHandle.isNotBlank()) {
                        Text(
                            text = "@$usernameHandle",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (email.isNotBlank()) {
                        Text(
                            text = email,
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = planLabelUz,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            HorizontalDivider(color = ext.borderSubtle)

            SheetActionItem(
                icon = Icons.Outlined.AutoAwesome,
                title = "Modellar ($unlockedModelsCount/6 ochiq)",
                subtitle = "Qo'shimcha modellarni ko'rish va so'rov yuborish",
                accent = true,
                onClick = {
                    onDismiss()
                    onOpenModels()
                },
                testTag = "account_sheet_models"
            )
            SheetActionItem(
                icon = Icons.Outlined.Settings,
                title = "Sozlamalar",
                subtitle = "Mavzu, bildirishnomalar, shaxsiy moslashuv",
                onClick = {
                    onDismiss()
                    onOpenSettings()
                },
                testTag = "account_sheet_settings"
            )

            Spacer(modifier = Modifier.height(2.dp))

            Surface(
                onClick = {
                    onDismiss()
                    onSignOutRequest()
                },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_sheet_sign_out")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = "Hisobdan chiqish",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Hisobdan chiqish",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachmentToolsSheet(
    onPickImage: () -> Unit,
    onPickFile: () -> Unit,
    onStartImageMode: () -> Unit = {},
    onInsertPrompt: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = KlaudThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Qo'shish va shablonlar",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NewsreaderFontFamily),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))

            SheetActionItem(
                icon = Icons.Outlined.AutoAwesome,
                title = "Rasm yaratish / tahrirlash",
                subtitle = "Tanlangan model kuchiga mos rasm chizish yoki rasmni o'zgartirish",
                accent = true,
                onClick = {
                    onDismiss()
                    onStartImageMode()
                },
                testTag = "attach_generate_image"
            )
            SheetActionItem(
                icon = Icons.Outlined.FolderZip,
                title = "ZIP yoki fayl biriktirish",
                subtitle = ".zip arxiv, HTML, Python, Kotlin, JS, CSS, JSON va boshqalar",
                onClick = {
                    onDismiss()
                    onPickFile()
                },
                testTag = "attach_pick_file"
            )
            SheetActionItem(
                icon = Icons.Outlined.Image,
                title = "Galereyadan rasm tanlash",
                subtitle = "Rasmni tahlil qilish, tanish yoki qo'shish / olib tashlash",
                onClick = {
                    onDismiss()
                    onPickImage()
                },
                testTag = "attach_pick_image"
            )
            SheetActionItem(
                icon = Icons.Outlined.Code,
                title = "Yangi HTML ilova / fayl yaratish",
                subtitle = "Ilova ichida darhol ishlatib ko'rish mumkin bo'lgan fayl",
                onClick = {
                    onDismiss()
                    onInsertPrompt("Quyidagi g'oya bo'yicha chiroyli, animatsiyali va to'liq ishlaydigan bitta index.html faylini yaratib ber:\n")
                },
                testTag = "attach_code_template"
            )
            SheetActionItem(
                icon = Icons.Outlined.Description,
                title = "Matnni tahrirlash va xulosa",
                subtitle = "Uzun matndan asosiy fikrlarni ajratib olish",
                onClick = {
                    onDismiss()
                    onInsertPrompt("Quyidagi matnni qisqacha xulosa qilib, asosiy nuqtalarini ro'yxat qilib ber:\n")
                },
                testTag = "attach_summary_template"
            )
            SheetActionItem(
                icon = Icons.Outlined.Translate,
                title = "Professional tarjima",
                subtitle = "O'zbek, ingliz va rus tillari orasida tabiiy tarjima",
                onClick = {
                    onDismiss()
                    onInsertPrompt("Quyidagi matnni tabiiy va professional tarzda ingliz tiliga tarjima qil:\n")
                },
                testTag = "attach_translate_template"
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Maslahat: ZIP arxiv biriktirsangiz, Alder ichidagi kodlarni o'qib tuzatishi yoki qayta yozishi mumkin.",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkMuted
            )
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Boolean = false,
    onClick: () -> Unit,
    testTag: String
) {
    val ext = KlaudThemeTokens.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (accent) MaterialTheme.colorScheme.primaryContainer else ext.composerBackground,
        border = BorderStroke(1.dp, if (accent) ext.terracottaBorder else ext.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        if (accent) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (accent) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResponseStyleSheet(
    selectedStyle: ResponseStyleOption,
    onSelectStyle: (ResponseStyleOption) -> Unit,
    onDismiss: () -> Unit
) {
    val ext = KlaudThemeTokens.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Javob uslubi",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NewsreaderFontFamily),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Alder qanday ohangda va tuzilmada javob berishini belgilang",
                style = MaterialTheme.typography.bodySmall,
                color = ext.inkMuted
            )
            Spacer(modifier = Modifier.height(4.dp))

            ResponseStyleOption.entries.forEach { style ->
                val isSelected = style == selectedStyle
                Surface(
                    onClick = {
                        onSelectStyle(style)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        ext.composerBackground
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) MaterialTheme.colorScheme.primary else ext.borderSubtle
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = style.labelUz,
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onBackground
                                }
                            )
                            Text(
                                text = style.descriptionUz,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = "Tanlangan",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtifactViewerSheet(
    artifact: ArtifactItem,
    startInPreview: Boolean = artifact.isHtml,
    onDownload: (ArtifactItem) -> Unit,
    onShare: (ArtifactItem) -> Unit,
    onDismiss: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val ext = KlaudThemeTokens.colors
    var copied by remember { mutableStateOf(false) }
    var showPreview by remember(artifact.id, startInPreview) {
        mutableStateOf(artifact.isHtml && startInPreview)
    }
    var reloadKey by remember(artifact.id) { mutableIntStateOf(0) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val (accentColor, fileIcon, typeBadge) = fileTypeVisuals(artifact.resolvedFileName, artifact.language)
    val lines = remember(artifact.code) { artifact.code.split('\n') }
    val highlighted = remember(artifact.code, artifact.language) {
        highlightCode(artifact.code, artifact.language)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ClaudeCodeBg,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
        ) {
            // Header bar with file identity + Copy / Download / Reload / Share / Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ClaudeCodeHeader)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(accentColor.copy(alpha = 0.2f), RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = fileIcon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artifact.resolvedFileName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = ClaudeCodeText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$typeBadge • ${lines.size} qator • ${artifact.sizeLabel}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = ClaudeCodeMuted
                    )
                }
                IconButton(
                    onClick = { onDownload(artifact) },
                    modifier = Modifier.testTag("viewer_download_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = "Download papkasiga yuklab olish",
                        tint = ext.sky,
                        modifier = Modifier.size(21.dp)
                    )
                }
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(artifact.code))
                        copied = true
                    },
                    modifier = Modifier.testTag("viewer_copy_button")
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = "Nusxalash",
                        tint = if (copied) ext.success else ClaudeCodeText,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = { onShare(artifact) }) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Ulashish",
                        tint = ClaudeCodeText,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Yopish",
                        tint = ClaudeCodeMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // HTML-only Preview (Run) / Code segmented toggle bar
            if (artifact.isHtml) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ClaudeCodeHeader)
                        .padding(start = 12.dp, end = 8.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ClaudeCodeBg,
                        border = BorderStroke(1.dp, Color(0xFF243145)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                onClick = { showPreview = true },
                                shape = RoundedCornerShape(8.dp),
                                color = if (showPreview) ext.orange else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("viewer_tab_preview")
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = if (showPreview) Color.White else ClaudeCodeMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Ko'rish (Run)",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (showPreview) Color.White else ClaudeCodeMuted
                                    )
                                }
                            }
                            Surface(
                                onClick = { showPreview = false },
                                shape = RoundedCornerShape(8.dp),
                                color = if (!showPreview) ext.blue else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("viewer_tab_code")
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Code,
                                        contentDescription = null,
                                        tint = if (!showPreview) Color.White else ClaudeCodeMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Kod",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (!showPreview) Color.White else ClaudeCodeMuted
                                    )
                                }
                            }
                        }
                    }
                    if (showPreview) {
                        IconButton(
                            onClick = { reloadKey++ },
                            modifier = Modifier.testTag("viewer_reload_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Sahifani qayta yuklash",
                                tint = ClaudeCodeText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Color(0xFF243145))

            if (artifact.isHtml && showPreview) {
                // Sandboxed in-app HTML live preview
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            settings.builtInZoomControls = false
                            settings.displayZoomControls = false
                            webChromeClient = WebChromeClient()
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                    // Keep sandboxed: block local file/content/intent navigation
                                    return scheme == "file" || scheme == "content" || scheme == "intent"
                                }
                            }
                            setBackgroundColor(android.graphics.Color.WHITE)
                        }
                    },
                    update = { webView ->
                        val tag = "${artifact.id}:$reloadKey:${artifact.code.hashCode()}"
                        if (webView.tag != tag) {
                            webView.tag = tag
                            webView.loadDataWithBaseURL(
                                "about:blank",
                                artifact.code,
                                "text/html",
                                "UTF-8",
                                null
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("html_preview_webview")
                )
            } else {
                // Syntax-highlighted code viewer for ALL file types
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(start = 12.dp, end = 10.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        lines.indices.forEach { idx ->
                            Text(
                                text = "${idx + 1}",
                                style = ClaudeCodeStyle.copy(fontSize = 11.5.sp),
                                color = Color(0xFF4E627C)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState())
                            .padding(end = 16.dp)
                    ) {
                        Text(
                            text = highlighted,
                            style = ClaudeCodeStyle,
                            color = ClaudeCodeText
                        )
                    }
                }
            }

            // Bottom quick action bar (Download to phone + Copy full code)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ClaudeCodeHeader)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    onClick = { onDownload(artifact) },
                    shape = RoundedCornerShape(12.dp),
                    color = ext.blue,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Yuklab olish",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White
                        )
                    }
                }
                Surface(
                    onClick = {
                        clipboard.setText(AnnotatedString(artifact.code))
                        copied = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFF1F2B3D),
                    border = BorderStroke(1.dp, Color(0xFF33445E)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = null,
                            tint = if (copied) ext.success else ClaudeCodeText,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (copied) "Nusxalandi" else "Nusxalash",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (copied) ext.success else ClaudeCodeText
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RenameConversationDialog(
    currentTitle: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember(currentTitle) { mutableStateOf(currentTitle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Suhbatni qayta nomlash",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NewsreaderFontFamily)
            )
        },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                singleLine = true,
                label = { Text("Yangi nom") },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) onConfirm(title.trim())
                },
                enabled = title.isNotBlank()
            ) {
                Text("Saqlash")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Bekor qilish")
            }
        }
    )
}

@Composable
fun CreateProjectDialog(
    onConfirm: (name: String, description: String, instructions: String, colorIndex: Int) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var instructions by remember { mutableStateOf("") }
    var selectedColor by remember { mutableIntStateOf(0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Yangi loyiha yaratish",
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NewsreaderFontFamily)
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Loyiha nomi") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Qisqa tavsif") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Maxsus ko'rsatma") },
                    placeholder = { Text("Masalan: Faqat Kotlin Compose'da javob ber…") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProjectSwatches.forEachIndexed { idx, color ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (idx == selectedColor) 2.5.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = idx },
                            contentAlignment = Alignment.Center
                        ) {
                            if (idx == selectedColor) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Tanlangan rang",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), description.trim(), instructions.trim(), selectedColor) },
                enabled = name.isNotBlank()
            ) {
                Text("Yaratish")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Bekor qilish")
            }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmText: String = "O'chirish",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = NewsreaderFontFamily)
            )
        },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(confirmText)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Bekor qilish")
            }
        }
    )
}
