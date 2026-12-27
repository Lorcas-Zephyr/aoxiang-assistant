// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.intellij.markdown.IElementType
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.MarkdownTokenTypes
import org.intellij.markdown.ast.ASTNode
import org.intellij.markdown.ast.findChildOfType
import org.intellij.markdown.ast.getTextInNode
import org.intellij.markdown.ast.impl.ListCompositeNode
import org.intellij.markdown.flavours.gfm.GFMElementTypes
import org.intellij.markdown.flavours.gfm.GFMFlavourDescriptor
import org.intellij.markdown.flavours.gfm.GFMTokenTypes
import org.intellij.markdown.flavours.gfm.StrikeThroughDelimiterParser
import org.intellij.markdown.html.HtmlGenerator
import org.intellij.markdown.parser.CancellationToken
import org.intellij.markdown.parser.LinkMap
import org.intellij.markdown.parser.MarkdownParser
import org.intellij.markdown.parser.sequentialparsers.EmphasisLikeParser
import org.intellij.markdown.parser.sequentialparsers.SequentialParser
import org.intellij.markdown.parser.sequentialparsers.SequentialParserManager
import org.intellij.markdown.parser.sequentialparsers.impl.AutolinkParser
import org.intellij.markdown.parser.sequentialparsers.impl.BacktickParser
import org.intellij.markdown.parser.sequentialparsers.impl.EmphStrongDelimiterParser
import org.intellij.markdown.parser.sequentialparsers.impl.ImageParser
import org.intellij.markdown.parser.sequentialparsers.impl.InlineLinkParser
import org.intellij.markdown.parser.sequentialparsers.impl.ReferenceLinkParser

/** 行距是段落间距的几倍 */
internal object MarkdownGap {
    const val None = 0f
    const val Tight = 0.5f
    const val AfterHeading = 0.67f
    const val Block = 1f
    const val Heading = 1.67f
    const val TopHeading = 2.33f
}

/** GitHub 语法去掉公式和高亮：价格里的 `$5 和 $6`、代码说明里的 `==` 在更新日志里很常见，应当原样显示 */
private object MarkdownFlavour : GFMFlavourDescriptor(
    useSafeLinks = true,
    absolutizeAnchorLinks = false,
    makeHttpsAutoLinks = true,
    useTagFilter = false,
) {
    override val sequentialParserManager: SequentialParserManager = object : SequentialParserManager() {
        override fun getParserSequence(): List<SequentialParser> = listOf(
            AutolinkParser(listOf(MarkdownTokenTypes.AUTOLINK, GFMTokenTypes.GFM_AUTOLINK)),
            BacktickParser(),
            ImageParser(),
            InlineLinkParser(),
            ReferenceLinkParser(),
            EmphasisLikeParser(EmphStrongDelimiterParser(), StrikeThroughDelimiterParser()),
        )
    }
}

private val HeadingLevels: Map<IElementType, Int> = mapOf(
    MarkdownElementTypes.ATX_1 to 1,
    MarkdownElementTypes.ATX_2 to 2,
    MarkdownElementTypes.ATX_3 to 3,
    MarkdownElementTypes.ATX_4 to 4,
    MarkdownElementTypes.ATX_5 to 5,
    MarkdownElementTypes.ATX_6 to 6,
    MarkdownElementTypes.SETEXT_1 to 1,
    MarkdownElementTypes.SETEXT_2 to 2,
)

/** 嵌套超过这么多层就不再往里拆，剩下的按原文显示，避免恶意内容耗尽调用栈 */
internal const val MarkdownMaxDepth = 64

/** 缩进最多画这么多层，再深的列表与最里一层对齐，窄屏上还有地方放文字 */
internal const val MarkdownMaxLanes = 6

/** 把一篇 Markdown 拆成从上到下的行。只能用一次。 */
internal class MarkdownBlockReader(private val source: String) {
    private val rows = ArrayList<MarkdownRow>()
    private val lanes = ArrayList<MarkdownLane>()
    private var inline = MarkdownInlineReader(source, emptyMap())

    // 紧凑列表（各项之间没有空行）里的行距更小。tight 用于下一行，tightInside 用于再往后的行
    private var tight = false
    private var tightInside = false

    fun read(): ImmutableList<MarkdownRow> {
        val text: CharSequence = source
        val root = MarkdownParser(MarkdownFlavour, assertionsEnabled = false, cancellationToken = CancellationToken.NonCancellable)
            .buildMarkdownTreeFromString(text)
        inline = MarkdownInlineReader(source, linkDefinitions(root))
        blocks(root, 0)
        return rows.toImmutableList()
    }

    private fun slice(node: ASTNode): String = node.getTextInNode(source).toString()

