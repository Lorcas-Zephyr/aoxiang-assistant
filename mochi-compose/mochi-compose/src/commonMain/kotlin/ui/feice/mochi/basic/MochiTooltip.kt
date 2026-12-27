// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.BasicTooltipBox
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberBasicTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.theme.MochiTheme

/**
 * 长按或鼠标悬停时显示一句说明，适合只有图标的按钮。点击仍由 [content] 里的控件处理。
 * 说明里需要按钮，或需要由代码控制显示时，用 [MochiTipPopover]。
 *
 * 说明文字不能代替无障碍名称，图标按钮仍需设置 `contentDescription`。
 *
 * @param text 说明文字，保持在一句以内。
 * @param enabled 是否显示说明，不影响 [content] 的点击。
 * @param content 被说明的控件。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
public fun MochiTooltip(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: MochiTooltipColors = MochiTooltipDefaults.colors(),
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val position = remember(density) {
        with(density) {
            TooltipPosition(MochiTooltipDefaults.Gap.roundToPx(), MochiTooltipDefaults.WindowMargin.roundToPx())
        }
    }
    val state = rememberBasicTooltipState(isPersistent = false)
    val active = enabled && text.isNotBlank()
    if (!active && state.isVisible) SideEffect { state.dismiss() }

    BasicTooltipBox(
        positionProvider = position,
        modifier = modifier,
        state = state,
        focusable = false,
        enableUserInput = active,
        tooltip = {
            MochiBlurText(
                text = text,
                modifier = Modifier
                    .widthIn(max = MochiTooltipDefaults.MaxWidth)
                    .background(colors.container, MochiTheme.shapes.medium)
                    .padding(MochiTooltipDefaults.HorizontalPadding, MochiTooltipDefaults.VerticalPadding),
                color = colors.content,
                style = MochiTheme.textStyles.footnote,
            )
        },
        content = content,
    )
}

internal class TooltipPosition(private val gap: Int, private val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val x = anchorBounds.center.x - popupContentSize.width / 2
        val above = anchorBounds.top - gap - popupContentSize.height
        val below = anchorBounds.bottom + gap
        val spaceBelow = windowSize.height - below - popupContentSize.height
        val y = if (above >= margin || above >= spaceBelow) above else below
        return IntOffset(
            clamp(x, windowSize.width - popupContentSize.width),
            clamp(y, windowSize.height - popupContentSize.height),
        )
    }

    // 窗口过窄时先压缩边距，保留完整文字。
    private fun clamp(value: Int, available: Int): Int {
        if (available <= 0) return 0
        val inset = minOf(margin, available / 2)
        return value.coerceIn(inset, available - inset)
    }
}
