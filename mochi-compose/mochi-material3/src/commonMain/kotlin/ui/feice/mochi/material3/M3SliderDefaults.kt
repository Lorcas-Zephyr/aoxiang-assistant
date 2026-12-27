// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

/**
 * [M3Slider] 与 [M3RangeSlider] 在启用与禁用下的配色。通常用 [M3SliderDefaults.colors] 创建，只改需要的几项。
 *
 * @property activeTrack 激活段轨道（起点到手柄，范围滑块为两手柄之间）的颜色。
 * @property inactiveTrack 未激活段轨道的颜色。
 * @property handle 手柄的颜色。
 * @property activeStopIndicator 激活段上停点与步进刻度的颜色。
 * @property inactiveStopIndicator 未激活段上停点与步进刻度的颜色。
 * @property valueIndicatorContainer 拖动时值气泡的底色。
 * @property valueIndicatorContent 值气泡内文字的颜色。
 * @property disabledActiveTrack 禁用后激活段轨道的颜色。
 * @property disabledInactiveTrack 禁用后未激活段轨道的颜色。
 * @property disabledHandle 禁用后手柄的颜色。
 * @property disabledActiveStopIndicator 禁用后激活段上停点与刻度的颜色。
 * @property disabledInactiveStopIndicator 禁用后未激活段上停点与刻度的颜色。
 */
@Immutable
public data class M3SliderColors(
    val activeTrack: Color,
    val inactiveTrack: Color,
    val handle: Color,
    val activeStopIndicator: Color,
    val inactiveStopIndicator: Color,
    val valueIndicatorContainer: Color,
    val valueIndicatorContent: Color,
    val disabledActiveTrack: Color,
    val disabledInactiveTrack: Color,
    val disabledHandle: Color,
    val disabledActiveStopIndicator: Color,
    val disabledInactiveStopIndicator: Color,
) {
    internal fun track(enabled: Boolean, active: Boolean): Color = when {
        !enabled -> if (active) disabledActiveTrack else disabledInactiveTrack
        active -> activeTrack
        else -> inactiveTrack
    }

    internal fun handle(enabled: Boolean): Color = if (enabled) handle else disabledHandle

    internal fun stopIndicator(enabled: Boolean, active: Boolean): Color = when {
        !enabled -> if (active) disabledActiveStopIndicator else disabledInactiveStopIndicator
        active -> activeStopIndicator
        else -> inactiveStopIndicator
    }
}

/** [M3Slider] 与 [M3RangeSlider] 的尺寸与默认配色。 */
public object M3SliderDefaults {
    /** 轨道高度。 */
    public val TrackHeight: Dp = 16.dp

    /** 手柄宽度，按住时收窄到 [PressedHandleWidth]。 */
    public val HandleWidth: Dp = 4.dp

    /** 按住时的手柄宽度。 */
    public val PressedHandleWidth: Dp = 2.dp

    /** 手柄高度。 */
    public val HandleHeight: Dp = 44.dp

    /** 手柄与两侧轨道段之间的间隙（每侧）。 */
    public val HandleGap: Dp = 6.dp

    /** 轨道段朝向手柄间隙一侧的内圆角半径，外端为全圆角。 */
    public val TrackInsideCornerRadius: Dp = 2.dp

    /** 轨道两端停点与步进刻度圆点的直径。 */
    public val StopIndicatorSize: Dp = 4.dp

    /** 值气泡底边与手柄顶边之间的距离。 */
    public val ValueIndicatorBottomSpace: Dp = 12.dp

    /** 值气泡的圆角半径，以 G2 连续曲线绘制。 */
    public val ValueIndicatorCornerRadius: Dp = 4.dp

    /** 值气泡文字的水平内边距。 */
    public val ValueIndicatorHorizontalPadding: Dp = 8.dp

    /** 值气泡的垂直内边距。 */
    public val ValueIndicatorVerticalPadding: Dp = 4.dp

    /**
     * 创建滑块配色。没有传入的颜色取自当前主题的 M3 同名角色，禁用色按 M3 透明度规则合成。
     *
     * @param activeTrack 激活段轨道的颜色。
     * @param inactiveTrack 未激活段轨道的颜色。
     * @param handle 手柄的颜色。
     * @param activeStopIndicator 激活段上停点与步进刻度的颜色。
     * @param inactiveStopIndicator 未激活段上停点与步进刻度的颜色。
     * @param valueIndicatorContainer 拖动时值气泡的底色。
     * @param valueIndicatorContent 值气泡内文字的颜色。
     * @param disabledActiveTrack 禁用后激活段轨道的颜色。
     * @param disabledInactiveTrack 禁用后未激活段轨道的颜色。
     * @param disabledHandle 禁用后手柄的颜色。
     * @param disabledActiveStopIndicator 禁用后激活段上停点与刻度的颜色。
     * @param disabledInactiveStopIndicator 禁用后未激活段上停点与刻度的颜色。
     */
    @Composable
    public fun colors(
        activeTrack: Color = MochiTheme.colorScheme.primary,
        inactiveTrack: Color = MochiTheme.colorScheme.secondaryContainer,
        handle: Color = MochiTheme.colorScheme.primary,
        // 停点与所在轨道形成对比：激活侧取未激活轨道色，未激活侧取激活轨道色
        activeStopIndicator: Color = MochiTheme.colorScheme.secondaryContainer,
        inactiveStopIndicator: Color = MochiTheme.colorScheme.primary,
        valueIndicatorContainer: Color = MochiTheme.colorScheme.inverseSurface,
        valueIndicatorContent: Color = MochiTheme.colorScheme.inverseOnSurface,
        disabledActiveTrack: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        disabledInactiveTrack: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.12f).compositeOver(MochiTheme.colorScheme.surface),
        disabledHandle: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f).compositeOver(MochiTheme.colorScheme.surface),
        disabledActiveStopIndicator: Color = MochiTheme.colorScheme.onSurface.copy(
            alpha = 0.12f,
        ).compositeOver(MochiTheme.colorScheme.surface),
        disabledInactiveStopIndicator: Color = MochiTheme.colorScheme.onSurface.copy(
            alpha = 0.38f,
        ).compositeOver(MochiTheme.colorScheme.surface),
    ): M3SliderColors = remember(
        activeTrack,
        inactiveTrack,
        handle,
        activeStopIndicator,
        inactiveStopIndicator,
        valueIndicatorContainer,
        valueIndicatorContent,
        disabledActiveTrack,
        disabledInactiveTrack,
        disabledHandle,
        disabledActiveStopIndicator,
        disabledInactiveStopIndicator,
    ) {
        M3SliderColors(
            activeTrack,
            inactiveTrack,
            handle,
            activeStopIndicator,
            inactiveStopIndicator,
            valueIndicatorContainer,
            valueIndicatorContent,
            disabledActiveTrack,
            disabledInactiveTrack,
            disabledHandle,
            disabledActiveStopIndicator,
            disabledInactiveStopIndicator,
        )
    }
}
