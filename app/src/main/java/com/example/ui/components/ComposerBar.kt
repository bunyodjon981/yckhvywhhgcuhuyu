package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ai.ImageAspectRatio
import com.example.ai.ImageStyleOption
import com.example.ai.ResponseStyleOption
import com.example.data.AttachedFileData
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KlaudThemeTokens

@Composable
fun ClaudeComposerBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    attachedBitmap: Bitmap?,
    onClearAttachment: () -> Unit,
    attachedFile: AttachedFileData? = null,
    onClearFileAttachment: () -> Unit = {},
    isStreaming: Boolean,
    extendedThinking: Boolean,
    onToggleThinking: () -> Unit,
    imageModeEnabled: Boolean = false,
    onToggleImageMode: () -> Unit = {},
    selectedAspectRatio: ImageAspectRatio = ImageAspectRatio.SQUARE,
    onSelectAspectRatio: (ImageAspectRatio) -> Unit = {},
    selectedImageStyle: ImageStyleOption = ImageStyleOption.AUTO,
    onSelectImageStyle: (ImageStyleOption) -> Unit = {},
    dailyImageQuotaLabel: String? = null,
    selectedStyle: ResponseStyleOption,
    onOpenAttachments: () -> Unit,
    onOpenStyleSheet: () -> Unit,
    onVoiceInput: () -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    showDisclaimer: Boolean = true,
    modifier: Modifier = Modifier
) {
    val ext = KlaudThemeTokens.colors
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = when {
            isStreaming -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            isFocused -> ext.borderStrong
            else -> ext.borderSubtle
        },
        animationSpec = tween(180),
        label = "composer_border"
    )

    val canSend = inputText.isNotBlank() || attachedBitmap != null || attachedFile != null

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 720.dp),
            shape = RoundedCornerShape(26.dp),
            color = ext.composerBackground,
            tonalElevation = if (ext.isDark) 2.dp else 0.dp,
            shadowElevation = if (ext.isDark) 4.dp else 6.dp,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 6.dp)
            ) {
                // Attached image thumbnail preview
                AnimatedVisibility(
                    visible = attachedBitmap != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    attachedBitmap?.let { bitmap ->
                        Box(
                            modifier = Modifier
                                .padding(bottom = 10.dp)
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Biriktirilgan rasm",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(1.dp, ext.borderSubtle, RoundedCornerShape(14.dp))
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .minimumInteractiveComponentSize()
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.72f))
                                    .clickable { onClearAttachment() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "Rasmni olib tashlash",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }

                // Attached ZIP or source file chip preview
                AnimatedVisibility(
                    visible = attachedFile != null,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    attachedFile?.let { file ->
                        val chipAccent = if (file.isZip) ext.blue else ext.success
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = chipAccent.copy(alpha = if (ext.isDark) 0.16f else 0.10f),
                            border = BorderStroke(1.dp, chipAccent.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 8.dp, bottom = 10.dp)
                                .testTag("attached_file_chip")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (file.isZip) Icons.Outlined.FolderZip else Icons.Outlined.Description,
                                    contentDescription = null,
                                    tint = chipAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.displayName,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (file.isZip) {
                                            "ZIP • ${file.entryCount} ta fayl • ${file.sizeLabel}"
                                        } else {
                                            "Fayl • ${file.sizeLabel}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.inkMuted
                                    )
                                }
                                IconButton(
                                    onClick = onClearFileAttachment,
                                    modifier = Modifier.testTag("clear_attached_file_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Faylni olib tashlash",
                                        tint = ext.inkMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Image Aspect Ratio, Style & Daily Quota controls when Image Mode is active
                AnimatedVisibility(
                    visible = imageModeEnabled,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 8.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImageAspectRatio.entries.forEach { ratio ->
                                val active = selectedAspectRatio == ratio
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) ext.blue else Color.Transparent,
                                    border = BorderStroke(1.dp, if (active) ext.blue else ext.borderSubtle),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectAspectRatio(ratio) }
                                        .testTag("ratio_chip_${ratio.id}")
                                ) {
                                    Text(
                                        text = ratio.labelUz,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                            if (!dailyImageQuotaLabel.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ext.success.copy(alpha = if (ext.isDark) 0.16f else 0.10f),
                                    border = BorderStroke(1.dp, ext.success.copy(alpha = 0.30f)),
                                    modifier = Modifier.testTag("daily_image_quota_pill")
                                ) {
                                    Text(
                                        text = dailyImageQuotaLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ext.success,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImageStyleOption.entries.forEach { style ->
                                val active = selectedImageStyle == style
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) ext.orange else Color.Transparent,
                                    border = BorderStroke(1.dp, if (active) ext.orange else ext.borderSubtle),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onSelectImageStyle(style) }
                                        .testTag("img_style_chip_${style.id}")
                                ) {
                                    Text(
                                        text = style.labelUz,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Multi-line text field
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp, bottom = 8.dp)
                ) {
                    if (inputText.isEmpty()) {
                        Text(
                            text = when {
                                imageModeEnabled && attachedBitmap != null -> "Rasmda nima o'zgartirilsin?"
                                imageModeEnabled -> "Qanday rasm yaratmoqchisiz?"
                                else -> "Bugun sizga qanday yordam bera olaman?"
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = ext.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = inputText,
                        onValueChange = onInputChange,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences
                        ),
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("composer_input")
                            .onFocusChanged { isFocused = it.isFocused }
                    )
                }

                // Bottom toolbar row inside composer (1-to-1 Claude layout)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    // + Attachment / Tools button
                    IconButton(
                        onClick = onOpenAttachments,
                        modifier = Modifier.testTag("attach_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .border(1.dp, ext.borderSubtle, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Add,
                                contentDescription = "Rasm yoki shablon biriktirish",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    // Horizontally scrollable middle pills so compact screens never clip
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Extended Thinking toggle pill
                        val thinkBg by animateColorAsState(
                            targetValue = if (extendedThinking) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                Color.Transparent
                            },
                            animationSpec = tween(180),
                            label = "think_bg"
                        )
                        val thinkBorder by animateColorAsState(
                            targetValue = if (extendedThinking) ext.terracottaBorder else ext.borderSubtle,
                            animationSpec = tween(180),
                            label = "think_border"
                        )
                        val thinkTint by animateColorAsState(
                            targetValue = if (extendedThinking) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(180),
                            label = "think_tint"
                        )

                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .background(thinkBg)
                                .border(1.dp, thinkBorder, RoundedCornerShape(18.dp))
                                .clickable { onToggleThinking() }
                                .testTag("thinking_toggle")
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Psychology,
                                contentDescription = "Chuqur fikrlash rejimi",
                                tint = thinkTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Fikrlash",
                                style = MaterialTheme.typography.labelMedium,
                                color = thinkTint,
                                maxLines = 1
                            )
                        }

                        // Image generation / editing mode toggle pill
                        val imgBg by animateColorAsState(
                            targetValue = if (imageModeEnabled) {
                                ext.orange.copy(alpha = if (ext.isDark) 0.22f else 0.14f)
                            } else {
                                Color.Transparent
                            },
                            animationSpec = tween(180),
                            label = "img_mode_bg"
                        )
                        val imgBorder by animateColorAsState(
                            targetValue = if (imageModeEnabled) ext.orange else ext.borderSubtle,
                            animationSpec = tween(180),
                            label = "img_mode_border"
                        )
                        val imgTint by animateColorAsState(
                            targetValue = if (imageModeEnabled) ext.orange else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(180),
                            label = "img_mode_tint"
                        )

                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .background(imgBg)
                                .border(1.dp, imgBorder, RoundedCornerShape(18.dp))
                                .clickable { onToggleImageMode() }
                                .testTag("image_mode_toggle")
                                .padding(horizontal = 9.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = "Rasm yaratish rejimi",
                                tint = imgTint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Rasm",
                                style = MaterialTheme.typography.labelMedium,
                                color = imgTint,
                                maxLines = 1
                            )
                        }

                        // Style selector button
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { onOpenStyleSheet() }
                                .testTag("style_button")
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Tune,
                                contentDescription = "Javob uslubi",
                                tint = if (selectedStyle != ResponseStyleOption.NORMAL) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            if (selectedStyle != ResponseStyleOption.NORMAL) {
                                Text(
                                    text = selectedStyle.labelUz,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Right action button: Stop / Send / Voice Mic morph
                    val buttonScale by animateFloatAsState(
                        targetValue = if (isStreaming || canSend) 1f else 0.96f,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "send_scale"
                    )

                    AnimatedContent(
                        targetState = when {
                            isStreaming -> "stop"
                            canSend -> "send"
                            else -> "voice"
                        },
                        transitionSpec = {
                            (scaleIn(spring(dampingRatio = 0.72f)) + fadeIn(tween(120))) togetherWith
                                (scaleOut(tween(100)) + fadeOut(tween(100)))
                        },
                        label = "composer_action"
                    ) { state ->
                        when (state) {
                            "stop" -> {
                                IconButton(
                                    onClick = onStop,
                                    modifier = Modifier
                                        .scale(buttonScale)
                                        .testTag("stop_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(
                                                MaterialTheme.colorScheme.primary,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Stop,
                                            contentDescription = "To'xtatish",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            "send" -> {
                                IconButton(
                                    onClick = onSend,
                                    modifier = Modifier
                                        .scale(buttonScale)
                                        .testTag("send_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(
                                                MaterialTheme.colorScheme.primary,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = "Yuborish",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            else -> {
                                IconButton(
                                    onClick = onVoiceInput,
                                    modifier = Modifier.testTag("voice_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .background(
                                                MaterialTheme.colorScheme.onBackground,
                                                CircleShape
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.GraphicEq,
                                            contentDescription = "Ovozli kiritish",
                                            tint = MaterialTheme.colorScheme.background,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showDisclaimer) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Alder xato qilishi mumkin. Muhim ma'lumotlarni tekshiring.",
                style = MaterialTheme.typography.labelSmall,
                color = ext.inkMuted
            )
        }
    }
}
