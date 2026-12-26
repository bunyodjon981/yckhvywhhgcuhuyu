package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.util.Log
import android.util.LruCache
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

object ImageAttachmentHelper {
    private const val TAG = "ImageAttachment"
    private const val MAX_DIMENSION = 1280
    private const val JPEG_QUALITY = 84

    // Keep decoded images in memory (~24 MB max) so they never flicker or disappear on scroll/navigation
    private val bitmapCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun getCachedBitmap(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val cached = bitmapCache.get(path)
        if (cached != null && !cached.isRecycled) return cached
        if (cached != null) bitmapCache.remove(path)
        return null
    }

    private fun putCachedBitmap(path: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            bitmapCache.put(path, bitmap)
        }
    }

    suspend fun saveAndDecode(context: Context, uri: Uri): Pair<String, Bitmap>? =
        withContext(Dispatchers.IO) {
            try {
                val contentResolver = context.contentResolver
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }

                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                    return@withContext null
                }

                var sampleSize = 1
                while (
                    boundsOpts.outWidth / sampleSize > MAX_DIMENSION * 2 ||
                    boundsOpts.outHeight / sampleSize > MAX_DIMENSION * 2
                ) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val rawBitmap = contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext null

                val scaled = scaleDownIfNeeded(rawBitmap)
                val dir = File(context.filesDir, "attachments").apply { mkdirs() }
                val outFile = File(dir, "img_${UUID.randomUUID()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
                }
                if (scaled !== rawBitmap) {
                    rawBitmap.recycle()
                }
                putCachedBitmap(outFile.absolutePath, scaled)
                outFile.absolutePath to scaled
            } catch (e: Exception) {
                Log.e(TAG, "Failed to decode image attachment", e)
                null
            }
        }

    suspend fun loadBitmapFromPath(path: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            getCachedBitmap(path)?.let { return@withContext it }
            val file = File(path)
            if (!file.exists()) return@withContext null
            val decoded = BitmapFactory.decodeFile(file.absolutePath)
            if (decoded != null) {
                putCachedBitmap(path, decoded)
            }
            decoded
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load saved image", e)
            null
        }
    }

    suspend fun saveGeneratedBitmap(context: Context, bitmap: Bitmap): String? =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
                val outFile = File(dir, "gen_${UUID.randomUUID()}.png")
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                putCachedBitmap(outFile.absolutePath, bitmap)
                outFile.absolutePath
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save generated image", e)
                null
            }
        }

    /**
     * Composites a subtle, semi-transparent Alder agent logo mark in the bottom-right corner
     * of generated images so it remains tastefully visible on both bright and dark images.
     */
    suspend fun applyAlderWatermark(context: Context, source: Bitmap): Bitmap =
        withContext(Dispatchers.Default) {
            try {
                val output = source.copy(Bitmap.Config.ARGB_8888, true) ?: return@withContext source
                val canvas = Canvas(output)
                val w = output.width.toFloat()
                val h = output.height.toFloat()
                val minSide = minOf(w, h)

                val logoSize = (minSide * 0.085f).coerceIn(28f, 88f).toInt()
                val margin = (minSide * 0.028f).coerceIn(10f, 32f)
                val textSize = (logoSize * 0.42f).coerceIn(11f, 34f)
                val padH = logoSize * 0.24f
                val padV = logoSize * 0.16f
                val gap = logoSize * 0.20f

                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    alpha = 115 // Subtle translucent (~45%)
                    this.textSize = textSize
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                }
                val label = "Alder"
                val textWidth = textPaint.measureText(label)
                val pillWidth = padH + logoSize + gap + textWidth + padH
                val pillHeight = logoSize + padV * 2f

                val left = w - margin - pillWidth
                val top = h - margin - pillHeight
                val right = w - margin
                val bottom = h - margin

                // Soft translucent dark pill so the subtle mark stays legible on white backgrounds
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(62, 6, 19, 35)
                    style = Paint.Style.FILL
                }
                val corner = pillHeight * 0.36f
                canvas.drawRoundRect(RectF(left, top, right, bottom), corner, corner, bgPaint)

                // Decode and mask our new Alder app logo into a rounded icon
                val rawLogo = BitmapFactory.decodeResource(context.resources, R.drawable.alder_app_icon_1798279000964)
                if (rawLogo != null) {
                    val scaledLogo = Bitmap.createScaledBitmap(rawLogo, logoSize, logoSize, true)
                    val roundedLogo = Bitmap.createBitmap(logoSize, logoSize, Bitmap.Config.ARGB_8888)
                    val logoCanvas = Canvas(roundedLogo)
                    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG)
                    val r = logoSize * 0.26f
                    logoCanvas.drawRoundRect(RectF(0f, 0f, logoSize.toFloat(), logoSize.toFloat()), r, r, maskPaint)
                    maskPaint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                    logoCanvas.drawBitmap(scaledLogo, 0f, 0f, maskPaint)

                    val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        alpha = 120 // Subtle semi-transparent logo (~47%)
                    }
                    canvas.drawBitmap(roundedLogo, left + padH, top + padV, logoPaint)
                    if (scaledLogo !== rawLogo) scaledLogo.recycle()
                    roundedLogo.recycle()
                    rawLogo.recycle()
                }

                // Draw faint "Alder" wordmark beside the logo
                val fm = textPaint.fontMetrics
                val baseline = top + pillHeight / 2f - (fm.ascent + fm.descent) / 2f
                canvas.drawText(label, left + padH + logoSize + gap, baseline, textPaint)

                output
            } catch (e: Exception) {
                Log.w(TAG, "Watermark overlay skipped due to error", e)
                source
            }
        }

    private fun scaleDownIfNeeded(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val maxSide = maxOf(width, height)
        if (maxSide <= MAX_DIMENSION) return bitmap
        val scale = MAX_DIMENSION.toFloat() / maxSide.toFloat()
        val matrix = Matrix().apply { postScale(scale, scale) }
        return Bitmap.createBitmap(bitmap, 0, 0, width, height, matrix, true)
    }
}
