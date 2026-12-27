// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.effect.content.forPixels
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.shape.G2RectClipShape
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.smoothstep

/** 横向滑动接手的横纵位移比阈值，避免斜滑滚列表误触卡片移除。 */
internal const val CardStackHorizontalAngleRatio: Float = 1.35f

/** 新卡片从顶部进入时的初始缩放比例。 */
internal const val CardEnterStartScale: Float = 0.92f

/** 新卡片从顶部进入时的初始上移距离。 */
internal val CardEnterSlideOffset: Dp = 12.dp

/**
 * 单张卡片的进出场、横滑位移与当前帧层深缓存。
 *
 * 层深与高度裁剪由父级 [MochiCardStack] 在测量阶段写入，绘制与图形层阶段直接按帧读取，
 * 折叠与展开全程无需重组卡片内容子树。
 */
@Stable
internal class CardStackEntryState(initialEntered: Boolean) {
    val enterAnim: Animatable<Float, AnimationVector1D> = Animatable(if (initialEntered) 1f else 0f)
    val offsetX: Animatable<Float, AnimationVector1D> = Animatable(0f)
    val collapsePresence: Animatable<Float, AnimationVector1D> = Animatable(1f)
    var dismissing: Boolean by mutableStateOf(false)

    // 父 Layout 在测量阶段更新的当帧几何快照（仅在 placement / graphicsLayer / drawBehind 读取）
    var depth: Float by mutableFloatStateOf(0f)
    var clampedDepth: Float by mutableFloatStateOf(0f)
    var topClipPx: Float by mutableFloatStateOf(0f)
    var measuredWidthPx: Int by mutableIntStateOf(0)
    var measuredHeightPx: Int by mutableIntStateOf(0)

    /** 当前卡片对层深与展开列表高度的有效占位权重（0..1）。 */
    val weight: Float
        get() = (enterAnim.value.coerceIn(0f, 1f) * collapsePresence.value.coerceIn(0f, 1f))
}

/**
 * 单张堆叠卡片的表面外壳：承载按压形变、G2 连续圆角裁切、后层深浅插值底色、按压柔光与展开态单卡手势。
 */
