package com.example.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

data class AttachedFileData(
    val displayName: String,
    val isZip: Boolean,
    val entryCount: Int,
    val sizeBytes: Long,
    val extractedPromptContext: String
) {
    val sizeLabel: String
        get() = when {
            sizeBytes < 1024 -> "${sizeBytes} B"
            sizeBytes < 1024 * 1024 -> String.format("%.1f KB", sizeBytes / 1024.0)
            else -> String.format("%.1f MB", sizeBytes / (1024.0 * 1024.0))
        }
}

object ZipHelper {
    private const val MAX_ENTRIES = 45
    private const val MAX_ENTRY_BYTES = 80 * 1024
    private const val MAX_TOTAL_BYTES = 640 * 1024
    private const val MAX_STANDALONE_BYTES = 180 * 1024

    private val TEXT_EXTENSIONS = setOf(
        "html", "htm", "css", "scss", "sass", "less", "js", "mjs", "cjs", "jsx", "ts", "tsx",
        "py", "kt", "kts", "java", "c", "h", "cpp", "hpp", "cc", "cs", "scala", "groovy",
        "go", "rs", "php", "rb", "swift", "dart", "sql", "xml", "svg", "lua", "r",
        "json", "jsonc", "yaml", "yml", "toml", "ini", "cfg", "conf", "properties", "env",
        "gradle", "sh", "bash", "zsh", "bat", "ps1", "md", "txt", "csv", "tsv", "log",
        "rst", "tex", "dockerfile", "gitignore", "editorconfig", "vue", "svelte", "astro",
        "graphql", "gql", "prisma", "tf", "hcl", "cmake", "proto"
    )

    suspend fun readAttachedUri(context: Context, uri: Uri): AttachedFileData? =
        withContext(Dispatchers.IO) {
            runCatching {
                val (rawName, reportedSize) = resolveFileMeta(context, uri)
                val safeName = rawName.ifBlank { "biriktirilgan_fayl" }
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
                val isZip = safeName.endsWith(".zip", ignoreCase = true) ||
                    mime == "application/zip" ||
                    mime == "application/x-zip-compressed"

                context.contentResolver.openInputStream(uri)?.use { stream ->
                    if (isZip) {
                        extractZipContext(safeName, reportedSize, stream)
                    } else {
                        extractSingleFileContext(safeName, reportedSize, stream)
                    }
                }
            }.getOrNull()
        }

