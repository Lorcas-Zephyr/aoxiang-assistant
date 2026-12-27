// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.chart

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat
import kotlin.math.abs
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHapticProfile

/**
 * 图表的颜色。
 *
 * @property grid 刻度线的颜色。
 * @property axisLabel 坐标文字的颜色。
 * @property rule 选中数据时竖线的颜色。
 * @property annotationContainer 数值气泡的底色。
 * @property annotationLabel 气泡里标签的颜色。
 * @property annotationValue 气泡里数值的颜色。
 * @property palette 数据依次使用的颜色。
 */
@Immutable
public data class MochiChartColors(
    /** 水平网格线 */
    val grid: Color,
    /** 坐标轴标签 */
    val axisLabel: Color,
    /** 选择时的竖向规则线 */
    val rule: Color,
    /** 选择气泡的底色 */
    val annotationContainer: Color,
    /** 选择气泡里的类别名 */
    val annotationLabel: Color,
    /** 选择气泡里的数值 */
    val annotationValue: Color,
    /** 系列 / 扇区没指定颜色时按顺序取用；单系列默认取第一个（primary） */
    val palette: ImmutableList<Color>,
)

/**
 * 图表的交互与动画。
 *
 * @param selectable 长按或横向拖动选择最近的数据点（Swift Charts 的 chartXSelection / chartAngleSelection）
 * @param keepSelection 松手后保留选择；此时轻点另一个点直接选中，轻点已选中的点取消
 * @param dimAlpha 有选择时其他数据项淡到多少
 * @param animate 首次出现时柱子长出 / 折线描出 / 扇区扫开；关掉后直接出现（数据变化仍然过渡）
 * @param annotationAboveChart 选择气泡放到绘图区上方（盖住图表上面的标题行，像「健康」App）；false = 贴在图表内顶部
 */
@Immutable
public data class MochiChartBehavior(
    val selectable: Boolean = true,
    val keepSelection: Boolean = false,
    val dimAlpha: Float = 0.3f,
    val animate: Boolean = true,
    val annotationAboveChart: Boolean = false,
    val hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
)

/** 图表的默认尺寸、颜色和数值格式。 */
public object MochiChartDefaults {
    /** modifier 没给固定高度时的高度 */
    public val Height: Dp = 200.dp

    /** 柱子顶端的连续圆角半径（窄柱子自动收到半宽，变成圆头） */
    public val BarCornerRadius: Dp = 4.dp

    /** 折线线宽（Swift Charts LineMark 默认 2pt） */
    public val LineWidth: Dp = 2.dp

    /** 折线图圆点的默认半径。 */
    public val PointRadius: Dp = 3.dp

    /** 环形图内半径占外半径的比例（Apple 示例里的 0.618）；0 = 饼图 */
    public const val SectorInnerRadiusRatio: Float = 0.618f

    /** 扇区每一侧往里收的距离，相邻扇区之间的缝是它的两倍 */
    public val SectorAngularInset: Dp = 1.5.dp

    /** 扇区四角的连续圆角半径 */
    public val SectorCornerRadius: Dp = 5.dp

    /** 纵轴大约画几条网格线 */
    public const val YTickCount: Int = 4

    /**
     * 默认数值格式：按系统语言分组，≥ 100 取整，其余最多两位小数（12000 → 12,000，2.5 → 2.5）。
     * 坐标轴、选择气泡和无障碍描述默认都用它。
     */
    public val ValueFormatter: (Float) -> String = { formatValue(it) }

    /** [ValueFormatter] 的实现 */
    public fun formatValue(value: Float): String {
        if (!value.isFinite()) return "–"
        val format = NumberFormat.getNumberInstance()
        format.minimumFractionDigits = 0
        format.maximumFractionDigits = if (abs(value) >= 100f) 0 else 2
        return format.format(value.toDouble())
    }

    /** 图表的默认颜色列表，取自当前主题，换主题时会一起变化。 */
    @Composable
    public fun palette(): ImmutableList<Color> {
        val cs = MochiTheme.colorScheme
        val base = MochiDefaults.groupedContainer().compositeOver(cs.surface)
        return remember(cs.primary, cs.tertiary, cs.secondary, base) {
            persistentListOf(
                cs.primary,
                cs.tertiary,
                cs.secondary,
                lerp(cs.primary, base, 0.45f),
                lerp(cs.tertiary, base, 0.45f),
                lerp(cs.secondary, base, 0.45f),
            )
        }
    }

    /** 坐标文字的默认样式。 */
    @Composable
    public fun axisLabelStyle(): TextStyle {
        val base = MochiTheme.textStyles.labelSmall
        return remember(base) { base.copy(fontWeight = FontWeight.Normal, letterSpacing = 0.sp) }
    }

    /** 创建图表的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        // 网格线和列表分隔线同色（iOS 的 separator）
        grid: Color = LocalMochiControlPalette.current?.listDivider
            ?.takeUnless { it == Color.Unspecified }
            ?: MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        axisLabel: Color = MochiTheme.colorScheme.onSurfaceVariant,
        rule: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.3f),
        // 半透明的系统填充色先叠到卡片底色上，盖在柱子上时不透出下面
        annotationContainer: Color = MochiDefaults.fill().compositeOver(
            MochiDefaults.groupedContainer().compositeOver(MochiTheme.colorScheme.surface),
        ),
        annotationLabel: Color = MochiTheme.colorScheme.onSurfaceVariant,
        annotationValue: Color = MochiTheme.colorScheme.onSurface,
        palette: ImmutableList<Color> = palette(),
    ): MochiChartColors = remember(grid, axisLabel, rule, annotationContainer, annotationLabel, annotationValue, palette) {
        MochiChartColors(grid, axisLabel, rule, annotationContainer, annotationLabel, annotationValue, palette)
    }

    /** 创建图表的交互和动画设置。每一项的含义见 [MochiChartBehavior]。 */
    public fun behavior(
        selectable: Boolean = true,
        keepSelection: Boolean = false,
        dimAlpha: Float = 0.3f,
        animate: Boolean = true,
        annotationAboveChart: Boolean = false,
        hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
    ): MochiChartBehavior = MochiChartBehavior(selectable, keepSelection, dimAlpha, animate, annotationAboveChart, hapticProfile)
}
