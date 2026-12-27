// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

/**
 * [M3Checkbox] 与 [M3TriStateCheckbox] 在启用与禁用、各选中状态下的配色。
 * 通常用 [M3CheckboxDefaults.colors] 创建，只改需要的几项。
 *
 * @property checkedBox 选中或部分选中时盒子的颜色。
 * @property uncheckedBox 未选中时盒子的颜色，默认透明。
 * @property disabledCheckedBox 禁用且选中时盒子的颜色。
 * @property disabledUncheckedBox 禁用且未选中时盒子的颜色，默认透明。
 * @property disabledIndeterminateBox 禁用且部分选中时盒子的颜色。
 * @property checkedBorder 选中或部分选中时描边的颜色。
 * @property uncheckedBorder 未选中时描边的颜色。
 * @property disabledBorder 禁用且选中时描边的颜色。
 * @property disabledUncheckedBorder 禁用且未选中时描边的颜色。
 * @property disabledIndeterminateBorder 禁用且部分选中时描边的颜色。
 * @property checkedCheck 选中时对勾与横线的颜色。
 * @property uncheckedCheck 未选中时对勾的颜色，默认透明。
 * @property disabledCheck 禁用后对勾与横线的颜色。
 */
@Immutable
public data class M3CheckboxColors(
    val checkedBox: Color,
    val uncheckedBox: Color,
    val disabledCheckedBox: Color,
    val disabledUncheckedBox: Color,
    val disabledIndeterminateBox: Color,
    val checkedBorder: Color,
    val uncheckedBorder: Color,
    val disabledBorder: Color,
    val disabledUncheckedBorder: Color,
    val disabledIndeterminateBorder: Color,
    val checkedCheck: Color,
    val uncheckedCheck: Color,
    val disabledCheck: Color,
) {
    internal fun box(enabled: Boolean, state: ToggleableState): Color = when {
        !enabled -> when (state) {
            ToggleableState.On -> disabledCheckedBox
            ToggleableState.Indeterminate -> disabledIndeterminateBox
            ToggleableState.Off -> disabledUncheckedBox
        }

        state == ToggleableState.Off -> uncheckedBox

        else -> checkedBox
    }

    internal fun border(enabled: Boolean, state: ToggleableState): Color = when {
        !enabled -> when (state) {
            ToggleableState.On -> disabledBorder
            ToggleableState.Indeterminate -> disabledIndeterminateBorder
            ToggleableState.Off -> disabledUncheckedBorder
        }

        state == ToggleableState.Off -> uncheckedBorder

        else -> checkedBorder
    }

    internal fun check(enabled: Boolean, state: ToggleableState): Color = when {
        !enabled -> disabledCheck
        state == ToggleableState.Off -> uncheckedCheck
        else -> checkedCheck
    }
}

/** [M3Checkbox] 与 [M3TriStateCheckbox] 的尺寸与默认配色。 */
public object M3CheckboxDefaults {
    /** 盒子的边长。 */
    public val Size: Dp = 18.dp

    /** 盒子的圆角半径，以 G2 连续曲线绘制。 */
    public val CornerRadius: Dp = 2.dp

    /** 描边与对勾的线宽。 */
    public val StrokeWidth: Dp = 2.dp

    /** 独立操作时预留的最小触控区域。 */
    public val TouchSize: Dp = 44.dp

    /**
     * 创建勾选框配色。没有传入的颜色取自当前主题的 M3 同名角色，禁用色按 M3 透明度规则推导。
     *
     * @param checkedBox 选中或部分选中时盒子的颜色。
     * @param uncheckedBox 未选中时盒子的颜色。
     * @param disabledCheckedBox 禁用且选中时盒子的颜色。
     * @param disabledUncheckedBox 禁用且未选中时盒子的颜色。
     * @param disabledIndeterminateBox 禁用且部分选中时盒子的颜色。
     * @param checkedBorder 选中或部分选中时描边的颜色。
     * @param uncheckedBorder 未选中时描边的颜色。
     * @param disabledBorder 禁用且选中时描边的颜色。
     * @param disabledUncheckedBorder 禁用且未选中时描边的颜色。
     * @param disabledIndeterminateBorder 禁用且部分选中时描边的颜色。
     * @param checkedCheck 选中时对勾与横线的颜色。
     * @param uncheckedCheck 未选中时对勾的颜色。
     * @param disabledCheck 禁用后对勾与横线的颜色。
     */
    @Composable
    public fun colors(
        checkedBox: Color = MochiTheme.colorScheme.primary,
        uncheckedBox: Color = Color.Transparent,
        disabledCheckedBox: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledUncheckedBox: Color = Color.Transparent,
        disabledIndeterminateBox: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        checkedBorder: Color = MochiTheme.colorScheme.primary,
        uncheckedBorder: Color = MochiTheme.colorScheme.onSurfaceVariant,
        disabledBorder: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledUncheckedBorder: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        disabledIndeterminateBorder: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.38f),
        checkedCheck: Color = MochiTheme.colorScheme.onPrimary,
        uncheckedCheck: Color = Color.Transparent,
        disabledCheck: Color = MochiTheme.colorScheme.surface,
    ): M3CheckboxColors = remember(
        checkedBox,
        uncheckedBox,
        disabledCheckedBox,
        disabledUncheckedBox,
        disabledIndeterminateBox,
        checkedBorder,
        uncheckedBorder,
        disabledBorder,
        disabledUncheckedBorder,
        disabledIndeterminateBorder,
        checkedCheck,
        uncheckedCheck,
        disabledCheck,
    ) {
        M3CheckboxColors(
            checkedBox,
            uncheckedBox,
            disabledCheckedBox,
            disabledUncheckedBox,
            disabledIndeterminateBox,
            checkedBorder,
            uncheckedBorder,
            disabledBorder,
            disabledUncheckedBorder,
            disabledIndeterminateBorder,
            checkedCheck,
            uncheckedCheck,
            disabledCheck,
        )
    }
}
