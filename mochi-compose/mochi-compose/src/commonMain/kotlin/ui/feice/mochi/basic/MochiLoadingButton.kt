// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.basic.parts.mochiPointerInput
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle

/**
 * 带加载状态的文字按钮，适合点击后要等一会儿才有结果的操作，例如登录、发送验证码。
 * 立即完成的操作用 [MochiButton]，需要显示下载进度时用 [MochiDownloadButton]。
 *
 * [loading] 由调用方保存：在 [onClick] 里立刻设为 `true`，完成或失败后设回 `false`。
 * 加载时按钮保持原来的颜色和宽度，点击没有反应，读屏会念出正在进行。
 * 很快完成时不显示转圈。转圈一旦显示会至少停留约半秒，收起后才能再次点击。
 *
 * ```kotlin
 * var sending by remember { mutableStateOf(false) }
 * val scope = rememberCoroutineScope()
 * MochiLoadingButton(
 *     onClick = {
 *         sending = true
 *         scope.launch {
 *             try { sendCode() } finally { sending = false }
 *         }
 *     },
 *     text = "获取验证码",
 *     loading = sending,
 *     loadingText = "正在发送",
 * )
 * ```
 *
 * @param onClick 点击时调用。加载时不会调用。
 * @param text 按钮上的文字，也是读屏念出的名称。变化时使用模糊过渡。
 * @param loading 是否正在加载。
 * @param enabled 是否可以点击，为 `false` 时按钮变灰。不需要把 [loading] 算进来，否则加载时也会变灰。
 * @param loadingText 加载时显示在转圈旁边的文字。传 `null` 时只显示转圈。
 *   比 [text] 长时，按钮始终按它的宽度留出位置。加载期间和刚完成时请保持不变，不要随 [loading] 改成 `null`。
 * @param style 决定按钮的强调程度和默认配色。
 * @param colors 默认按 [style] 取主题颜色。转圈与文字同色。
 * @param minHeight 最小高度。内容更高时按钮随之变高。
 */
@Composable
public fun MochiLoadingButton(
    onClick: () -> Unit,
    text: String,
    loading: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loadingText: String? = null,
    style: MochiButtonStyle = MochiButtonStyle.Filled,
    colors: MochiButtonColors = MochiButtonDefaults.colors(style),
    minHeight: Dp = MochiButtonDefaults.Height,
) {
    val indicatorShown = rememberIndicatorShown(loading)
    // 转圈还没收起时也不能点，看到的和能做的保持一致
    val busy = loading || indicatorShown
    MochiButton(
        onClick = if (busy) IgnoreClick else onClick,
        // 不用 enabled = false 拦截：那样会换成禁用配色，键盘焦点也会丢
        modifier = modifier
            .semantics(mergeDescendants = true) {
                if (busy) {
                    disabled()
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                    if (loadingText != null) stateDescription = loadingText
                }
            }
            .onPreviewKeyEvent { busy && it.isActivationDown() }
            .mochiPointerInput(busy) {
                if (!busy) return@mochiPointerInput
                awaitPointerEventScope {
                    while (true) {
                        // 只吃掉按下，按钮就不会有按压反馈；移动不吃，仍然可以从按钮上开始滚动页面
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { if (it.changedToDown()) it.consume() }
                    }
                }
            },
        enabled = enabled,
        style = style,
        colors = colors,
        minHeight = minHeight,
    ) {
        LoadingButtonContent(text, indicatorShown, loadingText)
    }
}

@Composable
private fun LoadingButtonContent(text: String, showIndicator: Boolean, loadingText: String?) {
    val indicatorSize = indicatorSize()
    Layout(
        content = {
            // 两种状态都占位但不绘制，按钮取较大的一个，切换时宽高不变
            Box(Modifier.drawWithContent {}) {
                MochiBlurText(text)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (loadingText == null) {
                        Spacer(Modifier.size(indicatorSize))
                    } else {
                        Spacer(Modifier.size(width = indicatorSize + IndicatorGap, height = indicatorSize))
                        MochiBlurText(loadingText)
                    }
                }
            }
            Box(contentAlignment = Alignment.Center) {
                if (loadingText == null) {
                    MochiBlurCrossfade(showIndicator) { if (it) Indicator(indicatorSize) else MochiBlurText(text) }
                } else {
                    // 转圈撑开位置把文字推过去，文字只在原地换字
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MochiRoomVisibility(showIndicator) {
                            Indicator(indicatorSize, Modifier.padding(end = IndicatorGap))
                        }
                        MochiBlurText(if (showIndicator) loadingText else text)
                    }
                }
            }
        },
        // 过渡途中新旧内容同时存在，读屏只取这一份名称
        modifier = Modifier.clearAndSetSemantics { this.text = AnnotatedString(text) },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val reserved = measurables[0].measure(loose)
        // 过渡途中可能比两端都宽几像素，只画出去，不撑大按钮
        val visible = measurables[1].measure(loose)
        val width = constraints.constrainWidth(reserved.width)
        val height = constraints.constrainHeight(reserved.height)
        layout(width, height) {
            reserved.place(0, 0)
            visible.place((width - visible.width) / 2, (height - visible.height) / 2)
        }
    }
}

@Composable
private fun Indicator(size: Dp, modifier: Modifier = Modifier) {
    MochiActivityIndicator(modifier, size = size, color = LocalContentColor.current)
}

/** 辐条四周有空隙，和文字一样高会显小，所以比字号略大；字号变大时一起变大 */
@Composable
private fun indicatorSize(): Dp {
    val fontSize = LocalTextStyle.current.fontSize
    if (!fontSize.isSp) return DefaultIndicatorSize
    return with(LocalDensity.current) { (fontSize.toPx() * IndicatorScale).roundToInt().toDp() }
}

/**
 * 转圈此刻是否显示。很快完成的操作不显示转圈，显示后至少停留一小段时间，避免一闪而过。
 * 按帧计时而不是用动画，关闭系统动画时仍然有效。
 */
@Composable
private fun rememberIndicatorShown(loading: Boolean): Boolean {
    var shown by remember { mutableStateOf(loading) }
    val shownAt = remember { longArrayOf(0L) }
    LaunchedEffect(loading) {
        if (loading == shown) return@LaunchedEffect
        val from = if (loading) withFrameNanos { it } else shownAt[0]
        val wait = if (loading) ShowDelayNanos else MinShownNanos
        var now = withFrameNanos { it }
        while (now - from < wait) now = withFrameNanos { it }
        if (loading) shownAt[0] = now
        shown = loading
    }
    return shown
}

private fun KeyEvent.isActivationDown(): Boolean = type == KeyEventType.KeyDown &&
    !isCtrlPressed &&
    !isAltPressed &&
    !isMetaPressed &&
    (key == Key.Enter || key == Key.NumPadEnter || key == Key.Spacebar || key == Key.DirectionCenter)

private val IgnoreClick: () -> Unit = {}

private const val IndicatorScale = 1.125f

private val DefaultIndicatorSize = 18.dp

private val IndicatorGap = 8.dp

private const val ShowDelayNanos = 150_000_000L

private const val MinShownNanos = 500_000_000L
