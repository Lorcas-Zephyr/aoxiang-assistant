// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.scroll

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.pager.PagerState
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * 基于已测量行高/列宽增量累加的滚动度量源（移植自 Cirro `AccumulatedLayoutMetrics`）：
 * - 列表每项为一行、网格同一行（或列）内连续可见项取最大主轴尺寸为一行，滚过即精确记入前缀和数组；
 * - 发生跳页或快速惯性跳过未测量区间时，按当前已知步进插入一段估算间隙，后续滚回该区间时仅局部拆分替换，不会令静止手指下的内容跳动；
 * - 当检测到 `totalItemsCount`、`mainAxisItemSpacing` 或同一下标的 `key` 变化（筛选 / 重排）时自动重置缓存。
 */
internal class AccumulatedLayoutMetrics(
    private val state: ScrollableState,
    private val layoutInfo: () -> Any = {
        when (state) {
            is LazyListState -> state.layoutInfo
            is LazyGridState -> state.layoutInfo
            else -> state
        }
    },
) : MochiScrollIndicatorMetrics {
    private var lineStarts = IntArray(0)
    private var lineEnds = IntArray(0)
    private var lineSizes = LongArray(0)
    private var lineGaps = LongArray(0)
    private var lineOffsets = LongArray(1)
    private var lines = 0
    private var sizeSum = 0L
    private var itemsSum = 0L
    private var end = 0
    private val itemKeys = HashMap<Int, Any>()

    private var total = 0
    private var before = 0L
    private var after = 0L
    private var spacing = 0L
    private var viewport = 0
    private var reverse = false

    private var anchorStart = -1
    private var anchorOffset = 0L

    private var pendingStarts = IntArray(0)
    private var pendingEnds = IntArray(0)
    private var pendingSizes = LongArray(0)
    private var pendingOffsets = LongArray(0)
    private var pendingCount = 0
    private var sampleLineSize = 0L
    private var sampleItemsPerLine = 1.0
    private var sampledLayout: Any? = null

    override val viewportSize: Int
        get() {
            sample()
            return viewport
        }

    override val contentSize: Int
        get() {
            sample()
            return contentSizePx().toIntClamped()
        }

    override val scrollOffset: Int
        get() {
            sample()
            if (total <= 0) return 0
            val line = lineOf(anchorStart)
            if (line < 0) return 0
            val range = (contentSizePx() - viewport).coerceAtLeast(0L)
            var offset = (lineOffsets[line] - anchorOffset).coerceIn(0L, range)
            if (reverse) offset = range - offset
            return offset.toIntClamped()
        }

    private fun sample() {
        val layout = layoutInfo()
        if (layout === sampledLayout) return
        sampledLayout = layout
        pendingCount = 0
        when (layout) {
            is LazyListLayoutInfo -> readList(layout)
            is LazyGridLayoutInfo -> readGrid(layout)
            else -> return
        }
        commit()
    }

    private fun readList(info: LazyListLayoutInfo) {
        val vertical = info.orientation == Orientation.Vertical
        begin(
            total = info.totalItemsCount,
            beforePx = info.beforeContentPadding,
            afterPx = info.afterContentPadding,
            itemSpacing = info.mainAxisItemSpacing,
            viewportPx = if (vertical) info.viewportSize.height else info.viewportSize.width,
            reversed = info.reverseLayout,
        )
        if (info.visibleItemsInfo.any { item -> itemKeys[item.index]?.let { it != item.key } == true }) {
            resetMeasurements()
        }
        for (item in info.visibleItemsInfo) {
            itemKeys[item.index] = item.key
            addLine(item.index, item.index + 1, item.size.toLong(), item.offset.toLong())
        }
    }

    private fun readGrid(info: LazyGridLayoutInfo) {
        val vertical = info.orientation == Orientation.Vertical
        begin(
            total = info.totalItemsCount,
            beforePx = info.beforeContentPadding,
            afterPx = info.afterContentPadding,
            itemSpacing = info.mainAxisItemSpacing,
            viewportPx = if (vertical) info.viewportSize.height else info.viewportSize.width,
            reversed = info.reverseLayout,
        )
        if (info.visibleItemsInfo.any { item ->
                val line = if (vertical) item.row else item.column
                line >= 0 && itemKeys[item.index]?.let { it != item.key } == true
            }
        ) {
            resetMeasurements()
        }
        var start = -1
        var endItem = 0
        var row = -1
        var size = 0L
        var offset = 0L
        for (item in info.visibleItemsInfo) {
            val itemRow = if (vertical) item.row else item.column
            if (itemRow == -1) continue
            itemKeys[item.index] = item.key
            val itemOffset = (if (vertical) item.offset.y else item.offset.x).toLong()
            val itemSize = (if (vertical) item.size.height else item.size.width).toLong()
            if (start >= 0 && itemRow == row) {
                size = max(size, itemSize)
                endItem = item.index + 1
            } else {
                if (start >= 0) addLine(start, endItem, size, offset)
                start = item.index
                endItem = item.index + 1
                row = itemRow
                size = itemSize
                offset = itemOffset
            }
        }
        if (start >= 0) addLine(start, endItem, size, offset)
    }

    private fun begin(total: Int, beforePx: Int, afterPx: Int, itemSpacing: Int, viewportPx: Int, reversed: Boolean) {
        val newSpacing = itemSpacing.toLong()
        if (total != this.total || newSpacing != spacing) resetMeasurements()
        spacing = newSpacing
        this.total = total
        before = beforePx.toLong()
        after = afterPx.toLong()
        viewport = viewportPx
        reverse = reversed
    }

    private fun resetMeasurements() {
        lines = 0
        sizeSum = 0L
        itemsSum = 0L
        end = 0
        lineOffsets[0] = 0L
        anchorStart = -1
        anchorOffset = 0L
        sampleLineSize = 0L
        sampleItemsPerLine = 1.0
        itemKeys.clear()
    }

    private fun addLine(start: Int, endItem: Int, size: Long, offset: Long) {
        if (pendingCount >= pendingStarts.size) {
            val capacity = max(pendingCount + 1, pendingStarts.size * 2)
            pendingStarts = pendingStarts.copyOf(capacity)
            pendingEnds = pendingEnds.copyOf(capacity)
            pendingSizes = pendingSizes.copyOf(capacity)
            pendingOffsets = pendingOffsets.copyOf(capacity)
        }
        pendingStarts[pendingCount] = start
        pendingEnds[pendingCount] = endItem
        pendingSizes[pendingCount] = size
        pendingOffsets[pendingCount] = offset
        pendingCount++
    }

    private fun commit() {
        if (pendingCount == 0) return
        var sizeAcc = 0L
        var itemAcc = 0
        for (k in 0 until pendingCount) {
            sizeAcc += pendingSizes[k]
            itemAcc += pendingEnds[k] - pendingStarts[k]
        }
        sampleLineSize = sizeAcc / pendingCount
        sampleItemsPerLine = if (itemAcc > 0) itemAcc.toDouble() / pendingCount else 1.0

        var rebuildFrom = lines
        for (k in 0 until pendingCount) {
            val start = pendingStarts[k]
            val endItem = pendingEnds[k]
            val size = pendingSizes[k]
            val known = lineOf(start)
            if (known >= 0) {
                if (lineSizes[known] != size) {
                    sizeSum += size - lineSizes[known]
                    lineSizes[known] = size
                    rebuildFrom = minOf(rebuildFrom, known)
                }
            } else {
                rebuildFrom = minOf(rebuildFrom, insert(start, endItem, size))
            }
            if (endItem > end) end = endItem
        }
        if (rebuildFrom < lines) rebuild(rebuildFrom)

        val target = firstVisibleIndex()
        var k = 0
        while (k < pendingCount - 1 && pendingEnds[k] <= target) k++
        anchorStart = pendingStarts[k]
        anchorOffset = pendingOffsets[k]
    }

    private fun insert(start: Int, endItem: Int, size: Long): Int {
        var low = 0
        var high = lines
        while (low < high) {
            val mid = (low + high) ushr 1
            if (lineStarts[mid] < start) low = mid + 1 else high = mid
        }
        val index = low
        val from = if (index == 0) 0 else lineEnds[index - 1]
        val nextStart = if (index < lines) lineStarts[index] else start
        val step = if (index < lines && nextStart > from) {
            lineGaps[index].toDouble() / (nextStart - from)
        } else {
            stepPerItem()
        }
        val gap = ((start - from).coerceAtLeast(0) * step).toLong()
        val remainingGap = if (index < lines) {
            (lineGaps[index] - ((endItem - from) * step).toLong()).coerceAtLeast(0L)
        } else {
            0L
        }

        if (lines >= lineStarts.size) {
            val capacity = max(lines + 1, lineStarts.size * 2)
            lineStarts = lineStarts.copyOf(capacity)
            lineEnds = lineEnds.copyOf(capacity)
            lineSizes = lineSizes.copyOf(capacity)
            lineGaps = lineGaps.copyOf(capacity)
        }
        if (lines + 1 >= lineOffsets.size) {
            lineOffsets = lineOffsets.copyOf(max(lines + 2, lineOffsets.size * 2))
        }
        lineStarts.copyInto(lineStarts, index + 1, index, lines)
        lineEnds.copyInto(lineEnds, index + 1, index, lines)
        lineSizes.copyInto(lineSizes, index + 1, index, lines)
        lineGaps.copyInto(lineGaps, index + 1, index, lines)
        lineStarts[index] = start
        lineEnds[index] = endItem
        lineSizes[index] = size
        lineGaps[index] = gap
        if (index < lines) lineGaps[index + 1] = remainingGap
        sizeSum += size
        itemsSum += endItem - start
        lines++
        return index
    }

    private fun rebuild(from: Int) {
        var offset = if (from == 0) 0L else lineOffsets[from - 1] + lineSizes[from - 1] + spacing
        var k = from
        while (k < lines) {
            lineOffsets[k] = offset + lineGaps[k]
            offset = lineOffsets[k] + lineSizes[k] + spacing
            k++
        }
        lineOffsets[lines] = offset
    }

    private fun lineOf(itemIndex: Int): Int {
        if (itemIndex < 0) return -1
        var low = 0
        var high = lines - 1
        var found = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lineStarts[mid] <= itemIndex) {
                found = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return if (found >= 0 && itemIndex < lineEnds[found]) found else -1
    }

    private fun contentSizePx(): Long {
        if (total <= 0) return before + after
        if (lines == 0) return before + after + (total * stepPerItem()).toLong()
        val remaining = (total - end).coerceAtLeast(0)
        return before + lineOffsets[lines] - spacing + (remaining * stepPerItem()).toLong() + after
    }

    private fun stepPerItem(): Double {
        val lineSize = if (lines > 0) sizeSum.toDouble() / lines else sampleLineSize.toDouble()
        val perLine = if (lines > 1) max(sampleItemsPerLine, itemsSum.toDouble() / lines) else sampleItemsPerLine
        return (lineSize + spacing) / perLine.coerceAtLeast(1.0)
    }

    private fun firstVisibleIndex(): Int = when (state) {
        is LazyListState -> state.firstVisibleItemIndex
        is LazyGridState -> state.firstVisibleItemIndex
        else -> 0
    }
}

