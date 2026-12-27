// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.scroll

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.SuspendingPointerInputModifierNode
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.ReceiveChannel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.effect.overscroll.MochiOverscrollEffect
import ui.feice.mochi.theme.LocalMochiColorScheme

private val IndicatorEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/** 仅在手势起止边界翻转，通过归属令牌防止已取消的旧手势误清新一轮拖拽。 */
internal class ScrollIndicatorDragState {
    var active by mutableStateOf(false)
        private set
    private var owner: Any? = null

    fun start(token: Any) {
        owner = token
        active = true
    }

    fun finish(token: Any): Boolean {
        if (owner !== token) return false
        owner = null
        active = false
        return true
    }
}

internal class ScrollIndicatorDragSample(val scroll: Float, val pointer: Float)

/**
 * 按 `pointerDelta * content / track` 增量映射滑块位移，使未测量行导致的预估总长修正只作用于后续移动，
 * 不会让静止手指下的内容发生跳变。
 */
internal class ScrollIndicatorDragMapping(private var lastPosition: Float) {
    fun sample(position: Float, content: Int, viewport: Int, track: Float, reverse: Boolean): ScrollIndicatorDragSample? {
        val previous = lastPosition
        lastPosition = position
        if (!position.isFinite() || !previous.isFinite()) return null
        val pointer = position - previous
        if (pointer == 0f) return null
        if (content == Int.MAX_VALUE || viewport == Int.MAX_VALUE || viewport <= 0 || !track.isFinite() || track <= 0f) {
            return null
        }
        if (content <= viewport) return ScrollIndicatorDragSample(0f, pointer)
        val result = (pointer.toDouble() * content / track * if (reverse) -1 else 1).toFloat()
        return result.takeIf { it.isFinite() }?.let { ScrollIndicatorDragSample(it, pointer) }
    }
}

internal suspend fun runScrollIndicatorDrag(
    state: ScrollableState,
    positions: ReceiveChannel<Float>,
    initialPosition: Float,
    metrics: () -> MochiScrollIndicatorMetrics?,
    track: () -> Float,
    reverse: () -> Boolean,
    vertical: Boolean,
    overscrollEffect: OverscrollEffect?,
    onStarted: () -> Unit,
    onFinished: () -> Unit,
) {
    var started = false
    try {
        state.scroll(MutatePriority.UserInput) {
            started = true
            onStarted()
            val mapping = ScrollIndicatorDragMapping(initialPosition)
            for (position in positions) {
                val current = metrics()
                val sample = mapping.sample(
                    position = position,
                    content = current?.contentSize ?: Int.MAX_VALUE,
                    viewport = current?.viewportSize ?: Int.MAX_VALUE,
                    track = track(),
                    reverse = reverse(),
                ) ?: continue
                if (overscrollEffect == null) {
                    scrollBy(sample.scroll)
                    continue
                }
                val gain = abs(sample.scroll / sample.pointer)
                val flip = if (reverse()) 1f else -1f
                overscrollEffect.applyToScroll(
                    offsetOf(-sample.pointer, vertical),
                    NestedScrollSource.UserInput,
                ) { available ->
                    if (gain <= 0f) {
                        Offset.Zero
                    } else {
                        val consumed = scrollBy(axisValue(available, vertical) * flip * gain)
                        offsetOf(consumed * flip / gain, vertical)
                    }
                }
            }
        }
    } finally {
        if (started) onFinished()
        if (started && overscrollEffect != null) {
            withContext(NonCancellable) {
                overscrollEffect.applyToFling(Velocity.Zero) { Velocity.Zero }
            }
        }
    }
}

private fun offsetOf(value: Float, vertical: Boolean): Offset = if (vertical) Offset(0f, value) else Offset(value, 0f)

private fun axisValue(offset: Offset, vertical: Boolean): Float = if (vertical) offset.y else offset.x

