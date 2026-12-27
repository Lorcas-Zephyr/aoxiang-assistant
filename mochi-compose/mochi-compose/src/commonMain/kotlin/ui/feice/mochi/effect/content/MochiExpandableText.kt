// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiTransition
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.elastic.MochiPressDefaults
import ui.feice.mochi.list.LocalListCardClip
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * 长文字先显示前几行，最后一行末尾是「展开」，点一下显示全文，再点「收起」恢复。适合简介、评论和更新说明。
 * 文字没有超出 [collapsedLines] 行时，与普通文字相同。只有一行、想让它自己滚动显示完，用 [MochiMarqueeText]。
 *
 * 展开状态由调用方保存。不需要在别处读取或改变状态时，用不带 `expanded` 参数的重载。
 *
 * ```kotlin
 * var expanded by rememberSaveable { mutableStateOf(false) }
 * MochiExpandableText(
 *     text = summary,
 *     expanded = expanded,
 *     onExpandedChange = { expanded = it },
 *     expandLabel = "展开",
 *     collapseLabel = "收起",
 * )
 * ```
 *
 * 它自己带有高度动画，外面不要再加 [mochiAnimateHeight]。放在列表卡片里时，卡片高度会跟着变化。
 *
 * @param text 完整的文字。
 * @param expanded 是否显示全文。
 * @param onExpandedChange 点「展开」时收到 `true`，点「收起」时收到 `false`。
 * @param expandLabel 收起时末尾显示的操作文字，例如「展开」。
 * @param collapseLabel 展开后末尾显示的操作文字，例如「收起」。
 * @param collapsedLines 收起时显示几行，至少为 1。
 * @param color 正文颜色。不指定时使用 [style] 或所在容器的颜色。
 * @param style 正文样式，操作文字的字号与它相同。
 */
@Composable
public fun MochiExpandableText(
    text: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    expandLabel: String,
    collapseLabel: String,
    modifier: Modifier = Modifier,
    collapsedLines: Int = 3,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
) {
    MochiExpandableText(
        text = remember(text) { AnnotatedString(text) },
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        expandLabel = expandLabel,
        collapseLabel = collapseLabel,
        modifier = modifier,
        collapsedLines = collapsedLines,
        color = color,
        style = style,
    )
}

/**
 * 自己记住展开状态的长文字，适合简介这类只在当前位置展开的内容。换了 [text] 后回到 [initiallyExpanded]。
 * 放在懒加载列表里滚出屏幕再滚回来，仍保持原来的状态。需要在别处控制展开时，用带 `expanded` 参数的重载。
 *
 * @param text 完整的文字。
 * @param expandLabel 收起时末尾显示的操作文字，例如「展开」。
 * @param collapseLabel 展开后末尾显示的操作文字，例如「收起」。
 * @param initiallyExpanded 第一次显示时是否展开。
 * @param collapsedLines 收起时显示几行，至少为 1。
 * @param color 正文颜色。不指定时使用 [style] 或所在容器的颜色。
 * @param style 正文样式，操作文字的字号与它相同。
 */
@Composable
public fun MochiExpandableText(
    text: String,
    expandLabel: String,
    collapseLabel: String,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
    collapsedLines: Int = 3,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
) {
    MochiExpandableText(
        text = remember(text) { AnnotatedString(text) },
        expandLabel = expandLabel,
        collapseLabel = collapseLabel,
        modifier = modifier,
        initiallyExpanded = initiallyExpanded,
        collapsedLines = collapsedLines,
        color = color,
        style = style,
    )
}

/**
 * 自己记住展开状态的长文字，[text] 可以带链接和局部样式。换了 [text] 后回到 [initiallyExpanded]。
 *
 * @param text 完整的文字，其中的链接可以点击。
 * @param expandLabel 收起时末尾显示的操作文字，例如「展开」。
 * @param collapseLabel 展开后末尾显示的操作文字，例如「收起」。
 * @param initiallyExpanded 第一次显示时是否展开。
 * @param collapsedLines 收起时显示几行，至少为 1。
 * @param color 正文颜色。不指定时使用 [style] 或所在容器的颜色。
 * @param style 正文样式，操作文字的字号与它相同。
 */
@Composable
public fun MochiExpandableText(
    text: AnnotatedString,
    expandLabel: String,
    collapseLabel: String,
    modifier: Modifier = Modifier,
    initiallyExpanded: Boolean = false,
    collapsedLines: Int = 3,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
) {
    var expanded by rememberSaveable(text.text) { mutableStateOf(initiallyExpanded) }
    MochiExpandableText(
        text = text,
        expanded = expanded,
        onExpandedChange = { expanded = it },
        expandLabel = expandLabel,
        collapseLabel = collapseLabel,
        modifier = modifier,
        collapsedLines = collapsedLines,
        color = color,
        style = style,
    )
}

