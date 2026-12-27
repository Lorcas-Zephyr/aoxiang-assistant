// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.markdown

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.Locale
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.shape.mochiFocusRing

/**
 * 一段带样式的文字。链接是普通样式加自己判定点击：`BasicText` 为每个 [LinkAnnotation] 建一个布局节点，
 * 一篇更新日志常有上百个链接，滚动会变卡。读屏需要的链接信息只写进语义，键盘用 Tab 逐个经过。
 */
@Composable
internal fun MarkdownText(
    inline: MarkdownInline,
    textStyle: TextStyle,
    style: MochiMarkdownStyle,
    allowAnyLink: Boolean,
    onOpen: (String) -> Unit,
    modifier: Modifier = Modifier,
    headingLevel: Int = 0,
) {
    val links = remember(inline, allowAnyLink) {
        inline.spans.filter { it.url != null && (allowAnyLink || isOpenableMarkdownLink(it.url)) }
    }
    val chips = remember(inline) { inline.spans.filter { it.style == MarkdownSpanStyle.Code } }
    val display = remember(inline, links, style) { inline.toAnnotatedString(links, style) }
    val levelText = headingDescription(headingLevel, Locale.current.language)
    val headingModifier = if (headingLevel == 0) {
        Modifier
    } else {
        Modifier.semantics {
            heading()
            if (levelText != null) stateDescription = levelText
        }
    }
    if (links.isEmpty() && chips.isEmpty()) {
        BasicText(text = display, modifier = modifier.then(headingModifier), style = textStyle)
        return
    }

    val layout = remember { mutableStateOf<TextLayoutResult?>(null) }
    val currentOnOpen by rememberUpdatedState(onOpen)
    val state = remember(links) { MarkdownLinkState(links, { layout.value }) { currentOnOpen(it.url.orEmpty()) } }
    val spoken = remember(display, state) { state.spokenText(display) }
    // 只有获得焦点后才跟随排版结果重组，普通阅读时不增加开销
    val focusedLayout = if (state.focused) layout.value else null
    val focusedLink = links.getOrNull(state.index)
    val inset = with(LocalDensity.current) { ChipInset.toPx() }
    val focusShape = remember(focusedLayout, focusedLink, inset) { LinkFocusShape(focusedLayout, focusedLink, inset) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    val highlights = Modifier.drawWithCache {
        val current = layout.value
        val fontSize = if (textStyle.fontSize.isSp) textStyle.fontSize.toPx() else ChipFallbackHeight.toPx()
        fun path(spans: List<MarkdownSpan>): Path? = current?.let { result ->
            val boxes = spans.flatMap { result.lineBoxes(it.start, it.end, fontSize * ChipHeightEm, inset) }
            highlightPath(boxes, ChipShape, layoutDirection, this)
        }
        val chipPath = path(chips)
        onDrawBehind {
            if (chipPath != null) drawPath(chipPath, style.codeContainer)
            state.pressed?.let { link -> path(listOf(link)) }?.let { drawPath(it, style.linkColor, alpha = PressedAlpha) }
        }
    }
    BasicText(
        text = display,
        modifier = modifier
            .then(headingModifier)
            .then(if (links.isEmpty()) Modifier else Modifier.markdownLinks(state, spoken, focusShape, rtl))
            .then(highlights),
        style = textStyle,
        onTextLayout = { layout.value = it },
    )
}

/** 点击、键盘和读屏三种方式打开 [state] 里的链接。 */
private fun Modifier.markdownLinks(state: MarkdownLinkState, spoken: AnnotatedString, focusShape: Shape, rtl: Boolean): Modifier = this
    .semantics { text = spoken }
    // 向外移半个线宽，与文字区域同一坐标系，焦点框才对得准链接
    .mochiFocusRing(focusShape, width = FocusWidth, inset = -FocusWidth / 2)
    .onFocusChanged { state.onFocusChange(it.isFocused) }
    .onKeyEvent { state.onKeyEvent(it, rtl) }
    .focusable()
    .then(if (state.hovering) Modifier.pointerHoverIcon(PointerIcon.Hand) else Modifier)
    .pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull()
                state.hovering = change != null &&
                    change.type == PointerType.Mouse &&
                    event.type != PointerEventType.Exit &&
                    state.linkAt(change.position) != null
            }
        }
    }
    .pointerInput(state) {
        awaitEachGesture {
            val down = awaitFirstDown()
            // 没点中链接就不处理，外层的点击和选取照常工作
            val link = state.linkAt(down.position) ?: return@awaitEachGesture
            down.consume()
            state.pressed = link
            try {
                val up = waitForUpOrCancellation()
                if (up != null) {
                    up.consume()
                    if (state.linkAt(up.position) == link) state.open(link)
                }
            } finally {
                state.pressed = null
            }
        }
    }

