// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import kotlinx.collections.immutable.toImmutableList
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.findChildOfType
import org.intellij.markdown.ast.getTextInNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.parser.LinkMap

/** 把一段行内语法读成纯文字加样式区间。[definitions] 是文中 `[名称]: 地址` 的定义。 */
internal class MarkdownInlineReader(private val source: String, private val definitions: Map<String, String>) {
    private enum class Break { None, Space, Soft, Hard }

    private val out = StringBuilder()
    private val spans = ArrayList<MarkdownSpan>()

    // 空白先记下，等后面真的有文字再写出，这样段首段尾和被忽略的标签旁边不会多出空格
    private var pending = Break.None
    private var inLink = false
    private var inTable = false

    fun read(nodes: List<ASTNode>, inTable: Boolean = false): MarkdownInline {
        out.clear()
        spans.clear()
        pending = Break.None
        inLink = false
        this.inTable = inTable
        children(nodes, 0)
        return MarkdownInline(out.toString(), spans.toImmutableList())
    }

    private fun slice(node: ASTNode): String = node.getTextInNode(source).toString()

    private fun children(nodes: List<ASTNode>, depth: Int) {
        nodes.forEachIndexed { index, node ->
            // 解析器把 <a@b.com> 拆成三段，两边的尖括号不显示
            val besideEmail = (node.type == MarkdownTokenTypes.LT && nodes.getOrNull(index + 1).isEmail()) ||
                (node.type == MarkdownTokenTypes.GT && nodes.getOrNull(index - 1).isEmail())
            if (!besideEmail) visit(node, depth)
        }
    }

    private fun ASTNode?.isEmail(): Boolean = this?.type == MarkdownTokenTypes.EMAIL_AUTOLINK

    private fun visit(node: ASTNode, depth: Int) {
        if (depth >= MarkdownMaxDepth) {
            text(slice(node))
            return
        }
        when (node.type) {
            MarkdownElementTypes.STRONG -> span(MarkdownSpanStyle.Bold) { children(node.children.inside(2), depth + 1) }

            MarkdownElementTypes.EMPH -> span(MarkdownSpanStyle.Italic) { children(node.children.inside(1), depth + 1) }

            GFMElementTypes.STRIKETHROUGH -> {
                val tildes = node.children.takeWhile { it.type == GFMTokenTypes.TILDE }.size
                span(MarkdownSpanStyle.Strikethrough) { children(node.children.inside(tildes), depth + 1) }
            }

            MarkdownElementTypes.CODE_SPAN -> code(node)

            MarkdownElementTypes.INLINE_LINK -> {
                val label = node.findChildOfType(MarkdownElementTypes.LINK_TEXT)
                val target = node.findChildOfType(MarkdownElementTypes.LINK_DESTINATION)
                link(target?.let { markdownUrl(slice(it)) }.orEmpty()) {
                    if (label != null) children(label.children.inside(1), depth + 1)
                }
            }

            MarkdownElementTypes.FULL_REFERENCE_LINK, MarkdownElementTypes.SHORT_REFERENCE_LINK -> {
                val url = definition(node)
                if (url == null) {
                    children(node.children, depth + 1)
                } else {
                    link(url) { label(node)?.let { children(it.children.inside(1), depth + 1) } }
                }
            }

            MarkdownElementTypes.IMAGE -> image(node, depth)

            MarkdownElementTypes.AUTOLINK -> {
                val address = slice(node).removeSurrounding("<", ">")
                link(markdownUrl(if (address.startsWith("www.", ignoreCase = true)) "https://$address" else address)) { text(address) }
            }

            GFMTokenTypes.GFM_AUTOLINK -> bareLink(slice(node))

            MarkdownTokenTypes.EMAIL_AUTOLINK -> slice(node).let { address -> link("mailto:" + markdownUrl(address)) { text(address) } }

            // 不渲染 HTML：标签本身忽略，标签之间的文字照常显示
            MarkdownTokenTypes.HTML_TAG -> if (slice(node).startsWith("<br", ignoreCase = true)) pend(Break.Hard)

            // 引用里折行的行首标记。表格单元格里的 > 只是普通字符
            MarkdownTokenTypes.BLOCK_QUOTE -> if (inTable) text(slice(node))

            MarkdownTokenTypes.EOL -> pend(Break.Soft)

            MarkdownTokenTypes.HARD_LINE_BREAK -> pend(Break.Hard)

            else -> if (node.children.isEmpty()) text(decodeMarkdown(slice(node))) else children(node.children, depth + 1)
        }
    }

