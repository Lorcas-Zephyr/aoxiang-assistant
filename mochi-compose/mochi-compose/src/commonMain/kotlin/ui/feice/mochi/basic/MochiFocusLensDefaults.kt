// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * [MochiFocusLens] 的颜色。
 *
 * @property lensBackgroundColor 镜头里内容的底色，避免透明内容透出后面的画面。
 * @property innerRimColor 镜头内侧边缘的颜色。
 * @property outerRimColor 镜头外侧边缘的颜色。
 * @property scrimColor 镜头以外区域叠加的颜色。
 * @property fallbackScrimColor 设备不支持模糊时，镜头以外区域叠加的颜色。
 */
@Immutable
public data class MochiFocusLensColors(
    /** 放大镜的底色，内容有透明部分时可以看到。 */
    public val lensBackgroundColor: Color,
    /** 放大镜内圈边缘的颜色。 */
    public val innerRimColor: Color,
    /** 放大镜外圈边缘的颜色。 */
    public val outerRimColor: Color,
    /** 周围内容上遮罩的颜色。 */
    public val scrimColor: Color,
    /** 设备不支持模糊时，周围内容上遮罩的颜色。 */
    public val fallbackScrimColor: Color,
)

/** 光学散焦放大镜与焦点镜头默认参数。 */
public object MochiFocusLensDefaults {
    /** 默认镜头视窗尺寸。 */
    public val LensSize: DpSize = DpSize(136.dp, 136.dp)

    /** 默认镜头圆角半径（半边长即为正圆）。 */
    public val CornerRadius: Dp = 68.dp

    /** 默认放大倍数。 */
    public const val Magnification: Float = 1.65f

    /** 镜头外圈散焦模糊半径。 */
    public val BackdropBlur: Dp = 10.dp

    /** 按住激活模式下镜头中心相对指尖向上的避让距离。 */
    public val FingerOffset: Dp = 52.dp

    /** 创建放大镜的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        lensBackgroundColor: Color = MochiDefaults.solidGroupedContainer(),
        innerRimColor: Color = Color.White.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.42f else 0.85f),
        outerRimColor: Color = if (MochiTheme.colorScheme.isDark) {
            Color.White.copy(alpha = 0.18f)
        } else {
            Color.Black.copy(alpha = 0.12f)
        },
        scrimColor: Color = if (MochiTheme.colorScheme.isDark) {
            Color.Black.copy(alpha = 0.24f)
        } else {
            MochiTheme.colorScheme.surface.copy(alpha = 0.12f)
        },
        fallbackScrimColor: Color = if (MochiTheme.colorScheme.isDark) {
            Color.Black.copy(alpha = 0.50f)
        } else {
            Color.Black.copy(alpha = 0.28f)
        },
    ): MochiFocusLensColors = remember(lensBackgroundColor, innerRimColor, outerRimColor, scrimColor, fallbackScrimColor) {
        MochiFocusLensColors(lensBackgroundColor, innerRimColor, outerRimColor, scrimColor, fallbackScrimColor)
    }
}