private class ScrollStateMetrics(private val state: ScrollState) : MochiScrollIndicatorMetrics {
    override val viewportSize: Int
        get() = if (state.maxValue == Int.MAX_VALUE) Int.MAX_VALUE else state.viewportSize

    override val contentSize: Int
        get() {
            val maxVal = state.maxValue
            if (maxVal == Int.MAX_VALUE) return Int.MAX_VALUE
            return (state.viewportSize.toLong() + maxVal.toLong()).toIntClamped()
        }

    override val scrollOffset: Int
        get() = if (state.maxValue == Int.MAX_VALUE) Int.MAX_VALUE else state.value.coerceAtLeast(0)
}

private class PagerMetrics(private val state: PagerState) : MochiScrollIndicatorMetrics {
    override val viewportSize: Int
        get() {
            val info = state.layoutInfo
            return if (info.orientation == Orientation.Vertical) info.viewportSize.height else info.viewportSize.width
        }

    override val contentSize: Int
        get() {
            val info = state.layoutInfo
            val count = state.pageCount
            if (count <= 0) return 0
            val total = info.beforeContentPadding.toLong() +
                count.toLong() * info.pageSize.toLong() +
                (count - 1).coerceAtLeast(0).toLong() * info.pageSpacing.toLong() +
                info.afterContentPadding.toLong()
            return total.toIntClamped()
        }

