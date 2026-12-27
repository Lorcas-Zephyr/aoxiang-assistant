// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.roundToInt
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.rememberDigitGlyphs
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.mochiOpticalLeading

/**
 * 一个读数：上面是数值和单位，下面是名称，例如「24 ms」和「延迟」。适合网络状态、个人主页的关注数这类只看几个数的地方。
 * 直接放在页面背景上，不带底色和边框。几个读数并排时放进 [MochiStatRow]。
 *
 * 数值有上下限、需要看出占比时用 [MochiGauge]，在设置列表里显示用 `MochiListRow` 的 `value`。
 *
 * 数值变化时逐位滚动，每个数字一样宽。位数增减时单位平滑移动。读屏把整个读数念成一句，例如「延迟 24 ms」。
 *
 * ```kotlin
 * MochiStat(value = latency?.toString(), label = "延迟", unit = "ms")
 * ```
 *
 * @param value 已经格式化好的数值，例如 `"24"`、`"1,024"`。还没有数据时传 `null`，显示一条短横线。
 * @param label 数值下面的名称。
 * @param unit 数值后面的小字单位，例如 `"ms"`、`"%"`、`"万"`。间距已经处理好，不需要加空格。
 * @param onClick 点击整个读数时调用。传 `null` 时只显示，不可点击。
 * @param valueStyle 数值的文字样式，单位的大小随它变化。页面上只有一个主要读数时，可以换成 `displayMedium` 等更大的样式。
 * @param horizontalAlignment 数值和名称在自身宽度内如何对齐。
 */
