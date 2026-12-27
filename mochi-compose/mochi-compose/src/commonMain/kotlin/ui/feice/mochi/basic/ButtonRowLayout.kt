// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.HorizontalAlignmentLine
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.Measured
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ParentDataModifierNode
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import kotlin.math.max
import kotlin.math.roundToLong
import kotlin.math.sign

/**
 * 按钮内部单行横排容器：完整实现 [RowScope]，无权重且外层宽度受限溢出时采用小项优先注水分配（small-first water-filling），
 * 确保图标、箭头、关闭符号始终保留完整自然宽度，仅对超宽文本子项施加有界上限以触发缩字与单行省略。
 */
@Composable
internal fun MochiButtonContentRow(
    modifier: Modifier = Modifier,
    horizontalSpacing: Dp = 8.dp,
    centerContent: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val policy = remember(horizontalSpacing, centerContent) {
        ButtonRowMeasurePolicy(
            horizontalSpacing = horizontalSpacing,
            centerContent = centerContent,
            preserveSmallFixedItems = false,
            fillCappedOverflowItems = false,
            rowHeight = null,
        )
    }
    Layout(
        content = { ButtonRowScopeInstance.content() },
        modifier = modifier,
        measurePolicy = policy,
    )
}

/**
 * 按钮组单行横排容器：支持 [RowScope] 权重与对齐、同行高度拉齐，并在全无权重按钮超出窄屏宽度时按小项优先注水分配压缩超宽文字按钮，
 * 保护圆形图标按钮不失真、末列按钮不被挤成 0px 且整组维持单行高度。
 */
@Composable
internal fun MochiButtonGroupRow(
    rowHeight: GroupRowHeightHolder,
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    content: @Composable RowScope.() -> Unit,
) {
    val policy = remember(rowHeight, spacing) {
        ButtonRowMeasurePolicy(
            horizontalSpacing = spacing,
            centerContent = false,
            preserveSmallFixedItems = true,
            fillCappedOverflowItems = true,
            rowHeight = rowHeight,
        )
    }
    Layout(
        content = { ButtonRowScopeInstance.content() },
        modifier = modifier,
        measurePolicy = policy,
    )
}

/** 按钮组在同一次测量轮次中把最高子项高度下发为组内 [MochiButton] 的最小高度，避免显式多行子项导致邻近胶囊高低错落 */
@Stable
internal class GroupRowHeightHolder {
    var minHeightPx: Int = 0
}

/** 默认正文按钮（24dp → 12dp）、顶栏文字按钮（16dp → 10dp）与下拉按钮（20/18dp → 12dp）复用的弹性内边距元素实例 */
internal val DefaultElasticButtonPadding = ElasticButtonPaddingElement(
    defaultStart = ButtonHorizontalPadding,
    defaultEnd = ButtonHorizontalPadding,
    minHorizontal = ButtonMinHorizontalPadding,
    vertical = ButtonVerticalPadding,
)

internal val BarElasticButtonPadding = ElasticButtonPaddingElement(
    defaultStart = 16.dp,
    defaultEnd = 16.dp,
    minHorizontal = 10.dp,
    vertical = 10.dp,
)

internal val DropdownElasticButtonPadding = ElasticButtonPaddingElement(
    defaultStart = 20.dp,
    defaultEnd = 18.dp,
    minHorizontal = 12.dp,
    vertical = 0.dp,
)

/**
 * 通用弹性按钮内边距：宽度无界或充裕时保持完整默认起止留白（与常规 `Modifier.padding` 完全一致）；
 * 当外层约束收紧且自然宽度 + 默认水平留白超出可用宽度时，按比例让步至最低 [minHorizontal]，推迟缩字并阻止提早截断。
 */
