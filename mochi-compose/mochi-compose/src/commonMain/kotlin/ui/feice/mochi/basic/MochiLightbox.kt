// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.animateToSteady
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.anim.snapToSteady
import ui.feice.mochi.effect.content.forPixels
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.hasLiveSource
import ui.feice.mochi.effect.glass.mochiBackdropBlur
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsBlur

/** 图片查看器状态控制器。 */
@Stable
public class MochiLightboxState internal constructor() {
    /** 当前打开展示的资源键；为 `null` 表示已关闭。 */
    public var activeKey: Any? by mutableStateOf(null)
        private set

    internal var closingKey: Any? by mutableStateOf(null)
    internal val sources = mutableStateMapOf<Any, LightboxSourceInfo>()

    /** 打开指定键的媒体检视。 */
    public fun open(key: Any) {
        if (closingKey == key) {
            closingKey = null
        }
        activeKey = key
    }

    /** 关闭当前媒体检视并缩回源缩略图（同步锁定 closingKey 避免首帧原位缩略图闪回）。 */
    public fun dismiss() {
        val cur = activeKey
        if (cur != null) {
            closingKey = cur
            activeKey = null
        }
    }

    /** 指定键是否正由查看器接管显示（原位缩略图应隐藏）。 */
    public fun isItemHidden(key: Any): Boolean = activeKey == key || closingKey == key
}

internal data class LightboxSourceInfo(val boundsInRoot: Rect, val cornerRadius: Dp)

/** 图片和遮罩共用进度。首帧等待排版，反向沿用上一帧的速度，只有手势松开才指定新的初速。 */
internal class LightboxMotion(initiallyOpen: Boolean) {
    private val progress = Animatable(if (initiallyOpen) 1f else 0f)
    val value get() = progress.value
    var velocity = 0f
        private set

    suspend fun settle(open: Boolean) {
        progress.snapToSteady(if (open) 1f else 0f)
        velocity = 0f
    }

    suspend fun animate(open: Boolean, framePeriod: Long, fresh: Boolean = false, releaseVelocity: Float? = null) {
        if (fresh) {
            if (value != 0f || velocity != 0f) settle(false)
            awaitFrameSettle(framePeriod)
        }
        progress.animateToSteady(
            if (open) 1f else 0f,
            if (open) MochiMotionTokens.Present else MochiMotionTokens.Settle,
            releaseVelocity ?: velocity,
            framePeriod,
            maxStepFrames = 1L,
        ) { velocity = it }
    }
}

/** 创建并记住图片查看器的状态。缩略图和 [MochiLightbox] 使用同一个状态。 */
@Composable
public fun rememberMochiLightboxState(): MochiLightboxState = remember { MochiLightboxState() }

/**
 * 标记一张可以放大查看的缩略图。打开 [MochiLightbox] 时，图片会从这里放大，关闭时缩回原处。
 *
 * @param state 与 [MochiLightbox] 相同的状态。
 * @param key 图片的标识，打开时传给 [MochiLightboxState.open]。
 * @param cornerRadius 缩略图的圆角半径，应与它实际的圆角一致。
 */
@Composable
public fun Modifier.mochiLightboxSource(state: MochiLightboxState, key: Any, cornerRadius: Dp = 16.dp): Modifier {
    DisposableEffect(state, key) {
        onDispose { state.sources.remove(key) }
    }
    return this
        .onGloballyPositioned { coords ->
            if (coords.isAttached) {
                val pos = coords.positionInRoot()
                val rect = Rect(pos, Size(coords.size.width.toFloat(), coords.size.height.toFloat()))
                state.sources[key] = LightboxSourceInfo(rect, cornerRadius)
            }
        }
        .graphicsLayer {
            alpha = if (state.isItemHidden(key)) 0f else 1f
        }
}

