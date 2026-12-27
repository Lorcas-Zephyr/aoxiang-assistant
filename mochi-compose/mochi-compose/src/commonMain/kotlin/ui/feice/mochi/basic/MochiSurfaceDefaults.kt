// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import ui.feice.mochi.basic.parts.MinTouchTarget
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme

/** [MochiSurface] 的形状、配色和可点击区域下限。 */
public object MochiSurfaceDefaults {
    /** 可点击容器的最小宽度和高度，受父布局约束。 */
    public val MinSize: Dp = MinTouchTarget

    /** [MochiSurface] 的默认形状，取主题的大号圆角。 */
    @Composable
    @ReadOnlyComposable
    public fun shape(): Shape = MochiTheme.shapes.large

    /** [MochiSurface] 的默认底色，取主题的表面色。 */
    @Composable
    @ReadOnlyComposable
    public fun color(): Color = MochiTheme.colorScheme.surface

    /**
     * 根据底色选择合适的文字颜色。
     *
     * @param color 容器底色。不是主题里的颜色时，返回外层正在使用的文字颜色。
     */
    @Composable
    @ReadOnlyComposable
    public fun contentColor(color: Color): Color = with(MochiTheme.colorScheme) {
        when (color) {
            primary -> onPrimary

            primaryContainer -> onPrimaryContainer

            secondary -> onSecondary

            secondaryContainer -> onSecondaryContainer

            tertiary -> onTertiary

            tertiaryContainer -> onTertiaryContainer

            error -> onError

            errorContainer -> onErrorContainer

            inverseSurface -> inverseOnSurface

            surfaceVariant -> onSurfaceVariant

            surface, surfaceBright, surfaceDim, surfaceContainerLowest, surfaceContainerLow,
            surfaceContainer, surfaceContainerHigh, surfaceContainerHighest,
            -> onSurface

            background -> onBackground

            else -> LocalContentColor.current
        }
    }
}

/** [MochiHorizontalDivider] 和 [MochiVerticalDivider] 共用的默认值。 */
public object MochiDividerDefaults {
    /** 分隔线的默认粗细，一个像素。 */
    public val Thickness: Dp = Dp.Hairline

    /** 分隔线的默认颜色，与列表里的分隔线相同。 */
    @Composable
    public fun color(): Color = MochiListDefaults.colors().divider
}