    /** 去掉两端各 [count] 个标记 */
    private fun List<ASTNode>.inside(count: Int): List<ASTNode> = if (size >= count * 2) subList(count, size - count) else this

    private fun label(node: ASTNode): ASTNode? = node.findChildOfType(MarkdownElementTypes.LINK_TEXT)
        ?: node.findChildOfType(MarkdownElementTypes.LINK_LABEL)

    private fun definition(node: ASTNode): String? {
        val label = node.findChildOfType(MarkdownElementTypes.LINK_LABEL) ?: return null
        return definitions[LinkMap.normalizeLabel(slice(label)).toString()]
    }

    /** 图片只显示替代文字，不发起任何网络请求 */
    private fun image(node: ASTNode, depth: Int) {
        val target = node.children.firstOrNull { it.type in ImageTargets }
        val known = target != null && (target.type == MarkdownElementTypes.INLINE_LINK || definition(target) != null)
        val alt = target?.let { label(it) }
        if (known && alt != null) children(alt.children.inside(1), depth + 1) else children(node.children, depth + 1)
    }

    private fun code(node: ASTNode) {
        val raw = node.children.inside(1)
            .filter { inTable || it.type != MarkdownTokenTypes.BLOCK_QUOTE }
            .joinToString("") { slice(it) }
            .replace('\n', ' ')
            .let { if (inTable) it.replace("\\|", "|") else it }
        // 反引号旁边各留一个空格是为了能写出反引号本身，不算内容
        val code = if (raw.isBlank()) raw else raw.removeSurrounding(" ")
        if (code.isEmpty()) return
        span(MarkdownSpanStyle.Code) {
            flush(code.first())
            out.append(code)
        }
    }

    /** 正文里直接写的网址。中文标点紧跟在网址后面时不算网址的一部分。 */
    private fun bareLink(raw: String) {
        val end = raw.indexOfFirst { it in CjkPunctuation }.let { if (it < 0) raw.length else it }
        val address = raw.substring(0, end)
        val url = if ("://" in address) address else "https://$address"
        link(markdownUrl(url)) { text(address) }
        if (end < raw.length) text(raw.substring(end))
    }

    private inline fun link(url: String, content: () -> Unit) {
        if (inLink || url.isEmpty()) {
            content()
            return
        }
        inLink = true
        span(MarkdownSpanStyle.Link, url, content)
        inLink = false
    }

    private inline fun span(style: MarkdownSpanStyle, url: String? = null, content: () -> Unit) {
        val before = out.length
        val owed = pending != Break.None
        content()
        // 进入样式前欠下的空白写在了最前面，不算在样式里
        val start = if (owed && out.length > before && out[before].isWhitespace()) before + 1 else before
        if (start < out.length) spans += MarkdownSpan(style, start, out.length, url)
    }

    private fun pend(value: Break) {
        if (value > pending) pending = value
    }

    private fun text(value: String) {
        for (char in value) {
            when (char) {
                ' ', '\t' -> pend(Break.Space)

                '\n' -> pend(Break.Soft)

                else -> {
                    flush(char)
                    out.append(char)
                }
            }
        }
    }

    private fun flush(next: Char) {
        val separator = when {
            pending == Break.None || out.isEmpty() -> null

            pending == Break.Hard -> '\n'

            // 中文原文里的折行不代表空格
            pending == Break.Soft && out.last().isCjk() && next.isCjk() -> null

            else -> ' '
        }
        if (separator != null) out.append(separator)
        pending = Break.None
    }

    private fun Char.isCjk(): Boolean = this in '\u2E80'..'\u9FFF' || this in '\uF900'..'\uFAFF' || this in '\uFF00'..'\uFFEF'

    private companion object {
        const val CjkPunctuation = "，。；：！？、（）《》「」『』【】“”‘’…"
        val ImageTargets = setOf(
            MarkdownElementTypes.INLINE_LINK,
            MarkdownElementTypes.FULL_REFERENCE_LINK,
            MarkdownElementTypes.SHORT_REFERENCE_LINK,
        )
    }
}