@Composable
public fun MochiStat(
    value: String?,
    label: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    onClick: (() -> Unit)? = null,
    valueStyle: TextStyle = MochiTheme.textStyles.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
) {
    val scheme = MochiTheme.colorScheme
    val shown = value ?: EmptyValue
    val spoken = if (unit.isNullOrEmpty()) "$label $shown" else "$label $shown $unit"
    val clickable = onClick != null && !LocalMochiPreviewOnly.current
    val target = if (clickable) {
        Modifier
            .defaultMinSize(MinTouchSize, MinTouchSize)
            .mochiPressDeform()
            .mochiFocusRing(MochiTheme.shapes.small, inset = FocusRingInset)
            .clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Column(
        modifier.then(target).clearAndSetSemantics { text = AnnotatedString(spoken) },
        horizontalAlignment = horizontalAlignment,
    ) {
        StatValue(value, unit, valueStyle, atStart = horizontalAlignment == Alignment.Start)
        val footnote = MochiTheme.textStyles.footnote
        val labelStyle = remember(footnote, horizontalAlignment) {
            footnote.copy(
                textAlign = when (horizontalAlignment) {
                    Alignment.CenterHorizontally -> TextAlign.Center
                    Alignment.End -> TextAlign.End
                    else -> TextAlign.Start
                },
            )
        }
        Text(label, color = scheme.onSurfaceVariant, style = labelStyle)
    }
}

/**
 * 把几个 [MochiStat] 排成一行，占满可用宽度。每个读数一样宽，数值的基线对齐。
 *
 * 屏幕较窄或字号较大时自动换行，并让各行数量尽量接近，例如四个读数排成两行两列。
 * 左右没有内边距，放在页面上时自己加上页面边距，让第一个读数和标题、正文的左边对齐。
 *
 * ```kotlin
 * MochiStatRow(Modifier.padding(horizontal = MochiDefaults.PageHorizontalPadding)) {
 *     MochiStat(value = "24", label = "延迟", unit = "ms")
 *     MochiStat(value = "8.6", label = "码率", unit = "Mbps")
 *     MochiStat(value = "0.3", label = "丢包", unit = "%")
 * }
 * ```
 *
 * @param content 要并排的读数，每个直接子项占一格。
 */
@Composable
public fun MochiStatRow(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val policy = remember { StatRowMeasurePolicy() }
    Layout(content, modifier, policy)
}

@Composable
private fun StatValue(value: String?, unit: String?, style: TextStyle, atStart: Boolean) {
    val scheme = MochiTheme.colorScheme
    val color by animateColorAsState(
        targetValue = if (value == null) scheme.onSurfaceVariant else style.color.takeOrElse { scheme.onSurface },
        animationSpec = if (mochiReduceMotion()) snap() else spring(),
        label = "statValue",
    )
    val last = remember { LastReading(value, unit) }
    val direction = remember(value, unit) {
        // 单位变了数量级也变了，数字大小不能直接比
        val change = if (unit == last.unit) rollDirection(last.value, value) else 0
        last.value = value
        last.unit = unit
        change
    }
    Row(Modifier.then(if (atStart) Modifier.mochiOpticalLeading(style) else Modifier).shrinkToWidth()) {
        val outerDirection = LocalLayoutDirection.current
        // 数字在从右到左的语言里也从左往右读，单位仍按外面的方向排在数字后面
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            MochiCounterText(
                text = value ?: EmptyValue,
                direction = direction,
                modifier = Modifier.alignByBaseline().then(digitBaseline(style)),
                color = color,
                style = style,
            )
        }
        CompositionLocalProvider(LocalLayoutDirection provides outerDirection) {
            MochiBlurCrossfade(
                unit?.takeIf { it.isNotEmpty() },
                modifier = Modifier.alignByBaseline(),
                transition = MochiBlurTransitions.Counter,
                direction = direction,
                contentAlignment = Alignment.CenterStart,
            ) { current ->
                if (current != null) {
                    Text(
                        current,
                        Modifier.padding(start = unitGap(current, style.fontSize)),
                        color = scheme.onSurfaceVariant,
                        style = unitStyle(style),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
            }
        }
    }
}

/** 滚动的数字是画出来的，自己不带文字基线，这里按同一份字形补上 */
@Composable
private fun digitBaseline(style: TextStyle): Modifier {
    val digits = remember(style) {
        style.merge(TextStyle(fontFeatureSettings = "tnum", textMotion = style.textMotion ?: TextMotion.Animated))
    }
    val glyphs = rememberDigitGlyphs(digits)
    return Modifier.layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val baseline = (placeable.height - glyphs.height) / 2f + glyphs.layouts[0].firstBaseline
        layout(placeable.width, placeable.height, mapOf(FirstBaseline to baseline.roundToInt())) { placeable.place(0, 0) }
    }
}

/** 单独一格也放不下的长数值连同单位整体缩小，不裁切也不省略：少一位数字就是另一个数 */
private fun Modifier.shrinkToWidth(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity))
    val fits = !constraints.hasBoundedWidth || placeable.width <= constraints.maxWidth
    val scale = if (fits) 1f else constraints.maxWidth / placeable.width.toFloat()
    val baseline = placeable[FirstBaseline]
    val lines: Map<AlignmentLine, Int> =
        if (baseline == AlignmentLine.Unspecified) emptyMap() else mapOf(FirstBaseline to (baseline * scale).roundToInt())
    layout(if (fits) placeable.width else constraints.maxWidth, (placeable.height * scale).roundToInt(), lines) {
        if (fits) {
            placeable.place(0, 0)
        } else {
            placeable.placeWithLayer(0, 0) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

/** 单位约为数值的一半大，但不小于名称的字号。字体跟随正文，数值用点阵等展示字体时中文单位仍然清楚 */
@Composable
private fun unitStyle(valueStyle: TextStyle): TextStyle {
    val base = MochiTheme.textStyles.footnote
    return remember(base, valueStyle.fontSize) {
        val value = valueStyle.fontSize
        val size = if (value.isSp && base.fontSize.isSp) {
            (value.value * UnitScale).coerceAtLeast(base.fontSize.value).coerceAtMost(value.value).sp
        } else {
            base.fontSize
        }
        base.copy(fontSize = size, lineHeight = TextUnit.Unspecified, fontWeight = FontWeight.Medium)
    }
}

/** 汉字和假名的字框自带留白，百分号和度数紧跟数字，拉丁字母需要的间隔最大。都按数值字号的比例取 */
@Composable
private fun unitGap(unit: String, valueSize: TextUnit): Dp {
    if (!valueSize.isSp) return FallbackUnitGap
    val first = unit.first()
    val em = when {
        first in TightUnits -> TightUnitGapEm
        first.code >= FirstCjkCode -> CjkUnitGapEm
        else -> LatinUnitGapEm
    }
    return with(LocalDensity.current) { valueSize.toDp() * em }
}

private class LastReading(var value: String?, var unit: String?)

/** 数值变大往上滚，变小往下滚。看不出大小时返回 0，每位走较近的方向 */
internal fun rollDirection(from: String?, to: String?): Int {
    val a = from?.readingOrNull() ?: return 0
    val b = to?.readingOrNull() ?: return 0
    return abs(b).compareTo(abs(a))
}

private fun String.readingOrNull(): Double? = filterNot { it in GroupingMarks }.replace('\u2212', '-').toDoubleOrNull()

/**
 * 每格宽度相同，最宽的一个能单行放下时才并排。
 * 数字位数来回变化时不能跟着反复换行，所以列数减少后，要多出一截空间才恢复。
 */
private class StatRowMeasurePolicy : MeasurePolicy {
    private var columns = 0
    private var layoutKey: List<Any>? = null

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        if (measurables.isEmpty()) return layout(constraints.minWidth, constraints.minHeight) {}
        val gap = ColumnGap.roundToPx()
        val needed = measurables.maxOf { it.maxIntrinsicWidth(Constraints.Infinity) }
        val count: Int
        val cell: Int
        if (constraints.hasBoundedWidth) {
            count = columnsFor(measurables.size, constraints.maxWidth, needed, gap, listOf(density, fontScale))
            cell = ((constraints.maxWidth - gap * (count - 1)) / count).coerceAtLeast(0)
        } else {
            count = measurables.size
            cell = needed
        }
        val placeables = measurables.map { it.measure(Constraints.fixedWidth(cell)) }
        val tops = IntArray(placeables.size)
        var y = 0
        for (start in placeables.indices step count) {
            val row = start until minOf(start + count, placeables.size)
            val baselines = row.map { placeables[it][FirstBaseline].takeIf { line -> line != AlignmentLine.Unspecified } ?: 0 }
            val baseline = baselines.max()
            if (start > 0) y += RowGap.roundToPx()
            val top = y
            for (i in row) {
                tops[i] = top + baseline - baselines[i - start]
                y = maxOf(y, tops[i] + placeables[i].height)
            }
        }
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else cell * count + gap * (count - 1)
        return layout(width.coerceAtLeast(constraints.minWidth), y.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            placeables.forEachIndexed { i, placeable -> placeable.placeRelative(i % count * (cell + gap), tops[i]) }
        }
    }

    private fun columnsFor(items: Int, width: Int, needed: Int, gap: Int, scale: List<Any>): Int {
        val key = scale + items + width
        val fit = balancedColumns(items, width, needed, gap)
        val next = if (key == layoutKey && fit > columns) {
            balancedColumns(items, width, needed + needed / 4, gap).coerceAtLeast(columns)
        } else {
            fit
        }
        layoutKey = key
        columns = next
        return next
    }
}

/** 先求最多能放几列，再按这个行数把每行排匀：四个放得下三列时排成 2+2，不排成 3+1 */
internal fun balancedColumns(items: Int, width: Int, needed: Int, gap: Int): Int {
    val fit = ((width + gap) / (needed + gap).coerceAtLeast(1)).coerceIn(1, items)
    val rows = (items + fit - 1) / fit
    return (items + rows - 1) / rows
}

/** 没有数据时的短横线，和一个数字差不多宽 */
private const val EmptyValue = "–"

private const val UnitScale = 0.5f

private const val LatinUnitGapEm = 0.14f
private const val CjkUnitGapEm = 0.08f
private const val TightUnitGapEm = 0.06f
private const val TightUnits = "%‰°℃℉′″"

/** 中日韩部首、假名、汉字和全角符号都在它之后 */
private const val FirstCjkCode = 0x2E80

private const val GroupingMarks = ", '\u00A0\u202F\u2019"

private val FallbackUnitGap = 3.dp
private val ColumnGap = 16.dp
private val RowGap = 20.dp
private val MinTouchSize = 44.dp

/** 文字贴着左边线，焦点环往外让开一点，仍留在列间距以内 */
private val FocusRingInset = (-4).dp
