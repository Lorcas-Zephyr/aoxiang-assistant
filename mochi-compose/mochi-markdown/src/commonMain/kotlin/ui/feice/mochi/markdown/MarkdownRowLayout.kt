// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.effect.mask.mochiScrollFadeMask

/** 一行：左侧的缩进层加正文。列表符号与正文第一行的基线对齐。 */
@Composable
internal fun MarkdownRowLayout(
    row: MarkdownRow,
    style: MochiMarkdownStyle,
    allowAnyLink: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gap = style.blockSpacing * row.gap
    // 缩进跟随字号，大字号下编号仍放得下
    val em = with(LocalDensity.current) { style.text.fontSize.let { if (it.isSp) it.toDp() else DefaultEm } }
    val content = row.content
    // 符号和文字合成一句朗读。有链接时保持独立，读屏才能找到链接
    val merged = content is MarkdownContent.Paragraph &&
        content.text.spans.none { it.style == MarkdownSpanStyle.Link } &&
        row.lanes.any { it is MarkdownLane.Item && it.marker != null }
    Row(
        modifier
            .fillMaxWidth()
            .then(if (merged) Modifier.semantics(mergeDescendants = true) {} else Modifier)
            .quoteBars(row.lanes, gap, em, style.dividerColor)
            .padding(top = gap),
    ) {
        row.lanes.forEach { lane ->
            when (lane) {
                is MarkdownLane.Quote -> Spacer(Modifier.width(QuoteIndent))
                is MarkdownLane.Item -> ItemMarker(lane, lane.width(em), em, style)
            }
        }
        val quoted = row.lanes.any { it is MarkdownLane.Quote }
        val body = Modifier.weight(1f).alignByBaseline()
        when (content) {
            is MarkdownContent.Paragraph -> MarkdownText(
                inline = content.text,
                textStyle = if (quoted) style.text.copy(color = style.secondaryColor) else style.text,
                style = style,
                allowAnyLink = allowAnyLink,
                onOpen = onOpen,
                modifier = body,
            )

            is MarkdownContent.Heading -> MarkdownText(
                inline = content.text,
                textStyle = when (content.level) {
                    1 -> style.heading1
                    2 -> style.heading2
                    3 -> style.heading3
                    else -> style.heading4
                },
                style = style,
                allowAnyLink = allowAnyLink,
                onOpen = onOpen,
                modifier = body,
                headingLevel = content.level,
            )

            is MarkdownContent.Code -> MarkdownCode(content.text, style, body)

            is MarkdownContent.Table -> MarkdownTable(content, style, allowAnyLink, onOpen, body)

            MarkdownContent.Divider -> Spacer(
                Modifier
                    .weight(1f)
                    .padding(vertical = DividerPadding)
                    .height(hairline())
                    .background(style.dividerColor),
            )
        }
    }
}

/** 物理像素不足一格时仍画一格，低密度屏幕上线条不会消失 */
@Composable
internal fun hairline(): Dp = with(LocalDensity.current) { 0.5.dp.coerceAtLeast(1f.toDp()) }

private fun MarkdownLane.Item.width(em: Dp): Dp = em * (0.85f + 0.6f * digits).coerceAtLeast(ItemMinEm)

@Composable
private fun RowScope.ItemMarker(lane: MarkdownLane.Item, width: Dp, em: Dp, style: MochiMarkdownStyle) {
    when (val marker = lane.marker) {
        null -> Spacer(Modifier.width(width))

        is MarkdownMarker.Task -> {
            val center = with(LocalDensity.current) { em.toPx() } * CapCenter
            Box(
                Modifier
                    .width(width)
                    .alignBy { it.measuredHeight / 2 + center.roundToInt() },
                contentAlignment = Alignment.CenterStart,
            ) {
                MochiCheckbox(
                    checked = marker.checked,
                    onCheckedChange = null,
                    modifier = Modifier
                        .semantics {
                            role = Role.Checkbox
                            toggleableState = ToggleableState(marker.checked)
                        }
                        .size(em * TaskEm),
                )
            }
        }

        is MarkdownMarker.Bullet -> MarkerText(
            text = if (marker.level % 2 == 0) "•" else "◦",
            style = style,
            // 圆点只是排版符号，不朗读
            modifier = Modifier.width(width).alignByBaseline().clearAndSetSemantics {}.padding(end = em * MarkerGapEm),
        )

        is MarkdownMarker.Number -> MarkerText(
            text = marker.text,
            style = style,
            modifier = Modifier.width(width).alignByBaseline().padding(end = em * MarkerGapEm),
        )
    }
}

@Composable
private fun MarkerText(text: String, style: MochiMarkdownStyle, modifier: Modifier = Modifier) {
    BasicText(
        text = text,
        modifier = modifier,
        style = style.text.copy(color = style.secondaryColor, textAlign = TextAlign.End, fontFeatureSettings = "tnum"),
        softWrap = false,
    )
}

/** 引用左侧的竖线。连续几行的竖线首尾相接，两端是圆头。 */
private fun Modifier.quoteBars(lanes: ImmutableList<MarkdownLane>, gap: Dp, em: Dp, color: Color): Modifier {
    if (lanes.none { it is MarkdownLane.Quote }) return this
    return drawBehind {
        val stroke = QuoteBar.toPx()
        var start = 0f
        for (lane in lanes) {
            when (lane) {
                is MarkdownLane.Item -> start += lane.width(em).toPx()

                is MarkdownLane.Quote -> {
                    val offset = start + stroke / 2f
                    val x = if (layoutDirection == LayoutDirection.Rtl) size.width - offset else offset
                    val top = if (lane.first) gap.toPx() + stroke / 2f else 0f
                    val bottom = if (lane.last) size.height - stroke / 2f else size.height
                    drawLine(color, Offset(x, top), Offset(x, bottom), stroke)
                    if (lane.first) drawHalfCap(color, Offset(x, top), stroke, up = true)
                    if (lane.last) drawHalfCap(color, Offset(x, bottom), stroke, up = false)
                    start += QuoteIndent.toPx()
                }
            }
        }
    }
}

private fun DrawScope.drawHalfCap(color: Color, center: Offset, diameter: Float, up: Boolean) {
    drawArc(
        color = color,
        startAngle = if (up) 180f else 0f,
        sweepAngle = 180f,
        useCenter = true,
        topLeft = center - Offset(diameter / 2f, diameter / 2f),
        size = Size(diameter, diameter),
    )
}

@Composable
private fun MarkdownCode(code: String, style: MochiMarkdownStyle, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    // 代码在从右到左的语言里也从左边开始读
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier
                .fillMaxWidth()
                .clip(style.codeShape)
                .background(style.codeContainer)
                .mochiScrollFadeMask(scroll, extent = FadeExtent, vertical = false)
                .horizontalScroll(scroll)
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            BasicText(text = code, style = style.code, softWrap = false)
        }
    }
}

internal val FadeExtent = 16.dp
private val DefaultEm = 17.dp
private val DividerPadding = 4.dp
private val QuoteBar = 3.dp
private val QuoteIndent = 15.dp

// 以下以正文字号为单位
private const val ItemMinEm = 1.4f
private const val MarkerGapEm = 0.5f
private const val TaskEm = 1.15f

/** 大写字母和汉字的视觉中心高出基线多少 */
private const val CapCenter = 0.36f
