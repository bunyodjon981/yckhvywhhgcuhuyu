package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.ai.ArtifactItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object FileDownloadHelper {

    fun sanitizeFileName(raw: String, fallbackExt: String = "txt"): String {
        val cleaned = raw
            .replace('\\', '/')
            .substringAfterLast('/')
            .replace("..", "")
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_', '.')
            .take(64)

        val ext = fallbackExt.lowercase().trimStart('.').ifBlank { "txt" }
        return when {
            cleaned.isBlank() -> "alder_file.$ext"
            '.' in cleaned -> cleaned
            else -> "$cleaned.$ext"
        }
    }

    fun inferExtension(language: String): String = when (language.lowercase().trim()) {
        "html", "htm", "xhtml" -> "html"
        "python", "py" -> "py"
        "kotlin", "kt", "kts" -> "kt"
        "javascript", "js", "mjs" -> "js"
        "typescript", "ts" -> "ts"
        "tsx" -> "tsx"
        "jsx" -> "jsx"
        "css" -> "css"
        "scss" -> "scss"
        "json" -> "json"
        "xml", "svg" -> "xml"
        "sql" -> "sql"
        "java" -> "java"
        "c" -> "c"
        "cpp", "c++", "cc" -> "cpp"
        "csharp", "cs" -> "cs"
        "go", "golang" -> "go"
        "rust", "rs" -> "rs"
        "php" -> "php"
        "ruby", "rb" -> "rb"
        "swift" -> "swift"
        "dart" -> "dart"
        "bash", "sh", "shell", "zsh" -> "sh"
        "yaml", "yml" -> "yml"
        "toml" -> "toml"
        "csv" -> "csv"
        "markdown", "md" -> "md"
        "gradle" -> "gradle"
        else -> "txt"
    }

    fun inferMimeType(fileName: String, language: String): String {
        val ext = fileName.substringAfterLast('.', inferExtension(language)).lowercase()
        return when (ext) {
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "js", "mjs" -> "application/javascript"
            "json" -> "application/json"
            "xml" -> "application/xml"
            "svg" -> "image/svg+xml"
            "csv" -> "text/csv"
            "md" -> "text/markdown"
            "zip" -> "application/zip"
            "py" -> "text/x-python"
            else -> "text/plain"
        }
    }

    suspend fun saveTextFileToDownloads(
        context: Context,
        fileName: String,
        content: String,
        language: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(fileName, inferExtension(language))
        val mime = inferMimeType(safeName, language)
        val bytes = content.toByteArray(Charsets.UTF_8)
        saveBytesToDownloads(context, safeName, bytes, mime)
    }

    suspend fun saveZipBundleToDownloads(
        context: Context,
        zipName: String,
        files: List<ArtifactItem>
    ): Result<String> = withContext(Dispatchers.IO) {
        if (files.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Bo'sh fayllar ro'yxati"))
        }
        runCatching {
            val baos = ByteArrayOutputStream()
            val usedNames = mutableSetOf<String>()
            ZipOutputStream(baos).use { zos ->
                files.forEach { file ->
                    val baseName = sanitizeFileName(
                        file.resolvedFileName,
                        inferExtension(file.language)
                    )
                    var uniqueName = baseName
                    var counter = 2
                    while (!usedNames.add(uniqueName.lowercase())) {
                        val dot = baseName.lastIndexOf('.')
                        uniqueName = if (dot > 0) {
                            "${baseName.substring(0, dot)}_$counter${baseName.substring(dot)}"
                        } else {
                            "${baseName}_$counter"
                        }
                        counter++
                    }
                    zos.putNextEntry(ZipEntry(uniqueName))
                    zos.write(file.code.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
            val safeZipName = sanitizeFileName(
                if (zipName.endsWith(".zip", ignoreCase = true)) zipName else "$zipName.zip",
                "zip"
            )
            saveBytesToDownloads(
                context = context,
                fileName = safeZipName,
                bytes = baos.toByteArray(),
                mimeType = "application/zip"
            ).getOrThrow()
        }
    }

    suspend fun saveBitmapToDownloads(
        context: Context,
        bitmap: Bitmap,
        fileNamePrefix: String = "alder_rasm"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safePrefix = fileNamePrefix
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .trim('_')
                .take(36)
                .ifBlank { "alder_rasm" }
            val fileName = "${safePrefix}_${System.currentTimeMillis()}.png"
            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
            saveBytesToDownloads(
                context = context,
                fileName = fileName,
                bytes = baos.toByteArray(),
                mimeType = "image/png"
            ).getOrThrow()
        }
    }

    suspend fun saveBitmapToGalleryAndGetUri(
        context: Context,
        bitmap: Bitmap,
        displayName: String = "alder_rasm_${System.currentTimeMillis()}.png"
    ): Result<Uri> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Alder")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Rasmni ulashish uchun saqlab bo'lmadi")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                } ?: error("Rasm oqimini ochib bo'lmadi")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                }
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            uri
        }
    }

    private fun saveBytesToDownloads(
        context: Context,
        fileName: String,
        bytes: ByteArray,
        mimeType: String
    ): Result<String> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Download papkasiga fayl yaratib bo'lmadi")
            try {
                resolver.openOutputStream(uri)?.use { out ->
                    out.write(bytes)
                } ?: error("Fayl oqimini ochib bo'lmadi")
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw e
            }
            fileName
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            if (!dir.exists()) dir.mkdirs()
            var target = File(dir, fileName)
            var counter = 2
            while (target.exists()) {
                val dot = fileName.lastIndexOf('.')
                val next = if (dot > 0) {
                    "${fileName.substring(0, dot)}_$counter${fileName.substring(dot)}"
                } else {
                    "${fileName}_$counter"
                }
                target = File(dir, next)
                counter++
            }
            FileOutputStream(target).use { it.write(bytes) }
            target.name
        }
    }
}
