// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * 解析好的 Markdown，由 [parseMochiMarkdown] 生成，交给 [MochiMarkdown] 或 [mochiMarkdown] 显示。
 * 里面不含颜色和字号，切换主题时可以继续使用。
 */
@Immutable
public class MochiMarkdownDocument internal constructor(internal val rows: ImmutableList<MarkdownRow>) {
    /** 是否没有任何可显示的内容。 */
    public val isEmpty: Boolean get() = rows.isEmpty()
}

/**
 * 解析 Markdown 文字。耗时随长度增加，长文请在后台线程调用。
 * 语法写错时不会抛出异常，认不出的部分按普通文字保留。
 *
 * ```kotlin
 * val document = withContext(Dispatchers.Default) { parseMochiMarkdown(text) }
 * ```
 *
 * @param text Markdown 原文。
 */
public fun parseMochiMarkdown(text: String): MochiMarkdownDocument {
    val source = text.replace("\r\n", "\n").replace('\r', '\n')
    if (source.isBlank()) return EmptyDocument
    // 内容常来自网络。解析器遇到没料到的输入时，整篇按普通文字显示，不让页面崩溃
    val rows = runCatching { MarkdownBlockReader(source).read() }.getOrElse {
        persistentListOf(MarkdownRow(MarkdownContent.Paragraph(MarkdownInline(source.trim())), persistentListOf(), 0f))
    }
    return MochiMarkdownDocument(rows)
}

private val EmptyDocument = MochiMarkdownDocument(persistentListOf())

/**
 * 从上到下排列的一行。列表和引用不嵌套布局，而是在每一行记下左侧的缩进层，长文可以逐行懒加载。
 *
 * @property lanes 从外到内的缩进层。
 * @property gap 与上一行的距离，是段落间距的倍数。
 */
@Immutable
internal data class MarkdownRow(val content: MarkdownContent, val lanes: ImmutableList<MarkdownLane>, val gap: Float)

@Immutable
internal sealed interface MarkdownContent {
    data class Paragraph(val text: MarkdownInline) : MarkdownContent

    data class Heading(val level: Int, val text: MarkdownInline) : MarkdownContent

    data class Code(val text: String) : MarkdownContent

    /** 第一行是表头，每一行的单元格数都与 [columns] 相同。 */
    data class Table(val columns: ImmutableList<MarkdownAlign>, val rows: ImmutableList<ImmutableList<MarkdownInline>>) : MarkdownContent

    data object Divider : MarkdownContent
}

internal enum class MarkdownAlign { Start, Left, Center, Right }

@Immutable
internal sealed interface MarkdownLane {
    /** 引用左侧的竖线。[first] 和 [last] 标出竖线的两端。 */
    data class Quote(val first: Boolean = true, val last: Boolean = false) : MarkdownLane

    /** 列表项。只有该项的第一行带 [marker]，[digits] 是同一列表里最长编号的位数，无序列表为 0。 */
    data class Item(val marker: MarkdownMarker?, val digits: Int) : MarkdownLane
}

@Immutable
internal sealed interface MarkdownMarker {
    data class Bullet(val level: Int) : MarkdownMarker

    data class Number(val text: String) : MarkdownMarker

    data class Task(val checked: Boolean) : MarkdownMarker
}

/** 一段带样式的文字，不含颜色和字号。 */
@Immutable
internal data class MarkdownInline(val text: String, val spans: ImmutableList<MarkdownSpan> = persistentListOf())

@Immutable
internal data class MarkdownSpan(val style: MarkdownSpanStyle, val start: Int, val end: Int, val url: String? = null)

internal enum class MarkdownSpanStyle { Bold, Italic, Strikethrough, Code, Link }
