package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FilterBAndW
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ai.QuickImageEditAction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Full-size rounded square placeholder with a sparkling animated matrix of dots
 * while the AI image is being synthesized or edited.
 */
@Composable
fun ImageGeneratingCard(
    modelName: String,
    qualityLabel: String,
    prompt: String,
    isEditing: Boolean,
    startedAtMs: Long = 0L,
    modifier: Modifier = Modifier
) {
    val ext = KlaudThemeTokens.colors
    val infiniteTransition = rememberInfiniteTransition(label = "alder_image_dots")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "dots_phase"
    )
    val anchorTime = remember(startedAtMs) {
        if (startedAtMs > 0L) startedAtMs else System.currentTimeMillis()
    }
    var elapsedSec by remember(anchorTime) {
        mutableIntStateOf(((System.currentTimeMillis() - anchorTime) / 1000L).toInt().coerceAtLeast(0))
    }
    var dotStep by remember { mutableIntStateOf(0) }

    LaunchedEffect(anchorTime) {
        while (true) {
            elapsedSec = ((System.currentTimeMillis() - anchorTime) / 1000L).toInt().coerceAtLeast(0)
            dotStep = (dotStep + 1) % 4
            delay(500L)
        }
    }

    val palette = listOf(ext.blue, ext.sky, ext.success, ext.orange)
    val baseSurface = if (ext.isDark) Color(0xFF0E1729) else Color(0xFFF1F5FD)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = baseSurface,
        border = BorderStroke(1.dp, ext.terracottaBorder),
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 330.dp)
            .aspectRatio(1f)
            .testTag("image_generating_placeholder")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Animated twinkling dot matrix filling the image square
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp)
            ) {
                val cols = 12
                val rows = 12
                val stepX = size.width / (cols - 1).coerceAtLeast(1)
                val stepY = size.height / (rows - 1).coerceAtLeast(1)
                val maxRadius = minOf(stepX, stepY) * 0.23f

                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val seed = r * 1.15f + c * 0.85f
                        val diagonalWave = (sin(phase + seed) + 1f) * 0.5f
                        val twinkle = (sin(phase * 1.7f - r * 0.65f + c * 1.3f) + 1f) * 0.5f
                        val intensity = (diagonalWave * 0.65f + twinkle * 0.35f).coerceIn(0f, 1f)
                        val dotColor = palette[(r + c) % palette.size]
                        val cx = c * stepX
                        val cy = r * stepY
                        val radius = maxRadius * (0.35f + intensity * 0.8f)

                        drawCircle(
                            color = dotColor.copy(alpha = 0.14f + intensity * 0.78f),
                            radius = radius,
                            center = Offset(cx, cy)
                        )
                    }
                }
            }

            // Subtle vignette so the top badge and bottom status label are always crisp
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                baseSurface.copy(alpha = 0.55f),
                                Color.Transparent,
                                baseSurface.copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            // Top model badge
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, ext.borderSubtle),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = ext.orange,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$modelName • $qualityLabel",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Bottom live status bar
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val trailingDots = ".".repeat(dotStep)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isEditing) "Rasm tahrirlanmoqda$trailingDots" else "Rasm yaratilmoqda$trailingDots",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = NewsreaderFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${elapsedSec}s",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = ext.blue
                    )
                }
                if (prompt.isNotBlank()) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Displays a generated AI image inline in the chat bubble with tap-to-enlarge,
 * download to phone, and share controls.
 */
@Composable
fun GeneratedImageCard(
    bitmap: Bitmap,
    modelName: String,
    caption: String,
    onEnlarge: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onQuickEdit: ((QuickImageEditAction) -> Unit)? = null,
    isQuickEditEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val ext = KlaudThemeTokens.colors

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = ext.composerBackground,
        border = BorderStroke(1.dp, ext.borderSubtle),
        shadowElevation = if (ext.isDark) 4.dp else 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 330.dp)
            .testTag("generated_image_card")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                    .clickable(onClick = onEnlarge)
            ) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = caption.ifBlank { "Yaratilgan rasm" },
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                // Subtle enlarge hint badge
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.56f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.OpenInFull,
                        contentDescription = "Kattalashtirib ko'rish",
                        tint = Color.White,
                        modifier = Modifier
                            .padding(7.dp)
                            .size(16.dp)
                    )
                }

                if (modelName.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.56f),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = modelName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kattalashtirish uchun bosing",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("generated_image_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Rasmni ulashish",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier.testTag("generated_image_download_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = "Download papkasiga yuklab olish",
                        tint = ext.blue,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            if (onQuickEdit != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickImageEditAction.entries.forEach { action ->
                        val chipIcon = when (action) {
                            QuickImageEditAction.ENHANCE -> Icons.Outlined.AutoFixHigh
                            QuickImageEditAction.CHANGE_BG -> Icons.Outlined.Landscape
                            QuickImageEditAction.BW -> Icons.Outlined.FilterBAndW
                            QuickImageEditAction.ANIME -> Icons.Outlined.Palette
                        }
                        val chipTint = when (action) {
                            QuickImageEditAction.ENHANCE -> ext.blue
                            QuickImageEditAction.CHANGE_BG -> ext.success
                            QuickImageEditAction.BW -> MaterialTheme.colorScheme.onSurface
                            QuickImageEditAction.ANIME -> ext.orange
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = chipTint.copy(alpha = if (ext.isDark) 0.14f else 0.08f),
                            border = BorderStroke(1.dp, chipTint.copy(alpha = 0.28f)),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = isQuickEditEnabled) { onQuickEdit(action) }
                                .testTag("quick_edit_${action.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = chipIcon,
                                    contentDescription = null,
                                    tint = if (isQuickEditEnabled) chipTint else ext.inkMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = action.labelUz,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = if (isQuickEditEnabled) MaterialTheme.colorScheme.onSurface else ext.inkMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-screen pinch-zoom & pan image viewer dialog with download and share actions.
 */
@Composable
fun FullScreenImageViewerDialog(
    bitmap: Bitmap,
    title: String,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = title.ifBlank { "Kattalashtirilgan rasm" },
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offsetX = 0f
                                    offsetY = 0f
                                } else {
                                    scale = 2.5f
                                }
                            }
                        )
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 4f)
                            scale = newScale
                            if (newScale > 1f) {
                                val maxOffset = 420f * newScale
                                offsetX = (offsetX + pan.x).coerceIn(-maxOffset, maxOffset)
                                offsetY = (offsetY + pan.y).coerceIn(-maxOffset, maxOffset)
                            } else {
                                offsetX = 0f
                                offsetY = 0f
                            }
                        }
                    }
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY
                    )
            )

            // Top overlay bar with title, Share, Download, Close
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("fullscreen_image_close")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Yopish",
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title.ifBlank { "Rasm" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("fullscreen_image_share")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Ulashish",
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier.testTag("fullscreen_image_download")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = "Download papkasiga yuklab olish",
                        tint = Color(0xFF38BDF8)
                    )
                }
            }
        }
    }
}