    override val scrollOffset: Int
        get() {
            val info = state.layoutInfo
            val count = state.pageCount
            if (count <= 0) return 0
            val step = (info.pageSize + info.pageSpacing).toDouble()
            val raw = ((state.currentPage + state.currentPageOffsetFraction) * step).roundToInt().toLong()
            val range = (contentSize.toLong() - viewportSize.toLong()).coerceAtLeast(0L)
            val clamped = raw.coerceIn(0L, range)
            return (if (info.reverseLayout) range - clamped else clamped).toIntClamped()
        }
}

private class StaggeredGridMetrics(private val state: LazyStaggeredGridState) : MochiScrollIndicatorMetrics {
    override val viewportSize: Int
        get() {
            val info = state.layoutInfo
            return if (info.orientation == Orientation.Vertical) info.viewportSize.height else info.viewportSize.width
        }

    override val contentSize: Int
        get() {
            val info = state.layoutInfo
            val visible = info.visibleItemsInfo
            val total = info.totalItemsCount
            if (total <= 0 || visible.isEmpty()) return 0
            val vertical = info.orientation == Orientation.Vertical
            var minIdx = Int.MAX_VALUE
            var maxIdx = Int.MIN_VALUE
            var minStart = Int.MAX_VALUE
            var maxEnd = Int.MIN_VALUE
            for (item in visible) {
                val start = if (vertical) item.offset.y else item.offset.x
                val size = if (vertical) item.size.height else item.size.width
                if (item.index < minIdx) minIdx = item.index
                if (item.index > maxIdx) maxIdx = item.index
                if (start < minStart) minStart = start
                if (start + size > maxEnd) maxEnd = start + size
            }
            val span = (maxIdx - minIdx + 1).coerceAtLeast(1)
            val step = (maxEnd - minStart + info.mainAxisItemSpacing).toDouble() / span
            val est = info.beforeContentPadding.toLong() + (total * step).toLong() + info.afterContentPadding.toLong()
            return est.toIntClamped()
        }

