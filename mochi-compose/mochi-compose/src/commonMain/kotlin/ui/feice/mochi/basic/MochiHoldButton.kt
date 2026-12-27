// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * [MochiHoldButton] 的颜色。
 *
 * @property container 按钮底色。
 * @property content 文字和图标的颜色。
 * @property progress 按住时填充部分的颜色。
 */
@Immutable
public data class MochiHoldButtonColors(
    val container: Color,
    val content: Color,
    /** 按住时沿阅读方向填满的进度层 */
    val progress: Color,
)

/** 长按确认按钮的默认值 */
public object MochiHoldButtonDefaults {
    /** 默认需要按住的时长，单位为毫秒。 */
    public const val HoldMillis: Int = 1200

    /** 长按确认按钮的最小高度。 */
    public val Height: Dp = 52.dp

    /** 创建长按按钮的配色，默认使用警示色。 */
    @Composable
    public fun colors(
        container: Color = MochiTheme.colorScheme.error.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.22f else 0.12f),
        content: Color = MochiTheme.colorScheme.error,
        progress: Color = MochiTheme.colorScheme.error.copy(alpha = if (MochiTheme.colorScheme.isDark) 0.4f else 0.24f),
    ): MochiHoldButtonColors = remember(container, content, progress) { MochiHoldButtonColors(container, content, progress) }
}

/**
 * 需要按住一段时间才执行的按钮，用于清空数据、恢复出厂设置这类无法撤销的操作。
 * 普通的危险操作用 [MochiDialog] 确认即可，不必都用长按。
 *
 * 按住时按钮从一侧逐渐填满，填满后执行。提前松手会取消。键盘上按住回车或空格也可以确认。
 *
 * @param onConfirm 按满时间后调用一次。
 * @param holdMillis 需要按住多久，单位为毫秒。
 * @param content 按钮里的内容，写清楚需要按住，例如「按住清空」。
 */
