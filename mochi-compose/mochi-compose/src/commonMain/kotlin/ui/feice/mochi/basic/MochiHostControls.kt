// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 由宿主主题在局部提供控件实现。

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

/**
 * 让 Mochi 使用其他主题的按钮等控件，用于制作主题适配。Material 3 应用直接使用 `mochi-material3` 模块。
 *
 * 颜色和内边距为 `null` 时，应使用原控件的默认值。显示按钮内容时，需要把原主题的文字颜色和样式传给 Mochi。
 */
public interface MochiHostControls {
    /**
     * 绘制普通按钮。
     *
     * @param onClick 点击时调用。
     * @param style 调用方选择的按钮样式。
     * @param cornerRadius 圆角半径。`null` 表示使用自己的默认形状。
     * @param contentPadding 内容边距。`null` 表示使用自己的默认值。
     * @param colors 调用方指定的颜色。`null` 表示使用自己的默认配色。
     * @param content 按钮内容，应提供合适的文字样式和颜色。
     */
    @Composable
    public fun Button(
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        style: MochiButtonStyle,
        colors: MochiButtonColors?,
        cornerRadius: Dp?,
        contentPadding: PaddingValues?,
        content: @Composable RowScope.() -> Unit,
    )

    /**
     * 绘制图标按钮。
     *
     * @param onClick 点击时调用。
     * @param style 调用方选择的按钮样式。
     * @param cornerRadius 圆角半径。`null` 表示使用自己的默认形状。
     * @param colors 调用方指定的颜色。`null` 表示使用自己的默认配色。
     * @param content 按钮图标。
     */
    @Composable
    public fun IconButton(
        onClick: () -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        style: MochiButtonStyle,
        colors: MochiButtonColors?,
        cornerRadius: Dp?,
        content: @Composable () -> Unit,
    )

    /**
     * 绘制开关。
     *
     * @param checked 当前是否打开。
     * @param onCheckedChange 切换时调用。为 `null` 时只显示状态，不处理点击。
     * @param colors 调用方指定的颜色。`null` 表示使用自己的默认配色。
     */
    @Composable
    public fun Switch(
        checked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier,
        enabled: Boolean,
        colors: MochiSwitchColors?,
    )

    /**
     * 绘制滑块。
     *
     * @param value 当前值。
     * @param onValueChange 拖动时持续调用。
     * @param valueRange 数值范围。
     * @param steps 两端之间的停顿点数量。`0` 表示可以停在任意位置。
     * @param onValueChangeFinished 手指松开后调用。
     * @param colors 调用方指定的颜色。`null` 表示使用自己的默认配色。
     */
    @Composable
    public fun Slider(
        value: Float,
        onValueChange: (Float) -> Unit,
        modifier: Modifier,
        enabled: Boolean,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        onValueChangeFinished: (() -> Unit)?,
        colors: MochiSliderColors?,
    )
}

internal val LocalMochiHostControls = staticCompositionLocalOf<MochiHostControls?> { null }