    override val scrollOffset: Int
        get() {
            val info = state.layoutInfo
            val visible = info.visibleItemsInfo
            if (info.totalItemsCount <= 0 || visible.isEmpty()) return 0
            val vertical = info.orientation == Orientation.Vertical
            var minIdx = Int.MAX_VALUE
            var maxIdx = Int.MIN_VALUE
            var minStart = Int.MAX_VALUE
            var maxEnd = Int.MIN_VALUE
            for (item in visible) {
                val start = if (vertical) item.offset.y else item.offset.x
                val size = if (vertical) item.size.height else item.size.width
                if (item.index < minIdx) minIdx = item.index
                if (item.index > maxIdx) maxIdx = item.index
                if (start < minStart) minStart = start
                if (start + size > maxEnd) maxEnd = start + size
            }
            val span = (maxIdx - minIdx + 1).coerceAtLeast(1)
            val step = (maxEnd - minStart + info.mainAxisItemSpacing).toDouble() / span
            val range = (contentSize.toLong() - viewportSize.toLong()).coerceAtLeast(0L)
            val raw = (minIdx * step - minStart).toLong().coerceIn(0L, range)
            return raw.toIntClamped()
        }
}

internal fun createScrollIndicatorMetrics(state: ScrollableState): MochiScrollIndicatorMetrics? = when (state) {
    is LazyListState, is LazyGridState -> AccumulatedLayoutMetrics(state)
    is ScrollState -> ScrollStateMetrics(state)
    is PagerState -> PagerMetrics(state)
    is LazyStaggeredGridState -> StaggeredGridMetrics(state)
    else -> null
}

internal fun resolveScrollOrientation(state: ScrollableState, explicit: Orientation?): Orientation = explicit ?: when (state) {
    is LazyListState -> state.layoutInfo.orientation
    is LazyGridState -> state.layoutInfo.orientation
    is LazyStaggeredGridState -> state.layoutInfo.orientation
    is PagerState -> state.layoutInfo.orientation
    else -> Orientation.Vertical
}

internal fun defaultReverseScrolling(state: ScrollableState): Boolean = when (state) {
    is LazyListState -> state.layoutInfo.reverseLayout
    is LazyGridState -> state.layoutInfo.reverseLayout
    is LazyStaggeredGridState -> false
    is PagerState -> state.layoutInfo.reverseLayout
    else -> false
}

private fun Long.toIntClamped(): Int = when {
    this <= 0L -> 0
    this >= Int.MAX_VALUE -> Int.MAX_VALUE
    else -> toInt()
}
