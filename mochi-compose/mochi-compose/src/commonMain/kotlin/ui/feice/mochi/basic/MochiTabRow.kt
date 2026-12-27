// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.animate
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextMotion
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 页面里的一排文字标签，用来切换同一主题下的内容，例如「全部、未读、已归档」。
 * 切换应用的主要页面用 [MochiTabBar]，两到五个简短选项也可以用 [MochiSegmentedControl]。
 * 内容放在 `HorizontalPager` 里左右滑动时，用接收 `PagerState` 的重载。
 *
 * 选中状态由调用方保存。[selectedIndex] 改变后，下划线从原来的标签滑到新标签。
 *
 * @param tabs 标签文字。
 * @param selectedIndex 当前标签的序号，从 0 开始。超出范围时没有选中项，也不显示下划线。
 * @param onSelect 切换标签时调用，参数是新的序号。
 * @param scrollable 标签较多或文字较长时设为 `true`，可以横向滚动，选中的标签会滚到中间。为 `false` 时平分宽度。
 */
@Composable
public fun MochiTabRow(
    tabs: ImmutableList<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollable: Boolean = false,
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
) {
    val reduceMotion = mochiReduceMotion()
    val motion = remember { IndexTabRowMotion(selectedIndex, selectedIndex in tabs.indices) }
    LaunchedEffect(motion, selectedIndex, tabs.size, reduceMotion) {
        motion.moveTo(selectedIndex, selectedIndex in tabs.indices, reduceMotion)
    }
    TabRowImpl(motion, tabs, selectedIndex, onSelect, enabled, scrollable, colors, modifier)
}

/**
 * 与 `HorizontalPager` 联动的页内标签。左右滑动页面时，下划线和文字颜色跟着手指移动，点标签会翻到对应的页。
 *
 * 当前页保存在 [state] 里，不需要另外记录选中的序号。
 *
 * ```kotlin
 * val pager = rememberPagerState { tabs.size }
 * MochiTabRow(pager, tabs)
 * HorizontalPager(pager) { page -> … }
 * ```
 *
 * @param state 与 `HorizontalPager` 相同的状态。
 * @param tabs 标签文字，按页的顺序排列，数量与页数相同。
 * @param enabled 是否可以点标签翻页。为 `false` 时仍然跟随页面滑动。
 * @param scrollable 标签较多或文字较长时设为 `true`，可以横向滚动，翻页时标签行一起滚动。为 `false` 时平分宽度。
 */
@Composable
public fun MochiTabRow(
    state: PagerState,
    tabs: ImmutableList<String>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    scrollable: Boolean = false,
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
) {
    val scope = rememberCoroutineScope()
    val reduceMotion = mochiReduceMotion()
    val motion = remember(state) { PagerTabRowMotion(state) }
    TabRowImpl(motion, tabs, state.currentPage, { motion.select(scope, it, reduceMotion) }, enabled, scrollable, colors, modifier)
}

@Composable
private fun TabRowImpl(
    motion: TabRowMotion,
    tabs: ImmutableList<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    enabled: Boolean,
    scrollable: Boolean,
    colors: MochiTabBarColors,
    modifier: Modifier = Modifier,
) {
    var row = modifier.fillMaxWidth().selectableGroup().alpha(if (enabled) 1f else MochiDefaults.DisabledAlpha)
    if (scrollable) {
        val scroll = rememberScrollState()
        RevealSelection(motion, scroll, selectedIndex, tabs.size)
        row = row.centerOnResize(motion, scroll).horizontalScroll(scroll)
    }
    Layout(
        content = {
            tabs.forEachIndexed { index, title ->
                PageTab(motion, index, title, index == selectedIndex, { onSelect(index) }, enabled, colors, scrollable)
            }
        },
        modifier = row.drawBehind {
            val edges = motion.edges
            if (edges.size == 0) return@drawBehind
            val position = motion.shownPosition
            val presence = motion.presence
            val dx = edges.width(position) * IndicatorHalfFraction * presence
            if (dx <= 0f) return@drawBehind
            val start = edges.center(position)
            val x = if (layoutDirection == LayoutDirection.Rtl) size.width - start else start
            val stroke = MochiTabRowDefaults.IndicatorHeight.toPx()
            val y = edges.bottom - stroke / 2f
            // 收到零宽时圆头还有一个点，随宽度一起淡出
            drawLine(colors.selectedContent, Offset(x - dx, y), Offset(x + dx, y), stroke, StrokeCap.Round, alpha = presence)
        },
        measurePolicy = remember(motion, scrollable) { TabRowMeasurePolicy(motion, scrollable) },
    )
}