internal suspend fun AwaitPointerEventScope.awaitIndicatorLongPress(down: PointerInputChange, timeoutMillis: Long): PointerInputChange? {
    var latest = down
    val early = withTimeoutOrNull(timeoutMillis) {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            if (event.changes.any { it.id != down.id && it.pressed }) return@withTimeoutOrNull true
            val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
            if (!change.pressed ||
                change.isConsumed ||
                (change.position - down.position).getDistance() > viewConfiguration.touchSlop ||
                change.position.x < 0f ||
                change.position.y < 0f ||
                change.position.x > size.width ||
                change.position.y > size.height
            ) {
                return@withTimeoutOrNull true
            }
            latest = change
            if (awaitPointerEvent(PointerEventPass.Final).changes.any { it.isConsumed }) {
                return@withTimeoutOrNull true
            }
        }
        @Suppress("UNREACHABLE_CODE")
        false
    }
    return if (early == null) latest else null
}

private class OutlineCache {
    var width: Float = Float.NaN
    var length: Float = Float.NaN
    var shape: Shape? = null
    var direction: LayoutDirection? = null
    var densityValue: Float = Float.NaN
    var outline: Outline? = null

    fun obtain(shape: Shape, barSize: Size, direction: LayoutDirection, scope: ContentDrawScope): Outline {
        val existing = outline
        if (existing != null &&
            this.shape == shape &&
            this.width == barSize.width &&
            this.length == barSize.height &&
            this.direction == direction &&
            this.densityValue == scope.density
        ) {
            return existing
        }
        return shape.createOutline(barSize, direction, scope).also {
            this.shape = shape
            this.width = barSize.width
            this.length = barSize.height
            this.direction = direction
            this.densityValue = scope.density
            this.outline = it
        }
    }
}

private fun ContentDrawScope.drawIndicatorThumb(
    metrics: MochiScrollIndicatorMetrics?,
    vertical: Boolean,
    spec: MochiScrollIndicatorSpec,
    extraInsets: androidx.compose.foundation.layout.PaddingValues?,
    color: Color,
    overscrollPx: Float,
    opacity: Float,
    expansion: Float,
    outlineCache: OutlineCache,
) {
    if (metrics == null || !opacity.isFinite() || opacity <= 0f) return
    val normalWidth = spec.thickness.toPx()
    val expandedWidth = spec.expandedThickness.toPx()
    val width = normalWidth + (expandedWidth - normalWidth) * expansion.coerceIn(0f, 1f)
    if (!width.isFinite() || width <= 0f) return

    val viewport = metrics.viewportSize
    val content = metrics.contentSize
    val offset = metrics.scrollOffset
    if (viewport == Int.MAX_VALUE || content == Int.MAX_VALUE || offset == Int.MAX_VALUE) return

    val extent = if (vertical) size.height else size.width
    if (viewport <= 0 || abs(extent - viewport) > 1f) return

    val rtl = layoutDirection == LayoutDirection.Rtl
    val insets = spec.resolveInsets(this, layoutDirection, vertical, extraInsets)
    val axisStart = if (vertical) {
        insets.top
    } else if (rtl) {
        insets.right
    } else {
        insets.left
    }
    val axisEnd = if (vertical) {
        insets.bottom
    } else if (rtl) {
        insets.left
    } else {
        insets.right
    }
    val bar = calculateMochiScrollIndicator(
        viewportSizePx = extent,
        contentSizePx = content.toFloat(),
        scrollOffsetPx = offset.toFloat(),
        overscrollPx = overscrollPx,
        density = density,
        startInsetPx = axisStart,
        endInsetPx = axisEnd,
        reverseAxis = !vertical && rtl,
        minimumLengthPx = spec.minimumLength.toPx(),
        minimumOverscrollLengthPx = spec.minimumOverscrollLength.toPx(),
    )
    if (!bar.isVisible) return

    val cross = if (vertical) {
        if (rtl) insets.left else size.width - insets.right - width
    } else {
        size.height - insets.bottom - width
    }
    if (!cross.isFinite() || cross < 0f) return

    val origin = if (vertical) Offset(cross, bar.startPx) else Offset(bar.startPx, cross)
    val barSize = if (vertical) Size(width, bar.lengthPx) else Size(bar.lengthPx, width)
    val outline = outlineCache.obtain(spec.shape, barSize, layoutDirection, this)
    translate(origin.x, origin.y) {
        drawOutline(outline, color, alpha = opacity.coerceAtMost(1f))
    }
}

