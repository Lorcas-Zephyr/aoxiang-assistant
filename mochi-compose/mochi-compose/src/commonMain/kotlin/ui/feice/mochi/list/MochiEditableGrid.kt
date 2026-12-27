// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.forPixels
import ui.feice.mochi.effect.content.mochiAnimateHeight
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 可以长按拖动排序的卡片网格，适合快捷操作、小工具等数量不多的内容。每张卡片还可以占用多列。
 * 数据很多时应使用懒加载网格，这里会一次创建所有卡片。
 *
 * 拖动时只显示预览，松手后才调用 [onMove]，需要由调用方更新 [items]。
 *
 * @param items 卡片数据。
 * @param key 返回每张卡片的标识，不能重复，也不能随位置变化。
 * @param onMove 拖动结束后调用，把第 `from` 项移到 `to` 的位置。
 * @param editing 是否可以拖动和调整宽度，不影响点击。
 * @param span 每张卡片占几列。空间不足时会自动减少。
 * @param onSpanChange 用户调整宽度时调用。传 `null` 时不能调整。
 * @param onItemClick 点击卡片时调用。
 * @param scrollState 外层页面的滚动状态。传入后，拖到屏幕边缘时页面会自动滚动。
 * @param minColumnWidth 每列的最小宽度，用来决定显示几列。
 * @param rowHeight 每行高度。
 * @param spacing 卡片之间的距离。
 * @param actionLabels 读屏使用的排序和调整宽度的操作名称。
 * @param content 卡片内容，参数是数据和实际占用的列数。
 */
@Composable
public fun <T> MochiEditableGrid(
    items: ImmutableList<T>,
    key: (T) -> Any,
    onMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
    editing: Boolean = true,
    span: (T) -> Int = { 1 },
    onSpanChange: ((item: T, span: Int) -> Unit)? = null,
    onItemClick: ((T) -> Unit)? = null,
    scrollState: ScrollableState? = null,
    minColumnWidth: Dp = MochiEditableGridDefaults.MinColumnWidth,
    rowHeight: Dp = MochiEditableGridDefaults.RowHeight,
    spacing: Dp = MochiEditableGridDefaults.Spacing,
    actionLabels: MochiGridActionLabels = MochiEditableGridDefaults.actionLabels(),
    content: @Composable BoxScope.(item: T, span: Int) -> Unit,
) {
    require(minColumnWidth.value.isFinite() && minColumnWidth >= MochiEditableGridDefaults.HandleSize)
    require(rowHeight.value.isFinite() && rowHeight >= MochiEditableGridDefaults.HandleSize)
    require(spacing.value.isFinite() && spacing >= 0.dp)
    val keys = items.map(key)
    val spans = items.map(span)
    require(keys.distinct().size == items.size) { "Each grid item must have a unique key" }
    require(spans.all { it > 0 }) { "Spans must be positive" }
    val currentMove by rememberUpdatedState(onMove)
    val currentResize by rememberUpdatedState(onSpanChange)
    val currentItems by rememberUpdatedState(items)
    val haptics = rememberMochiHaptics()
    val reduce = mochiReduceMotion()
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        require(constraints.hasBoundedWidth) { "MochiEditableGrid requires a bounded width" }
        if (constraints.maxWidth == 0) return@BoxWithConstraints
        val metrics = with(density) {
            GridMetrics(constraints.maxWidth, minColumnWidth.roundToPx(), rowHeight.roundToPx(), spacing.roundToPx(), rtl)
        }
        val resizable = onSpanChange != null && metrics.columns > 1
        val session = remember(keys, spans, metrics, editing, resizable) { GridSession(metrics, spans) }
        val active = session.drag
        val preview = session.preview()
        val move: (Int, Int) -> Unit = { from, to -> currentMove(from, to) }
        val resize: (Int, Int) -> Unit = { index, count -> currentResize?.invoke(currentItems[index], count) }
        LaunchedEffect(active, scrollState) {
            if (active != null && scrollState != null) {
                val edge = with(density) { MochiEditableGridDefaults.ScrollEdge.toPx() }
                val speed = with(density) { MochiEditableGridDefaults.MaxScrollSpeed.toPx() }
                session.autoScroll(scrollState, edge, speed, haptics)
            }
        }
        val input = if (editing) {
            Modifier.pointerInput(session) { gridGestures(session, resizable, haptics, move, resize) }
        } else {
            Modifier
        }
        Layout(
            modifier = Modifier
                .fillMaxWidth()
                .mochiAnimateHeight(enabled = !reduce)
                .onGloballyPositioned { session.coordinates = it }
                .semantics {
                    val rows = (preview.height + metrics.gap) / (metrics.rowHeight + metrics.gap)
                    collectionInfo = CollectionInfo(rows, metrics.columns)
                }
                .then(input),
            content = {
                preview.cells.forEach { cell ->
                    val index = cell.source
                    val item = items[index]
                    androidx.compose.runtime.key(keys[index]) {
                        val motion = remember { GridCardMotion(cell) }
                        DisposableEffect(session) {
                            session.cards[index] = motion
                            onDispose { session.cards.remove(index) }
                        }
                        val dragging = active != null && active.cell.source == index && !active.resizing
                        AnimateGridCard(motion, cell, dragging, reduce)
                        val shape = MochiEditableGridDefaults.Shape
                        val raisedShadow = MochiTheme.shadows.raised
                        val dark = MochiTheme.colorScheme.isDark
                        val shadowColor = MochiTheme.colorScheme.shadow
                        val cardColor = MochiDefaults.groupedContainer()
                        MochiSurface(
                            modifier = Modifier
                                .layoutId(motion)
                                .drawBehind {
                                    val lift = motion.lift.value.coerceIn(0f, 1f)
                                    if (lift > 0.001f) {
                                        drawMochiShadow(
                                            rect = Rect(Offset.Zero, size),
                                            cornerRadius = MochiListDefaults.SectionCorner.toPx(),
                                            shadow = raisedShadow.resolve(this, dark, lift),
                                            color = shadowColor,
                                            opaqueInterior = cardColor.alpha >= 1f,
                                        )
                                    }
                                }
                                .gridActions(cell, metrics, items.size, editing, resizable, actionLabels, move, resize),
                            shape = shape,
                            color = cardColor,
                            contentColor = MochiTheme.colorScheme.onSurface,
                            onClick = onItemClick?.let { click -> { click(item) } },
                        ) {
                            content(item, cell.span)
                            MochiBlurVisibility(editing && resizable, Modifier.align(Alignment.BottomEnd)) {
                                ResizeHandle(rtl)
                            }
                        }
                    }
                }
            },
        ) { measurables, limits ->
            val motions = measurables.map { it.layoutId as GridCardMotion }
            val children = measurables.mapIndexed { i, child ->
                val width = motions[i].width.value.roundToInt().coerceIn(1, metrics.width)
                child.measure(Constraints.fixed(width, metrics.rowHeight))
            }
            layout(metrics.width, preview.height.coerceIn(limits.minHeight, limits.maxHeight)) {
                children.forEachIndexed { i, child ->
                    val motion = motions[i]
                    val held = active?.takeIf { it.motion === motion && !it.resizing }
                    val dragging = held != null
                    val point = held?.location ?: motion.position
                    val x = point.x.roundToInt()
                    val y = point.y.roundToInt()
                    val lift = motion.lift.value.coerceIn(0f, 1f)
                    if (lift > 0f) {
                        child.placeWithLayer(x, y, zIndex = if (dragging) 2f else 1f) {
                            scaleX = 1f + 0.03f * lift
                            scaleY = scaleX
                        }
                    } else {
                        child.place(x, y, zIndex = if (dragging) 2f else 0f)
                    }
                }
            }
        }
    }
}

