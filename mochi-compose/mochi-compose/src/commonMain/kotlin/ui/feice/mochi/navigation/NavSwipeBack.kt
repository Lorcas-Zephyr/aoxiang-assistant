// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.utils.BackEventCompat

/**
 * 全屏右滑返回（iOS 26 / v0.3.0 曲线）：手指在页面任意未消费区域向右拖动，页面 1:1 跟着手指走；
 * 松手时只要还在起点右侧即按速度判断：往左甩得够快（超过 [FullSwipeCancelVelocity]）就弹回，往右或停住就返回。
 * - 只看子元素未消费的触摸：横向滚动、滑块、左滑行、开关等自行处理横向拖动的元素照常，竖向滑动照常滚动；
 * - 侧推页：页面 1:1 跟手向右滑出，露出底层视差页并同步驱动共享顶栏形变；
 * - 从来源打开的页：与系统预测性返回一致通过 `back` 跟手缩小偏移，松手缩回来源。
 */
internal suspend fun PointerInputScope.fullSwipeBack(
    e: MochiNavEntry,
    geo: NavGeometry,
    scope: CoroutineScope,
    framePeriodNanos: Long,
    reduceMotion: () -> Boolean = { false },
) {
    val nav = geo.nav
    val tracker = VelocityTracker()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val top = nav.entries.lastOrNull { !it.closing }
        if (top !== e || nav.under(e) == null || e.closing || e.backActive || !nav.canPop) return@awaitEachGesture
        val slop = viewConfiguration.touchSlop
        val w = size.width.toFloat().coerceAtLeast(1f)
        val h = size.height.toFloat().coerceAtLeast(1f)
        val tr = nav.effectiveTransition(e)
        val allowDownward = e.source == null && tr.supportsDownwardSwipeDismiss
        val useSharedBar = e.source == null && tr.usesSharedTopBar
        tracker.resetTracking()
        tracker.addPosition(down.uptimeMillis, down.position)
        var dx = 0f
        var dy = 0f
        var claimed = false
        var verticalDismiss = false
        var abortedByClose = false
        var base = 1f

        try {
            while (true) {
                val ev = awaitPointerEvent()
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                if (!ch.pressed && !claimed) break
                if (e.closing || e !in nav.entries) {
                    abortedByClose = true
                    break
                }
                if (!claimed) {
                    if (ch.isConsumed) return@awaitEachGesture
                    dx += ch.position.x - ch.previousPosition.x
                    dy += ch.position.y - ch.previousPosition.y
                    val claimHorizontal = dx > slop && dx > abs(dy) * 1.2f
                    val claimVertical = allowDownward && dy > slop && dy > abs(dx) * 1.2f
                    if (!claimVertical && abs(dy) > slop && abs(dy) >= abs(dx)) return@awaitEachGesture
                    if (!claimHorizontal && dx < -slop) return@awaitEachGesture
                    if (allowDownward && dy < -slop) return@awaitEachGesture
                    if (claimHorizontal || claimVertical) {
                        ch.consume()
                        claimed = true
                        verticalDismiss = claimVertical
                        e.started = true
                        base = e.progress.value.coerceIn(0f, 1f)
                        if (useSharedBar) {
                            e.beginBarMotion(returning = true)
                        } else if (e.source == null) {
                            e.beginSlideMotion(returning = true)
                        }
                        if (e.source == null) e.steadyVel.fill(0f)
                        e.backActive = true
                        e.backEdge = BackEventCompat.EDGE_LEFT
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            if (e.source == null) {
                                e.progress.stop()
                                if (useSharedBar) e.barMotion.takeOver(base) else e.barMotion.snapTo(1f)
                            } else {
                                e.back.stop()
                            }
                        }
                        dx = 0f
                        dy = 0f
                    }
                } else {
                    tracker.addPointerInputChange(ch)
                    ch.consume()
                    dx += ch.position.x - ch.previousPosition.x
                    dy += ch.position.y - ch.previousPosition.y
                    if (!ch.pressed) break
                    if (e.source == null) {
                        val disp = (if (verticalDismiss) dy else dx).coerceAtLeast(0f)
                        val span = if (verticalDismiss) h else w
                        val nextP = (base - disp / span).coerceIn(0f, 1f)
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            e.progress.snapTo(nextP)
                            if (useSharedBar) e.barMotion.dragTo(nextP)
                        }
                    } else {
                        e.backDy = dy
                        val nextBack = (dx.coerceAtLeast(0f) / (w * FullSwipeSourceSpan)).coerceIn(0f, 1f)
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            e.back.snapTo(nextBack)
                        }
                    }
                }
            }
            if (!claimed || abortedByClose || e.closing || e !in nav.entries) return@awaitEachGesture

            val vel = tracker.calculateVelocity()
            val primaryDisp = if (verticalDismiss) dy else dx
            val primaryVel = if (verticalDismiss) vel.y else vel.x
            val span = if (verticalDismiss) h else w
            val mult = nav.durationScale.coerceAtLeast(0f)
            val isSlide = e.source == null
            val isTop = nav.entries.lastOrNull { !it.closing } === e
            val commit = isTop && primaryDisp > 0f && primaryVel > -FullSwipeCancelVelocity.toPx()
            e.backActive = false

            if (commit) {
                if (isSlide) {
                    e.releaseVelocity = -(primaryVel / span).coerceAtLeast(0f)
                }
                nav.pop()
                if (!e.closing) scope.launch { reopenIfKept(e, nav, geo, framePeriodNanos, mult, reduceMotion()) }
            } else if (isSlide) {
                val cancelVel = if (isTop) -primaryVel / span else 0f
                val enterSpec = tr.enterSpring(geo.spec)
                scope.launch {
                    e.beginAnimating()
                    try {
                        coroutineScope {
                            if (useSharedBar) {
                                launch {
                                    e.barMotion.animateTo(1f, framePeriodNanos, cancelVel, durationMultiplier = mult)
                                }
                            }
                            if (reduceMotion() || mult <= 0f) {
                                e.progress.snapTo(1f)
                            } else {
                                e.progress.animateWallClock(1f, enterSpec, initialVelocity = cancelVel, durationMultiplier = mult)
                            }
                        }
                    } finally {
                        e.endAnimating()
                    }
                }
            } else {
                scope.launch {
                    e.beginAnimating()
                    try {
                        if (reduceMotion() || mult <= 0f) {
                            e.back.snapTo(0f)
                        } else {
                            e.back.animateWallClock(0f, geo.spec.cancel, durationMultiplier = mult)
                        }
                    } finally {
                        e.endAnimating()
                    }
                }
            }
        } catch (c: CancellationException) {
            if (claimed && !e.closing && e in nav.entries) {
                val mult = nav.durationScale.coerceAtLeast(0f)
                e.backActive = false
                if (e.source == null) {
                    val enterSpec = tr.enterSpring(geo.spec)
                    scope.launch {
                        e.beginAnimating()
                        try {
                            coroutineScope {
                                if (useSharedBar) {
                                    launch { e.barMotion.animateTo(1f, framePeriodNanos, durationMultiplier = mult) }
                                }
                                if (reduceMotion() || mult <= 0f) {
                                    e.progress.snapTo(1f)
                                } else {
                                    e.progress.animateWallClock(1f, enterSpec, durationMultiplier = mult)
                                }
                            }
                        } finally {
                            e.endAnimating()
                        }
                    }
                } else {
                    scope.launch {
                        e.beginAnimating()
                        try {
                            if (reduceMotion() || mult <= 0f) {
                                e.back.snapTo(0f)
                            } else {
                                e.back.animateWallClock(0f, geo.spec.cancel, durationMultiplier = mult)
                            }
                        } finally {
                            e.endAnimating()
                        }
                    }
                }
            }
            throw c
        } finally {
            if (claimed) e.backActive = false
        }
    }
}

/** 从来源打开的页：手指划过屏幕宽的这么多，缩小到底 */
private const val FullSwipeSourceSpan = 0.7f

/** 松手时往左快过这个就取消返回 */
private val FullSwipeCancelVelocity = 150.dp