/** 一段文字里的链接及其交互状态。Tab 在同一段的链接之间移动，走到头再交给下一个控件，回车打开当前链接。 */
private class MarkdownLinkState(
    private val links: List<MarkdownSpan>,
    private val layout: () -> TextLayoutResult?,
    val open: (MarkdownSpan) -> Unit,
) {
    var pressed by mutableStateOf<MarkdownSpan?>(null)
    var hovering by mutableStateOf(false)
    var focused by mutableStateOf(false)
        private set
    var index by mutableIntStateOf(0)
        private set
    private var armed = false

    fun linkAt(position: Offset): MarkdownSpan? = layout()?.linkAt(position, links)

    /** 给读屏的文字带上可以激活的链接 */
    fun spokenText(display: AnnotatedString): AnnotatedString = buildAnnotatedString {
        append(display)
        links.forEach { link ->
            val clickable = LinkAnnotation.Clickable(
                tag = link.url.orEmpty(),
                linkInteractionListener = LinkInteractionListener { open(link) },
            )
            addLink(clickable, link.start, link.end)
        }
    }

    fun onFocusChange(value: Boolean) {
        focused = value
        if (!value) armed = false
    }

    fun onKeyEvent(event: KeyEvent, rtl: Boolean): Boolean = when (event.key) {
        Key.Tab -> event.type == KeyEventType.KeyDown && move(if (event.isShiftPressed) -1 else 1)

        Key.DirectionRight -> event.type == KeyEventType.KeyDown && move(if (rtl) -1 else 1)

        Key.DirectionLeft -> event.type == KeyEventType.KeyDown && move(if (rtl) 1 else -1)

        Key.Enter, Key.NumPadEnter, Key.DirectionCenter -> {
            // 松开时才打开，长按产生的重复按键不会打开好几次
            if (event.type == KeyEventType.KeyDown) {
                armed = true
            } else if (event.type == KeyEventType.KeyUp && armed) {
                armed = false
                links.getOrNull(index)?.let(open)
            }
            true
        }

        else -> false
    }

    private fun move(step: Int): Boolean {
        val next = index + step
        if (next !in links.indices) return false
        index = next
        return true
    }
}

private fun MarkdownInline.toAnnotatedString(links: List<MarkdownSpan>, style: MochiMarkdownStyle): AnnotatedString = buildAnnotatedString {
    append(text)
    for (span in spans) {
        val look = when (span.style) {
            MarkdownSpanStyle.Bold -> SpanStyle(fontWeight = FontWeight.Bold)

            MarkdownSpanStyle.Italic -> SpanStyle(fontStyle = FontStyle.Italic)

            MarkdownSpanStyle.Strikethrough -> SpanStyle(textDecoration = TextDecoration.LineThrough)

            // 等宽字体看起来比正文大一圈
            MarkdownSpanStyle.Code -> SpanStyle(fontFamily = style.code.fontFamily, fontSize = 0.9.em)

            MarkdownSpanStyle.Link -> continue
        }
        addStyle(look, span.start, span.end)
    }
    for (link in links) {
        // 删除线和下划线写在同一个属性里，叠在一起时要合并
        val struck = spans.any { it.style == MarkdownSpanStyle.Strikethrough && it.start <= link.start && it.end >= link.end }
        val line = if (struck) TextDecoration.Underline + TextDecoration.LineThrough else TextDecoration.Underline
        addStyle(SpanStyle(color = style.linkColor, textDecoration = line), link.start, link.end)
    }
}

/** 读屏在朗读标题时补充的级别。没有对应译文的语言只朗读「标题」。 */
internal fun headingDescription(level: Int, language: String): String? = when {
    level == 0 -> null
    language == "zh" -> "$level 级标题"
    language == "en" -> "Level $level"
    language == "es" -> "Nivel $level"
    else -> null
}

private val ChipShape: Shape = MochiRoundedRectangle(5.dp)
internal val ChipInset = 3.dp
private val ChipFallbackHeight = 17.dp
private val FocusWidth = 2.dp

/** 行内代码底色的高度，以字号为单位 */
internal const val ChipHeightEm = 1.3f
private const val PressedAlpha = 0.16f
