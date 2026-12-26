package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Html
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.ArtifactItem
import com.example.ui.markdown.MarkdownBlock
import com.example.ui.markdown.MarkdownParser
import com.example.ui.theme.ClaudeCodeBg
import com.example.ui.theme.ClaudeCodeComment
import com.example.ui.theme.ClaudeCodeHeader
import com.example.ui.theme.ClaudeCodeKeyword
import com.example.ui.theme.ClaudeCodeMuted
import com.example.ui.theme.ClaudeCodeNumber
import com.example.ui.theme.ClaudeCodeString
import com.example.ui.theme.ClaudeCodeStyle
import com.example.ui.theme.ClaudeCodeText
import com.example.ui.theme.ClaudeCodeType
import com.example.ui.theme.ClaudeProseStyle
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily
import kotlinx.coroutines.delay

private val LiveReasoningPhases = listOf(
    "Muammoni tahlil qilmoqda…",
    "Arxitekturani rejalashtirmoqda…",
    "Yechimni tayyorlamoqda…"
)

@Composable
fun ClaudeMarkdownContent(
    content: String,
    isStreaming: Boolean,
    conversationId: String,
    conversationTitle: String,
    onOpenArtifact: (ArtifactItem) -> Unit,
    onOpenArtifactPreview: ((ArtifactItem, Boolean) -> Unit)? = null,
    onDownloadFile: ((ArtifactItem) -> Unit)? = null,
    onDownloadZip: ((List<ArtifactItem>) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val blocks = remember(content, isStreaming) {
        MarkdownParser.parse(content, isCurrentlyStreaming = isStreaming)
    }

    val completedFiles = remember(blocks, conversationId, conversationTitle) {
        blocks.mapIndexedNotNull { index, block ->
            if (block is MarkdownBlock.FileCard && !block.isStreaming && block.code.isNotBlank()) {
                ArtifactItem(
                    id = "${conversationId}_${index}_${block.fileName}_${block.code.hashCode()}",
                    title = block.fileName,
                    fileName = block.fileName,
                    language = block.language,
                    code = block.code,
                    conversationId = conversationId,
                    conversationTitle = conversationTitle
                )
            } else {
                null
            }
        }
    }

    fun openFile(item: ArtifactItem, startInPreview: Boolean) {
        if (onOpenArtifactPreview != null) {
            onOpenArtifactPreview(item, startInPreview)
        } else {
            onOpenArtifact(item)
        }
    }

    SelectionContainer {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            blocks.forEachIndexed { index, block ->
                val isLast = index == blocks.lastIndex
                when (block) {
                    is MarkdownBlock.Thinking -> {
                        ThinkingAccordion(
                            text = block.text,
                            isStreaming = block.isStreaming
                        )
                    }

                    is MarkdownBlock.FileCard -> {
                        val artifact = remember(block, index, conversationId, conversationTitle) {
                            ArtifactItem(
                                id = "${conversationId}_${index}_${block.fileName}_${block.code.hashCode()}",
                                title = block.fileName,
                                fileName = block.fileName,
                                language = block.language,
                                code = block.code,
                                conversationId = conversationId,
                                conversationTitle = conversationTitle
                            )
                        }
                        AlderFileArtifactCard(
                            artifact = artifact,
                            isStreaming = block.isStreaming,
                            onOpen = { openFile(artifact, artifact.isHtml) },
                            onRunPreview = if (artifact.isHtml) {
                                { openFile(artifact, true) }
                            } else null,
                            onDownload = onDownloadFile?.let { cb -> { cb(artifact) } }
                        )
                    }

                    is MarkdownBlock.CodeBlock -> {
                        ClaudeCodeBlockCard(
                            language = block.language,
                            code = block.code,
                            isStreaming = block.isStreaming,
                            onOpenArtifact = {
                                val title = "${block.language.uppercase()} fayl"
                                onOpenArtifact(
                                    ArtifactItem(
                                        id = "${conversationId}_${index}_${block.code.hashCode()}",
                                        title = title,
                                        fileName = title,
                                        language = block.language,
                                        code = block.code,
                                        conversationId = conversationId,
                                        conversationTitle = conversationTitle
                                    )
                                )
                            }
                        )
                    }

                    is MarkdownBlock.Heading -> {
                        val sizeSp = when (block.level) {
                            1 -> 22.sp
                            2 -> 19.5.sp
                            3 -> 17.5.sp
                            else -> 16.5.sp
                        }
                        Text(
                            text = formatInlineMarkdown(block.text),
                            style = ClaudeProseStyle.copy(
                                fontFamily = NewsreaderFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = sizeSp,
                                lineHeight = sizeSp * 1.3f
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = if (index == 0) 0.dp else 4.dp)
                        )
                    }

                    is MarkdownBlock.BulletItem -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = (block.indent * 16 + 4).dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 10.dp)
                                    .size(5.dp)
                                    .background(
                                        KlaudThemeTokens.colors.sky.copy(alpha = 0.9f),
                                        CircleShape
                                    )
                            )
                            Text(
                                text = formatInlineMarkdown(block.text),
                                style = ClaudeProseStyle,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MarkdownBlock.NumberedItem -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 4.dp),
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${block.number}.",
                                style = ClaudeProseStyle.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = formatInlineMarkdown(block.text),
                                style = ClaudeProseStyle,
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    is MarkdownBlock.Quote -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp)
                                )
                                .padding(vertical = 8.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(22.dp)
                                    .background(
                                        KlaudThemeTokens.colors.sky,
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = formatInlineMarkdown(block.text),
                                style = ClaudeProseStyle.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    MarkdownBlock.Divider -> {
                        HorizontalDivider(
                            color = KlaudThemeTokens.colors.borderSubtle,
                            thickness = 1.dp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                    }

                    is MarkdownBlock.Paragraph -> {
                        Text(
                            text = formatInlineMarkdown(block.text),
                            style = ClaudeProseStyle,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }

                if (isLast && isStreaming && block !is MarkdownBlock.Thinking && block !is MarkdownBlock.FileCard) {
                    ClaudeStreamingDot()
                }
            }

            // Multi-file ZIP bundle download bar when 2+ completed files exist in this message
            if (!isStreaming && completedFiles.size >= 2 && onDownloadZip != null) {
                ZipBundleDownloadBar(
                    fileCount = completedFiles.size,
                    onDownloadZip = { onDownloadZip(completedFiles) }
                )
            }
        }
    }
}

@Composable
private fun ThinkingAccordion(
    text: String,
    isStreaming: Boolean
) {
    var expanded by remember(isStreaming) { mutableStateOf(isStreaming) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220),
        label = "thinking_chevron"
    )
    var phaseIdx by remember { mutableIntStateOf(0) }
    LaunchedEffect(isStreaming) {
        if (isStreaming) {
            while (true) {
                delay(1700)
                phaseIdx = (phaseIdx + 1) % LiveReasoningPhases.size
            }
        }
    }
    val ext = KlaudThemeTokens.colors
    val pulse by rememberInfiniteTransition(label = "think_pulse").animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "think_pulse_val"
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isStreaming) {
            ext.orange.copy(alpha = if (ext.isDark) 0.10f else 0.08f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        },
        border = BorderStroke(
            1.dp,
            if (isStreaming) ext.orange.copy(alpha = 0.35f) else ext.borderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isStreaming) {
                    ClaudeSparkLogo(
                        size = 18.dp,
                        color = ext.blue,
                        accentColor = ext.orange,
                        isAnimating = true
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = ext.orange,
                        modifier = Modifier.size(17.dp)
                    )
                }
                AnimatedContent(
                    targetState = if (isStreaming) LiveReasoningPhases[phaseIdx] else "Fikrlash jarayoni",
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                    label = "reasoning_header",
                    modifier = Modifier.weight(1f)
                ) { label ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Medium
                        ),
                        color = if (isStreaming) ext.orange else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.alpha(if (isStreaming) pulse else 1f)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Yig'ish" else "Ochish",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .size(20.dp)
                        .rotate(chevronRotation)
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(150))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp)
                ) {
                    HorizontalDivider(
                        color = ext.borderSubtle,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                    Text(
                        text = text.ifBlank { "Bosqichma-bosqich reja tuzilmoqda…" },
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontStyle = FontStyle.Italic,
                            lineHeight = 20.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun AlderFileArtifactCard(
    artifact: ArtifactItem,
    isStreaming: Boolean,
    onOpen: () -> Unit,
    onRunPreview: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = KlaudThemeTokens.colors
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val (accentColor, fileIcon, typeBadge) = fileTypeVisuals(artifact.resolvedFileName, artifact.language)
    val lineCount = remember(artifact.code) { artifact.lineCount }
    val sizeLabel = remember(artifact.code) { artifact.sizeLabel }

    Surface(
        onClick = { if (!isStreaming) onOpen() },
        shape = RoundedCornerShape(16.dp),
        color = ext.composerBackground,
        border = BorderStroke(
            width = 1.dp,
            color = if (isStreaming) accentColor.copy(alpha = 0.55f) else ext.borderStrong.copy(alpha = 0.6f)
        ),
        shadowElevation = if (ext.isDark) 2.dp else 3.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("file_card_${artifact.resolvedFileName}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                        .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = fileIcon,
                        contentDescription = typeBadge,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artifact.resolvedFileName,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = accentColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = typeBadge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp
                                ),
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = if (isStreaming) {
                                "Yaratilmoqda… $lineCount qator"
                            } else {
                                "$lineCount qator • $sizeLabel"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = ext.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (!isStreaming) {
                    if (artifact.isHtml && onRunPreview != null) {
                        Surface(
                            onClick = onRunPreview,
                            shape = RoundedCornerShape(10.dp),
                            color = accentColor,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("file_run_${artifact.resolvedFileName}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "HTML faylni ishlatish",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Run",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = Color.White
                                )
                            }
                        }
                    } else {
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(artifact.code))
                                copied = true
                            },
                            modifier = Modifier.testTag("file_copy_${artifact.resolvedFileName}")
                        ) {
                            Icon(
                                imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                                contentDescription = if (copied) "Nusxalandi" else "Kodni nusxalash",
                                tint = if (copied) ext.success else ext.inkMuted,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    if (onDownload != null) {
                        IconButton(
                            onClick = onDownload,
                            modifier = Modifier.testTag("file_download_${artifact.resolvedFileName}")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = "Faylni yuklab olish",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (isStreaming) {
                LinearProgressIndicator(
                    color = accentColor,
                    trackColor = accentColor.copy(alpha = 0.16f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }
        }
    }
}

@Composable
private fun ZipBundleDownloadBar(
    fileCount: Int,
    onDownloadZip: () -> Unit
) {
    val ext = KlaudThemeTokens.colors
    Surface(
        onClick = onDownloadZip,
        shape = RoundedCornerShape(14.dp),
        color = ext.blue.copy(alpha = if (ext.isDark) 0.16f else 0.10f),
        border = BorderStroke(1.dp, ext.blue.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("download_zip_bundle_button")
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
                    .size(34.dp)
                    .background(ext.blue, RoundedCornerShape(9.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.FolderZip,
                    contentDescription = "ZIP yuklab olish",
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Barcha fayllarni ZIP qilib yuklab olish",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "$fileCount ta fayl bitta arxivda Download papkasiga saqlanadi",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted
                )
            }
            Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = null,
                tint = ext.blue,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
fun fileTypeVisuals(fileName: String, language: String): Triple<Color, ImageVector, String> {
    val extColors = KlaudThemeTokens.colors
    val ext = fileName.substringAfterLast('.', language).lowercase().trim()
    return when (ext) {
        "html", "htm", "xhtml" -> Triple(extColors.orange, Icons.Outlined.Html, "HTML")
        "py", "python" -> Triple(extColors.success, Icons.Outlined.Terminal, "PYTHON")
        "kt", "kts", "kotlin" -> Triple(extColors.blue, Icons.Outlined.Code, "KOTLIN")
        "java" -> Triple(extColors.blue, Icons.Outlined.Code, "JAVA")
        "sql" -> Triple(extColors.blue, Icons.Outlined.DataObject, "SQL")
        "css", "scss" -> Triple(extColors.sky, Icons.Outlined.Code, "CSS")
        "js", "mjs", "jsx", "javascript" -> Triple(extColors.sky, Icons.Outlined.Code, "JS")
        "ts", "tsx", "typescript" -> Triple(extColors.sky, Icons.Outlined.Code, "TS")
        "json" -> Triple(extColors.orange, Icons.Outlined.DataObject, "JSON")
        "xml", "svg" -> Triple(extColors.sky, Icons.Outlined.Code, "XML")
        "sh", "bash", "zsh", "shell" -> Triple(extColors.success, Icons.Outlined.Terminal, "SHELL")
        "md", "markdown" -> Triple(extColors.blue, Icons.Outlined.Description, "MD")
        "csv" -> Triple(extColors.success, Icons.Outlined.Description, "CSV")
        else -> Triple(MaterialTheme.colorScheme.onSurfaceVariant, Icons.Outlined.Description, ext.uppercase().ifBlank { "FILE" })
    }
}

@Composable
fun ClaudeCodeBlockCard(
    language: String,
    code: String,
    isStreaming: Boolean = false,
    onOpenArtifact: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val highlighted = remember(code, language) { highlightCode(code, language) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ClaudeCodeBg)
            .border(1.dp, Color(0xFF243145), RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ClaudeCodeHeader)
                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = language.lowercase().ifBlank { "code" },
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily
                ),
                color = ClaudeCodeMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (onOpenArtifact != null && !isStreaming) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenArtifact.invoke() }
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Code,
                        contentDescription = "Fayl sifatida ochish",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Ochish",
                        style = MaterialTheme.typography.labelSmall,
                        color = ClaudeCodeText
                    )
                }
            }

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        clipboard.setText(AnnotatedString(code))
                        copied = true
                    }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = if (copied) "Nusxalandi" else "Kodni nusxalash",
                    tint = if (copied) ClaudeCodeString else ClaudeCodeMuted,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (copied) "Nusxalandi" else "Nusxalash",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (copied) ClaudeCodeString else ClaudeCodeMuted
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Text(
                text = highlighted,
                style = ClaudeCodeStyle,
                color = ClaudeCodeText
            )
        }
    }
}

@Composable
private fun formatInlineMarkdown(text: String): AnnotatedString {
    val inlineBg = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary
    return remember(text, inlineBg, primaryColor) {
        buildAnnotatedString {
            var i = 0
            while (i < text.length) {
                when {
                    text[i] == '`' -> {
                        val end = text.indexOf('`', i + 1)
                        if (end > i) {
                            val codeContent = text.substring(i + 1, end)
                            val startIdx = length
                            append(codeContent)
                            addStyle(
                                SpanStyle(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 13.5.sp,
                                    background = inlineBg,
                                    color = primaryColor
                                ),
                                start = startIdx,
                                end = length
                            )
                            i = end + 1
                        } else {
                            append(text[i])
                            i++
                        }
                    }

                    text.startsWith("**", i) -> {
                        val end = text.indexOf("**", i + 2)
                        if (end > i + 1) {
                            val boldContent = text.substring(i + 2, end)
                            val startIdx = length
                            append(boldContent)
                            addStyle(
                                SpanStyle(fontWeight = FontWeight.Bold),
                                start = startIdx,
                                end = length
                            )
                            i = end + 2
                        } else {
                            append(text[i])
                            i++
                        }
                    }

                    text[i] == '*' && (i + 1 < text.length && text[i + 1] != ' ') -> {
                        val end = text.indexOf('*', i + 1)
                        if (end > i + 1) {
                            val italicContent = text.substring(i + 1, end)
                            val startIdx = length
                            append(italicContent)
                            addStyle(
                                SpanStyle(fontStyle = FontStyle.Italic),
                                start = startIdx,
                                end = length
                            )
                            i = end + 1
                        } else {
                            append(text[i])
                            i++
                        }
                    }

                    else -> {
                        append(text[i])
                        i++
                    }
                }
            }
        }
    }
}

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "object", "interface", "data", "sealed", "enum",
    "return", "if", "else", "when", "for", "while", "import", "package", "private",
    "public", "internal", "override", "suspend", "true", "false", "null", "try",
    "catch", "throw", "def", "from", "as", "async", "await", "function", "const",
    "let", "export", "default", "new", "this", "SELECT", "FROM", "WHERE", "INSERT",
    "UPDATE", "DELETE", "CREATE", "TABLE", "in", "is", "by", "lambda", "with",
    "html", "head", "body", "script", "style", "div", "span", "button", "input"
)

fun highlightCode(code: String, language: String): AnnotatedString = buildAnnotatedString {
    append(code)
    val commentPattern = if (language.lowercase() in listOf("python", "py", "bash", "sh", "yaml")) {
        Regex("#[^\\n]*")
    } else {
        Regex("//[^\\n]*")
    }
    commentPattern.findAll(code).forEach { match ->
        addStyle(
            SpanStyle(color = ClaudeCodeComment, fontStyle = FontStyle.Italic),
            match.range.first,
            match.range.last + 1
        )
    }

    Regex("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'").findAll(code).forEach { match ->
        addStyle(SpanStyle(color = ClaudeCodeString), match.range.first, match.range.last + 1)
    }

    Regex("\\b\\d+(?:\\.\\d+)?\\b").findAll(code).forEach { match ->
        addStyle(SpanStyle(color = ClaudeCodeNumber), match.range.first, match.range.last + 1)
    }

    Regex("\\b[A-Za-z_][A-Za-z0-9_]*\\b").findAll(code).forEach { match ->
        val word = match.value
        when {
            word in CODE_KEYWORDS -> addStyle(
                SpanStyle(color = ClaudeCodeKeyword, fontWeight = FontWeight.Medium),
                match.range.first,
                match.range.last + 1
            )
            word.first().isUpperCase() && word.length > 1 && word.any { it.isLowerCase() } -> addStyle(
                SpanStyle(color = ClaudeCodeType),
                match.range.first,
                match.range.last + 1
            )
        }
    }
}