internal class DrawOnlyScrollIndicatorNode(
    private var metrics: MochiScrollIndicatorMetrics?,
    private var orientation: Orientation,
    private var spec: MochiScrollIndicatorSpec,
    private var overscroll: () -> Float,
    private var alpha: () -> Float,
    private var expansion: () -> Float,
) : Modifier.Node(),
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {
    private val outlineCache = OutlineCache()

    fun update(
        metrics: MochiScrollIndicatorMetrics?,
        orientation: Orientation,
        spec: MochiScrollIndicatorSpec,
        overscroll: () -> Float,
        alpha: () -> Float,
        expansion: () -> Float,
    ) {
        this.metrics = metrics
        this.orientation = orientation
        this.spec = spec
        this.overscroll = overscroll
        this.alpha = alpha
        this.expansion = expansion
        invalidateDraw()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val resolvedColor = spec.color.takeOrElse {
            currentValueOf(LocalMochiColorScheme).onSurface.copy(alpha = MochiScrollIndicatorDefaults.Alpha)
        }
        val reduceMotion = isReduceMotion()
        drawIndicatorThumb(
            metrics = metrics,
            vertical = orientation == Orientation.Vertical,
            spec = spec,
            extraInsets = null,
            color = resolvedColor,
            overscrollPx = if (reduceMotion) 0f else overscroll(),
            opacity = alpha(),
            expansion = expansion(),
            outlineCache = outlineCache,
        )
    }
}