/** 选中项变化时把标签行滚过去。跟随分页时，每次位置变化都同步滚动。 */
@Composable
private fun RevealSelection(motion: TabRowMotion, scroll: ScrollState, selectedIndex: Int, count: Int) {
    val reduceMotion = mochiReduceMotion()
    val followsPager = motion is PagerTabRowMotion
    LaunchedEffect(motion, scroll, if (followsPager) -1 else selectedIndex, count, reduceMotion) {
        if (selectedIndex !in 0 until count) return@LaunchedEffect
        // 新增的标签要先测量，才知道滚到哪里
        snapshotFlow { motion.edges.size }.first { it == count }
        val position = if (followsPager) motion.shownPosition else selectedIndex.toFloat()
        val target = motion.edges.scrollFor(position, scroll).roundToInt()
        if (reduceMotion) scroll.scrollTo(target) else scroll.animateScrollTo(target, MochiMotionTokens.Settle)
    }
    if (followsPager) {
        LaunchedEffect(motion, scroll) {
            var last = motion.shownPosition
            snapshotFlow { motion.shownPosition }.collect { position ->
                val edges = motion.edges
                if (position != last && edges.size > 0 && !scroll.isScrollInProgress) {
                    // 用户可能先把标签行滑到了别处。翻页开头的一小段里逐渐消去这段距离，不会突然跳回中间
                    val away = scroll.value - edges.scrollFor(last, scroll)
                    val keep = (1f - abs(position - last) * CatchUpRate).coerceAtLeast(0f)
                    scroll.dispatchRawDelta(edges.scrollFor(position, scroll) + away * keep - scroll.value)
                }
                last = position
            }
        }
    }
}

/** 首次显示和宽度变化时，在绘制之前直接把选中的标签放到中间。 */
private fun Modifier.centerOnResize(motion: TabRowMotion, scroll: ScrollState): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    Snapshot.withoutReadObservation {
        val viewport = scroll.viewportSize
        if (motion.edges.size > 0 && viewport != motion.centeredViewport) {
            motion.centeredViewport = viewport
            scroll.dispatchRawDelta(motion.edges.scrollFor(motion.shownPosition, scroll) - scroll.value)
        }
    }
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