    private fun linkDefinitions(root: ASTNode): Map<String, String> {
        val found = HashMap<String, String>()
        val pending = ArrayDeque(root.children)
        while (pending.isNotEmpty()) {
            val node = pending.removeFirst()
            if (node.type == MarkdownElementTypes.LINK_DEFINITION) {
                val label = node.findChildOfType(MarkdownElementTypes.LINK_LABEL) ?: continue
                val target = node.findChildOfType(MarkdownElementTypes.LINK_DESTINATION) ?: continue
                val key = LinkMap.normalizeLabel(slice(label)).toString()
                // 重复定义时以先写的为准
                if (key !in found) found[key] = markdownUrl(slice(target))
            } else if (node.type != MarkdownElementTypes.PARAGRAPH) {
                pending.addAll(node.children)
            }
        }
        return found
    }

    private fun blocks(parent: ASTNode, depth: Int) {
        for (node in parent.children) block(node, depth)
    }

    private fun block(node: ASTNode, depth: Int) {
        val level = HeadingLevels[node.type]
        when {
            level != null -> heading(node, level)

            node.type == MarkdownElementTypes.PARAGRAPH -> paragraph(inline.read(node.children))

            node.type == MarkdownElementTypes.CODE_FENCE -> emit(MarkdownContent.Code(fencedCode(node)))

            node.type == MarkdownElementTypes.CODE_BLOCK -> emit(MarkdownContent.Code(indentedCode(node)))

            node.type == MarkdownElementTypes.HTML_BLOCK -> paragraph(MarkdownInline(htmlBlockText(node)))

            node.type == MarkdownTokenTypes.HORIZONTAL_RULE -> emit(MarkdownContent.Divider)

            node.type == GFMElementTypes.TABLE -> table(node)

            node.type in Containers -> if (depth >= MarkdownMaxDepth) {
                paragraph(MarkdownInline(slice(node).trim()))
            } else {
                container(node, depth)
            }
        }
    }

    private fun container(node: ASTNode, depth: Int) {
        val outerTight = tight
        val outerInside = tightInside
        val before = rows.size
        when (node.type) {
            MarkdownElementTypes.UNORDERED_LIST, MarkdownElementTypes.ORDERED_LIST -> list(node, depth)

            else -> {
                tightInside = false
                lane(MarkdownLane.Quote()) {
                    node.findChildOfType(GFMTokenTypes.ALERT_TITLE)?.let { alertTitle(slice(it)) }
                    blocks(node, depth + 1)
                }
            }
        }
        tight = if (rows.size > before) outerInside else outerTight
        tightInside = outerInside
    }

    private fun list(node: ASTNode, depth: Int) {
        val items = node.children.filter { it.type == MarkdownElementTypes.LIST_ITEM }
        val ordered = node.type == MarkdownElementTypes.ORDERED_LIST
        val firstNumber = items.firstOrNull()?.findChildOfType(MarkdownTokenTypes.LIST_NUMBER)?.let { slice(it).trim() }.orEmpty()
        val start = firstNumber.takeWhile { it.isDigit() }.toIntOrNull() ?: 1
        val delimiter = firstNumber.lastOrNull()?.takeIf { it == ')' } ?: '.'
        val digits = if (ordered) (start + items.size - 1).toString().length else 0
        val bulletLevel = lanes.count { it is MarkdownLane.Item && it.digits == 0 }
        val compact = (node as? ListCompositeNode)?.loose != true
        items.forEachIndexed { index, item ->
            if (index > 0) tight = compact
            tightInside = compact
            val checkBox = item.findChildOfType(GFMTokenTypes.CHECK_BOX)?.let { slice(it).trim() }
            val marker = when {
                checkBox != null -> MarkdownMarker.Task(checkBox.getOrNull(1)?.lowercaseChar() == 'x')
                ordered -> MarkdownMarker.Number("${start + index}$delimiter")
                else -> MarkdownMarker.Bullet(bulletLevel)
            }
            lane(MarkdownLane.Item(marker, digits)) { blocks(item, depth + 1) }
        }
    }

    private inline fun lane(lane: MarkdownLane, content: () -> Unit) {
        val covered = if (lanes.size >= MarkdownMaxLanes) lanes.removeAt(lanes.lastIndex) else null
        lanes += lane
        val before = rows.size
        content()
        // 空的列表项也要显示编号
        if (rows.size == before && lane is MarkdownLane.Item) emit(MarkdownContent.Paragraph(MarkdownInline("")))
        val index = lanes.lastIndex
        if (rows.size > before && lane is MarkdownLane.Quote) {
            val row = rows.last()
            val closed = row.lanes.mapIndexed { at, old ->
                if (at == index && old is MarkdownLane.Quote) old.copy(last = true) else old
            }
            rows[rows.lastIndex] = row.copy(lanes = closed.toImmutableList())
        }
        lanes.removeAt(index)
        if (covered != null) lanes += covered
    }

