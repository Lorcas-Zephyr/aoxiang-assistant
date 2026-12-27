// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glass.GlassMotionWhile
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.MochiGlassContent
import ui.feice.mochi.effect.glass.engine.GlassGlowState
import ui.feice.mochi.effect.glass.glassFor
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.glass.resolved
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.overlay.InWindowBanner
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.SystemClock
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.rememberSafeStatusBarTopPx
import ui.feice.mochi.utils.smoothstep

// MochiToastHost 与 MochiNotificationHost 共用的顶部进出场弹性轨迹参数：
// 进场由欠阻尼弹簧（0.57s / 0.64）驱动横撑纵压落位，退场沿 280ms 对称 S 曲线原路收回顶边。
internal val TopBannerEnterSpring = MochiMotions.responseSpring(0.57f, 0.64f)
internal val TopBannerExitSpec = tween<Float>(
    durationMillis = 280,
    easing = CubicBezierEasing(0.40f, 0.0f, 0.60f, 1.0f),
)
internal val TopBannerDragResetSpring = spring<Float>(dampingRatio = 1f, stiffness = 520f, visibilityThreshold = 0.5f)
internal val TopBannerPressDownSpring = MochiMotionTokens.PressDown
internal val TopBannerPressReleaseSpring = MochiMotionTokens.PressRelease

internal const val TopBannerStartScaleX = 0.42f
internal const val TopBannerStartScaleY = 1.82f
internal const val TopBannerPressScale = 1.028f

internal enum class TopBannerRelease { Tap, Dismiss, Return }

/** 提示和通知共用一次手势的采样、跟手和松手交接。每次按下只接管自己的拖动任务。 */
internal suspend fun AwaitPointerEventScope.dragTopBanner(
    down: PointerInputChange,
    scope: CoroutineScope,
    drag: Animatable<Float, *>,
    reduceMotion: Boolean,
    dismissPx: Float,
    pullLimit: Dp,
    exitHeight: Float,
    onDrag: (Offset) -> Unit,
): TopBannerRelease {
    val tracker = VelocityTracker()
    tracker.addPointerInputChange(down)
    val start = drag.value
    var dy = 0f
    var shown = start
    var moved = false
    var released = false
    val updates = Channel<Float>(Channel.CONFLATED)
    val driver = scope.launch(start = CoroutineStart.UNDISPATCHED) {
        if (drag.isRunning) drag.stop()
        for (y in updates) drag.snapTo(y)
    }
    try {
        while (true) {
            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
            if (c.isConsumed) break
            tracker.addPointerInputChange(c)
            dy += c.position.y - c.previousPosition.y
            if (abs(dy) > viewConfiguration.touchSlop) moved = true
            shown = start + when {
                dy < 0f -> dy
                reduceMotion -> 0f
                else -> rubberBand(dy, size.height.coerceAtLeast(1) * 3f, (pullLimit.toPx() - start).coerceAtLeast(0f))
            }
            c.consume()
            if (!c.pressed) {
                released = true
                break
            }
            updates.trySend(shown)
            onDrag(c.position)
        }
    } finally {
        // 未消费的尾帧不能再调用 snapTo，否则会把刚启动的回弹或退出动画取消。
        driver.cancel()
        updates.cancel()
        if (!released) {
            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                if (reduceMotion) drag.snapTo(0f) else drag.animateTo(0f, TopBannerDragResetSpring)
            }
        }
    }
    if (!released) return TopBannerRelease.Return
    if (!moved) return TopBannerRelease.Tap
    val v = tracker.calculateVelocity().y
    val dismiss = dy < -dismissPx || v < -600f
    val away = shown - size.height * exitHeight
    scope.launch(start = CoroutineStart.UNDISPATCHED) {
        if (reduceMotion) {
            drag.snapTo(if (dismiss) shown else 0f)
        } else {
            drag.snapTo(shown)
            if (dismiss) {
                drag.animateTo(away, MochiMotionTokens.Settle, initialVelocity = v.coerceAtMost(0f))
            } else {
                drag.animateTo(0f, MochiMotionTokens.Control, initialVelocity = v)
            }
        }
    }
    return if (dismiss) TopBannerRelease.Dismiss else TopBannerRelease.Return
}

/**
 * 显示从屏幕顶部滑入的应用内通知，例如新消息或来电提醒。整个应用放一个，通常放在根布局最上层。
 * 只反馈操作结果的短提示用 [MochiToastHost]。
 *
 * 用 [MochiNotificationState.show] 发出通知，新通知会替换正在显示的那条。按住通知时不会自动消失，向上滑可以提前收起。
 *
 * @param state 用来发出通知的状态。
 * @param topMargin 通知到顶部安全区的距离。
 */
