// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.chart

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlinx.collections.immutable.ImmutableList

/**
 * 图表里的一个数据点：横轴类别 [label] + 数值 [value]。
 *
 * @param label 类别名，横轴标签、选择气泡和无障碍描述都用它
 * @param value 数值；NaN 按 0 处理
 * @param color 只给这一个点换颜色（柱状图的某根柱子、环形图的某个扇区），[Color.Unspecified] = 跟系列或调色板
 */
@Immutable
public data class MochiChartPoint(val label: String, val value: Float, val color: Color = Color.Unspecified)

/**
 * 图表里的一组数据。显示多组时，按顺序对应，横轴标签取自第一组。
 *
 * @property name 名称，显示在选中数据的气泡里，也用于读屏。
 * @property points 数据，按横轴顺序排列。
 * @property color 颜色。不指定时按顺序使用 [MochiChartColors.palette]。
 */
@Immutable
public data class MochiChartSeries(val name: String, val points: ImmutableList<MochiChartPoint>, val color: Color = Color.Unspecified)

/** 多个系列的柱子怎么摆（对应 Swift Charts 的 `position(by:)` 与默认堆叠） */
public enum class MochiBarArrangement {
    /** 同一类别的柱子并排显示，适合比较各组大小。 */
    Grouped,

    /** 同一类别的柱子叠在一起，适合查看总量。 */
    Stacked,
}
