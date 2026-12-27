// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * [MochiKeypad] 的颜色。
 *
 * @property container 按键底色。设置了 [MochiKeypadVibrancy] 时不使用。
 * @property pressedContainer 按下时的底色。
 * @property content 数字的颜色。
 * @property secondaryContent 数字下方字母的颜色。
 */
@Immutable
public data class MochiKeypadColors(
    /** 按键圆底 */
    val container: Color,
    /** 按下时的圆底（不是叠加层，按下时整个圆换成这个颜色） */
    val pressedContainer: Color,
    /** 数字 */
    val content: Color,
    /** 数字下面的字母小字（ABC、DEF…）和 0 下面的「+」 */
    val secondaryContent: Color,
)

/**
 * 让键盘按键透出背后内容的颜色，适合放在壁纸或照片上。键盘本身不能放在 [backdrop] 里面。
 *
 * @property backdrop 背后的内容。
 * @property matrix 4×5 颜色矩阵，按行排列共 20 个数，用来调整透出的颜色。可以使用 `mochi-ios` 模块的 `IosVibrancy.fill`。
 * @property blur 背后内容的模糊程度。
 */
@Stable
public data class MochiKeypadVibrancy(val backdrop: MochiBackdrop, val matrix: List<Float>, val blur: Dp = 0.dp)

/** [MochiKeypad] 的尺寸、动效时长与配色默认值。 */
public object MochiKeypadDefaults {
    /** 按键的默认直径。 */
    public val KeySize: Dp = 78.dp

    /** 同一行按键之间的默认距离。 */
    public val HorizontalSpacing: Dp = 26.dp

    /** 两行按键之间的默认距离。 */
    public val VerticalSpacing: Dp = 16.dp

    /** 可用宽度不够时按键跟着缩小，但不小于它（可点区域不低于 44dp 的同时留出余量）；字号不缩 */
    public val MinKeySize: Dp = 56.dp

    /** 松手后按键底色恢复所需的时长，单位为毫秒。 */
    public const val ReleaseFadeMillis: Int = 420

    /** 数字下方的字母，下标是数字；1 和 0 没有字母（0 可以显示「+」） */
    public val Letters: ImmutableList<String> = persistentListOf(
        "",
        "",
        "ABC",
        "DEF",
        "GHI",
        "JKL",
        "MNO",
        "PQRS",
        "TUV",
        "WXYZ",
    )

    /** 创建普通页面上使用的键盘配色。放在壁纸或照片上时用 [wallpaperColors]。 */
    @Composable
    public fun colors(
        container: Color = MochiDefaults.fill(),
        pressedContainer: Color = MochiTheme.colorScheme.onSurface.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.45f else 0.28f),
        content: Color = MochiTheme.colorScheme.onSurface,
        secondaryContent: Color = MochiTheme.colorScheme.onSurface,
    ): MochiKeypadColors = remember(container, pressedContainer, content, secondaryContent) {
        MochiKeypadColors(container, pressedContainer, content, secondaryContent)
    }

    /** 创建放在壁纸、照片或深色背景上的键盘配色：半透明白色按键和白色数字。 */
    @Composable
    public fun wallpaperColors(
        container: Color = Color.White.copy(alpha = 0.2f),
        pressedContainer: Color = Color.White.copy(alpha = 0.62f),
        content: Color = Color.White,
        secondaryContent: Color = Color.White,
    ): MochiKeypadColors = remember(container, pressedContainer, content, secondaryContent) {
        MochiKeypadColors(container, pressedContainer, content, secondaryContent)
    }
}
