// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.parts.drawG2Capsule
import ui.feice.mochi.basic.parts.mochiPointerInput
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.stringResource

/**
 * [MochiPageControl] 的颜色。
 *
 * @property active 当前页圆点的颜色。
 * @property inactive 其他圆点的颜色。
 * @property track 按住拖动时背景的颜色。
 */
@Immutable
public data class MochiPageControlColors(
    val active: Color,
    val inactive: Color,
    /** 按住拖动时出现的底衬 */
    val track: Color,
)

/** 页面指示器的默认值 */
public object MochiPageControlDefaults {
    /** 圆点的直径。 */
    public val DotSize: Dp = 8.dp

    /** 当前页拉长后的宽度 */
    public val ActiveWidth: Dp = 20.dp

    /** 相邻两点中心的距离 */
    public val Pitch: Dp = 18.dp

    /** 整条的高度（也是按住拖动的热区高度） */
    public val Height: Dp = 28.dp

    /** 最多同时显示几个圆点。 */
    public const val MaxVisible: Int = 7

    /** 创建页码圆点的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        active: Color = MochiTheme.colorScheme.onSurface,
        inactive: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.25f),
        track: Color = MochiDefaults.fill(),
    ): MochiPageControlColors = remember(active, inactive, track) { MochiPageControlColors(active, inactive, track) }
}

/**
 * 一排页码圆点，显示一共有几页、当前在哪页。点击左右两侧可以翻页，按住拖动可以快速翻页。
 * 配合 `HorizontalPager` 使用时，直接用接收 `PagerState` 的重载。
 *
 * @param pageCount 总页数。
 * @param position 返回当前位置，翻页途中带小数，例如 `1.5f` 表示在第 2 页和第 3 页中间。
 * @param onPageSelect 用户选择页面时调用，参数是页码，从 0 开始。
 * @param maxVisible 最多显示几个圆点，页数更多时只显示当前页附近的一段。
 */
@Composable
public fun MochiPageControl(
    pageCount: Int,
    position: () -> Float,
    onPageSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    maxVisible: Int = MochiPageControlDefaults.MaxVisible,
    colors: MochiPageControlColors = MochiPageControlDefaults.colors(),
) {
    PageControlImpl(
        pageCount = pageCount,
        position = position,
        onTapSelect = onPageSelect,
        onScrubSelect = onPageSelect,
        modifier = modifier,
        maxVisible = maxVisible,
        colors = colors,
    )
}

@Composable
private fun PageControlImpl(
    pageCount: Int,
    position: () -> Float,
    onTapSelect: (Int) -> Unit,
    onScrubSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    maxVisible: Int = MochiPageControlDefaults.MaxVisible,
    colors: MochiPageControlColors = MochiPageControlDefaults.colors(),
) {
    if (pageCount <= 0) return
    val safeMaxVisible = maxVisible.coerceAtLeast(1)
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val tapSelect by rememberUpdatedState(onTapSelect)
    val scrubSelect by rememberUpdatedState(onScrubSelect)
    val scrub = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val selectedPage by remember(position, pageCount) {
        derivedStateOf { position().takeUnless(Float::isNaN)?.roundToInt()?.coerceIn(0, pageCount - 1) ?: 0 }
    }
    val pageDescription = stringResource(MochiString.PageOf, selectedPage + 1, pageCount)
    val visible = minOf(pageCount, safeMaxVisible)
    val trackCache = remember { G2PathCache() }
    val dotCache = remember { G2PathCache() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val width = MochiPageControlDefaults.Pitch * visible + 16.dp
    Canvas(
        modifier
            .width(width)
            .height(MochiPageControlDefaults.Height)
            .semantics { contentDescription = pageDescription }
            .graphicsLayer {
                val s = 1f + 0.08f * scrub.value
                scaleX = s
                scaleY = s
            }
            .mochiPointerInput(pageCount, safeMaxVisible, rtl) {
                val pitch = MochiPageControlDefaults.Pitch.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    // 按住 300ms 不动进入拖动选页；先松手就是点按
                    // true = 松手（点按），false = 移动太多（交给外面的滚动），null = 按住够久（拖动选页）
                    var up: Boolean? = null
                    withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis.coerceAtMost(300L)) {
                        while (up == null) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id }
                            if (c == null || !c.pressed) {
                                up = true
                            } else if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                                up = false
                            }
                        }
                    }
                    if (up == true) {
                        val cur = position().takeUnless(Float::isNaN)?.roundToInt()?.coerceIn(0, pageCount - 1) ?: 0
                        val forward = if (rtl) down.position.x < size.width / 2f else down.position.x >= size.width / 2f
                        val next = if (forward) cur + 1 else cur - 1
                        if (next in 0 until pageCount) {
                            currentHaptics.tick()
                            tapSelect(next)
                        }
                        return@awaitEachGesture
                    }
                    if (up == false) return@awaitEachGesture
                    scope.launch { scrub.animateTo(1f, MochiMotionTokens.PressDown) }
                    currentHaptics.longPress()
                    var last = position().takeUnless(Float::isNaN)?.roundToInt()?.coerceIn(0, pageCount - 1) ?: 0
                    try {
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            c.consume()
                            val dx = if (rtl) size.width / 2f - c.position.x else c.position.x - size.width / 2f
                            val curPos = position().takeUnless(Float::isNaN) ?: 0f
                            val i = PageControlGeometry.indexAt(dx, curPos, pageCount, safeMaxVisible, pitch)
                            if (i != last) {
                                last = i
                                currentHaptics.tick()
                                scrubSelect(i)
                            }
                        }
                    } finally {
                        scope.launch { scrub.animateTo(0f, MochiMotionTokens.Settle) }
                    }
                }
            },
    ) {
        val rawPos = position().takeUnless(Float::isNaN) ?: 0f
        val pos = rawPos.coerceIn(0f, (pageCount - 1).coerceAtLeast(0).toFloat())
        val dot = MochiPageControlDefaults.DotSize.toPx()
        val active = MochiPageControlDefaults.ActiveWidth.toPx()
        val pitch = MochiPageControlDefaults.Pitch.toPx()
        val sc = scrub.value
        if (sc > 0f) {
            drawG2Capsule(trackCache, Rect(Offset.Zero, size), colors.track, alpha = sc.coerceIn(0f, 1f))
        }
        val start = PageControlGeometry.windowStart(pos, pageCount, safeMaxVisible)
        val cx = size.width / 2f
        val cy = size.height / 2f
        val first = (start - 1f).toInt().coerceAtLeast(0)
        val last = (start + visible + 1f).toInt().coerceAtMost(pageCount - 1)
        val isRtl = layoutDirection == LayoutDirection.Rtl
        for (i in first..last) {
            val s = PageControlGeometry.dotScale(i, pos, pageCount, safeMaxVisible)
            if (s <= 0f) continue
            val w = PageControlGeometry.dotWidth(i, pos, dot, active) * s
            val h = dot * s
            val dx = (i - start - (visible - 1) / 2f) * pitch
            val x = if (isRtl) cx - dx else cx + dx
            val t = (1f - abs(i - pos)).coerceIn(0f, 1f)
            val color = androidx.compose.ui.graphics.lerp(colors.inactive, colors.active, t)
            if (abs(w - h) < 0.25f) {
                drawCircle(color, radius = h / 2f, center = Offset(x, cy))
            } else {
                val r = h / 2f
                drawG2Capsule(dotCache, Rect(x - w / 2f, cy - r, x + w / 2f, cy + r), color)
            }
        }
    }
}

/**
 * 与 `HorizontalPager` 联动的页码圆点，点击和拖动会直接翻页。
 *
 * @param state 与 `HorizontalPager` 相同的状态。
 * @param maxVisible 最多显示几个圆点，页数更多时只显示当前页附近的一段。
 */
@Composable
public fun MochiPageControl(
    state: PagerState,
    modifier: Modifier = Modifier,
    maxVisible: Int = MochiPageControlDefaults.MaxVisible,
    colors: MochiPageControlColors = MochiPageControlDefaults.colors(),
) {
    val scope = rememberCoroutineScope()
    val scrollJob = remember { arrayOfNulls<Job>(1) }
    PageControlImpl(
        pageCount = state.pageCount,
        position = { state.currentPage + state.currentPageOffsetFraction },
        onTapSelect = { page ->
            scrollJob[0]?.cancel()
            scrollJob[0] = scope.launch { state.animateScrollToPage(page) }
        },
        onScrubSelect = { page ->
            scrollJob[0]?.cancel()
            scrollJob[0] = scope.launch { state.scrollToPage(page) }
        },
        modifier = modifier,
        maxVisible = maxVisible,
        colors = colors,
    )
}
