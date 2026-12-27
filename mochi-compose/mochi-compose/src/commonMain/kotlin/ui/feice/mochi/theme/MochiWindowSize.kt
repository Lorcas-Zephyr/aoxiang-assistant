// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.mochiReduceMotion

/** 可用宽度的分类，用来决定使用单列还是多列布局。用 [MochiDefaults.widthClass] 取得。 */
public enum class MochiWidthClass {
    /** 小于 600dp，通常是手机竖屏。 */
    Compact,

    /** 600dp 到 840dp，通常是小平板或手机横屏。 */
    Medium,

    /** 840dp 或以上，通常是平板横屏和桌面窗口。 */
    Expanded,
}

/**
 * 应用可在根部指定自适应分栏与导航换位的动画。默认 null 保留各组件原有行为。
 * 使用 [mochiReflowProgress] 的布局在减弱动态效果时直接到位。
 */
public val LocalMochiReflowSpec: ProvidableCompositionLocal<FiniteAnimationSpec<Float>?> = staticCompositionLocalOf { null }

private val ReflowSaver = Saver<Animatable<Float, AnimationVector1D>, Float>(
    save = { it.value },
    restore = { Animatable(it) },
)

/**
 * 窗口变宽或变窄时，返回布局变化的进度：`0f` 为上下排列，`1f` 为左右并排，中间平滑变化。
 * 每个页面读取一次，让所有行使用同一个进度。
 *
 * @param expanded 是否应使用并排布局。
 */
@Composable
public fun mochiReflowProgress(expanded: Boolean): Float = rememberReflowFraction(expanded).value.coerceIn(0f, 1f)

/** 只在绘制或摆放阶段读进度，避免让整页跟着弹簧重组。 */
@Composable
internal fun rememberReflowFraction(expanded: Boolean): State<Float> {
    val target = if (expanded) 1f else 0f
    val spec = LocalMochiReflowSpec.current ?: return rememberUpdatedState(target)
    val motion = rememberSaveable(saver = ReflowSaver) { Animatable(target) }
    val reduce = mochiReduceMotion()
    LaunchedEffect(target, spec, reduce) {
        if (reduce) motion.snapTo(target) else motion.animateTo(target, spec)
    }
    return if (reduce) rememberUpdatedState(target) else motion.asState()
}

/** 标题骨架的正文宽度上限。传 [Dp.Infinity] 使用全部可用宽度。 */
public val LocalMochiContentMaxWidth: ProvidableCompositionLocal<Dp> = compositionLocalOf { MochiDefaults.ContentMaxWidth }

@Composable
internal fun horizontalSafeInsets(): WindowInsets =
    WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures).only(WindowInsetsSides.Horizontal)

@Composable
internal fun safeWindowWidth(): Dp {
    val insets = horizontalSafeInsets()
    val direction = LocalLayoutDirection.current
    val width = LocalWindowInfo.current.containerSize.width
    return with(LocalDensity.current) {
        (width - insets.getLeft(this, direction) - insets.getRight(this, direction)).coerceAtLeast(0).toDp()
    }
}

@Composable
internal fun compactWindowHeight(): Boolean {
    val height = LocalWindowInfo.current.containerSize.height
    return height > 0 && with(LocalDensity.current) { height.toDp() < 480.dp }
}