@Composable
public fun MochiNotificationHost(
    state: MochiNotificationState,
    modifier: Modifier = Modifier,
    colors: MochiNotificationColors = MochiNotificationDefaults.colors(),
    topMargin: Dp = MochiNotificationDefaults.TopMargin,
) {
    val haptics = rememberMochiHaptics()
    val controller = rememberTopNotificationController(state, haptics)
    val active = controller.shown ?: return
    val needsBackdrop = glassOn(GlassRole.Sheet)

    InWindowBanner(
        leaving = { controller.closing || state.current?.id != active.id },
        needsBackdrop = needsBackdrop,
    ) { inputTarget ->
        val density = LocalDensity.current
        val statusTopPx = rememberSafeStatusBarTopPx().toFloat()
        val topMarginPx = with(density) { topMargin.toPx() }
        val topInsetPx = statusTopPx + topMarginPx
        val glass = rememberGlassFill(GlassRole.Sheet)
        if (glass != null) {
            GlassMotionWhile(active = !controller.settled || controller.drag.value != 0f)
        }
        val resolvedColors = resolveNotificationColors(colors, glass != null)

        Box(
            modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(
                    top = topMargin,
                    start = MochiNotificationDefaults.HorizontalMargin,
                    end = MochiNotificationDefaults.HorizontalMargin,
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            NotificationBannerSurface(
                data = active,
                state = state,
                controller = controller,
                glass = glass,
                topInsetPx = topInsetPx,
                colors = resolvedColors,
                modifier = inputTarget,
            )
        }
    }
}

@Composable
internal fun MochiNotificationBox(
    state: MochiNotificationState,
    modifier: Modifier = Modifier,
    colors: MochiNotificationColors = MochiNotificationDefaults.colors(),
    topMargin: Dp = MochiNotificationDefaults.TopMargin,
    backgroundColor: Color = MochiDefaults.groupedBackground(),
    content: @Composable BoxScope.() -> Unit,
) {
    val haptics = rememberMochiHaptics()
    val controller = rememberTopNotificationController(state, haptics)
    val material = MochiTheme.materials.glassFor(GlassRole.Sheet).resolved()
    val backdrop = if (material != null) rememberMochiBackdrop(backgroundColor) else null
    val glass = rememberGlassFill(material, backdrop?.source)
    if (glass != null && controller.shown != null) {
        GlassMotionWhile(active = !controller.settled || controller.drag.value != 0f)
    }
    val resolvedColors = resolveNotificationColors(colors, glass != null)
    val topInsetPx = with(LocalDensity.current) { topMargin.toPx() }

    Box(modifier.clipToBounds()) {
        Box(
            Modifier
                .matchParentSize()
                .then(if (backdrop != null) Modifier.mochiBackdropSource(backdrop) else Modifier),
            content = content,
        )
        val active = controller.shown
        if (active != null) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(
                        top = topMargin,
                        start = MochiNotificationDefaults.HorizontalMargin,
                        end = MochiNotificationDefaults.HorizontalMargin,
                    ),
                contentAlignment = Alignment.TopCenter,
            ) {
                NotificationBannerSurface(
                    data = active,
                    state = state,
                    controller = controller,
                    glass = glass,
                    topInsetPx = topInsetPx,
                    colors = resolvedColors,
                )
            }
        }
    }
}

@Composable
private fun resolveNotificationColors(colors: MochiNotificationColors, glassActive: Boolean): MochiNotificationColors {
    if (!glassActive) return colors
    val defaults = MochiNotificationDefaults.colors()
    if (colors != defaults) return colors
    val dark = MochiTheme.colorScheme.isDark
    val label = MochiGlassContent.label(dark)
    val secondary = MochiGlassContent.secondary(dark)
    return remember(colors, label, secondary, dark) {
        colors.copy(
            title = label,
            message = label.copy(alpha = if (dark) 0.88f else 0.80f),
            time = secondary,
        )
    }
}

@Stable
private class TopNotificationController(
    val presence: Animatable<Float, *>,
    val drag: Animatable<Float, *>,
    val press: Animatable<Float, *>,
    val reduceMotion: Boolean,
) {
    var shown by mutableStateOf<MochiNotificationData?>(null)
    var closing by mutableStateOf(false)
    var settled by mutableStateOf(false)
    var held by mutableStateOf(false)
    var cardWidthPx by mutableFloatStateOf(0f)
    var cardHeightPx by mutableFloatStateOf(0f)

    fun scaleX(): Float {
        if (reduceMotion) return 1f
        return (lerp(TopBannerStartScaleX, 1f, presence.value) * press.value).coerceAtLeast(0.2f)
    }

    fun scaleY(): Float {
        if (reduceMotion) return 1f
        return (lerp(TopBannerStartScaleY, 1f, presence.value) * press.value).coerceAtLeast(0.2f)
    }

    fun translationY(topInsetPx: Float): Float {
        val h = cardHeightPx
        if (reduceMotion || h <= 0f) return drag.value
        val startShiftY = -(topInsetPx + 0.5f * h * (1f + TopBannerStartScaleY))
        return drag.value + startShiftY * (1f - presence.value)
    }

    fun alpha(): Float {
        val p = presence.value.coerceIn(0f, 1f)
        return if (reduceMotion) p else smoothstep(0f, 0.30f, p)
    }

    fun inMotion(): Boolean = !settled ||
        closing ||
        presence.isRunning ||
        drag.isRunning ||
        press.isRunning ||
        abs(drag.value) > 0.1f ||
        abs(press.value - 1f) > 0.001f
}