internal data class ElasticButtonPaddingElement(val defaultStart: Dp, val defaultEnd: Dp, val minHorizontal: Dp, val vertical: Dp) :
    ModifierNodeElement<ElasticButtonPaddingNode>() {
    override fun create(): ElasticButtonPaddingNode = ElasticButtonPaddingNode(defaultStart, defaultEnd, minHorizontal, vertical)

    override fun update(node: ElasticButtonPaddingNode) {
        val changed = node.defaultStart != defaultStart ||
            node.defaultEnd != defaultEnd ||
            node.minHorizontal != minHorizontal ||
            node.vertical != vertical
        node.defaultStart = defaultStart
        node.defaultEnd = defaultEnd
        node.minHorizontal = minHorizontal
        node.vertical = vertical
        if (changed) node.invalidateMeasurement()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiElasticButtonPadding"
        properties["defaultStart"] = defaultStart
        properties["defaultEnd"] = defaultEnd
        properties["minHorizontal"] = minHorizontal
        properties["vertical"] = vertical
    }
}

internal class ElasticButtonPaddingNode(var defaultStart: Dp, var defaultEnd: Dp, var minHorizontal: Dp, var vertical: Dp) :
    Modifier.Node(),
    LayoutModifierNode {
    private fun IntrinsicMeasureScope.resolveHorizontalPads(measurable: IntrinsicMeasurable, maxWidth: Int, innerMaxHeight: Int): Long {
        val maxStart = defaultStart.roundToPx().coerceAtLeast(0)
        val maxEnd = defaultEnd.roundToPx().coerceAtLeast(0)
        if (maxWidth == Constraints.Infinity) return packInts(maxStart, maxEnd)
        val minFloor = minHorizontal.roundToPx().coerceAtLeast(0)
        val minStart = minFloor.coerceAtMost(maxStart)
        val minEnd = minFloor.coerceAtMost(maxEnd)
        val naturalW = measurable.maxIntrinsicWidth(innerMaxHeight).toLong().coerceAtLeast(0L)
        if (naturalW + maxStart.toLong() + maxEnd.toLong() <= maxWidth.toLong()) {
            return packInts(maxStart, maxEnd)
        }
        val budget = maxWidth.toLong() - naturalW
        val minTotal = minStart.toLong() + minEnd.toLong()
        if (budget <= minTotal) {
            return packInts(minStart, minEnd)
        }
        if (maxStart == maxEnd) {
            val hPad = (budget / 2L).coerceIn(minStart.toLong(), maxStart.toLong()).toInt()
            return packInts(hPad, hPad)
        }
        val slack = (budget - minTotal).toInt()
        val maxSlack = (maxStart - minStart) + (maxEnd - minEnd)
        if (maxSlack <= 0) return packInts(minStart, minEnd)
        val startExtra = ((maxStart - minStart).toLong() * slack / maxSlack).toInt()
        val endExtra = slack - startExtra
        return packInts(minStart + startExtra, minEnd + endExtra)
    }

    private fun IntrinsicMeasureScope.resolveVerticalPad(measurable: IntrinsicMeasurable, innerMaxWidth: Int, maxHeight: Int): Int {
        val defaultVPad = vertical.roundToPx().coerceAtLeast(0)
        if (defaultVPad == 0 || maxHeight == Constraints.Infinity) return defaultVPad
        val naturalH = measurable.maxIntrinsicHeight(innerMaxWidth).toLong().coerceAtLeast(0L)
        if (naturalH + defaultVPad.toLong() * 2L <= maxHeight.toLong()) return defaultVPad
        return ((maxHeight.toLong() - naturalH) / 2L)
            .coerceIn(0L, defaultVPad.toLong())
            .toInt()
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val defaultVPad = vertical.roundToPx().coerceAtLeast(0)
        val probeInnerMaxH = if (constraints.hasBoundedHeight) {
            (constraints.maxHeight - defaultVPad * 2).coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }
        val packedH = resolveHorizontalPads(
            measurable = measurable,
            maxWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Constraints.Infinity,
            innerMaxHeight = probeInnerMaxH,
        )
        val startPad = unpackFirst(packedH)
        val endPad = unpackSecond(packedH)
        val horizontal = startPad + endPad
        val innerMaxWidth = if (constraints.hasBoundedWidth) {
            (constraints.maxWidth - horizontal).coerceAtLeast(0)
        } else {
            Constraints.Infinity
        }
        val vPad = resolveVerticalPad(
            measurable = measurable,
            innerMaxWidth = innerMaxWidth,
            maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else Constraints.Infinity,
        )
        val verticalTotal = vPad * 2
        val placeable = measurable.measure(constraints.offset(-horizontal, -verticalTotal))
        val width = constraints.constrainWidth(placeable.width + horizontal)
        val height = constraints.constrainHeight(placeable.height + verticalTotal)
        return layout(width, height) {
            placeable.placeRelative(startPad, vPad)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int {
        val verticalTotal = vertical.roundToPx().coerceAtLeast(0) * 2
        val minFloor = minHorizontal.roundToPx().coerceAtLeast(0)
        val minStart = minFloor.coerceAtMost(defaultStart.roundToPx().coerceAtLeast(0))
        val minEnd = minFloor.coerceAtMost(defaultEnd.roundToPx().coerceAtLeast(0))
        val innerH = if (height == Constraints.Infinity) Constraints.Infinity else (height - verticalTotal).coerceAtLeast(0)
        return (measurable.minIntrinsicWidth(innerH).toLong() + minStart.toLong() + minEnd.toLong())
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
    }

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurable: IntrinsicMeasurable, height: Int): Int {
        val verticalTotal = vertical.roundToPx().coerceAtLeast(0) * 2
        val maxStart = defaultStart.roundToPx().coerceAtLeast(0)
        val maxEnd = defaultEnd.roundToPx().coerceAtLeast(0)
        val innerH = if (height == Constraints.Infinity) Constraints.Infinity else (height - verticalTotal).coerceAtLeast(0)
        return (measurable.maxIntrinsicWidth(innerH).toLong() + maxStart.toLong() + maxEnd.toLong())
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int {
        val verticalTotal = vertical.roundToPx().coerceAtLeast(0) * 2
        val packedH = resolveHorizontalPads(measurable, width, Constraints.Infinity)
        val horiz = unpackFirst(packedH) + unpackSecond(packedH)
        val innerW = if (width == Constraints.Infinity) Constraints.Infinity else (width - horiz).coerceAtLeast(0)
        return (measurable.minIntrinsicHeight(innerW).toLong() + verticalTotal.toLong())
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
    }

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int {
        val verticalTotal = vertical.roundToPx().coerceAtLeast(0) * 2
        val packedH = resolveHorizontalPads(measurable, width, Constraints.Infinity)
        val horiz = unpackFirst(packedH) + unpackSecond(packedH)
        val innerW = if (width == Constraints.Infinity) Constraints.Infinity else (width - horiz).coerceAtLeast(0)
        return (measurable.maxIntrinsicHeight(innerW).toLong() + verticalTotal.toLong())
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
    }
}

private fun packInts(first: Int, second: Int): Long = (first.toLong() shl 32) or (second.toLong() and 0xFFFFFFFFL)
private fun unpackFirst(packed: Long): Int = (packed shr 32).toInt()
private fun unpackSecond(packed: Long): Int = packed.toInt()

internal object ButtonRowScopeInstance : RowScope {
    override fun Modifier.weight(weight: Float, fill: Boolean): Modifier {
        require(weight > 0.0) { "invalid weight $weight; must be greater than zero" }
        return this then ButtonRowWeightElement(
            weight = weight.coerceAtMost(Float.MAX_VALUE),
            fill = fill,
        )
    }

    override fun Modifier.align(alignment: Alignment.Vertical): Modifier = this then ButtonRowVerticalAlignElement(alignment)

    override fun Modifier.alignBy(alignmentLine: HorizontalAlignmentLine): Modifier = this then ButtonRowAlignLineElement(alignmentLine)

    override fun Modifier.alignByBaseline(): Modifier = alignBy(FirstBaseline)

    override fun Modifier.alignBy(alignmentLineBlock: (Measured) -> Int): Modifier =
        this then ButtonRowAlignByBlockElement(alignmentLineBlock)
}

internal data class ButtonRowParentData(
    var weight: Float = 0f,
    var fill: Boolean = true,
    var verticalAlignment: Alignment.Vertical? = null,
    var alignmentLineBlock: ((Measured) -> Int)? = null,
)

private data class ButtonRowWeightElement(val weight: Float, val fill: Boolean) : ModifierNodeElement<ButtonRowWeightNode>() {
    override fun create(): ButtonRowWeightNode = ButtonRowWeightNode(weight, fill)

    override fun update(node: ButtonRowWeightNode) {
        node.weight = weight
        node.fill = fill
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "weight"
        value = weight
        properties["weight"] = weight
        properties["fill"] = fill
    }
}

private class ButtonRowWeightNode(var weight: Float, var fill: Boolean) :
    Modifier.Node(),
    ParentDataModifierNode {
    override fun Density.modifyParentData(parentData: Any?): ButtonRowParentData =
        ((parentData as? ButtonRowParentData) ?: ButtonRowParentData()).also {
            it.weight = weight
            it.fill = fill
        }
}

private data class ButtonRowVerticalAlignElement(val alignment: Alignment.Vertical) :
    ModifierNodeElement<ButtonRowVerticalAlignNode>() {
    override fun create(): ButtonRowVerticalAlignNode = ButtonRowVerticalAlignNode(alignment)

    override fun update(node: ButtonRowVerticalAlignNode) {
        node.alignment = alignment
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "align"
        value = alignment
    }
}

private class ButtonRowVerticalAlignNode(var alignment: Alignment.Vertical) :
    Modifier.Node(),
    ParentDataModifierNode {
    override fun Density.modifyParentData(parentData: Any?): ButtonRowParentData =
        ((parentData as? ButtonRowParentData) ?: ButtonRowParentData()).also {
            it.verticalAlignment = alignment
            it.alignmentLineBlock = null
        }
}

private data class ButtonRowAlignLineElement(val alignmentLine: HorizontalAlignmentLine) :
    ModifierNodeElement<ButtonRowAlignLineNode>() {
    override fun create(): ButtonRowAlignLineNode = ButtonRowAlignLineNode(alignmentLine)

    override fun update(node: ButtonRowAlignLineNode) {
        node.alignmentLine = alignmentLine
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "alignBy"
        value = alignmentLine
    }
}

private class ButtonRowAlignLineNode(var alignmentLine: HorizontalAlignmentLine) :
    Modifier.Node(),
    ParentDataModifierNode {
    override fun Density.modifyParentData(parentData: Any?): ButtonRowParentData =
        ((parentData as? ButtonRowParentData) ?: ButtonRowParentData()).also { data ->
            val line = alignmentLine
            data.verticalAlignment = null
            data.alignmentLineBlock = { it[line] }
        }
}

private class ButtonRowAlignByBlockElement(val block: (Measured) -> Int) : ModifierNodeElement<ButtonRowAlignByBlockNode>() {
    override fun create(): ButtonRowAlignByBlockNode = ButtonRowAlignByBlockNode(block)

    override fun update(node: ButtonRowAlignByBlockNode) {
        node.block = block
    }

    override fun equals(other: Any?): Boolean = other is ButtonRowAlignByBlockElement && other.block === block

    override fun hashCode(): Int = block.hashCode()

    override fun InspectorInfo.inspectableProperties() {
        name = "alignBy"
        value = block
    }
}

private class ButtonRowAlignByBlockNode(var block: (Measured) -> Int) :
    Modifier.Node(),
    ParentDataModifierNode {
    override fun Density.modifyParentData(parentData: Any?): ButtonRowParentData =
        ((parentData as? ButtonRowParentData) ?: ButtonRowParentData()).also {
            it.verticalAlignment = null
            it.alignmentLineBlock = block
        }
}

private val SmallFixedButtonCap = 64.dp

/**
 * 小项优先注水分配（small-first water-filling）：
 * 将自然宽度不超过当前剩余均分额度的子项锁定为其完整自然宽度，仅将剩余预算均分给超宽子项。
 */
internal fun allocateWaterFillingWidths(
    naturalWidths: IntArray,
    budgetLong: Long,
    preLocked: BooleanArray? = null,
    lockedOut: BooleanArray? = null,
): IntArray {
    val n = naturalWidths.size
    if (n == 0) return IntArray(0)
    val safeBudget = budgetLong.coerceAtLeast(0L)
    if (n == 1) {
        val w = safeBudget.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        if (lockedOut != null) lockedOut[0] = naturalWidths[0] <= w
        return intArrayOf(w)
    }
    val allocated = IntArray(n)
    val locked = lockedOut ?: BooleanArray(n)
    var remainingBudget = safeBudget
    var remainingCount = n

    if (preLocked != null) {
        for (i in 0 until n) {
            if (preLocked[i]) {
                val w = naturalWidths[i].toLong().coerceAtLeast(0L).coerceAtMost(remainingBudget).toInt()
                allocated[i] = w
                locked[i] = true
                remainingBudget = (remainingBudget - w).coerceAtLeast(0L)
                remainingCount--
            }
        }
    }

    if (remainingCount > 0) {
        val order = IntArray(remainingCount)
        var pos = 0
        for (i in 0 until n) {
            if (!locked[i]) order[pos++] = i
        }
        for (i in 1 until order.size) {
            val key = order[i]
            val keyW = naturalWidths[key]
            var j = i - 1
            while (j >= 0 && naturalWidths[order[j]] > keyW) {
                order[j + 1] = order[j]
                j--
            }
            order[j + 1] = key
        }
        for (k in order.indices) {
            val idx = order[k]
            val nat = naturalWidths[idx].toLong().coerceAtLeast(0L)
            if (nat * remainingCount <= remainingBudget) {
                allocated[idx] = nat.toInt()
                locked[idx] = true
                remainingBudget -= nat
                remainingCount--
            } else {
                break
            }
        }
    }

    if (remainingCount > 0) {
        val share = remainingBudget / remainingCount
        var extra = (remainingBudget % remainingCount).toInt()
        for (i in 0 until n) {
            if (!locked[i]) {
                val bonus = if (extra > 0) {
                    extra--
                    1L
                } else {
                    0L
                }
                allocated[i] = (share + bonus).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            }
        }
    }
    return allocated
}

private class ButtonRowMeasurePolicy(
    private val horizontalSpacing: Dp,
    private val centerContent: Boolean,
    private val preserveSmallFixedItems: Boolean,
    private val fillCappedOverflowItems: Boolean,
    private val rowHeight: GroupRowHeightHolder?,
) : MeasurePolicy {
    private fun IntrinsicMeasureScope.buildPreLockedFixedItems(
        measurables: List<IntrinsicMeasurable>,
        naturalWidths: IntArray,
        height: Int,
        budgetLong: Long,
    ): BooleanArray? {
        if (!preserveSmallFixedItems) return null
        val capPx = SmallFixedButtonCap.roundToPx()
        var out: BooleanArray? = null
        var sum = 0L
        for (i in measurables.indices) {
            val nat = naturalWidths[i]
            if (nat in 1..capPx && measurables[i].minIntrinsicWidth(height) == nat) {
                val arr = out ?: BooleanArray(measurables.size).also { out = it }
                arr[i] = true
                sum += nat
            }
        }
        return if (out != null && sum <= budgetLong) out else null
    }

    private fun IntrinsicMeasureScope.computeChildMaxWidths(
        measurables: List<IntrinsicMeasurable>,
        maxWidth: Int,
        spacingPx: Int,
    ): IntArray {
        val n = measurables.size
        val totalSpacing = spacingPx.toLong() * (n - 1)
        var totalWeight = 0f
        for (i in 0 until n) {
            val w = (measurables[i].parentData as? ButtonRowParentData)?.weight ?: 0f
            if (w > 0f) totalWeight += w
        }
        if (totalWeight > 0f) {
            val out = IntArray(n)
            var fixedSpace = totalSpacing
            for (i in 0 until n) {
                val w = (measurables[i].parentData as? ButtonRowParentData)?.weight ?: 0f
                if (w <= 0f) {
                    val rem = (maxWidth.toLong() - fixedSpace).coerceAtLeast(0L).toInt()
                    val childW = measurables[i].maxIntrinsicWidth(Constraints.Infinity).coerceIn(0, rem)
                    out[i] = childW
                    fixedSpace += childW
                }
            }
            val remainingToWeight = (maxWidth.toLong() - fixedSpace).coerceAtLeast(0L)
            val unit = remainingToWeight.toFloat() / totalWeight
            var remainder = remainingToWeight
            for (i in 0 until n) {
                val w = (measurables[i].parentData as? ButtonRowParentData)?.weight ?: 0f
                if (w > 0f) remainder -= (unit * w).roundToLong()
            }
            for (i in 0 until n) {
                val w = (measurables[i].parentData as? ButtonRowParentData)?.weight ?: 0f
                if (w > 0f) {
                    val delta = remainder.sign
                    remainder -= delta
                    out[i] = ((unit * w).roundToLong() + delta)
                        .coerceAtLeast(0L)
                        .coerceAtMost(Int.MAX_VALUE.toLong())
                        .toInt()
                }
            }
            return out
        }

        val naturalWidths = IntArray(n) { measurables[it].maxIntrinsicWidth(Constraints.Infinity).coerceAtLeast(0) }
        val naturalSum = naturalWidths.sumOf { it.toLong() } + totalSpacing
        if (naturalSum <= maxWidth.toLong()) return naturalWidths
        val budget = (maxWidth.toLong() - totalSpacing).coerceAtLeast(0L)
        val preLocked = buildPreLockedFixedItems(measurables, naturalWidths, Constraints.Infinity, budget)
        return allocateWaterFillingWidths(naturalWidths, budget, preLocked = preLocked)
    }

    private fun IntrinsicMeasureScope.computeIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int, isMin: Boolean): Int {
        if (measurables.isEmpty()) return 0
        val n = measurables.size
        val spacingPx = horizontalSpacing.roundToPx().coerceAtLeast(0)
        var fixedSpace = spacingPx.toLong() * (n - 1)
        var totalWeight = 0f
        var maxWeightUnit = 0f
        for (i in 0 until n) {
            val w = (measurables[i].parentData as? ButtonRowParentData)?.weight ?: 0f
            val intrinsic = if (isMin) {
                measurables[i].minIntrinsicWidth(height)
            } else {
                measurables[i].maxIntrinsicWidth(height)
            }.coerceAtLeast(0)
            if (w <= 0f) {
                fixedSpace += intrinsic
            } else {
                totalWeight += w
                maxWeightUnit = max(maxWeightUnit, intrinsic / w)
            }
        }
        return ((maxWeightUnit * totalWeight).roundToLong() + fixedSpace)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
    }

    private fun IntrinsicMeasureScope.computeIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int, isMin: Boolean): Int {
        if (measurables.isEmpty()) return 0
        if (width == Constraints.Infinity) {
            var maxH = 0
            for (i in measurables.indices) {
                val h = if (isMin) {
                    measurables[i].minIntrinsicHeight(Constraints.Infinity)
                } else {
                    measurables[i].maxIntrinsicHeight(Constraints.Infinity)
                }
                if (h > maxH) maxH = h
            }
            return maxH
        }
        val spacingPx = horizontalSpacing.roundToPx().coerceAtLeast(0)
        val childWidths = computeChildMaxWidths(measurables, width, spacingPx)
        var maxH = 0
        for (i in measurables.indices) {
            val h = if (isMin) {
                measurables[i].minIntrinsicHeight(childWidths[i])
            } else {
                measurables[i].maxIntrinsicHeight(childWidths[i])
            }
            if (h > maxH) maxH = h
        }
        return maxH
    }

    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        if (measurables.isEmpty()) {
            rowHeight?.minHeightPx = constraints.minHeight
            return layout(constraints.minWidth, constraints.minHeight) {}
        }
        val n = measurables.size
        val spacingPx = horizontalSpacing.roundToPx().coerceAtLeast(0)
        val totalSpacingLong = spacingPx.toLong() * (n - 1)
        val innerMaxHeight = constraints.maxHeight

        if (rowHeight != null) {
            rowHeight.minHeightPx = computeIntrinsicHeight(measurables, constraints.maxWidth, isMin = false)
                .coerceIn(constraints.minHeight, constraints.maxHeight)
        }

        val placeables = arrayOfNulls<Placeable>(n)
        var totalWeight = 0f
        var hasAlignmentLines = false
        for (i in 0 until n) {
            val data = measurables[i].parentData as? ButtonRowParentData
            if (data != null) {
                if (data.weight > 0f) totalWeight += data.weight
                if (data.alignmentLineBlock != null) hasAlignmentLines = true
            }
        }

        if (totalWeight > 0f) {
            var fixedSpace = totalSpacingLong
            for (i in 0 until n) {
                val data = measurables[i].parentData as? ButtonRowParentData
                if ((data?.weight ?: 0f) <= 0f) {
                    val remainingMax = if (constraints.maxWidth == Constraints.Infinity) {
                        Constraints.Infinity
                    } else {
                        (constraints.maxWidth.toLong() - fixedSpace).coerceAtLeast(0L).toInt()
                    }
                    val pl = measurables[i].measure(
                        Constraints(minWidth = 0, maxWidth = remainingMax, minHeight = 0, maxHeight = innerMaxHeight),
                    )
                    placeables[i] = pl
                    fixedSpace += pl.width
                }
            }
            val targetSpace = if (constraints.maxWidth != Constraints.Infinity) {
                constraints.maxWidth.toLong()
            } else {
                constraints.minWidth.toLong()
            }
            val remainingToWeight = (targetSpace - fixedSpace).coerceAtLeast(0L)
            val weightUnitSpace = remainingToWeight.toFloat() / totalWeight
            var remainder = remainingToWeight
            for (i in 0 until n) {
                val w = (measurables[i].parentData as? ButtonRowParentData)?.weight ?: 0f
                if (w > 0f) remainder -= (weightUnitSpace * w).roundToLong()
            }
            for (i in 0 until n) {
                val data = measurables[i].parentData as? ButtonRowParentData
                val w = data?.weight ?: 0f
                if (w > 0f) {
                    val delta = remainder.sign
                    remainder -= delta
                    val childMainSize = ((weightUnitSpace * w).roundToLong() + delta)
                        .coerceAtLeast(0L)
                        .coerceAtMost(Int.MAX_VALUE.toLong())
                        .toInt()
                    val fill = data?.fill ?: true
                    placeables[i] = measurables[i].measure(
                        Constraints(
                            minWidth = if (fill && childMainSize != Constraints.Infinity) childMainSize else 0,
                            maxWidth = childMainSize,
                            minHeight = 0,
                            maxHeight = innerMaxHeight,
                        ),
                    )
                }
            }
        } else if (!constraints.hasBoundedWidth) {
            val childConstraints = Constraints(
                minWidth = 0,
                maxWidth = Constraints.Infinity,
                minHeight = 0,
                maxHeight = innerMaxHeight,
            )
            for (i in 0 until n) {
                placeables[i] = measurables[i].measure(childConstraints)
            }
        } else {
            val naturalWidths = IntArray(n) { measurables[it].maxIntrinsicWidth(innerMaxHeight).coerceAtLeast(0) }
            val naturalSumLong = naturalWidths.sumOf { it.toLong() } + totalSpacingLong
            if (naturalSumLong <= constraints.maxWidth.toLong()) {
                var usedLong = 0L
                for (i in 0 until n) {
                    val rem = (constraints.maxWidth.toLong() - usedLong - spacingPx.toLong() * (n - 1 - i))
                        .coerceAtLeast(0L)
                        .toInt()
                    val pl = measurables[i].measure(
                        Constraints(minWidth = 0, maxWidth = rem, minHeight = 0, maxHeight = innerMaxHeight),
                    )
                    placeables[i] = pl
                    usedLong += pl.width
                }
            } else {
                val budget = (constraints.maxWidth.toLong() - totalSpacingLong).coerceAtLeast(0L)
                val preLocked = buildPreLockedFixedItems(measurables, naturalWidths, innerMaxHeight, budget)
                val locked = BooleanArray(n)
                val allocated = allocateWaterFillingWidths(
                    naturalWidths = naturalWidths,
                    budgetLong = budget,
                    preLocked = preLocked,
                    lockedOut = locked,
                )
                for (i in 0 until n) {
                    val maxW = allocated[i]
                    val minW = if (fillCappedOverflowItems && !locked[i]) maxW else 0
                    placeables[i] = measurables[i].measure(
                        Constraints(minWidth = minW, maxWidth = maxW, minHeight = 0, maxHeight = innerMaxHeight),
                    )
                }
            }
        }

        var sumWidthLong = totalSpacingLong
        var maxChildHeight = 0
        var beforeBaseline = 0
        var afterBaseline = 0
        var baselinePositions: IntArray? = null
        if (hasAlignmentLines) {
            baselinePositions = IntArray(n) { AlignmentLine.Unspecified }
        }
        for (i in 0 until n) {
            val pl = checkNotNull(placeables[i])
            sumWidthLong += pl.width
            if (pl.height > maxChildHeight) maxChildHeight = pl.height
            val alignBlock = (measurables[i].parentData as? ButtonRowParentData)?.alignmentLineBlock
            if (alignBlock != null && baselinePositions != null) {
                val pos = alignBlock(pl)
                baselinePositions[i] = pos
                if (pos != AlignmentLine.Unspecified) {
                    beforeBaseline = max(beforeBaseline, pos)
                    afterBaseline = max(afterBaseline, pl.height - pos)
                }
            }
        }

        val contentWidth = sumWidthLong.coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val layoutWidth = constraints.constrainWidth(contentWidth)
        val desiredHeight = max(maxChildHeight, beforeBaseline + afterBaseline)
        val layoutHeight = constraints.constrainHeight(desiredHeight)

        return layout(layoutWidth, layoutHeight) {
            var x = if (centerContent) (layoutWidth - contentWidth) / 2 else 0
            for (i in 0 until n) {
                val pl = checkNotNull(placeables[i])
                val data = measurables[i].parentData as? ButtonRowParentData
                val basePos = baselinePositions?.get(i) ?: AlignmentLine.Unspecified
                val y = if (basePos != AlignmentLine.Unspecified) {
                    beforeBaseline - basePos
                } else {
                    (data?.verticalAlignment ?: Alignment.CenterVertically).align(pl.height, layoutHeight)
                }
                pl.placeRelative(x, y)
                x += pl.width + spacingPx
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        computeIntrinsicWidth(measurables, height, isMin = true)

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        computeIntrinsicWidth(measurables, height, isMin = false)

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        computeIntrinsicHeight(measurables, width, isMin = true)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        computeIntrinsicHeight(measurables, width, isMin = false)
}