@Composable
private fun ResizeHandle(rtl: Boolean) {
    Box(Modifier.size(MochiEditableGridDefaults.HandleSize), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .rotate(if (rtl) 45f else -45f)
                .size(18.dp, 3.dp)
                .background(MochiTheme.colorScheme.onSurfaceVariant, MochiCapsule),
        )
    }
}

private val GridPlacementSpring = MochiMotionTokens.Control.forPixels()

@Composable
private fun AnimateGridCard(motion: GridCardMotion, cell: GridSlot, dragging: Boolean, reduce: Boolean) {
    val flight = motion.flight
    val bounds = cell.bounds
    LaunchedEffect(flight, bounds.left, bounds.top, dragging, reduce) {
        if (!dragging) {
            val initial = flight.release
            flight.release = null
            launch { flight.x.follow(bounds.left.toFloat(), reduce, initial?.x) }
            flight.y.follow(bounds.top.toFloat(), reduce, initial?.y)
        }
    }
    LaunchedEffect(bounds.width, reduce) {
        motion.width.follow(bounds.width.toFloat(), reduce)
    }
    LaunchedEffect(dragging, reduce) {
        if (reduce) motion.lift.snapTo(0f) else motion.lift.animateTo(if (dragging) 1f else 0f)
    }
}

private suspend fun MochiSpringState.follow(target: Float, reduce: Boolean, speed: Float? = null) {
    if (reduce) {
        snapTo(target)
    } else if (value != target || (speed ?: velocity) != 0f) {
        animateTo(target, GridPlacementSpring, initialVelocity = speed)
    }
}

private fun Modifier.gridActions(
    cell: GridSlot,
    metrics: GridMetrics,
    size: Int,
    editing: Boolean,
    resizable: Boolean,
    labels: MochiGridActionLabels,
    move: (Int, Int) -> Unit,
    resize: (Int, Int) -> Unit,
): Modifier = semantics(mergeDescendants = true) {
    val start = if (metrics.rtl) metrics.width - cell.bounds.right else cell.bounds.left
    val row = cell.bounds.top / (metrics.rowHeight + metrics.gap)
    collectionItemInfo = CollectionItemInfo(row, 1, (start / metrics.pitch).roundToInt(), cell.span)
    if (editing) {
        val index = cell.source
        customActions = buildList {
            if (index > 0) add(gridAction(labels.earlier) { move(index, index - 1) })
            if (index < size - 1) add(gridAction(labels.later) { move(index, index + 1) })
            if (resizable && cell.span < metrics.columns) add(gridAction(labels.wider) { resize(index, cell.span + 1) })
            if (resizable && cell.span > 1) add(gridAction(labels.narrower) { resize(index, cell.span - 1) })
        }
    }
}

private fun gridAction(label: String, change: () -> Unit): CustomAccessibilityAction = CustomAccessibilityAction(label) {
    change()
    true
}