internal class ScrollIndicatorNode(
    private var state: ScrollableState,
    private var explicitOrientation: Orientation?,
    private var spec: MochiScrollIndicatorSpec,
    private var extraInsets: androidx.compose.foundation.layout.PaddingValues?,
    private var reverseScrolling: Boolean?,
    private var overscroll: (() -> Float)?,
    private var overscrollEffect: OverscrollEffect?,
    private var onDraggingChanged: (Boolean) -> Unit,
) : DelegatingNode(),
    DrawModifierNode,
    PointerInputModifierNode,
    CompositionLocalConsumerModifierNode {

    private var metrics: MochiScrollIndicatorMetrics? = createScrollIndicatorMetrics(state)
    private val dragState = ScrollIndicatorDragState()
    private val alphaAnim = Animatable(0f)
    private val expansionAnim = Animatable(0f)
    private val outlineCache = OutlineCache()
    private var alphaJob: Job? = null
    private var expandJob: Job? = null

    private val pointerNode = delegate(
        SuspendingPointerInputModifierNode {
            if (!spec.draggable) return@SuspendingPointerInputModifierNode
            runPointerLoop()
        },
    )

    override fun onAttach() {
        startObservers()
    }

    override fun onDetach() {
        alphaJob?.cancel()
        alphaJob = null
        expandJob?.cancel()
        expandJob = null
    }

    fun update(
        state: ScrollableState,
        explicitOrientation: Orientation?,
        spec: MochiScrollIndicatorSpec,
        extraInsets: androidx.compose.foundation.layout.PaddingValues?,
        reverseScrolling: Boolean?,
        overscroll: (() -> Float)?,
        overscrollEffect: OverscrollEffect?,
        onDraggingChanged: (Boolean) -> Unit,
    ) {
        val stateChanged = this.state != state
        val timingChanged = this.spec.autoHideMillis != spec.autoHideMillis ||
            this.spec.fadeInMillis != spec.fadeInMillis ||
            this.spec.fadeOutMillis != spec.fadeOutMillis
        val pointerChanged = stateChanged ||
            this.explicitOrientation != explicitOrientation ||
            this.spec != spec ||
            this.extraInsets != extraInsets ||
            this.overscrollEffect !== overscrollEffect

        this.state = state
        this.explicitOrientation = explicitOrientation
        this.spec = spec
        this.extraInsets = extraInsets
        this.reverseScrolling = reverseScrolling
        this.overscroll = overscroll
        this.overscrollEffect = overscrollEffect
        this.onDraggingChanged = onDraggingChanged

        if (stateChanged) {
            metrics = createScrollIndicatorMetrics(state)
        }
        if (isAttached && (stateChanged || timingChanged)) {
            startObservers()
        }
        if (pointerChanged) {
            pointerNode.resetPointerInputHandler()
        }
        invalidateDraw()
    }

    private fun currentVertical(): Boolean = resolveScrollOrientation(state, explicitOrientation) == Orientation.Vertical

    private fun currentOverscrollPx(): Float {
        val explicit = overscroll
        if (explicit != null) return explicit()
        val mochiEffect = overscrollEffect as? MochiOverscrollEffect ?: return 0f
        return if (currentVertical()) mochiEffect.offset.y else mochiEffect.offset.x
    }

    private fun startObservers() {
        alphaJob?.cancel()
        expandJob?.cancel()
        alphaJob = coroutineScope.launch {
            snapshotFlow {
                dragState.active || state.isScrollInProgress || currentOverscrollPx() != 0f
            }.collectLatest { active ->
                val reduceMotion = isReduceMotion()
                if (active) {
                    if (spec.fadeInMillis <= 0 || reduceMotion) {
                        alphaAnim.snapTo(1f)
                    } else {
                        alphaAnim.animateTo(1f, tween(spec.fadeInMillis, easing = IndicatorEasing))
                    }
                } else {
                    delay(spec.autoHideMillis.milliseconds)
                    if (spec.fadeOutMillis <= 0 || reduceMotion) {
                        alphaAnim.snapTo(0f)
                    } else {
                        alphaAnim.animateTo(0f, tween(spec.fadeOutMillis, easing = IndicatorEasing))
                    }
                }
            }
        }
        expandJob = coroutineScope.launch {
            snapshotFlow { dragState.active }.collectLatest { dragging ->
                val goal = if (dragging) 1f else 0f
                if (isReduceMotion()) {
                    expansionAnim.snapTo(goal)
                } else {
                    val millis = if (dragging) {
                        MochiScrollIndicatorDefaults.ExpandMillis
                    } else {
                        MochiScrollIndicatorDefaults.RetractMillis
                    }
                    expansionAnim.animateTo(goal, tween(millis, easing = IndicatorEasing))
                }
            }
        }
    }

    private suspend fun PointerInputScope.runPointerLoop() {
        fun vertical(): Boolean = currentVertical()
        fun rtl(): Boolean = currentValueOf(LocalLayoutDirection) == LayoutDirection.Rtl
        fun extent(vert: Boolean): Float = if (vert) size.height.toFloat() else size.width.toFloat()
        fun axis(p: Offset, vert: Boolean): Float = if (vert) p.y else p.x
        fun track(vert: Boolean, isRtl: Boolean): Float {
            val dir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            val ins = spec.resolveInsets(this, dir, vert, extraInsets)
            val axisStart = if (vert) {
                ins.top
            } else if (isRtl) {
                ins.right
            } else {
                ins.left
            }
            val axisEnd = if (vert) {
                ins.bottom
            } else if (isRtl) {
                ins.left
            } else {
                ins.right
            }
            return extent(vert) - axisStart.coerceAtLeast(0f) - axisEnd.coerceAtLeast(0f)
        }
        fun hit(position: Offset): Boolean {
            if (alphaAnim.value <= 0f) return false
            val current = metrics ?: return false
            val vert = vertical()
            val isRtl = rtl()
            val ext = extent(vert)
            if (current.viewportSize == Int.MAX_VALUE ||
                current.contentSize == Int.MAX_VALUE ||
                current.scrollOffset == Int.MAX_VALUE ||
                abs(current.viewportSize - ext) > 1f
            ) {
                return false
            }
            val dir = if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
            val ins = spec.resolveInsets(this, dir, vert, extraInsets)
            val axisStart = if (vert) {
                ins.top
            } else if (isRtl) {
                ins.right
            } else {
                ins.left
            }
            val axisEnd = if (vert) {
                ins.bottom
            } else if (isRtl) {
                ins.left
            } else {
                ins.right
            }
            val reduce = isReduceMotion()
            val bar = calculateMochiScrollIndicator(
                viewportSizePx = ext,
                contentSizePx = current.contentSize.toFloat(),
                scrollOffsetPx = current.scrollOffset.toFloat(),
                overscrollPx = if (reduce) 0f else currentOverscrollPx(),
                density = density,
                startInsetPx = axisStart,
                endInsetPx = axisEnd,
                reverseAxis = !vert && isRtl,
                minimumLengthPx = spec.minimumLength.toPx(),
                minimumOverscrollLengthPx = spec.minimumOverscrollLength.toPx(),
            )
            if (!bar.isVisible) return false
            val normalWidth = spec.thickness.toPx()
            val expandedWidth = spec.expandedThickness.toPx()
            val width = normalWidth + (expandedWidth - normalWidth) * expansionAnim.value.coerceIn(0f, 1f)
            val slop = spec.dragHitSlop.toPx()
            if (!width.isFinite() || width <= 0f || !slop.isFinite()) return false
            val crossStart = if (vert) {
                if (isRtl) ins.left else size.width - ins.right - width
            } else {
                size.height - ins.bottom - width
            }
            val cross = if (vert) position.x else position.y
            val along = axis(position, vert)
            return position.x >= 0f &&
                position.y >= 0f &&
                position.x <= size.width &&
                position.y <= size.height &&
                along >= bar.startPx - slop &&
                along <= bar.endPx + slop &&
                cross >= crossStart - slop &&
                cross <= crossStart + width + slop
        }

        coroutineScope {
            val workerScope = this
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (down.isConsumed || currentEvent.changes.count { it.pressed } != 1 || !hit(down.position)) {
                    return@awaitEachGesture
                }
                down.consume()
                awaitPointerEvent(PointerEventPass.Final)
                val press = awaitIndicatorLongPress(down, spec.longPressMillis) ?: return@awaitEachGesture
                if (!hit(press.position)) return@awaitEachGesture
                val vert = vertical()
                val positions = Channel<Float>(Channel.CONFLATED)
                val token = Any()
                val worker = workerScope.launch(start = CoroutineStart.UNDISPATCHED) {
                    runScrollIndicatorDrag(
                        state = state,
                        positions = positions,
                        initialPosition = axis(press.position, vert),
                        metrics = { metrics },
                        track = { track(vert, rtl()) },
                        reverse = { (!vert && rtl()) xor (reverseScrolling ?: defaultReverseScrolling(state)) },
                        vertical = vert,
                        overscrollEffect = overscrollEffect,
                        onStarted = {
                            dragState.start(token)
                            onDraggingChanged(true)
                            currentValueOf(LocalHapticFeedback).performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onFinished = {
                            if (dragState.finish(token)) onDraggingChanged(false)
                        },
                    )
                }
                var released = false
                try {
                    while (worker.isActive) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (!worker.isActive) break
                        if (event.changes.any { it.id != down.id && it.pressed }) break
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.isConsumed) break
                        positions.trySend(axis(change.position, vert))
                        change.consume()
                        if (!change.pressed) {
                            released = true
                            break
                        }
                    }
                } finally {
                    if (released) {
                        positions.close()
                    } else {
                        positions.cancel()
                        worker.cancel()
                    }
                }
            }
        }
    }

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        pointerNode.onPointerEvent(pointerEvent, pass, bounds)
    }

    override fun onCancelPointerInput() {
        pointerNode.onCancelPointerInput()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val resolvedColor = spec.color.takeOrElse {
            currentValueOf(LocalMochiColorScheme).onSurface.copy(alpha = MochiScrollIndicatorDefaults.Alpha)
        }
        val reduceMotion = isReduceMotion()
        drawIndicatorThumb(
            metrics = metrics,
            vertical = currentVertical(),
            spec = spec,
            extraInsets = extraInsets,
            color = resolvedColor,
            overscrollPx = if (reduceMotion) 0f else currentOverscrollPx(),
            opacity = alphaAnim.value,
            expansion = expansionAnim.value,
            outlineCache = outlineCache,
        )
    }
}