@Composable
public fun MochiHoldButton(
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    holdMillis: Int = MochiHoldButtonDefaults.HoldMillis,
    colors: MochiHoldButtonColors = MochiHoldButtonDefaults.colors(),
    content: @Composable RowScope.() -> Unit,
) {
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val confirm by rememberUpdatedState(onConfirm)
    val reduce by rememberUpdatedState(mochiReduceMotion())
    val scope = rememberCoroutineScope()
    val capsuleCache = remember { G2PathCache() }
    val hold = remember(scope) {
        HoldController(scope, reduceMotion = { reduce }) {
            currentHaptics.confirm()
            confirm()
        }
    }
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val previewOnly = LocalMochiPreviewOnly.current
    DisposableEffect(hold, enabled, holdMillis, windowFocused) {
        onDispose { hold.cancelAll() }
    }
    MochiButtonContentRow(
        modifier = modifier
            .defaultMinSize(minHeight = MochiHoldButtonDefaults.Height)
            .then(if (enabled) Modifier.mochiPressDeform() else Modifier)
            .mochiFocusRing(MochiCapsule)
            .drawBehind {
                val path = capsuleCache.get(Rect(Offset.Zero, size), size.minDimension / 2f, 1f)
                drawPath(path, colors.container)
                val p = hold.progress.value.coerceIn(0f, 1f)
                if (p > 0f) {
                    val w = size.width * p
                    val left = if (layoutDirection == LayoutDirection.Rtl) size.width - w else 0f
                    clipPath(path) {
                        drawRect(colors.progress, topLeft = Offset(left, 0f), size = Size(w, size.height))
                    }
                }
            }
            .semantics {
                role = Role.Button
                if (!enabled) {
                    disabled()
                } else {
                    onLongClick { hold.accessibilityConfirm() }
                }
            }
            .onFocusChanged { if (!it.isFocused) hold.releaseKeys() }
            .onKeyEvent { event ->
                if (!enabled || !windowFocused) return@onKeyEvent false
                val source = when (event.key) {
                    Key.Enter -> HoldSource.Enter
                    Key.NumPadEnter -> HoldSource.NumPadEnter
                    Key.Spacebar -> HoldSource.Space
                    else -> return@onKeyEvent false
                }
                when (event.type) {
                    KeyEventType.KeyDown -> hold.press(source, holdMillis)
                    KeyEventType.KeyUp -> hold.release(source)
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusable(enabled && !previewOnly)
            .then(
                if (!enabled) {
                    Modifier
                } else {
                    Modifier.pointerInput(holdMillis) {
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            hold.press(HoldSource.Pointer, holdMillis)
                            try {
                                // 不抢先消费移动事件：若外层页面滚动接手（Final 阶段已被消费），取消长按确认并顺滑滚动页面
                                while (true) {
                                    val c = awaitPointerEvent(PointerEventPass.Main).changes.firstOrNull { it.id == down.id } ?: break
                                    if (c.isConsumed) break
                                    if (!c.pressed) {
                                        c.consume()
                                        break
                                    }
                                    val fc = awaitPointerEvent(PointerEventPass.Final).changes.firstOrNull { it.id == down.id } ?: break
                                    if (fc.isConsumed) break
                                    if (!fc.pressed) {
                                        fc.consume()
                                        break
                                    }
                                }
                            } finally {
                                hold.release(HoldSource.Pointer)
                            }
                        }
                    }
                },
            )
            .then(DefaultElasticButtonPadding),
        horizontalSpacing = 8.dp,
        centerContent = true,
    ) {
        val textColor = if (enabled) colors.content else colors.content.copy(alpha = MochiDefaults.DisabledAlpha)
        CompositionLocalProvider(
            LocalContentColor provides textColor,
            LocalMochiSingleLineButtonText provides true,
        ) {
            content()
        }
    }
}

private enum class HoldSource { Pointer, Enter, NumPadEnter, Space }

// 只有最先按下的输入可以确认。重叠按下的其他键须先松开，自动连发不能接管计时。
private class HoldController(private val scope: CoroutineScope, private val reduceMotion: () -> Boolean, private val confirm: () -> Unit) {
    val progress = Animatable(0f)
    private val pressed = mutableSetOf<HoldSource>()
    private var owner: HoldSource? = null
    private var confirmed = false
    private var job: Job? = null

    fun press(source: HoldSource, holdMillis: Int) {
        if (!pressed.add(source) || pressed.size > 1) return
        owner = source
        confirmed = false
        // 取消上一次确认后的停顿或回弹，防止旧任务清掉新一次长按的进度。
        job?.cancel()
        job = scope.launch {
            runHoldTimer(progress, holdMillis)
            confirmed = true
            confirm()
            delay(250)
            if (reduceMotion()) progress.snapTo(0f) else progress.animateTo(0f, HoldResetSpring)
        }
    }

    fun release(source: HoldSource) {
        pressed.remove(source)
        if (owner != source) return
        owner = null
        if (!confirmed) cancelTimer()
    }

    fun releaseKeys() {
        pressed.removeAll { it != HoldSource.Pointer }
        owner?.takeUnless { it == HoldSource.Pointer }?.let(::release)
    }

    fun cancelAll() {
        pressed.clear()
        owner?.let(::release)
    }

    fun accessibilityConfirm(): Boolean {
        if (pressed.isNotEmpty()) {
            if (confirmed) return false
            confirmed = true
            cancelTimer()
        }
        confirm()
        return true
    }

    private fun cancelTimer() {
        job?.cancel()
        job = scope.launch {
            if (reduceMotion()) {
                progress.snapTo(0f)
            } else if (progress.value != 0f) {
                progress.animateTo(0f, HoldCancelSpring)
            }
        }
    }
}

// 填充进度就是确认计时器。关闭系统动画不能把长按变成轻点，回退动画仍遵循系统设置。
private object HoldDurationScale : MotionDurationScale {
    override val scaleFactor: Float = 1f
}

internal suspend fun runHoldTimer(progress: Animatable<Float, AnimationVector1D>, holdMillis: Int) {
    progress.snapTo(0f)
    withContext(HoldDurationScale) {
        progress.animateTo(1f, tween(holdMillis.coerceAtLeast(1), easing = LinearEasing))
    }
}

// 确认触发后比取消更缓地收起读条，留出满格视觉停顿。
private val HoldResetSpring = spring<Float>(dampingRatio = 1f, stiffness = 300f)
private val HoldCancelSpring = MochiMotionTokens.controlReset<Float>()