@Composable
private fun PageTab(
    motion: TabRowMotion,
    index: Int,
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    colors: MochiTabBarColors,
    scrollable: Boolean,
) {
    val previewOnly = LocalMochiPreviewOnly.current
    val tabShape = MochiTheme.shapes.small
    val tint = remember(motion, index, colors) {
        ColorProducer { lerp(colors.content, colors.selectedContent, motion.selection(index)) }
    }
    Box(
        Modifier
            .widthIn(min = MochiTabRowDefaults.MinHeight)
            .heightIn(min = MochiTabRowDefaults.MinHeight)
            .mochiFocusRing(tabShape, inset = 2.dp)
            .selectable(selected, null, mochiPressIndication(tabShape), enabled && !previewOnly, Role.Tab, onClick)
            .padding(horizontal = if (scrollable) MochiTabRowDefaults.HorizontalPadding else 4.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val base = MochiTheme.textStyles.labelLarge
        val style = remember(base) {
            base.copy(textAlign = TextAlign.Center, textMotion = base.textMotion ?: TextMotion.Animated)
        }
        if (LocalMochiFontCrossfade.current || style.brush != null) {
            Text(title, color = tint.invoke(), style = style)
        } else {
            // 颜色在绘制时读取，滑动中不重组也不重新排版
            BasicText(title, style = style, color = tint)
        }
    }
}

/** 下划线的位置来源。位置用标签序号表示，1.5 是第二个和第三个标签的正中间。 */
@Stable
private abstract class TabRowMotion {
    var edges: TabEdges by mutableStateOf(TabEdges.Empty)
    var centeredViewport = -1

    protected abstract val position: Float

    /** 0 表示没有选中项，下划线收到零宽。 */
    abstract val presence: Float

    // 标签刚减少时，位置可能还停在已经移除的标签上
    val shownPosition: Float get() = position.coerceIn(0f, lastIndex)

    protected val lastIndex: Float get() = (edges.size - 1).coerceAtLeast(0).toFloat()

    fun selection(index: Int): Float = (1f - abs(shownPosition - index)).coerceIn(0f, 1f) * presence
}

private class IndexTabRowMotion(index: Int, selected: Boolean) : TabRowMotion() {
    private val slide = MochiSpringState(index.coerceAtLeast(0).toFloat())
    private val reveal = MochiSpringState(if (selected) 1f else 0f)

    override val position: Float get() = slide.value
    override val presence: Float get() = reveal.value.coerceIn(0f, 1f)

    suspend fun moveTo(index: Int, selected: Boolean, reduceMotion: Boolean) {
        // 之前没有选中项时，下划线直接在新标签下长出来
        val appearing = reveal.value <= 0f
        coroutineScope {
            launch { reveal.moveTo(if (selected) 1f else 0f, reduceMotion) }
            launch { if (selected) slide.moveTo(index.toFloat(), reduceMotion || appearing) }
        }
    }

    private suspend fun MochiSpringState.moveTo(target: Float, immediate: Boolean) {
        if (immediate) snapTo(target) else animateTo(target, MochiMotionTokens.Settle)
    }
}

private class PagerTabRowMotion(private val state: PagerState) : TabRowMotion() {
    /** 下划线与分页位置相差几页。只在跨多页跳转时不为零。 */
    private var gap by mutableFloatStateOf(0f)
    private var selectJob: Job? = null
    private var gapJob: Job? = null

    override val position: Float get() = pagerPosition + gap

    // 页数多于标签时，滑到没有标签的页，下划线随之收起
    override val presence: Float get() = (1f - (position - lastIndex)).coerceIn(0f, 1f)

    private val pagerPosition: Float get() = state.currentPage + state.currentPageOffsetFraction

    fun select(scope: CoroutineScope, page: Int, reduceMotion: Boolean) {
        selectJob?.cancel()
        selectJob = scope.launch {
            if (reduceMotion) {
                gapJob?.cancel()
                gap = 0f
                state.scrollToPage(page)
                return@launch
            }
            val before = position
            val distance = page - before
            if (abs(distance) > DirectScrollPages && page in 0 until state.pageCount) {
                // 目标较远时分页器会先跳到目标旁边。先跳过去，再用 gap 补上差距，下划线才能从原处连续滑过去
                state.scrollToPage(page - distance.sign.toInt())
                gapJob?.cancel()
                gap = before - pagerPosition
                gapJob = scope.launch {
                    animate(gap, 0f, animationSpec = MochiMotionTokens.Settle) { value, _ -> gap = value }
                }
            }
            state.animateScrollToPage(page, animationSpec = MochiMotionTokens.Settle)
        }
    }
}

/** 各标签在整行里的位置，单位是像素，从阅读方向的起点算起。 */
private class TabEdges(private val starts: IntArray, private val widths: IntArray, val bottom: Int) {
    val size: Int get() = starts.size

    fun width(position: Float): Float = between(position) { widths[it].toFloat() }

    fun center(position: Float): Float = between(position) { starts[it] + widths[it] / 2f }

    /** 让 [position] 处在可见范围正中需要的滚动量，两端以能滚到的范围为限。 */
    fun scrollFor(position: Float, scroll: ScrollState): Float =
        (center(position) - scroll.viewportSize / 2f).coerceIn(0f, scroll.maxValue.toFloat())

    fun sameAs(other: TabEdges): Boolean =
        bottom == other.bottom && starts.contentEquals(other.starts) && widths.contentEquals(other.widths)

    private inline fun between(position: Float, value: (Int) -> Float): Float {
        val from = position.toInt().coerceIn(0, size - 1)
        val to = (from + 1).coerceAtMost(size - 1)
        val start = value(from)
        return start + (value(to) - start) * (position - from).coerceIn(0f, 1f)
    }

    companion object {
        val Empty = TabEdges(IntArray(0), IntArray(0), 0)
    }
}

/** 等宽或按内容宽度排成一行，同时记下每个标签的位置供下划线使用。 */
private class TabRowMeasurePolicy(private val motion: TabRowMotion, private val scrollable: Boolean) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val equal = !scrollable && constraints.hasBoundedWidth
        val placeables = measurables.mapIndexed { index, measurable ->
            val tab = if (equal) {
                val width = equalWidth(constraints.maxWidth, measurables.size, index)
                Constraints(minWidth = width, maxWidth = width, maxHeight = constraints.maxHeight)
            } else {
                Constraints(maxHeight = constraints.maxHeight)
            }
            measurable.measure(tab)
        }
        val widths = IntArray(placeables.size) { placeables[it].width }
        val starts = IntArray(placeables.size)
        for (i in 1 until starts.size) starts[i] = starts[i - 1] + widths[i - 1]
        val bottom = placeables.maxOfOrNull { it.height } ?: 0
        val edges = TabEdges(starts, widths, bottom)
        if (!Snapshot.withoutReadObservation { motion.edges.sameAs(edges) }) motion.edges = edges
        val width = widths.sum().coerceIn(constraints.minWidth, constraints.maxWidth)
        return layout(width, bottom.coerceIn(constraints.minHeight, constraints.maxHeight)) {
            // 大字号下有的标签会折成两行，其余标签跟它居中对齐
            placeables.forEachIndexed { index, tab -> tab.placeRelative(starts[index], (bottom - tab.height) / 2) }
        }
    }

    // 默认的固有尺寸会走一遍 measure，把试算的位置当成真实位置记下来
    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        rowWidth(measurables.map { it.minIntrinsicWidth(height) })

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int =
        rowWidth(measurables.map { it.maxIntrinsicWidth(height) })

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.withIndex().maxOfOrNull { (i, tab) -> tab.minIntrinsicHeight(tabWidth(width, measurables.size, i)) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurables: List<IntrinsicMeasurable>, width: Int): Int =
        measurables.withIndex().maxOfOrNull { (i, tab) -> tab.maxIntrinsicHeight(tabWidth(width, measurables.size, i)) } ?: 0

    private fun rowWidth(tabs: List<Int>): Int = if (scrollable) tabs.sum() else (tabs.maxOrNull() ?: 0) * tabs.size

    private fun tabWidth(width: Int, count: Int, index: Int): Int =
        if (scrollable || width == Constraints.Infinity) Constraints.Infinity else equalWidth(width, count, index)

    /** 除不尽时，前几个标签各多一个或少一个像素，总宽正好占满。 */
    private fun equalWidth(total: Int, count: Int, index: Int): Int {
        val base = (total / count.toFloat()).roundToInt()
        val spare = total - base * count
        return (base + if (index < abs(spare)) spare.sign else 0).coerceAtLeast(0)
    }
}

/** 下划线半长占标签宽度的比例，整条是 0.64。 */
private const val IndicatorHalfFraction = 0.32f

/** 标签行偏离中间时，翻过四分之一页就补回来。 */
private const val CatchUpRate = 4f

/** 目标在两页以内时分页器会一路滚过去，更远时先跳到目标旁边。 */
private const val DirectScrollPages = 2f
