package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ArtifactItem
import com.example.ai.DefaultQuickCategories
import com.example.ai.QuickImageEditAction
import com.example.data.ImageAttachmentHelper
import com.example.data.MessageDoc
import com.example.data.ProjectDoc
import com.example.ui.components.ClaudeMarkdownContent
import com.example.ui.components.ClaudeSparkLogo
import com.example.ui.components.ClaudeThinkingIndicator
import com.example.ui.components.FullScreenImageViewerDialog
import com.example.ui.components.GeneratedImageCard
import com.example.ui.components.ImageGeneratingCard
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily
import com.example.ui.theme.ProjectSwatches
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun ChatScreen(
    messages: List<MessageDoc>,
    streamingMessageId: String?,
    streamingText: String,
    isAwaitingFirstToken: Boolean,
    generatingImageMessageId: String? = null,
    generatingImageModelName: String = "",
    generatingImageQualityLabel: String = "",
    generatingImagePrompt: String = "",
    generatingImageIsEditing: Boolean = false,
    generatingImageStartedAtMs: Long = 0L,
    activeProject: ProjectDoc?,
    userName: String,
    conversationId: String,
    conversationTitle: String,
    onQuickPrompt: (String) -> Unit,
    onFeedback: (messageId: String, newFeedback: Int) -> Unit,
    onRegenerate: (assistantMessageId: String) -> Unit,
    onShareText: (String) -> Unit,
    onDownloadImage: (Bitmap) -> Unit = {},
    onShareImage: (Bitmap) -> Unit = {},
    onQuickEditImage: (Bitmap, QuickImageEditAction) -> Unit = { _, _ -> },
    speakingMessageId: String? = null,
    onToggleSpeakMessage: (messageId: String, text: String) -> Unit = { _, _ -> },
    onOpenArtifact: (ArtifactItem) -> Unit,
    onOpenArtifactPreview: (ArtifactItem, Boolean) -> Unit,
    onDownloadFile: (ArtifactItem) -> Unit,
    onDownloadZip: (List<ArtifactItem>) -> Unit,
    onRetryError: (errorMessageId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var enlargedImage by remember { mutableStateOf<Pair<Bitmap, String>?>(null) }

    val showScrollToBottom by remember {
        derivedStateOf {
            listState.canScrollForward
        }
    }

    // Auto-scroll smoothly when new messages appear or streaming progresses
    LaunchedEffect(messages.size, streamingText.length / 40, isAwaitingFirstToken, generatingImageMessageId) {
        if (messages.isNotEmpty() || isAwaitingFirstToken || generatingImageMessageId != null) {
            val target = (messages.size + (if (isAwaitingFirstToken) 1 else 0) - 1).coerceAtLeast(0)
            listState.animateScrollToItem(target)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = messages.isEmpty() && !isAwaitingFirstToken && generatingImageMessageId == null,
            transitionSpec = {
                fadeIn(tween(240)) togetherWith fadeOut(tween(180))
            },
            label = "chat_empty_switch"
        ) { isEmpty ->
            if (isEmpty) {
                ClaudeWelcomeView(
                    userName = userName,
                    activeProject = activeProject,
                    onQuickPrompt = onQuickPrompt
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 12.dp,
                        bottom = 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (activeProject != null) {
                        item(key = "project_banner") {
                            ActiveProjectBadge(project = activeProject)
                        }
                    }

                    items(messages, key = { it.id }) { msg ->
                        val isThisStreaming = msg.id == streamingMessageId
                        val displayedContent = if (isThisStreaming) streamingText else msg.content
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                                .animateItem(
                                    fadeInSpec = tween(220),
                                    placementSpec = spring(stiffness = Spring.StiffnessLow)
                                )
                        ) {
                            if (msg.role == "user") {
                                UserMessageBubble(
                                    message = msg,
                                    onShareText = onShareText,
                                    onEnlargeImage = { bmp ->
                                        enlargedImage = bmp to msg.content.ifBlank { "Yuborilgan rasm" }
                                    }
                                )
                            } else if (msg.errorFlag) {
                                ErrorMessageCard(
                                    errorText = msg.content,
                                    onRetry = { onRetryError(msg.id) }
                                )
                            } else if (
                                displayedContent.isNotBlank() ||
                                !msg.imagePath.isNullOrBlank() ||
                                isThisStreaming ||
                                msg.id == generatingImageMessageId
                            ) {
                                AssistantMessageBlock(
                                    message = msg,
                                    content = displayedContent,
                                    isStreaming = isThisStreaming,
                                    isGeneratingImage = msg.id == generatingImageMessageId,
                                    generatingImageModelName = generatingImageModelName,
                                    generatingImageQualityLabel = generatingImageQualityLabel,
                                    generatingImagePrompt = generatingImagePrompt,
                                    generatingImageIsEditing = generatingImageIsEditing,
                                    generatingImageStartedAtMs = generatingImageStartedAtMs,
                                    conversationId = conversationId,
                                    conversationTitle = conversationTitle,
                                    onFeedback = onFeedback,
                                    onRegenerate = { onRegenerate(msg.id) },
                                    onShareText = onShareText,
                                    onEnlargeImage = { bmp, title ->
                                        enlargedImage = bmp to title
                                    },
                                    onDownloadImage = onDownloadImage,
                                    onShareImage = onShareImage,
                                    onQuickEditImage = onQuickEditImage,
                                    isQuickEditEnabled = generatingImageMessageId == null,
                                    isSpeaking = speakingMessageId == msg.id,
                                    onToggleSpeak = { onToggleSpeakMessage(msg.id, displayedContent) },
                                    onOpenArtifact = onOpenArtifact,
                                    onOpenArtifactPreview = onOpenArtifactPreview,
                                    onDownloadFile = onDownloadFile,
                                    onDownloadZip = onDownloadZip
                                )
                            }
                        }
                    }

                    if (isAwaitingFirstToken) {
                        item(key = "awaiting_indicator") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 720.dp)
                                    .padding(vertical = 4.dp)
                            ) {
                                ClaudeThinkingIndicator()
                            }
                        }
                    }
                }
            }
        }

        // Floating scroll-to-bottom button
        AnimatedVisibility(
            visible = showScrollToBottom && messages.isNotEmpty(),
            enter = scaleIn() + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 12.dp)
        ) {
            SmallFloatingActionButton(
                onClick = {
                    scope.launch {
                        val target = (messages.size - 1).coerceAtLeast(0)
                        listState.animateScrollToItem(target)
                    }
                },
                shape = CircleShape,
                containerColor = KlaudThemeTokens.colors.composerBackground,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .border(1.dp, KlaudThemeTokens.colors.borderSubtle, CircleShape)
                    .testTag("scroll_to_bottom_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = "Pastga tushish",
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }

    enlargedImage?.let { (bmp, title) ->
        FullScreenImageViewerDialog(
            bitmap = bmp,
            title = title,
            onDownload = { onDownloadImage(bmp) },
            onShare = { onShareImage(bmp) },
            onDismiss = { enlargedImage = null }
        )
    }
}

@Composable
private fun ClaudeWelcomeView(
    userName: String,
    activeProject: ProjectDoc?,
    onQuickPrompt: (String) -> Unit
) {
    val ext = KlaudThemeTokens.colors
    var selectedCategoryId by remember { mutableStateOf<String?>(null) }

    val greeting = remember(userName) {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val base = when (hour) {
            in 5..11 -> "Xayrli tong"
            in 12..17 -> "Xayrli kun"
            else -> "Xayrli kech"
        }
        if (userName.isNotBlank()) "$base, $userName" else base
    }

    val selectedCategory = DefaultQuickCategories.find { it.id == selectedCategoryId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (activeProject != null) {
            ActiveProjectBadge(project = activeProject)
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Iconic Claude breathing starburst logo
        ClaudeSparkLogo(
            size = 52.dp,
            isAnimating = false,
            showGlow = true
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Editorial serif greeting (1-to-1 Claude home)
        Text(
            text = greeting,
            style = MaterialTheme.typography.displaySmall.copy(
                fontFamily = NewsreaderFontFamily,
                fontSize = 32.sp,
                lineHeight = 38.sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = if (activeProject != null) {
                "«${activeProject.name}» loyihasi kontekstida suhbat"
            } else {
                "Bugun sizga qanday yordam bera olaman?"
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(26.dp))

        // Signature Claude starter category pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
        ) {
            DefaultQuickCategories.forEach { category ->
                val isSelected = category.id == selectedCategoryId
                val icon = when (category.id) {
                    "code" -> Icons.Outlined.Code
                    "write" -> Icons.Outlined.Create
                    "learn" -> Icons.Outlined.MenuBook
                    "analyze" -> Icons.Outlined.TrendingUp
                    else -> Icons.Outlined.Lightbulb
                }
                Surface(
                    onClick = {
                        selectedCategoryId = if (isSelected) null else category.id
                    },
                    shape = RoundedCornerShape(22.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        ext.composerBackground
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) ext.terracottaBorder else ext.borderSubtle
                    ),
                    modifier = Modifier.testTag("category_chip_${category.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = category.labelUz,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                }
            }
        }

        // Expandable prompt suggestions when a category is tapped
        AnimatedVisibility(
            visible = selectedCategory != null,
            enter = slideInVertically { it / 3 } + fadeIn(tween(200)),
            exit = fadeOut(tween(150))
        ) {
            selectedCategory?.let { cat ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(top = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    cat.prompts.forEachIndexed { idx, promptText ->
                        Surface(
                            onClick = { onQuickPrompt(promptText) },
                            shape = RoundedCornerShape(14.dp),
                            color = ext.composerBackground,
                            border = BorderStroke(1.dp, ext.borderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("starter_prompt_${cat.id}_$idx")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = promptText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveProjectBadge(project: ProjectDoc) {
    val swatchColor = ProjectSwatches.getOrElse(project.colorIndex.toInt()) { ProjectSwatches.first() }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = swatchColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, swatchColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Folder,
                contentDescription = null,
                tint = swatchColor,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = project.name,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = swatchColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UserMessageBubble(
    message: MessageDoc,
    onShareText: (String) -> Unit,
    onEnlargeImage: (Bitmap) -> Unit = {}
) {
    val ext = KlaudThemeTokens.colors
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    val savedBitmap by produceState<Bitmap?>(
        initialValue = ImageAttachmentHelper.getCachedBitmap(message.imagePath),
        message.imagePath
    ) {
        value = message.imagePath?.let { ImageAttachmentHelper.loadBitmapFromPath(it) }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.End
    ) {
        savedBitmap?.let { bmp ->
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Foydalanuvchi rasmi (kattalashtirish uchun bosing)",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .size(width = 210.dp, height = 160.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(16.dp))
                    .clickable { onEnlargeImage(bmp) }
            )
        }

        if (message.content.isNotBlank()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ext.userBubble,
                border = BorderStroke(1.dp, ext.borderSubtle.copy(alpha = 0.6f)),
                modifier = Modifier.widthIn(max = 520.dp)
            ) {
                Text(
                    text = message.content,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }

        // Subtle copy button for user message
        Row(
            modifier = Modifier.padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(message.content))
                    copied = true
                }
            ) {
                Icon(
                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = "Xabarni nusxalash",
                    tint = if (copied) MaterialTheme.colorScheme.primary else ext.inkMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
            IconButton(onClick = { onShareText(message.content) }) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = "Ulashish",
                    tint = ext.inkMuted,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

@Composable
private fun AssistantMessageBlock(
    message: MessageDoc,
    content: String,
    isStreaming: Boolean,
    isGeneratingImage: Boolean,
    generatingImageModelName: String,
    generatingImageQualityLabel: String,
    generatingImagePrompt: String,
    generatingImageIsEditing: Boolean,
    generatingImageStartedAtMs: Long,
    conversationId: String,
    conversationTitle: String,
    onFeedback: (messageId: String, newFeedback: Int) -> Unit,
    onRegenerate: () -> Unit,
    onShareText: (String) -> Unit,
    onEnlargeImage: (Bitmap, String) -> Unit,
    onDownloadImage: (Bitmap) -> Unit,
    onShareImage: (Bitmap) -> Unit,
    onQuickEditImage: (Bitmap, QuickImageEditAction) -> Unit,
    isQuickEditEnabled: Boolean,
    isSpeaking: Boolean,
    onToggleSpeak: () -> Unit,
    onOpenArtifact: (ArtifactItem) -> Unit,
    onOpenArtifactPreview: (ArtifactItem, Boolean) -> Unit,
    onDownloadFile: (ArtifactItem) -> Unit,
    onDownloadZip: (List<ArtifactItem>) -> Unit
) {
    val ext = KlaudThemeTokens.colors
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    val generatedBitmap by produceState<Bitmap?>(
        initialValue = ImageAttachmentHelper.getCachedBitmap(message.imagePath),
        message.imagePath
    ) {
        value = message.imagePath?.let { ImageAttachmentHelper.loadBitmapFromPath(it) }
    }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (isGeneratingImage) {
            ImageGeneratingCard(
                modelName = generatingImageModelName.ifBlank { message.modelName },
                qualityLabel = generatingImageQualityLabel,
                prompt = generatingImagePrompt,
                isEditing = generatingImageIsEditing,
                startedAtMs = generatingImageStartedAtMs
            )
        } else {
            generatedBitmap?.let { bmp ->
                GeneratedImageCard(
                    bitmap = bmp,
                    modelName = message.modelName,
                    caption = content,
                    onEnlarge = { onEnlargeImage(bmp, content.ifBlank { message.modelName }) },
                    onDownload = { onDownloadImage(bmp) },
                    onShare = { onShareImage(bmp) },
                    onQuickEdit = { action -> onQuickEditImage(bmp, action) },
                    isQuickEditEnabled = isQuickEditEnabled
                )
            }
        }

        // Editorial Claude response content with sleek clickable File Cards
        if (!isGeneratingImage && content.isNotBlank()) {
            ClaudeMarkdownContent(
                content = content,
                isStreaming = isStreaming,
                conversationId = conversationId,
                conversationTitle = conversationTitle,
                onOpenArtifact = onOpenArtifact,
                onOpenArtifactPreview = onOpenArtifactPreview,
                onDownloadFile = onDownloadFile,
                onDownloadZip = onDownloadZip
            )
        }

        // Subtle Claude action row below finished messages
        if (!isStreaming && !isGeneratingImage && (content.isNotBlank() || generatedBitmap != null)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(content))
                        copied = true
                    },
                    modifier = Modifier.testTag("msg_copy_${message.id}")
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                        contentDescription = if (copied) "Nusxalandi" else "Nusxalash",
                        tint = if (copied) MaterialTheme.colorScheme.primary else ext.inkMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }

                IconButton(
                    onClick = {
                        onFeedback(message.id, if (message.feedback.toInt() == 1) 0 else 1)
                    },
                    modifier = Modifier.testTag("msg_like_${message.id}")
                ) {
                    Icon(
                        imageVector = if (message.feedback.toInt() == 1) {
                            Icons.Rounded.ThumbUp
                        } else {
                            Icons.Outlined.ThumbUp
                        },
                        contentDescription = "Foydali javob",
                        tint = if (message.feedback.toInt() == 1) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            ext.inkMuted
                        },
                        modifier = Modifier.size(16.dp)
                    )
                }

                IconButton(
                    onClick = {
                        onFeedback(message.id, if (message.feedback.toInt() == -1) 0 else -1)
                    },
                    modifier = Modifier.testTag("msg_dislike_${message.id}")
                ) {
                    Icon(
                        imageVector = if (message.feedback.toInt() == -1) {
                            Icons.Rounded.ThumbDown
                        } else {
                            Icons.Outlined.ThumbDown
                        },
                        contentDescription = "Yaxshilash kerak",
                        tint = if (message.feedback.toInt() == -1) {
                            MaterialTheme.colorScheme.error
                        } else {
                            ext.inkMuted
                        },
                        modifier = Modifier.size(16.dp)
                    )
                }

                IconButton(
                    onClick = onRegenerate,
                    modifier = Modifier.testTag("msg_regen_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Qayta yaratish",
                        tint = ext.inkMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }

                IconButton(
                    onClick = { onShareText(content) },
                    modifier = Modifier.testTag("msg_share_${message.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Ulashish",
                        tint = ext.inkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (content.isNotBlank()) {
                    IconButton(
                        onClick = onToggleSpeak,
                        modifier = Modifier.testTag("msg_speak_${message.id}")
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Outlined.StopCircle else Icons.Outlined.VolumeUp,
                            contentDescription = if (isSpeaking) "O'qishni to'xtatish" else "Ovoz chiqarib o'qish",
                            tint = if (isSpeaking) ext.blue else ext.inkMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                if (message.modelName.isNotBlank()) {
                    Text(
                        text = message.modelName,
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ErrorMessageCard(
    errorText: String,
    onRetry: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f)),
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
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Xatolik yuz berdi",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onRetry,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("error_retry_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Qayta urinish",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}