@Composable
internal fun CardStackItemSurface(
    state: CardStackEntryState,
    index: Int,
    expanded: Boolean,
    enabled: Boolean,
    reduceMotion: Boolean,
    maxVisibleBackCards: Int,
    cornerRadiusPx: Float,
    cardShape: Shape,
    colors: MochiCardStackColors,
    expandProgress: () -> Float,
    groupVisibility: () -> Float,
    haptics: MochiHaptics,
    dismissVelocityThreshold: Dp,
    onCardClick: (() -> Unit)?,
    onDismiss: (() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val currentHaptics by rememberUpdatedState(haptics)
    val currentExpanded by rememberUpdatedState(expanded)
    val currentEnabled by rememberUpdatedState(enabled)
    val currentOnCardClick by rememberUpdatedState(onCardClick)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(reduceMotion) {
        if (state.enterAnim.targetValue < 1f) {
            if (reduceMotion) {
                state.enterAnim.snapTo(1f)
            } else {
                state.enterAnim.animateTo(1f, MochiMotionTokens.Present)
            }
        }
    }

    val settlePixelSpec = remember { MochiMotionTokens.Settle.forPixels() }
    val controlPixelSpec = remember { MochiMotionTokens.Control.forPixels() }
    val glowSpec = remember(colors.glowColor) { MochiGlowSpec(colors.glowColor) }
    val glowState = rememberMochiGlowState(glowSpec)

    fun triggerDismiss(side: Float, velocity: Float, startOffset: Float) {
        val callback = currentOnDismiss ?: return
        if (state.dismissing) return
        state.dismissing = true
        val width = state.measuredWidthPx.toFloat().coerceAtLeast(1f)
        scope.launch {
            if (reduceMotion) {
                state.offsetX.snapTo(side * width * 1.15f)
                state.collapsePresence.snapTo(0f)
            } else {
                val slideJob = launch {
                    if (state.offsetX.value != startOffset) state.offsetX.snapTo(startOffset)
                    state.offsetX.animateTo(side * width * 1.15f, settlePixelSpec, initialVelocity = velocity)
                }
                val collapseJob = launch {
                    state.collapsePresence.animateTo(0f, MochiMotionTokens.Settle)
                }
                slideJob.join()
                collapseJob.join()
            }
            callback()
            // 等待外部状态列表移除当前项；若调用方未移除则自动复位恢复交互
            withFrameNanos { }
            withFrameNanos { }
            if (state.dismissing) {
                state.dismissing = false
                launch { state.collapsePresence.animateTo(1f, MochiMotionTokens.Control) }
                launch { state.offsetX.animateTo(0f, controlPixelSpec) }
            }
        }
    }

    fun resolveCardVisibility(): Float {
        val p = expandProgress().coerceIn(0f, 1f)
        val d = state.depth
        val c = state.clampedDepth
        val maxBack = maxVisibleBackCards.coerceAtLeast(0).toFloat()
        val baseCollapsedAlpha = (1f - c * MochiCardStackDefaults.BackAlphaStep).coerceIn(0f, 1f)
        val deepFade = if (d <= maxBack) 1f else (1f - (d - maxBack)).coerceIn(0f, 1f)
        val collapsedAlpha = baseCollapsedAlpha * deepFade
        val expandedReveal = if (d <= maxBack) {
            lerpFloat(collapsedAlpha, 1f, p)
        } else {
            lerpFloat(collapsedAlpha, 1f, smoothstep(0.08f, 0.55f, p))
        }
        val enterAlpha = smoothstep(0f, 0.55f, state.enterAnim.value.coerceIn(0f, 1f))
        val width = state.measuredWidthPx.toFloat().coerceAtLeast(1f)
        val swipeFade = (1f - (abs(state.offsetX.value) / (width * 1.05f)).coerceIn(0f, 1f) * 0.65f)
        return (expandedReveal * enterAlpha * swipeFade * groupVisibility()).coerceIn(0f, 1f)
    }

    val interactiveCard = enabled && (expanded || index == 0)
    val pressModifier = if (interactiveCard && !reduceMotion) {
        Modifier.mochiPressDeform(
            scale = MochiCardStackDefaults.PressScale,
            follow = MochiCardStackDefaults.PressFollow,
        )
    } else {
        Modifier
    }

    val expandedGestureModifier = if (expanded && enabled && (onCardClick != null || onDismiss != null)) {
        val flingVelocityPx = with(density) { dismissVelocityThreshold.toPx() }
        Modifier.pointerInput(state, flingVelocityPx, reduceMotion) {
            detectHorizontalDismissOrTap(
                canSwipe = { currentEnabled && currentExpanded && !state.dismissing && currentOnDismiss != null },
                canRubberBand = { currentEnabled && currentExpanded && !state.dismissing && currentOnDismiss == null },
                reduceMotion = reduceMotion,
                currentOffset = { state.offsetX.value },
                snapOffset = { target -> state.offsetX.snapTo(target) },
                settleBack = { velocity, start ->
                    scope.launch {
                        if (reduceMotion) {
                            state.offsetX.snapTo(0f)
                        } else {
                            if (state.offsetX.value != start) state.offsetX.snapTo(start)
                            state.offsetX.animateTo(0f, controlPixelSpec, initialVelocity = velocity)
                        }
                    }
                },
                onThresholdChanged = {
                    currentHaptics.threshold()
                },
                onSwipedOut = { side, velocity, start, wasArmed ->
                    if (!wasArmed) currentHaptics.confirm()
                    triggerDismiss(side, velocity, start)
                },
                onTap = {
                    if (currentEnabled && currentExpanded && !state.dismissing) {
                        val click = currentOnCardClick
                        if (click != null) {
                            currentHaptics.tapOpen()
                            click()
                        }
                    }
                },
                flingVelocityPx = flingVelocityPx,
                scope = scope,
            )
        }
    } else {
        Modifier
    }

    val semanticsModifier = when {
        !expanded && index > 0 -> Modifier.clearAndSetSemantics { }

        expanded -> Modifier.semantics(mergeDescendants = true) {
            if (!enabled) {
                disabled()
            } else {
                val click = currentOnCardClick
                if (click != null) {
                    role = Role.Button
                    onClick {
                        if (!state.dismissing) {
                            currentHaptics.tapOpen()
                            click()
                        }
                        true
                    }
                }
                val dismiss = currentOnDismiss
                if (dismiss != null && !state.dismissing) {
                    customActions = listOf(
                        CustomAccessibilityAction("移除") {
                            currentHaptics.confirm()
                            triggerDismiss(-1f, 0f, state.offsetX.value)
                            true
                        },
                    )
                }
            }
        }

        else -> Modifier
    }

    // 外层承载按压形变与手势，正文卡片默认无外阴影
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(pressModifier)
            .then(expandedGestureModifier)
            .then(semanticsModifier),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val vis = resolveCardVisibility()
                    alpha = vis
                    clip = true
                    val topClip = state.topClipPx.coerceIn(0f, size.height)
                    shape = if (topClip <= 0.5f) {
                        cardShape
                    } else {
                        G2RectClipShape(Rect(0f, topClip, size.width, size.height), cornerRadiusPx, 1f)
                    }
                }
                .drawBehind {
                    val p = expandProgress().coerceIn(0f, 1f)
                    val maxBack = maxVisibleBackCards.coerceAtLeast(1).toFloat()
                    val backFraction = ((state.clampedDepth / maxBack) * (1f - p)).coerceIn(0f, 1f)
                    val surfaceColor = lerp(colors.containerColor, colors.backContainerColor, backFraction)
                    drawRect(surfaceColor)
                }
                .then(if (interactiveCard) Modifier.mochiPressGlow(glowState, cardShape) else Modifier),
        ) {
            fun resolveContentAlpha(): Float {
                val d = state.depth
                if (d <= 0.001f) return 1f
                val maxBack = maxVisibleBackCards.coerceAtLeast(0).toFloat()
                // 超出可见叠边层数的深层卡本就在折叠态整体隐藏（vis == 0），无需内层再叠一层半透明造成双层离屏缓冲
                val deepBypass = (d - maxBack).coerceIn(0f, 1f)
                val p = expandProgress().coerceIn(0f, 1f)
                val peekMask = max((1f - d).coerceIn(0f, 1f), smoothstep(0.15f, 0.72f, p))
                return lerpFloat(peekMask, 1f, deepBypass)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .drawWithContent {
                        if (resolveContentAlpha() > 0.003f) {
                            drawContent()
                        }
                    }
                    .graphicsLayer {
                        // 折叠态下隐藏可见后层卡片内部图文，避免后卡末行文字在 9dp 叠边窄缝中露出碎笔划
                        alpha = resolveContentAlpha()
                    },
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.contentColor, content = content)
            }
        }
    }
}

