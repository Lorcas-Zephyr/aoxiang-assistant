// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MarkdownParseTest {
    private fun rows(text: String) = parseMochiMarkdown(text).rows

    private fun inline(text: String): MarkdownInline {
        val content = rows(text).single().content
        return (content as MarkdownContent.Paragraph).text
    }

    private fun MarkdownRow.text(): String = when (val it = content) {
        is MarkdownContent.Paragraph -> it.text.text
        is MarkdownContent.Heading -> it.text.text
        is MarkdownContent.Code -> it.text
        is MarkdownContent.Table -> it.rows.joinToString("\n") { row -> row.joinToString("|") { cell -> cell.text } }
        MarkdownContent.Divider -> "---"
    }

    private fun MarkdownRow.markers() = lanes.map { (it as? MarkdownLane.Item)?.marker }

    @Test
    fun headingsKeepTheirLevels() {
        val rows = rows("# 一\n\n### 三 ###\n\n二\n---\n\n正文")
        assertEquals(listOf(1, 3, 2), rows.mapNotNull { (it.content as? MarkdownContent.Heading)?.level })
        assertEquals(listOf("一", "三", "二", "正文"), rows.map { it.text() })
        assertEquals(MarkdownGap.None, rows.first().gap)
    }

    @Test
    fun inlineStylesCoverExactlyTheirText() {
        val result = inline("**粗** *斜* ~~删~~ `码`")
        assertEquals("粗 斜 删 码", result.text)
        assertEquals(
            listOf(
                MarkdownSpan(MarkdownSpanStyle.Bold, 0, 1),
                MarkdownSpan(MarkdownSpanStyle.Italic, 2, 3),
                MarkdownSpan(MarkdownSpanStyle.Strikethrough, 4, 5),
                MarkdownSpan(MarkdownSpanStyle.Code, 6, 7),
            ),
            result.spans.toList(),
        )
    }

    @Test
    fun nestedStylesOverlap() {
        val result = inline("***全部*** 和 [**粗链接**](https://example.com)")
        assertEquals("全部 和 粗链接", result.text)
        fun stylesAt(start: Int) = result.spans.filter { it.start == start }.map { it.style }.toSet()
        assertEquals(setOf(MarkdownSpanStyle.Bold, MarkdownSpanStyle.Italic), stylesAt(0))
        assertEquals(setOf(MarkdownSpanStyle.Bold, MarkdownSpanStyle.Link), stylesAt(5))
    }

    @Test
    fun nestedListsKeepMarkersOnTheirFirstRow() {
        val rows = rows("- 一\n  - 二\n    1. 三\n- 四")
        assertEquals(listOf("一", "二", "三", "四"), rows.map { it.text() })
        assertEquals(listOf<MarkdownMarker?>(MarkdownMarker.Bullet(0)), rows[0].markers())
        assertEquals(listOf(null, MarkdownMarker.Bullet(1)), rows[1].markers())
        assertEquals(listOf(null, null, MarkdownMarker.Number("1.")), rows[2].markers())
        assertEquals(listOf<MarkdownMarker?>(MarkdownMarker.Bullet(0)), rows[3].markers())
        assertEquals(List(3) { MarkdownGap.Tight }, rows.drop(1).map { it.gap })
    }

    @Test
    fun orderedListsContinueFromTheirFirstNumber() {
        val rows = rows("8. a\n9. b\n10. c")
        assertEquals(listOf("8.", "9.", "10."), rows.map { (it.markers().single() as MarkdownMarker.Number).text })
        // 同一列表里的编号按最长的一个留宽，文字才能对齐
        assertTrue(rows.all { (it.lanes.single() as MarkdownLane.Item).digits == 2 })
    }

    @Test
    fun paragraphsAfterTheFirstInAnItemHaveNoMarker() {
        val rows = rows("- 一\n\n  续\n\n- 二")
        assertEquals(listOf("一", "续", "二"), rows.map { it.text() })
        assertEquals(listOf<MarkdownMarker?>(null), rows[1].markers())
        assertEquals(MarkdownGap.Block, rows[2].gap)
    }

    @Test
    fun taskListsReadTheirState() {
        val rows = rows("- [x] 完成\n- [ ] 未完成")
        assertEquals(listOf("完成", "未完成"), rows.map { it.text() })
        assertEquals(listOf(true, false), rows.map { (it.markers().single() as MarkdownMarker.Task).checked })
    }

    @Test
    fun emptyItemsStillShowTheirMarker() {
        val rows = rows("1. 一\n2.\n3. 三")
        assertEquals(listOf("一", "", "三"), rows.map { it.text() })
    }

    @Test
    fun quotesMarkTheirFirstAndLastRow() {
        val rows = rows("> 一\n>\n> 二\n\n后")
        assertEquals(listOf<MarkdownLane>(MarkdownLane.Quote(first = true, last = false)), rows[0].lanes.toList())
        assertEquals(listOf<MarkdownLane>(MarkdownLane.Quote(first = false, last = true)), rows[1].lanes.toList())
        assertTrue(rows[2].lanes.isEmpty())
    }

    @Test
    fun codeBlocksKeepIndentationAndBlankLines() {
        assertEquals("val a = 1\n\n  b", rows("```kotlin\nval a = 1\n\n  b\n```").single().text())
        assertEquals("a\n  b", rows("    a\n      b").single().text())
        assertEquals("没有结尾", rows("```\n没有结尾").single().text())
    }

    @Test
    fun tablesAreRectangular() {
        val table = rows("| 名称 | 数量 |\n|:--|--:|\n| 甲 | 1 |\n| 乙 |").single().content as MarkdownContent.Table
        assertEquals(listOf(MarkdownAlign.Left, MarkdownAlign.Right), table.columns.toList())
        assertEquals(listOf("名称|数量", "甲|1", "乙|"), table.rows.map { row -> row.joinToString("|") { it.text } })
    }

    @Test
    fun dividersAreSeparateRows() {
        assertEquals(listOf("上", "---", "下"), rows("上\n\n***\n\n下").map { it.text() })
    }

    @Test
    fun onlyWebAndMailLinksMayOpen() {
        listOf("https://example.com", "HTTP://example.com", "mailto:a@example.com").forEach { assertTrue(isOpenableMarkdownLink(it), it) }
        listOf(
            "javascript:alert(1)",
            "JavaScript:alert(1)",
            "file:///sdcard/a",
            "content://a/b",
            "intent://a#Intent;end",
            "data:text/html,a",
            "tel:10086",
            "/docs/a.md",
            "#anchor",
            "",
        ).forEach { assertFalse(isOpenableMarkdownLink(it), it) }
    }

    @Test
    fun disguisedSchemesDoNotBecomeOpenable() {
        listOf(
            "[a](javascript:alert(1))",
            "[a](<java\tscript:alert(1)>)",
            "[a](&#106;avascript:alert(1))",
            "[a](javascript&colon;alert(1))",
            "<javascript:alert(1)>",
        ).forEach { source ->
            val urls = rows(source).flatMap { (it.content as MarkdownContent.Paragraph).text.spans }.mapNotNull { it.url }
            assertTrue(urls.none(::isOpenableMarkdownLink), "$source -> $urls")
        }
    }

    @Test
    fun bareAddressesBecomeLinks() {
        val web = inline("见 https://example.com/a，然后")
        assertEquals("见 https://example.com/a，然后", web.text)
        assertEquals(MarkdownSpan(MarkdownSpanStyle.Link, 2, 23, "https://example.com/a"), web.spans.single())
        assertEquals("https://www.example.com", inline("见 www.example.com").spans.single().url)
        val mail = inline("写信到 <me@example.com>。")
        assertEquals("写信到 me@example.com。", mail.text)
        assertEquals("mailto:me@example.com", mail.spans.single().url)
    }

    @Test
    fun styledTextExcludesTheSpaceBeforeIt() {
        val link = inline("使用 [JetBrains Markdown Parser](https://example.com) 解析")
        assertEquals("使用 JetBrains Markdown Parser 解析", link.text)
        assertEquals(MarkdownSpan(MarkdownSpanStyle.Link, 3, 28, "https://example.com"), link.spans.single())
        val bold = inline("the **two words** end").spans.single()
        assertEquals(4 to 13, bold.start to bold.end)
    }

    @Test
    fun referenceLinksUseTheirDefinition() {
        val link = inline("[说明][Doc]\n\n[doc]: https://example.com \"标题\"")
        assertEquals("说明", link.text)
        assertEquals("https://example.com", link.spans.single().url)
        assertEquals("[没有定义]", inline("[没有定义]").text)
    }

    @Test
    fun imagesShowTheirAlternativeText() {
        val image = inline("![截图](https://example.com/a.png)")
        assertEquals("截图", image.text)
        assertTrue(image.spans.isEmpty())
        assertTrue(parseMochiMarkdown("![](https://example.com/a.png)").isEmpty)
    }

    @Test
    fun htmlIsNeverShownAsMarkup() {
        assertEquals("文字粗", rows("<script>alert(1)</script>\n\n文字<b>粗</b>").single().text())
        assertEquals("居中\n第二行", rows("<p align=\"center\">居中<br>第二行</p>").single().text())
        assertTrue(parseMochiMarkdown("<!-- 注释 -->").isEmpty)
        assertEquals("a < b", plainTextOfHtml("a < b"))
        assertEquals("前", plainTextOfHtml("前<!-- 没有结尾"))
    }

    @Test
    fun escapesAndEntitiesAreDecoded() {
        assertEquals("\uD83D\uDE00 & *", inline("&#x1F600; &amp; \\*").text)
        assertEquals("\uFFFD", decodeMarkdown("&#xFFFFFF;"))
        assertEquals("&#xFFFFFFFF; &unknown;", decodeMarkdown("&#xFFFFFFFF; &unknown;"))
    }

    @Test
    fun softBreaksOnlyAddSpacesBetweenWords() {
        assertEquals("第一行第二行", inline("第一行\n第二行").text)
        assertEquals("one two", inline("one\ntwo").text)
        assertEquals("一\n二", inline("一  \n二").text)
    }

    @Test
    fun pricesAreNotFormulas() {
        assertEquals("从 $5 降到 $3", inline("从 $5 降到 $3").text)
    }

    @Test
    fun blankTextHasNoRows() {
        listOf("", "   ", "\n\n\t\n").forEach { assertTrue(parseMochiMarkdown(it).isEmpty) }
    }

    @Test
    fun windowsLineEndingsMatchUnixOnes() {
        val text = "# 一\n\n- 二\n- 三\n\n```\na\nb\n```"
        assertEquals(rows(text).toList(), rows(text.replace("\n", "\r\n")).toList())
    }

    @Test
    fun longTextKeepsEverySection() {
        val text = (1..1000).joinToString("\n\n") { "## 版本 $it\n\n- 修复 [问题 $it](https://example.com/$it)\n- 第二项" }
        val rows = rows(text)
        assertEquals(3000, rows.size)
        assertEquals("修复 问题 1000", rows[2998].text())
    }

    @Test
    fun deepNestingStaysReadable() {
        val quotes = rows(">".repeat(300) + " 文字")
        assertTrue(quotes.isNotEmpty())
        assertTrue(quotes.all { it.lanes.size <= MarkdownMaxLanes })
        val list = rows((0 until 20).joinToString("\n") { "  ".repeat(it) + "- 第 $it 层" })
        assertEquals(20, list.size)
        assertTrue(list.all { row -> row.lanes.size <= MarkdownMaxLanes && row.markers().any { it != null } })
    }

    @Test
    fun headingDescriptionsFollowTheLanguage() {
        assertEquals("2 级标题", headingDescription(2, "zh"))
        assertNotNull(headingDescription(1, "en"))
        assertNull(headingDescription(1, "fr"))
        assertNull(headingDescription(0, "zh"))
    }
}