/**
 * 全屏查看图片，从缩略图位置放大打开。可以双击放大，也可以拖动图片关闭。
 * 只想看清手指附近的局部时用 [MochiFocusLens]。
 *
 * 放在页面最上层，并给每张缩略图加上 [mochiLightboxSource]。
 *
 * ```kotlin
 * val lightbox = rememberMochiLightboxState()
 * Image(
 *     photo, null,
 *     Modifier.mochiLightboxSource(lightbox, key = photo.id).clickable { lightbox.open(photo.id) },
 * )
 * MochiLightbox(lightbox) { key -> FullPhoto(key) }
 * ```
 *
 * @param state 控制打开哪张图片。
 * @param backdrop 背后需要模糊的内容，通常由外层页面自动提供。
 * @param blurRadius 背景模糊程度。
 * @param targetAspectRatio 全屏显示时图片的宽高比，应与图片一致。
 * @param dragProgressOverride 用外部数值控制拖动进度，范围 `0f` 到 `1f`。传 `null` 时由手势控制。
 * @param caption 底部的说明文字，参数是图片标识。
 * @param content 根据标识显示图片。
 */
@Composable
public fun MochiLightbox(
    state: MochiLightboxState,
    modifier: Modifier = Modifier,
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
    blurRadius: Dp = MochiLightboxDefaults.BlurRadius,
    targetAspectRatio: Float = 4f / 3f,
    colors: MochiLightboxColors = MochiLightboxDefaults.colors(),
    dragProgressOverride: (() -> Float)? = null,
    caption: (@Composable (key: Any) -> Unit)? = null,
    content: @Composable (key: Any) -> Unit,
) {
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = ui.feice.mochi.utils.rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)

    var shownKey by remember(state) { mutableStateOf<Any?>(state.activeKey) }
    val openProgress = remember(state) { LightboxMotion(state.activeKey != null) }
    val framePeriod = rememberFramePeriodNanos()
    val dragX = remember { Animatable(0f) }
    val dragY = remember { Animatable(0f) }
    val zoom = remember { Animatable(1f) }
    val panX = remember { Animatable(0f) }
    val panY = remember { Animatable(0f) }

    var hostRootOffset by remember { mutableStateOf(Offset.Zero) }
    var hostSize by remember { mutableStateOf(Size.Zero) }
    var armed by remember { mutableStateOf(false) }

    val controlPxSpec = remember { MochiMotionTokens.Control.forPixels() }
    val dismissThresholdPx = with(density) { MochiLightboxDefaults.DismissDragThreshold.toPx() }
    val flingVelocityPx = with(density) { MochiLightboxDefaults.DismissVelocityThreshold.toPx() }
    var closingVelocityY by remember { mutableStateOf<Float?>(null) }

    BackHandler(enabled = state.activeKey != null) {
        state.dismiss()
    }

    val pendingClose = state.activeKey == null && state.closingKey != null
    LaunchedEffect(state, state.activeKey, pendingClose, reduceMotion, dragProgressOverride != null) {
        val target = state.activeKey
        if (target != null) {
            val resumingSameKey = shownKey == target
            shownKey = target
            state.closingKey = null
            closingVelocityY = null
            if (!resumingSameKey) {
                dragX.snapTo(0f)
                dragY.snapTo(0f)
                zoom.snapTo(1f)
                panX.snapTo(0f)
                panY.snapTo(0f)
            }
            if (dragProgressOverride != null) {
                openProgress.settle(open = true)
                return@LaunchedEffect
            }
            if (reduceMotion) {
                dragX.snapTo(0f)
                dragY.snapTo(0f)
                openProgress.settle(open = true)
            } else if (resumingSameKey) {
                coroutineScope {
                    launch { dragX.animateTo(0f, controlPxSpec) }
                    launch { dragY.animateTo(0f, controlPxSpec) }
                    launch { openProgress.animate(open = true, framePeriod = framePeriod) }
                }
            } else {
                openProgress.animate(open = true, framePeriod = framePeriod, fresh = true)
            }
        } else if (shownKey != null) {
            state.closingKey = shownKey
            if (reduceMotion) {
                openProgress.settle(open = false)
            } else {
                val initVel = closingVelocityY?.takeIf { hostSize.height > 1f }?.let {
                    -(abs(it) / hostSize.height).coerceAtMost(4f)
                }
                closingVelocityY = null
                coroutineScope {
                    launch { zoom.animateTo(1f, MochiMotionTokens.Settle) }
                    launch { panX.animateTo(0f, controlPxSpec) }
                    launch { panY.animateTo(0f, controlPxSpec) }
                    launch { openProgress.animate(open = false, framePeriod = framePeriod, releaseVelocity = initVel) }
                }
            }
            dragX.snapTo(0f)
            dragY.snapTo(0f)
            state.closingKey = null
            shownKey = null
        } else if (pendingClose) {
            // 在同一帧内打开又关闭，媒体层还未挂载，没有退场动画来归还缩略图。
            state.closingKey = null
        }
    }

    val targetKey = state.activeKey
    val isOpeningFirstFrame = targetKey != null && shownKey != targetKey
    val activeShown = targetKey ?: shownKey ?: return
    val openVal = if (isOpeningFirstFrame) {
        if (dragProgressOverride != null || reduceMotion) 1f else 0f
    } else {
        openProgress.value
    }
    val openClamped = openVal.coerceIn(0f, 1f)

    val extDrag = dragProgressOverride?.invoke()?.coerceIn(0f, 1f)
    val curDragX = if (extDrag != null) 0f else dragX.value
    val curDragY = if (extDrag != null) extDrag * dismissThresholdPx * 1.35f else dragY.value
    val dragSpanPx = (hostSize.height * 0.36f).coerceAtLeast(dismissThresholdPx * 2f)
    val dragFrac = extDrag ?: (abs(curDragY) / dragSpanPx).coerceIn(0f, 0.88f)

    val veilAlpha = (openClamped * (1f - dragFrac)).coerceIn(0f, 1f)
    val backdropLayer = backdrop?.layer
    val canBlur = backdropLayer != null &&
        supportsBlur &&
        MochiGraphics.blur &&
        blurRadius > 0.dp

    // 计算源缩略图局部矩形与全屏居中目标矩形
    val srcInfo = state.sources[activeShown]
    val fullRect = remember(hostSize, targetAspectRatio) {
        computeCenteredAspectRect(hostSize, targetAspectRatio.coerceAtLeast(0.2f), marginPx = 0f)
    }
    val localSrcRect = if (srcInfo != null) {
        srcInfo.boundsInRoot.translate(-hostRootOffset)
    } else {
        val c = Offset(hostSize.width * 0.5f, hostSize.height * 0.5f)
        Rect(c.x - 48f, c.y - 48f, c.x + 48f, c.y + 48f)
    }
    val srcCornerDp = srcInfo?.cornerRadius ?: 20.dp

    val draggedFullRect = run {
        val sc = 1f - 0.34f * dragFrac
        val w = fullRect.width * sc
        val h = fullRect.height * sc
        val cx = fullRect.center.x + curDragX
        val cy = fullRect.center.y + curDragY
        Rect(cx - w * 0.5f, cy - h * 0.5f, cx + w * 0.5f, cy + h * 0.5f)
    }
    val currentRect = lerpRect(localSrcRect, draggedFullRect, openVal)
    // 手势协程可跨帧存活。点击与平移要用最新边界，不能沿用首帧尚未测量的尺寸。
    val hitRect by rememberUpdatedState(currentRect)
    val panBounds by rememberUpdatedState(fullRect)
    val endCornerDp = if (dragFrac > 0.01f) srcCornerDp * 0.75f else 4.dp
    val currentCornerDp = srcCornerDp + (endCornerDp - srcCornerDp) * openClamped

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned {
                if (it.isAttached) {
                    hostRootOffset = it.positionInRoot()
                    hostSize = Size(it.size.width.toFloat(), it.size.height.toFloat())
                }
            }
            .pointerInput(activeShown, state.activeKey != null) {
                if (state.activeKey == null) return@pointerInput
                detectTapGestures(
                    onDoubleTap = { tapOffset ->
                        scope.launch {
                            if (zoom.value > 1.05f) {
                                launch { zoom.animateTo(1f, MochiMotionTokens.Control) }
                                launch { panX.animateTo(0f, controlPxSpec) }
                                launch { panY.animateTo(0f, controlPxSpec) }
                            } else {
                                val targetZ = MochiLightboxDefaults.DoubleTapZoom
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.5f
                                val tx = ((cx - tapOffset.x) * (targetZ - 1f)).coerceIn(-cx * 0.8f, cx * 0.8f)
                                val ty = ((cy - tapOffset.y) * (targetZ - 1f)).coerceIn(-cy * 0.6f, cy * 0.6f)
                                launch { zoom.animateTo(targetZ, MochiMotionTokens.Pop) }
                                launch { panX.animateTo(tx, controlPxSpec) }
                                launch { panY.animateTo(ty, controlPxSpec) }
                            }
                        }
                    },
                    onTap = { pt ->
                        if (zoom.value <= 1.02f && !hitRect.contains(pt)) {
                            state.dismiss()
                        }
                    },
                )
            }
            .pointerInput(activeShown, state.activeKey != null, dismissThresholdPx, flingVelocityPx) {
                if (state.activeKey == null || dragProgressOverride != null) return@pointerInput
                val tracker = VelocityTracker()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    tracker.resetTracking()
                    tracker.addPointerInputChange(down)
                    var dx = dragX.value
                    var dy = dragY.value
                    var dragging = false
                    var dragJob: Job? = null
                    var released = false
                    armed = false
                    val slop = viewConfiguration.touchSlop

                    try {
                        while (true) {
                            val ev = awaitPointerEvent()
                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                            tracker.addPointerInputChange(ch)
                            val delta = ch.positionChange()
                            if (!ch.pressed) {
                                released = !ch.isConsumed
                                if (dragging) {
                                    dx += delta.x
                                    dy += delta.y
                                    ch.consume()
                                }
                                break
                            }
                            if (zoom.value > 1.02f) {
                                // 放大态：单指平移浏览细节
                                if (!dragging && (ch.position - down.position).getDistance() > slop) {
                                    dragging = true
                                }
                                if (dragging) {
                                    ch.consume()
                                    val maxPx = (panBounds.width * (zoom.value - 1f) * 0.5f).coerceAtLeast(0f)
                                    val maxPy = (panBounds.height * (zoom.value - 1f) * 0.5f).coerceAtLeast(0f)
                                    scope.launch {
                                        panX.snapTo((panX.value + delta.x).coerceIn(-maxPx, maxPx))
                                        panY.snapTo((panY.value + delta.y).coerceIn(-maxPy, maxPy))
                                    }
                                }
                            } else {
                                // 常态：任意方向跟手拖拽关闭
                                if (!dragging && (ch.position - down.position).getDistance() > slop) {
                                    dragging = true
                                }
                                if (dragging) {
                                    dx += delta.x
                                    dy += delta.y
                                    ch.consume()
                                    val nowArmed = abs(dy) >= dismissThresholdPx
                                    if (nowArmed != armed) {
                                        armed = nowArmed
                                        currentHaptics.threshold()
                                    }
                                    dragJob?.cancel()
                                    dragJob = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        dragX.snapTo(dx)
                                        dragY.snapTo(dy)
                                    }
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        dragJob?.cancel()
                        scope.launch {
                            launch { dragX.animateTo(0f, controlPxSpec) }
                            launch { dragY.animateTo(0f, controlPxSpec) }
                        }
                        throw e
                    }

                    dragJob?.cancel()
                    if (dragging && zoom.value <= 1.02f) {
                        if (!released) tracker.resetTracking()
                        val vel = tracker.calculateVelocity()
                        val commit = released && (abs(dy) >= dismissThresholdPx || abs(vel.y) >= flingVelocityPx)
                        scope.launch(start = CoroutineStart.UNDISPATCHED) {
                            // 图片尺寸和遮罩明暗共用最后的拖动位移，缩回期间都从松手帧继续。
                            dragX.snapTo(dx)
                            dragY.snapTo(dy)
                            if (commit) {
                                closingVelocityY = vel.y
                                state.dismiss()
                            } else {
                                launch { dragX.animateTo(0f, controlPxSpec, initialVelocity = vel.x) }
                                launch { dragY.animateTo(0f, controlPxSpec, initialVelocity = vel.y) }
                            }
                        }
                    }
                }
            },
    ) {
        // 1. 全屏背景毛玻璃（固定半径 + 跟手 alpha）
        if (canBlur) {
            Spacer(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        alpha = veilAlpha
                        compositingStrategy = if (veilAlpha in 0.001f..0.999f) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
                    .mochiBackdropBlur(
                        backdrop = backdropLayer,
                        sigma = blurRadius,
                        saturation = 1.2f,
                    ),
            )
        }

        // 2. 遮罩底色层
        Spacer(
            modifier = Modifier
                .matchParentSize()
                .drawBehind {
                    if (veilAlpha > 0.002f) {
                        val c = if (canBlur && backdropLayer.hasLiveSource()) colors.frostedScrimColor else colors.fallbackScrimColor
                        drawRect(c, alpha = veilAlpha)
                    }
                },
        )

        // 3. 共享几何插值媒体层
        val widthDp = with(density) { currentRect.width.coerceAtLeast(1f).toDp() }
        val heightDp = with(density) { currentRect.height.coerceAtLeast(1f).toDp() }
        val dynamicShape = MochiRoundedRectangle(currentCornerDp.coerceAtLeast(0.dp))
        Box(
            modifier = Modifier
                .offset { IntOffset(currentRect.left.roundToInt(), currentRect.top.roundToInt()) }
                .size(widthDp, heightDp)
                .graphicsLayer {
                    val z = zoom.value
                    scaleX = z
                    scaleY = z
                    translationX = panX.value
                    translationY = panY.value
                }
                .clip(dynamicShape),
        ) {
            content(activeShown)
        }

        // 4. 顶栏关闭按钮与底部图注（随拖拽平滑隐去，背景未充分模糊前不显现避免叠字）
        val chromeAlpha = smoothstep(0.66f, 0.96f, veilAlpha)
        if (chromeAlpha > 0.01f) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .graphicsLayer { alpha = chromeAlpha },
                horizontalArrangement = Arrangement.End,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.chromeContainerColor, CircleShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                        ) { state.dismiss() }
                        .semantics { contentDescription = "关闭图片查看器" }
                        .drawBehind {
                            val r = 6.dp.toPx()
                            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                            drawLine(
                                colors.chromeContentColor,
                                Offset(center.x - r, center.y - r),
                                Offset(center.x + r, center.y + r),
                                stroke.width,
                                StrokeCap.Round,
                            )
                            drawLine(
                                colors.chromeContentColor,
                                Offset(center.x + r, center.y - r),
                                Offset(center.x - r, center.y + r),
                                stroke.width,
                                StrokeCap.Round,
                            )
                        },
                )
            }

            if (caption != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 20.dp)
                        .graphicsLayer { alpha = chromeAlpha },
                    contentAlignment = Alignment.Center,
                ) {
                    CompositionLocalProvider(LocalContentColor provides colors.chromeContentColor) {
                        caption(activeShown)
                    }
                }
            }
        }
    }
}

private fun computeCenteredAspectRect(container: Size, aspectRatio: Float, marginPx: Float): Rect {
    if (container.width <= 1f || container.height <= 1f) return Rect(0f, 0f, 1f, 1f)
    val availW = (container.width - marginPx * 2f).coerceAtLeast(1f)
    val availH = (container.height * 0.72f).coerceAtLeast(1f)
    val fitW = min(availW, availH * aspectRatio)
    val fitH = fitW / aspectRatio
    val left = (container.width - fitW) * 0.5f
    val top = (container.height - fitH) * 0.5f
    return Rect(left, top, left + fitW, top + fitH)
}

private fun lerpRect(a: Rect, b: Rect, t: Float): Rect {
    val l = lerp(a.left, b.left, t)
    val top = lerp(a.top, b.top, t)
    val r = lerp(a.right, b.right, t).coerceAtLeast(l + 1f)
    val bot = lerp(a.bottom, b.bottom, t).coerceAtLeast(top + 1f)
    return Rect(l, top, r, bot)
}