/**
 * 统一的横向滑动移除 + 轻点手势状态机（展开态单张卡片与折叠态整组堆叠共用）：
 * - 纵向滚动优先放行给外层列表；
 * - 横向越过 slop 后 1:1 跟手平移，无移除回调时施加橡皮筋阻尼；
 * - 越过距离阈值（[MochiCardStackDefaults.DismissThresholdFraction]）时触发一次轻触觉反馈；
 * - 松手按同向速度或位移阈值判定滑出，否则带初速度弹簧回弹。
 */
internal suspend fun PointerInputScope.detectHorizontalDismissOrTap(
    canSwipe: () -> Boolean,
    canRubberBand: () -> Boolean,
    reduceMotion: Boolean,
    currentOffset: () -> Float,
    snapOffset: suspend (Float) -> Unit,
    settleBack: (velocity: Float, startOffset: Float) -> Unit,
    onThresholdChanged: (armed: Boolean) -> Unit,
    onSwipedOut: (side: Float, velocity: Float, startOffset: Float, wasArmed: Boolean) -> Unit,
    onTap: () -> Unit,
    flingVelocityPx: Float,
    scope: CoroutineScope,
) {
    val hysteresisPx = 10.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tracker = VelocityTracker()
        tracker.addPointerInputChange(down)
        val start = currentOffset()
        val slop = viewConfiguration.touchSlop
        var dx = 0f
        var dy = 0f
        var claimed = false
        val activePointerId = down.id

        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == activePointerId }
            if (ch == null || !ch.pressed) {
                if (ch != null && !ch.isConsumed) {
                    ch.consume()
                    onTap()
                }
                return@awaitEachGesture
            }
            if (ch.isConsumed) return@awaitEachGesture
            tracker.addPointerInputChange(ch)
            dx += ch.position.x - ch.previousPosition.x
            dy += ch.position.y - ch.previousPosition.y
            // 纵向滚动优先，立即放行给外层滚动容器
            if (abs(dy) > slop && abs(dy) >= abs(dx)) return@awaitEachGesture
            val swipeAllowed = canSwipe() || (!reduceMotion && canRubberBand())
            if (swipeAllowed && abs(dx) > slop && abs(dx) > abs(dy) * CardStackHorizontalAngleRatio) {
                ch.consume()
                claimed = true
                break
            }
        }
        if (!claimed) return@awaitEachGesture

        val dismissible = canSwipe()
        var raw = start + (dx - sign(dx) * slop)
        var lastApplied = start
        var armed = false
        var armedSign = 0f
        val dragChannel = Channel<Float>(Channel.CONFLATED)
        val dragJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
            for (target in dragChannel) {
                snapOffset(target)
            }
        }

        fun applyDrag(r: Float) {
            val prev = lastApplied
            val w = size.width.toFloat().coerceAtLeast(1f)
            val next = if (dismissible) {
                r
            } else {
                val maxPull = 24.dp.toPx()
                if (r >= 0f) rubberBand(r, w, maxPull) else -rubberBand(-r, w, maxPull)
            }
            lastApplied = next
            dragChannel.trySend(next)
            if (dismissible) {
                val thresholdPx = w * MochiCardStackDefaults.DismissThresholdFraction
                val disarmPx = (thresholdPx - hysteresisPx).coerceAtLeast(0f)
                if (!armed) {
                    val outward = abs(next) > abs(prev)
                    if (abs(next) >= thresholdPx && outward) {
                        armed = true
                        armedSign = sign(next)
                        onThresholdChanged(true)
                    }
                } else {
                    val flippedSide = next != 0f && armedSign != 0f && sign(next) != armedSign
                    if (flippedSide) {
                        if (abs(next) >= thresholdPx) {
                            armedSign = sign(next)
                        } else {
                            armed = false
                            armedSign = 0f
                            onThresholdChanged(false)
                        }
                    } else if (abs(next) <= disarmPx) {
                        armed = false
                        armedSign = 0f
                        onThresholdChanged(false)
                    }
                }
            }
        }

        var completedDrag = false
        try {
            applyDrag(raw)
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val c = ev.changes.firstOrNull { it.id == activePointerId } ?: break
                if (c.isConsumed) break
                tracker.addPointerInputChange(c)
                val stepDx = c.position.x - c.previousPosition.x
                if (stepDx != 0f) {
                    raw += stepDx
                    applyDrag(raw)
                }
                c.consume()
                if (!c.pressed) {
                    completedDrag = true
                    break
                }
            }
            dragChannel.close()
            dragJob.cancel()
            if (!completedDrag) return@awaitEachGesture
            val vx = tracker.calculateVelocity().x
            val cur = lastApplied
            val w = size.width.toFloat().coerceAtLeast(1f)
            val thresholdPx = w * MochiCardStackDefaults.DismissThresholdFraction
            val cancellingFling = (cur < 0f && vx >= flingVelocityPx) || (cur > 0f && vx <= -flingVelocityPx)
            val fastFlingOut = abs(vx) >= flingVelocityPx && (cur == 0f || cur * vx > 0f)
            if (dismissible && !cancellingFling && (armed || abs(cur) >= thresholdPx || fastFlingOut)) {
                val side = when {
                    cur > 0f -> 1f
                    cur < 0f -> -1f
                    vx >= 0f -> 1f
                    else -> -1f
                }
                onSwipedOut(side, vx, cur, armed)
            } else {
                settleBack(vx, cur)
            }
        } finally {
            dragChannel.close()
            dragJob.cancel()
            if (!completedDrag) {
                settleBack(0f, lastApplied)
            }
        }
    }
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t