/**
 * 可以展开和收起的长文字，[text] 可以带链接和局部样式。展开状态由调用方保存。
 *
 * 收起时如果还有链接藏在后面，键盘只会停在「展开」上，展开后可以逐个选中链接。
 *
 * @param text 完整的文字，其中的链接可以点击。
 * @param expanded 是否显示全文。
 * @param onExpandedChange 点「展开」时收到 `true`，点「收起」时收到 `false`。
 * @param expandLabel 收起时末尾显示的操作文字，例如「展开」。
 * @param collapseLabel 展开后末尾显示的操作文字，例如「收起」。
 * @param collapsedLines 收起时显示几行，至少为 1。
 * @param color 正文颜色。不指定时使用 [style] 或所在容器的颜色。
 * @param style 正文样式，操作文字的字号与它相同。
 */
@Composable
public fun MochiExpandableText(
    text: AnnotatedString,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    expandLabel: String,
    collapseLabel: String,
    modifier: Modifier = Modifier,
    collapsedLines: Int = 3,
    color: Color = Color.Unspecified,
    style: TextStyle = LocalTextStyle.current,
) {
    require(collapsedLines >= 1) { "collapsedLines must be at least 1" }
    val state = remember { ExpandableTextState(expanded) }
    val requester = remember { BringIntoViewRequester() }
    val measurer = rememberTextMeasurer()
    val reduce = mochiReduceMotion()
    val transition = MochiTransition.current
    val card = LocalListCardClip.current

    val textStyle = remember(style) { if (style.textMotion == null) style.copy(textMotion = TextMotion.Animated) else style }
    val labelStyle = remember(textStyle) {
        textStyle.copy(
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Unspecified,
            textDecoration = TextDecoration.None,
            textIndent = null,
        )
    }
    val textColor = if (color == Color.Unspecified && style.brush != null) {
        null
    } else {
        val resolved = color.takeOrElse { style.color.takeOrElse { LocalContentColor.current } }
        remember(resolved) { ColorProducer { resolved } }
    }
    val accent = MochiTheme.colorScheme.primary

    LaunchedEffect(expanded, reduce) {
        state.animate(expanded, reduce, transition.spatial, requester, card)
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale = animateFloatAsState(
        targetValue = if (pressed && !reduce) MochiPressDefaults.Scale else 1f,
        animationSpec = if (pressed) MochiMotionTokens.PressDown else MochiMotionTokens.PressRelease,
        label = "expandableTextPress",
    )
    val actionLabel = if (expanded) collapseLabel else expandLabel
    val previewOnly = LocalMochiPreviewOnly.current

    Layout(
        content = {
            BasicText(
                text = text,
                modifier = Modifier
                    .semantics {
                        if (state.plan != null) {
                            if (expanded) {
                                collapse(collapseLabel) {
                                    onExpandedChange(false)
                                    true
                                }
                            } else {
                                expand(expandLabel) {
                                    onExpandedChange(true)
                                    true
                                }
                            }
                        }
                    }
                    // 收起时后面的链接看不见，键盘焦点不能落到上面
                    .focusProperties { if (!expanded && state.hasHiddenLink(text)) canFocus = false }
                    .drawWithContent { drawExpandableBody(state.plan, state.progress.value) },
                style = textStyle,
                onTextLayout = state.onTextLayout,
                color = textColor,
            )
            // 「展开」和「收起」共用这一个点击区，切换后键盘焦点还在原来的控件上
            Box(
                Modifier
                    .mochiFocusRing(inset = LabelRingInset)
                    .focusProperties { canFocus = !previewOnly }
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        enabled = !previewOnly,
                        role = Role.Button,
                        onClick = { onExpandedChange(!expanded) },
                    )
                    .semantics { contentDescription = actionLabel },
            )
        },
        modifier = modifier
            .bringIntoViewRequester(requester)
            .drawWithContent {
                drawContent()
                state.plan?.let { drawExpandableLabels(it, state.progress.value, accent, pressScale.value) }
            },
        measurePolicy = ExpandableTextMeasurePolicy(
            state = state,
            measurer = measurer,
            text = text,
            textStyle = textStyle,
            labelStyle = labelStyle,
            expandLabel = expandLabel,
            collapseLabel = collapseLabel,
            collapsedLines = collapsedLines,
            expanded = expanded,
        ),
    )
}

/** 焦点框向外让出的距离，不压到文字。 */
private val LabelRingInset = (-4).dp
