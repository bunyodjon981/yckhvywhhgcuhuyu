package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ImageAttachmentHelper
import com.example.ui.components.FullScreenImageViewerDialog
import com.example.ui.theme.KlaudThemeTokens
import com.example.ui.theme.NewsreaderFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class GalleryImageItem(
    val path: String,
    val title: String,
    val timestampMs: Long
)

@Composable
fun GalleryScreen(
    items: List<GalleryImageItem>,
    onBack: () -> Unit,
    onDownloadBitmap: (Bitmap, String) -> Unit,
    onShareBitmap: (Bitmap, String) -> Unit,
    onReeditImage: (String) -> Unit
) {
    BackHandler { onBack() }
    val ext = KlaudThemeTokens.colors
    var searchQuery by remember { mutableStateOf("") }
    var previewPair by remember { mutableStateOf<Pair<GalleryImageItem, Bitmap>?>(null) }

    val filteredItems = remember(items, searchQuery) {
        if (searchQuery.isBlank()) items
        else {
            val q = searchQuery.trim().lowercase()
            items.filter { it.title.lowercase().contains(q) }
        }
    }

    val dateFormatter = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("gallery_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Orqaga"
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Mening rasmlarim",
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = NewsreaderFontFamily,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${items.size} ta yaratilgan rasm",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted
                )
            }
        }

        // Search input
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(ext.composerBackground)
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = ext.inkMuted,
                modifier = Modifier.size(18.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text(
                        text = "Rasmlarni nomi bo'yicha qidirish...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.inkMuted
                    )
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gallery_search_input")
                )
            }
            if (searchQuery.isNotEmpty()) {
                IconButton(
                    onClick = { searchQuery = "" },
                    modifier = Modifier.testTag("gallery_search_clear")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Tozalash",
                        tint = ext.inkMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredItems.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Text(
                        text = if (searchQuery.isNotBlank()) "Mos rasm topilmadi" else "Hali rasm yaratilmagan",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Chatda yaratgan va tahrirlagan barcha rasmlaringiz shu yerda avtomatik jamlanadi.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ext.inkMuted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredItems, key = { it.path }) { item ->
                    GalleryGridCard(
                        item = item,
                        dateLabel = dateFormatter.format(Date(item.timestampMs)),
                        onOpen = { bmp -> previewPair = item to bmp },
                        onDownload = { bmp -> onDownloadBitmap(bmp, item.title) },
                        onReedit = { onReeditImage(item.path) }
                    )
                }
            }
        }
    }

    previewPair?.let { (item, bmp) ->
        FullScreenImageViewerDialog(
            bitmap = bmp,
            title = item.title,
            onDownload = { onDownloadBitmap(bmp, item.title) },
            onShare = { onShareBitmap(bmp, item.title) },
            onDismiss = { previewPair = null }
        )
    }
}

@Composable
private fun GalleryGridCard(
    item: GalleryImageItem,
    dateLabel: String,
    onOpen: (Bitmap) -> Unit,
    onDownload: (Bitmap) -> Unit,
    onReedit: () -> Unit
) {
    val ext = KlaudThemeTokens.colors
    var bitmap by remember(item.path) { mutableStateOf(ImageAttachmentHelper.getCachedBitmap(item.path)) }

    LaunchedEffect(item.path) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) {
                ImageAttachmentHelper.loadBitmapFromPath(item.path)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ext.composerBackground,
        border = BorderStroke(1.dp, ext.borderSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gallery_item_card")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(enabled = bitmap != null) { bitmap?.let(onOpen) }
            ) {
                val bmp = bitmap
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.62f))
                                )
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = onReedit,
                    modifier = Modifier.testTag("gallery_reedit_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Qayta tahrirlash",
                        tint = ext.orange,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = { bitmap?.let(onDownload) },
                    enabled = bitmap != null,
                    modifier = Modifier.testTag("gallery_download_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = "Yuklab olish",
                        tint = ext.blue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
