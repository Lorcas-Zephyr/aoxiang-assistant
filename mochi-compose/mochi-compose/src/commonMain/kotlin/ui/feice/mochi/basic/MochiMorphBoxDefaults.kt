// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.shape.MochiExpressiveShapes
import ui.feice.mochi.shape.MochiPolygon
import ui.feice.mochi.theme.MochiTheme

/** [MochiMorphBox] 平时和选中时的颜色。 */
@Immutable
public class MochiMorphBoxColors(
    /** 平时的底色。 */
    public val containerColor: Color,
    /** 平时内容的颜色。 */
    public val contentColor: Color,
    /** 选中时的底色。 */
    public val selectedContainerColor: Color,
    /** 选中时内容的颜色。 */
    public val selectedContentColor: Color,
    /** 描边的颜色。 */
    public val borderColor: Color,
) {
    override fun equals(other: Any?): Boolean = other is MochiMorphBoxColors &&
        other.containerColor == containerColor &&
        other.contentColor == contentColor &&
        other.selectedContainerColor == selectedContainerColor &&
        other.selectedContentColor == selectedContentColor &&
        other.borderColor == borderColor

    override fun hashCode(): Int {
        var h = containerColor.hashCode()
        h = h * 31 + contentColor.hashCode()
        h = h * 31 + selectedContainerColor.hashCode()
        h = h * 31 + selectedContentColor.hashCode()
        return h * 31 + borderColor.hashCode()
    }
}

/**
 * [MochiMorphBox] 的默认尺寸、三态形状与配色工厂。
 */
public object MochiMorphBoxDefaults {
    /** 容器的默认边长。 */
    public val Size: Dp = 56.dp

    /** 三态交互模式下的默认常态形状 */
    public val RestShape: MochiPolygon
        get() = MochiExpressiveShapes.Circle

    /** 三态交互模式下的默认按压形状 */
    public val PressedShape: MochiPolygon
        get() = MochiExpressiveShapes.Cookie4Sided

    /** 三态交互模式下的默认选中形状 */
    public val SelectedShape: MochiPolygon
        get() = MochiExpressiveShapes.Square

    /** 创建变形容器的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        containerColor: Color = MochiTheme.colorScheme.secondaryContainer,
        contentColor: Color = MochiTheme.colorScheme.onSecondaryContainer,
        selectedContainerColor: Color = MochiTheme.colorScheme.primary,
        selectedContentColor: Color = MochiTheme.colorScheme.onPrimary,
        borderColor: Color = Color.Transparent,
    ): MochiMorphBoxColors = remember(
        containerColor,
        contentColor,
        selectedContainerColor,
        selectedContentColor,
        borderColor,
    ) {
        MochiMorphBoxColors(
            containerColor = containerColor,
            contentColor = contentColor,
            selectedContainerColor = selectedContainerColor,
            selectedContentColor = selectedContentColor,
            borderColor = borderColor,
        )
    }
}
