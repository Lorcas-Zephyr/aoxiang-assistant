// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import org.intellij.markdown.html.entities.Entities

private val EscapeOrEntity = Regex(
    """\\([!"#$%&'()*+,\-./:;<=>?@\[\\\]\^_`\{\|\}~])|&#([0-9]{1,7});|&#[xX]([0-9a-fA-F]{1,6});|&[a-zA-Z0-9]+;""",
)

/** 还原反斜杠转义和 HTML 实体。 */
internal fun decodeMarkdown(raw: String): String {
    if ('\\' !in raw && '&' !in raw) return raw
    return EscapeOrEntity.replace(raw) { match ->
        val groups = match.groups
        val code = groups[2]?.value?.toInt() ?: groups[3]?.value?.toInt(16)
        groups[1]?.value
            ?: code?.let(::codePointToString)
            ?: Entities.map[match.value]?.let(::codePointToString)
            ?: match.value
    }
}

private fun codePointToString(code: Int): String = when {
    code !in 1..0x10FFFF || code in 0xD800..0xDFFF -> "\uFFFD"

    code < 0x10000 -> code.toChar().toString()

    else -> {
        val offset = code - 0x10000
        charArrayOf((0xD800 + (offset shr 10)).toChar(), (0xDC00 + (offset and 0x3FF)).toChar()).concatToString()
    }
}

/** 整理链接地址：去掉尖括号，还原转义，把空白和网址里不能直接出现的符号编码。 */
internal fun markdownUrl(raw: String): String = buildString {
    for (char in decodeMarkdown(raw.trim().removeSurrounding("<", ">"))) {
        if (char <= ' ' || char == '\u007F' || char in UnsafeUrlChars) {
            append('%').append(char.code.toString(16).uppercase().padStart(2, '0'))
        } else {
            append(char)
        }
    }
}

private const val UnsafeUrlChars = "\"<>\\^`{|}"

private val OpenableSchemes = listOf("https://", "http://", "mailto:")

/** 是否可以直接交给系统打开。其他协议和相对地址只交给应用自己的回调。 */
internal fun isOpenableMarkdownLink(url: String): Boolean = OpenableSchemes.any { url.startsWith(it, ignoreCase = true) }

/** HTML 块里的可见文字。注释、脚本和样式连同内容一起丢弃，其余标签只去掉标签本身。 */
internal fun plainTextOfHtml(html: String): String {
    val text = buildString {
        var index = 0
        while (index < html.length) {
            val open = html.indexOf('<', index)
            if (open < 0) {
                appendRange(html, index, html.length)
                break
            }
            appendRange(html, index, open)
            val next = html.getOrNull(open + 1)
            if (next == null || !(next.isLetter() || next == '/' || next == '!' || next == '?')) {
                append('<')
                index = open + 1
                continue
            }
            val hidden = HiddenHtml.firstOrNull { html.startsWith(it.first, open, ignoreCase = true) }
            if (hidden != null) {
                val end = html.indexOf(hidden.second, open + hidden.first.length, ignoreCase = true)
                if (end < 0) break
                // 结束标签留给下一轮按普通标签去掉
                index = if (hidden.second == CommentEnd) end + CommentEnd.length else end
                continue
            }
            val close = html.indexOf('>', open)
            if (close < 0) {
                // 没写完的标签按普通文字保留
                appendRange(html, open, html.length)
                break
            }
            if (html.startsWith("<br", open, ignoreCase = true)) append('\n')
            index = close + 1
        }
    }
    return text.lineSequence().map { decodeMarkdown(it.trim()) }.filter { it.isNotEmpty() }.joinToString("\n")
}

private const val CommentEnd = "-->"

private val HiddenHtml = listOf("<!--" to CommentEnd, "<script" to "</script", "<style" to "</style")