    private fun extractZipContext(
        zipName: String,
        reportedSize: Long,
        stream: InputStream
    ): AttachedFileData {
        val sb = StringBuilder()
        sb.appendLine("[Biriktirilgan ZIP arxiv: $zipName]")
        val skippedBinaries = mutableListOf<String>()
        var totalDecodedBytes = 0
        var entryCount = 0
        var truncatedEntries = 0

        ZipInputStream(stream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val sanitizedEntryPath = sanitizeZipEntryPath(entry.name)
                    if (sanitizedEntryPath != null) {
                        entryCount++
                        if (entryCount > MAX_ENTRIES || totalDecodedBytes >= MAX_TOTAL_BYTES) {
                            truncatedEntries++
                        } else if (!isTextReadableFile(sanitizedEntryPath)) {
                            skippedBinaries.add(sanitizedEntryPath)
                        } else {
                            val remaining = (MAX_TOTAL_BYTES - totalDecodedBytes).coerceAtMost(MAX_ENTRY_BYTES)
                            val (bytes, wasTruncated) = readLimitedBytes(zis, remaining)
                            totalDecodedBytes += bytes.size
                            val content = bytes.toString(Charsets.UTF_8)
                            val ext = sanitizedEntryPath.substringAfterLast('.', "txt").lowercase()
                            sb.appendLine()
                            sb.appendLine("--- FAYL: $sanitizedEntryPath ---")
                            sb.appendLine("```$ext")
                            sb.appendLine(content.trimEnd())
                            if (wasTruncated) {
                                sb.appendLine("... [fayl hajm chegarasi sabab qisqartirildi]")
                            }
                            sb.appendLine("```")
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        if (skippedBinaries.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Matn bo'lmagan fayllar (faqat nomlari): ${skippedBinaries.take(20).joinToString(", ")}")
        }
        if (truncatedEntries > 0) {
            sb.appendLine("Qo'shimcha $truncatedEntries ta fayl hajm/son chegarasi sabab ko'rsatilmadi.")
        }

        return AttachedFileData(
            displayName = zipName,
            isZip = true,
            entryCount = entryCount,
            sizeBytes = if (reportedSize > 0) reportedSize else totalDecodedBytes.toLong(),
            extractedPromptContext = sb.toString().trim()
        )
    }

    private fun extractSingleFileContext(
        fileName: String,
        reportedSize: Long,
        stream: InputStream
    ): AttachedFileData {
        val (bytes, wasTruncated) = readLimitedBytes(stream, MAX_STANDALONE_BYTES)
        val ext = fileName.substringAfterLast('.', "txt").lowercase()
        val sb = StringBuilder().apply {
            if (isTextReadableFile(fileName) || isLikelyPlainText(bytes)) {
                val content = bytes.toString(Charsets.UTF_8)
                appendLine("[Biriktirilgan fayl: $fileName]")
                appendLine("```$ext")
                appendLine(content.trimEnd())
                if (wasTruncated) {
                    appendLine("... [fayl hajm chegarasi sabab qisqartirildi]")
                }
                appendLine("```")
            } else {
                appendLine("[Biriktirilgan binar fayl: $fileName • hajmi: ${bytes.size} bayt]")
            }
        }
        return AttachedFileData(
            displayName = fileName,
            isZip = false,
            entryCount = 1,
            sizeBytes = if (reportedSize > 0) reportedSize else bytes.size.toLong(),
            extractedPromptContext = sb.toString().trim()
        )
    }

    /**
     * Rejects Zip Slip paths containing parent traversal or absolute prefixes.
     */
    private fun sanitizeZipEntryPath(rawPath: String): String? {
        val normalized = rawPath.replace('\\', '/').trim()
        if (normalized.isEmpty() || normalized.startsWith("/") || normalized.startsWith("~")) {
            return null
        }
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        if (segments.isEmpty() || segments.any { it == ".." || it == "." }) {
            return null
        }
        val cleanName = segments.last()
        if (cleanName.startsWith("._") || cleanName == ".DS_Store") return null
        if (segments.any { it == "__MACOSX" || it == "node_modules" || it == ".git" }) return null
        return segments.joinToString("/")
    }

    private fun isTextReadableFile(path: String): Boolean {
        val fileName = path.substringAfterLast('/').lowercase()
        if (fileName == "dockerfile" || fileName == "makefile" || fileName == "readme" ||
            fileName == "license" || fileName == "cmakelists.txt" || fileName.startsWith(".env") ||
            fileName == ".gitignore" || fileName == ".editorconfig" || fileName == ".prettierrc"
        ) return true
        val ext = fileName.substringAfterLast('.', "")
        return ext in TEXT_EXTENSIONS
    }

    private fun isLikelyPlainText(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return true
        val sampleLen = minOf(bytes.size, 1024)
        var nonPrintable = 0
        for (i in 0 until sampleLen) {
            val b = bytes[i].toInt() and 0xFF
            if (b == 0) return false
            if (b < 0x09 || (b in 0x0E..0x1F && b != 0x1B)) nonPrintable++
        }
        return nonPrintable.toFloat() / sampleLen.toFloat() < 0.08f
    }

    private fun readLimitedBytes(input: InputStream, maxBytes: Int): Pair<ByteArray, Boolean> {
        val buffer = ByteArray(4096)
        val out = ByteArrayOutputStream()
        var total = 0
        var truncated = false
        while (true) {
            val toRead = minOf(buffer.size, maxBytes - total + 1)
            val count = input.read(buffer, 0, toRead)
            if (count <= 0) break
            if (total + count > maxBytes) {
                val allowed = maxBytes - total
                if (allowed > 0) out.write(buffer, 0, allowed)
                truncated = true
                break
            }
            out.write(buffer, 0, count)
            total += count
        }
        return out.toByteArray() to truncated
    }

    private fun resolveFileMeta(context: Context, uri: Uri): Pair<String, Long> {
        var name = ""
        var size = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0) name = cursor.getString(nameIdx).orEmpty()
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
        return name to size
    }
}
