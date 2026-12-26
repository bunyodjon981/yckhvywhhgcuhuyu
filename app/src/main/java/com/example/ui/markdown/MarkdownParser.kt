package com.example.ui.markdown

import com.example.ai.ArtifactItem
import com.example.data.FileDownloadHelper

sealed interface MarkdownBlock {
    data class Thinking(val text: String, val isStreaming: Boolean) : MarkdownBlock
    data class FileCard(
        val fileName: String,
        val language: String,
        val code: String,
        val isStreaming: Boolean = false
    ) : MarkdownBlock
    data class CodeBlock(val language: String, val code: String, val isStreaming: Boolean = false) : MarkdownBlock
    data class Heading(val level: Int, val text: String) : MarkdownBlock
    data class BulletItem(val text: String, val indent: Int = 0) : MarkdownBlock
    data class NumberedItem(val number: String, val text: String) : MarkdownBlock
    data class Quote(val text: String) : MarkdownBlock
    data object Divider : MarkdownBlock
    data class Paragraph(val text: String) : MarkdownBlock
}

object MarkdownParser {
    private val THINKING_COMPLETE_REGEX = Regex("<thinking>([\\s\\S]*?)</thinking>", RegexOption.IGNORE_CASE)
    private val FILE_COMPLETE_REGEX = Regex(
        """<file\b([^>]*)>([\s\S]*?)</file>""",
        setOf(RegexOption.IGNORE_CASE)
    )
    private val FILE_OPEN_REGEX = Regex("""<file\b([^>]*)>""", RegexOption.IGNORE_CASE)
    private val ATTR_NAME_REGEX = Regex("""name\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val ATTR_LANG_REGEX = Regex("""lang(?:uage)?\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val CODE_FENCE_REGEX = Regex("```([a-zA-Z0-9_+#.-]*)\\s*\\n([\\s\\S]*?)```")
    private val NUMBERED_REGEX = Regex("^(\\d+)\\.\\s+(.*)$")
    private val HEADING_REGEX = Regex("^(#{1,4})\\s+(.*)$")

    fun parse(rawInput: String, isCurrentlyStreaming: Boolean = false): List<MarkdownBlock> {
        if (rawInput.isBlank()) return emptyList()
        val blocks = mutableListOf<MarkdownBlock>()

        // 1. Extract <thinking>...</thinking> block (complete or streaming anywhere)
        var remaining = rawInput
        val completeThinkMatch = THINKING_COMPLETE_REGEX.find(remaining)
        if (completeThinkMatch != null) {
            val thought = completeThinkMatch.groupValues[1].trim()
            if (thought.isNotEmpty()) {
                blocks.add(MarkdownBlock.Thinking(thought, isStreaming = false))
            }
            remaining = remaining.removeRange(completeThinkMatch.range).trimStart()
        } else {
            val openIdx = remaining.indexOf("<thinking>", ignoreCase = true)
            if (openIdx >= 0) {
                val afterOpen = remaining.substring(openIdx + "<thinking>".length).trim()
                blocks.add(MarkdownBlock.Thinking(afterOpen, isStreaming = isCurrentlyStreaming))
                remaining = remaining.substring(0, openIdx).trim()
            }
        }

        // 2. Sequentially split out <file ...>...</file> (and streaming unclosed <file ...>)
        var cursor = 0
        while (cursor < remaining.length) {
            val completeFile = FILE_COMPLETE_REGEX.find(remaining, startIndex = cursor)
            if (completeFile != null) {
                if (completeFile.range.first > cursor) {
                    parseMarkdownSegment(
                        remaining.substring(cursor, completeFile.range.first),
                        isCurrentlyStreaming = false,
                        blocks = blocks
                    )
                }
                val attrs = completeFile.groupValues[1]
                val body = stripWrappingCodeFence(completeFile.groupValues[2])
                val rawName = ATTR_NAME_REGEX.find(attrs)?.groupValues?.get(1).orEmpty()
                val rawLang = ATTR_LANG_REGEX.find(attrs)?.groupValues?.get(1).orEmpty()
                val lang = resolveLanguage(rawLang, rawName, body)
                val fileName = resolveFileName(rawName, lang, body, blocks.size)
                blocks.add(
                    MarkdownBlock.FileCard(
                        fileName = fileName,
                        language = lang,
                        code = body.trimEnd(),
                        isStreaming = false
                    )
                )
                cursor = completeFile.range.last + 1
            } else {
                // Check for a streaming unclosed <file ...>
                val openFile = FILE_OPEN_REGEX.find(remaining, startIndex = cursor)
                if (openFile != null) {
                    if (openFile.range.first > cursor) {
                        parseMarkdownSegment(
                            remaining.substring(cursor, openFile.range.first),
                            isCurrentlyStreaming = false,
                            blocks = blocks
                        )
                    }
                    val attrs = openFile.groupValues[1]
                    val body = stripWrappingCodeFence(remaining.substring(openFile.range.last + 1))
                    val rawName = ATTR_NAME_REGEX.find(attrs)?.groupValues?.get(1).orEmpty()
                    val rawLang = ATTR_LANG_REGEX.find(attrs)?.groupValues?.get(1).orEmpty()
                    val lang = resolveLanguage(rawLang, rawName, body)
                    val fileName = resolveFileName(rawName, lang, body, blocks.size)
                    blocks.add(
                        MarkdownBlock.FileCard(
                            fileName = fileName,
                            language = lang,
                            code = body,
                            isStreaming = isCurrentlyStreaming
                        )
                    )
                } else {
                    parseMarkdownSegment(
                        remaining.substring(cursor),
                        isCurrentlyStreaming = isCurrentlyStreaming,
                        blocks = blocks
                    )
                }
                break
            }
        }

        return blocks
    }

    private fun parseMarkdownSegment(
        segment: String,
        isCurrentlyStreaming: Boolean,
        blocks: MutableList<MarkdownBlock>
    ) {
        if (segment.isBlank()) return
        val lines = segment.split('\n')
        val paragraphBuffer = mutableListOf<String>()
        var inCodeBlock = false
        var codeLang = ""
        val codeBuffer = mutableListOf<String>()

        fun flushParagraph() {
            if (paragraphBuffer.isNotEmpty()) {
                val joined = paragraphBuffer.joinToString("\n").trim()
                if (joined.isNotEmpty()) {
                    blocks.add(MarkdownBlock.Paragraph(joined))
                }
                paragraphBuffer.clear()
            }
        }

        fun emitCodeOrFile(rawLang: String, code: String, streaming: Boolean) {
            val cleanCode = code.trimEnd()
            val linesCount = if (cleanCode.isEmpty()) 0 else cleanCode.count { it == '\n' } + 1
            // Convert any substantial code block into a sleek clickable File Card (no raw wall of code in chat!)
            if (linesCount >= 2 || cleanCode.length >= 50 || streaming) {
                val lang = resolveLanguage(rawLang, "", cleanCode)
                val fileName = resolveFileName("", lang, cleanCode, blocks.size)
                blocks.add(
                    MarkdownBlock.FileCard(
                        fileName = fileName,
                        language = lang,
                        code = cleanCode,
                        isStreaming = streaming
                    )
                )
            } else if (cleanCode.isNotBlank()) {
                blocks.add(
                    MarkdownBlock.CodeBlock(
                        language = rawLang.ifBlank { "text" },
                        code = cleanCode,
                        isStreaming = false
                    )
                )
            }
        }

        for (line in lines) {
            val trimmed = line.trim()
            if (inCodeBlock) {
                if (trimmed.startsWith("```")) {
                    emitCodeOrFile(codeLang, codeBuffer.joinToString("\n"), streaming = false)
                    codeBuffer.clear()
                    codeLang = ""
                    inCodeBlock = false
                } else {
                    codeBuffer.add(line)
                }
                continue
            }

            if (trimmed.startsWith("```")) {
                flushParagraph()
                codeLang = trimmed.removePrefix("```").trim()
                inCodeBlock = true
                continue
            }

            if (trimmed.isEmpty()) {
                flushParagraph()
                continue
            }

            if (trimmed == "---" || trimmed == "***" || trimmed == "___") {
                flushParagraph()
                blocks.add(MarkdownBlock.Divider)
                continue
            }

            val headingMatch = HEADING_REGEX.find(trimmed)
            if (headingMatch != null) {
                flushParagraph()
                blocks.add(
                    MarkdownBlock.Heading(
                        level = headingMatch.groupValues[1].length,
                        text = headingMatch.groupValues[2].trim()
                    )
                )
                continue
            }

            if (trimmed.startsWith("> ")) {
                flushParagraph()
                blocks.add(MarkdownBlock.Quote(trimmed.removePrefix("> ").trim()))
                continue
            }

            if (trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("• ")) {
                flushParagraph()
                val leadingSpaces = line.indexOfFirst { !it.isWhitespace() }.coerceAtLeast(0)
                blocks.add(
                    MarkdownBlock.BulletItem(
                        text = trimmed.drop(2).trim(),
                        indent = (leadingSpaces / 2).coerceAtMost(2)
                    )
                )
                continue
            }

            val numMatch = NUMBERED_REGEX.find(trimmed)
            if (numMatch != null) {
                flushParagraph()
                blocks.add(
                    MarkdownBlock.NumberedItem(
                        number = numMatch.groupValues[1],
                        text = numMatch.groupValues[2].trim()
                    )
                )
                continue
            }

            paragraphBuffer.add(line)
        }

        if (inCodeBlock) {
            emitCodeOrFile(codeLang, codeBuffer.joinToString("\n"), streaming = isCurrentlyStreaming)
        } else {
            flushParagraph()
        }
    }

    fun extractArtifacts(
        messageId: String,
        content: String,
        conversationId: String,
        conversationTitle: String,
        createdAt: Long
    ): List<ArtifactItem> {
        val parsed = parse(content, isCurrentlyStreaming = false)
        return parsed.mapIndexedNotNull { index, block ->
            when (block) {
                is MarkdownBlock.FileCard -> {
                    if (block.code.isBlank()) null
                    else ArtifactItem(
                        id = "${messageId}_f_$index",
                        title = block.fileName,
                        fileName = block.fileName,
                        language = block.language,
                        code = block.code,
                        conversationId = conversationId,
                        conversationTitle = conversationTitle,
                        createdAt = createdAt
                    )
                }

                else -> null
            }
        }
    }

    fun containsArtifactCandidate(content: String): Boolean =
        content.contains("<file", ignoreCase = true) || content.contains("```")

    private fun stripWrappingCodeFence(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return raw.trimStart('\r', '\n')
        val firstNewLine = trimmed.indexOf('\n')
        if (firstNewLine < 0) return raw.trimStart('\r', '\n')
        val withoutTop = trimmed.substring(firstNewLine + 1)
        val closingIdx = withoutTop.lastIndexOf("```")
        return if (closingIdx >= 0 && withoutTop.substring(closingIdx + 3).isBlank()) {
            withoutTop.substring(0, closingIdx).trimEnd()
        } else {
            withoutTop
        }
    }

    private fun resolveLanguage(rawLang: String, rawName: String, code: String): String {
        val lang = rawLang.trim().lowercase()
        if (lang.isNotBlank()) return lang
        val ext = rawName.substringAfterLast('.', "").lowercase()
        if (ext.isNotBlank()) return ext
        val sample = code.trimStart().lowercase()
        return when {
            sample.startsWith("<!doctype html") || sample.startsWith("<html") -> "html"
            sample.startsWith("<?xml") -> "xml"
            sample.startsWith("import ") && ("def " in sample || "print(" in sample) -> "py"
            sample.startsWith("package ") || "fun main(" in sample -> "kt"
            sample.startsWith("{") && sample.contains(":") -> "json"
            else -> "txt"
        }
    }

    private fun resolveFileName(
        rawName: String,
        language: String,
        code: String,
        fallbackIndex: Int
    ): String {
        if (rawName.isNotBlank()) {
            return FileDownloadHelper.sanitizeFileName(rawName, FileDownloadHelper.inferExtension(language))
        }
        val ext = FileDownloadHelper.inferExtension(language)
        if (ext == "html") {
            val titleTag = Regex("<title>(.*?)</title>", RegexOption.IGNORE_CASE)
                .find(code)?.groupValues?.get(1)?.trim()
            if (!titleTag.isNullOrBlank()) {
                val slug = titleTag.lowercase()
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .take(26)
                if (slug.isNotBlank()) return "$slug.html"
            }
            return if (fallbackIndex == 0) "index.html" else "page_${fallbackIndex + 1}.html"
        }
        val firstDecl = Regex("(?:class|fun|function|def|interface|object|struct)\\s+([A-Za-z0-9_]+)")
            .find(code)?.groupValues?.get(1)
        if (!firstDecl.isNullOrBlank()) return "${firstDecl}.$ext"
        return when (ext) {
            "py" -> "script.py"
            "kt" -> "Main.kt"
            "js" -> "app.js"
            "ts" -> "app.ts"
            "css" -> "style.css"
            "json" -> "data.json"
            "sql" -> "query.sql"
            "md" -> "document.md"
            "sh" -> "script.sh"
            "csv" -> "data.csv"
            else -> "alder_file_${fallbackIndex + 1}.$ext"
        }
    }
}