@Composable
private fun rememberTopNotificationController(state: MochiNotificationState, haptics: MochiHaptics): TopNotificationController {
    val reduceMotion = mochiReduceMotion()
    val presence = remember { Animatable(0f) }
    val drag = remember { Animatable(0f) }
    val press = remember { Animatable(1f) }
    val controller = remember(reduceMotion) { TopNotificationController(presence, drag, press, reduceMotion) }
    val framePeriod = rememberFramePeriodNanos()

    LaunchedEffect(state.current, reduceMotion) {
        val target = state.current
        if (target != null) {
            val fresh = controller.shown == null || presence.value <= 0.01f
            controller.shown = target
            controller.closing = false
            controller.settled = false
            haptics.tick()
            if (reduceMotion) {
                drag.snapTo(0f)
                presence.snapTo(1f)
                controller.settled = true
            } else {
                if (fresh) {
                    awaitFrameSettle(framePeriod)
                }
                coroutineScope {
                    launch { drag.animateTo(0f, TopBannerDragResetSpring) }
                    launch {
                        presence.animateTo(1f, TopBannerEnterSpring)
                        controller.settled = true
                    }
                }
            }
            var left = target.durationMillis
            var done = false
            while (!done && left > 0L) {
                if (controller.held) {
                    snapshotFlow { controller.held }.first { !it }
                    left = left.coerceAtLeast(800L)
                }
                val startMs = SystemClock.uptimeMillis()
                val interrupted = withTimeoutOrNull(left) {
                    snapshotFlow { controller.held }.first { it }
                }
                if (interrupted == null) {
                    done = true
                } else {
                    val elapsed = (SystemClock.uptimeMillis() - startMs).coerceAtLeast(0L)
                    left = (left - elapsed).coerceAtLeast(800L)
                }
            }
            if (state.current?.id == target.id) {
                state.dismiss()
            }
        } else if (controller.shown != null) {
            controller.closing = true
            controller.settled = false
            if (reduceMotion) {
                presence.snapTo(0f)
            } else {
                presence.animateTo(0f, TopBannerExitSpec)
            }
            controller.shown = null
            controller.closing = false
            drag.snapTo(0f)
        }
    }
    return controller
}