    private fun emit(content: MarkdownContent) {
        val gap = when {
            rows.isEmpty() -> MarkdownGap.None
            content is MarkdownContent.Heading -> if (content.level <= 2) MarkdownGap.TopHeading else MarkdownGap.Heading
            rows.last().content is MarkdownContent.Heading -> MarkdownGap.AfterHeading
            tight -> MarkdownGap.Tight
            else -> MarkdownGap.Block
        }
        rows += MarkdownRow(content, lanes.toImmutableList(), gap)
        for (index in lanes.indices) {
            lanes[index] = when (val lane = lanes[index]) {
                is MarkdownLane.Quote -> lane.copy(first = false)
                is MarkdownLane.Item -> lane.copy(marker = null)
            }
        }
        tight = tightInside
    }

    private fun paragraph(text: MarkdownInline) {
        if (text.text.isNotBlank()) emit(MarkdownContent.Paragraph(text))
    }

    private fun heading(node: ASTNode, level: Int) {
        val content = node.findChildOfType(MarkdownTokenTypes.ATX_CONTENT)
            ?: node.findChildOfType(MarkdownTokenTypes.SETEXT_CONTENT)
            ?: return
        val text = inline.read(content.children)
        if (text.text.isNotBlank()) emit(MarkdownContent.Heading(level, text))
    }

    /** GitHub 的 `[!NOTE]` 提示块：按引用显示，类型写成加粗的第一行 */
    private fun alertTitle(raw: String) {
        val title = raw.trim('[', ']', '!', ' ').lowercase().replaceFirstChar { it.uppercaseChar() }
        val bold = MarkdownSpan(MarkdownSpanStyle.Bold, 0, title.length)
        paragraph(MarkdownInline(title, persistentListOf(bold)))
    }

    private fun fencedCode(node: ASTNode): String {
        // 围栏自己有缩进时，每一行去掉同样多的空格
        val indent = slice(node).takeWhile { it == ' ' }.length
        var started = false
        val code = buildString {
            for (child in node.children) {
                when (child.type) {
                    MarkdownTokenTypes.EOL -> if (started) append('\n') else started = true
                    MarkdownTokenTypes.CODE_FENCE_CONTENT -> append(HtmlGenerator.trimIndents(slice(child), indent))
                }
            }
        }
        return code.removeSuffix("\n").expandTabs()
    }

    private fun indentedCode(node: ASTNode): String {
        val code = buildString {
            for (child in node.children) {
                when (child.type) {
                    MarkdownTokenTypes.EOL -> append('\n')
                    MarkdownTokenTypes.CODE_LINE -> append(HtmlGenerator.trimIndents(slice(child), 4))
                }
            }
        }
        return code.trimEnd().expandTabs()
    }

    private fun String.expandTabs(): String = replace("\t", "    ")

    private fun htmlBlockText(node: ASTNode): String {
        val html = buildString {
            for (child in node.children) {
                when (child.type) {
                    MarkdownTokenTypes.EOL -> append('\n')
                    MarkdownTokenTypes.HTML_BLOCK_CONTENT -> append(slice(child))
                }
            }
        }
        return plainTextOfHtml(html)
    }

    private fun table(node: ASTNode) {
        val separator = node.findChildOfType(GFMTokenTypes.TABLE_SEPARATOR) ?: return
        val columns = tableColumns(slice(separator))
        if (columns.isEmpty()) return
        val body = node.children
            .filter { it.type == GFMElementTypes.HEADER || it.type == GFMElementTypes.ROW }
            .map { row ->
                val cells = row.children.filter { it.type == GFMTokenTypes.CELL }.map { inline.read(it.children, inTable = true) }
                List(columns.size) { cells.getOrNull(it) ?: MarkdownInline("") }.toImmutableList()
            }
        if (body.isNotEmpty()) emit(MarkdownContent.Table(columns, body.toImmutableList()))
    }

    private fun tableColumns(separator: String): ImmutableList<MarkdownAlign> = separator.split('|')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .map {
            when {
                it.startsWith(':') && it.endsWith(':') -> MarkdownAlign.Center
                it.startsWith(':') -> MarkdownAlign.Left
                it.endsWith(':') -> MarkdownAlign.Right
                else -> MarkdownAlign.Start
            }
        }
        .toImmutableList()

    private companion object {
        val Containers = setOf(
            MarkdownElementTypes.UNORDERED_LIST,
            MarkdownElementTypes.ORDERED_LIST,
            MarkdownElementTypes.BLOCK_QUOTE,
            GFMElementTypes.ALERT,
        )
    }
}