@Composable
private fun NotificationBannerSurface(
    data: MochiNotificationData,
    state: MochiNotificationState,
    controller: TopNotificationController,
    glass: GlassFill?,
    topInsetPx: Float,
    colors: MochiNotificationColors,
    modifier: Modifier = Modifier,
) {
    DisposableEffect(data.id) { onDispose { controller.held = false } }
    val density = LocalDensity.current
    val dark = MochiTheme.colorScheme.isDark
    val corner = MochiNotificationDefaults.CornerRadius
    val cornerPx = with(density) { corner.toPx() }
    val holdReachPx = with(density) { 48.dp.toPx() }
    val shape = remember(corner) { MochiRoundedRectangle(corner) }
    val shadowColor = MochiTheme.colorScheme.shadow
    val shadowSpec = MochiTheme.shadows.floating
    val scope = rememberCoroutineScope()
    val currentData by rememberUpdatedState(data)
    val glassGlow = remember(scope) { GlassGlowState(scope) }
    val solidGlow = rememberMochiGlowState(remember(colors.glow) { MochiGlowSpec(colors.glow) })

    Box(
        modifier
            .widthIn(max = MochiNotificationDefaults.MaxWidth)
            .fillMaxWidth()
            .onSizeChanged {
                controller.cardWidthPx = it.width.toFloat()
                controller.cardHeightPx = it.height.toFloat()
            }
            .semantics(mergeDescendants = true) {
                liveRegion = LiveRegionMode.Polite
                val action = data.onClick
                if (action != null) {
                    role = Role.Button
                    onClick {
                        action()
                        state.dismiss()
                        true
                    }
                } else {
                    onClick(label = "关闭通知") {
                        state.dismiss()
                        true
                    }
                }
            }
            .pointerInput(data.id, controller.reduceMotion, glass != null) {
                val dismissPx = 28.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    controller.held = true
                    val ty0 = controller.translationY(topInsetPx)
                    if (glass != null) {
                        glassGlow.press(down.position + Offset(0f, ty0))
                    }
                    if (!controller.reduceMotion) {
                        scope.launch { controller.press.animateTo(TopBannerPressScale, TopBannerPressDownSpring) }
                    }
                    val release = try {
                        dragTopBanner(
                            down,
                            scope,
                            controller.drag,
                            controller.reduceMotion,
                            dismissPx,
                            16.dp,
                            1.2f,
                        ) { position ->
                            if (glass != null) glassGlow.drag(position + Offset(0f, controller.translationY(topInsetPx)))
                        }
                    } finally {
                        controller.held = false
                        glassGlow.release()
                        scope.launch { controller.press.animateTo(1f, TopBannerPressReleaseSpring) }
                    }
                    if (release == TopBannerRelease.Tap) currentData.onClick?.invoke()
                    if (release != TopBannerRelease.Return) state.dismiss()
                }
            },
    ) {
        if (glass != null) {
            GlassSurface(
                fill = glass,
                cornerRadius = corner,
                glow = glassGlow,
                modifier = Modifier.matchParentSize(),
                scaleX = controller::scaleX,
                scaleY = controller::scaleY,
                alpha = controller::alpha,
                hold = {
                    val w = controller.cardWidthPx
                    val h = controller.cardHeightPx
                    if (w <= 0f || h <= 0f) null else Rect(0f, -topInsetPx - h, w, max(h + holdReachPx, h))
                },
                fillMerge = { buf ->
                    val w = controller.cardWidthPx
                    val h = controller.cardHeightPx
                    if (w <= 0f || h <= 0f) {
                        false
                    } else {
                        val ty = controller.translationY(topInsetPx)
                        buf.setMain(0f, ty, w, ty + h, cornerPx)
                        true
                    }
                },
            )
            NotificationBannerContent(
                data = data,
                colors = colors,
                modifier = Modifier.graphicsLayer {
                    scaleX = controller.scaleX()
                    scaleY = controller.scaleY()
                    translationY = controller.translationY(topInsetPx)
                    alpha = controller.alpha()
                    transformOrigin = TransformOrigin.Center
                    compositingStrategy = if (controller.inMotion()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                },
            )
        } else {
            Box(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = controller.scaleX()
                        scaleY = controller.scaleY()
                        translationY = controller.translationY(topInsetPx)
                        alpha = controller.alpha()
                        transformOrigin = TransformOrigin.Center
                    }
                    .drawBehind {
                        drawMochiShadow(
                            size.toRect(),
                            cornerPx,
                            shadowSpec.resolve(density, dark, controller.alpha()),
                            shadowColor,
                            opaqueInterior = colors.container.alpha >= 1f,
                        )
                    }
                    .clip(shape)
                    .background(colors.container, shape)
                    .mochiPressGlow(solidGlow, shape),
            ) {
                NotificationBannerContent(
                    data = data,
                    colors = colors,
                    modifier = Modifier.graphicsLayer {
                        compositingStrategy = if (controller.inMotion()) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                    },
                )
            }
        }
    }
}

@Composable
private fun NotificationBannerContent(data: MochiNotificationData, colors: MochiNotificationColors, modifier: Modifier = Modifier) {
    val subhead = MochiTheme.textStyles.subhead
    val boldLineStyle = remember(subhead) { subhead.copy(fontWeight = FontWeight.SemiBold) }
    val footnote = MochiTheme.textStyles.footnote

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiBlurCrossfade(data.icon, contentAlignment = Alignment.Center) { icon ->
            if (icon != null) {
                Box(
                    Modifier
                        .padding(end = 14.dp)
                        .size(MochiNotificationDefaults.IconSize),
                    contentAlignment = Alignment.Center,
                ) {
                    icon()
                }
            }
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(Modifier.fillMaxWidth()) {
                MochiBlurText(
                    data.title,
                    style = boldLineStyle,
                    color = colors.title,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .alignBy(FirstBaseline),
                )
                MochiBlurCrossfade(
                    data.time,
                    modifier = Modifier.alignBy(FirstBaseline),
                    contentAlignment = Alignment.CenterEnd,
                ) { time ->
                    if (time != null) {
                        Text(
                            time,
                            style = footnote,
                            color = colors.time,
                            maxLines = 1,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }
            MochiBlurCrossfade(data.subtitle, contentAlignment = Alignment.CenterStart) { subtitle ->
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = boldLineStyle,
                        color = colors.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            MochiBlurCrossfade(data.message, contentAlignment = Alignment.CenterStart) { message ->
                if (message != null) {
                    Text(
                        message,
                        style = subhead,
                        color = colors.message,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
