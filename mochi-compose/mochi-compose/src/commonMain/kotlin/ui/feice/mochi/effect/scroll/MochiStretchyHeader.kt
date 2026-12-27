// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.scroll

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.effect.glass.GlassScrollWhile
import ui.feice.mochi.effect.overscroll.MochiOverscrollEffect
import ui.feice.mochi.utils.smoothstep

/**
 * 顶部弹性头图的默认尺寸、视差系数与顶栏联动参数。
 */
public object MochiStretchyHeaderDefaults {
    /** 头图的默认基准高度 */
    public val Height: Dp = 280.dp

    /** 向上正常滚动时的默认视差系数：`0f` = 1:1 随列表滚动，`0.5f` = 半速视差上移，`1f` = 钉在顶部被下方内容遮盖 */
    public const val ParallaxRatio: Float = 0.5f

    /** 头图底边接近顶栏下沿时，顶栏标题与滚动边缘渐隐平滑浮现的过渡距离 */
    public val BarFadeSpan: Dp = 36.dp

    /**
     * 根据头图滚动的位置计算顶栏的显示程度：头图还在时为 `0f`，即将滚过顶栏时逐渐变为 `1f`。
     * 可以传给 [ui.feice.mochi.navigation.MochiTitleBar] 的 `titleProgress` 和 `backgroundProgress`。
     *
     * @param state 与 [MochiStretchyHeader] 相同的状态。
     * @param barBottom 顶栏底边到屏幕顶部的距离，通常是状态栏加顶栏的高度。
     * @param fadeSpan 从开始出现到完全显示需要滚动的距离。
     */
    @Composable
    public fun barProgress(state: MochiStretchyHeaderState, barBottom: Dp, fadeSpan: Dp = BarFadeSpan): () -> Float {
        state.ObserveGlassScroll()
        val density = LocalDensity.current
        val bottomPx = with(density) { barBottom.toPx() }
        val spanPx = with(density) { fadeSpan.toPx().coerceAtLeast(1f) }
        return remember(state, bottomPx, spanPx) {
            {
                if (state.isPastHeader) {
                    1f
                } else {
                    val h = state.heightPx
                    if (h <= 0f) {
                        0f
                    } else {
                        val end = (h - bottomPx).coerceAtLeast(1f)
                        val start = (end - spanPx).coerceAtLeast(0f)
                        smoothstep(start, end, state.scrollPx)
                    }
                }
            }
        }
    }
}

/**
 * 头图当前的高度和滚动程度，用 [rememberMochiStretchyHeaderState] 创建。
 * 在 `graphicsLayer` 或绘制时读取这些值，滚动会更流畅。
 */
@Stable
public class MochiStretchyHeaderState internal constructor(
    private val listState: LazyListState? = null,
    private val scrollState: ScrollState? = null,
    private val headerIndex: Int = 0,
) {
    internal var measuredHeightPx by mutableFloatStateOf(0f)
    internal var measuredScrollPx by mutableFloatStateOf(0f)
    internal var measuredPullPx by mutableFloatStateOf(0f)
    internal var attached by mutableStateOf(false)

    private val pastHeaderState = if (listState != null) {
        derivedStateOf { listState.firstVisibleItemIndex > headerIndex }
    } else {
        null
    }

    internal val isPastHeader: Boolean
        get() = pastHeaderState?.value == true || (!attached && measuredHeightPx > 0f && measuredScrollPx >= measuredHeightPx * 0.5f)

    /** 头图平时的高度，单位为像素。 */
    public val heightPx: Float get() = measuredHeightPx

    /** 当前下拉的距离，单位为像素。 */
    public val pullPx: Float get() = measuredPullPx

    /** 当前上滑的距离，单位为像素。 */
    public val scrollPx: Float
        get() {
            if (pastHeaderState?.value == true) return measuredHeightPx.coerceAtLeast(1f)
            if (scrollState != null) return scrollState.value.toFloat().coerceAtLeast(0f)
            if (listState != null) {
                val idx = listState.firstVisibleItemIndex
                if (idx < headerIndex) return 0f
                if (idx == headerIndex) {
                    return max(listState.firstVisibleItemScrollOffset.toFloat(), measuredScrollPx).coerceAtLeast(0f)
                }
            }
            return if (!attached && measuredScrollPx > 0f) measuredHeightPx.coerceAtLeast(measuredScrollPx) else measuredScrollPx
        }

    /**
     * 计算当前折叠进度（`0f` = 展开停在顶部，`1f` = 滚过头图可见底边）。
     *
     * @param collapsedInsetPx 折叠终点的顶部预留像素高度（例如顶栏底边位置）；默认 `0f` 表示整张头图滚出视口顶边时到达 `1f`
     */
    public fun collapseProgress(collapsedInsetPx: Float = 0f): Float {
        if (isPastHeader) return 1f
        val h = measuredHeightPx
        if (h <= 0f) return 0f
        val span = (h - collapsedInsetPx).coerceAtLeast(1f)
        return (scrollPx / span).coerceIn(0f, 1f)
    }

    /** 返回头图滚出的程度，`0f` 为完全显示，`1f` 为完全滚过。 */
    public val progress: () -> Float = { collapseProgress(0f) }

    @Composable
    internal fun ObserveGlassScroll() {
        when {
            listState != null -> GlassScrollWhile(listState) { listState.isScrollInProgress }
            scrollState != null -> GlassScrollWhile(scrollState) { scrollState.isScrollInProgress }
        }
    }
}

/**
 * 创建并记住懒加载列表里头图的状态。
 *
 * @param listState 列表的滚动状态。
 * @param headerIndex 头图是列表的第几项，从 0 开始。
 */
@Composable
public fun rememberMochiStretchyHeaderState(listState: LazyListState, headerIndex: Int = 0): MochiStretchyHeaderState =
    remember(listState, headerIndex) {
        MochiStretchyHeaderState(listState = listState, headerIndex = headerIndex)
    }

/**
 * 创建并记住 `verticalScroll` 页面里头图的状态。
 *
 * @param scrollState 页面的滚动状态。
 */
@Composable
public fun rememberMochiStretchyHeaderState(scrollState: ScrollState): MochiStretchyHeaderState =
    remember(scrollState) { MochiStretchyHeaderState(scrollState = scrollState) }

/** 创建并记住头图的状态，不绑定滚动容器。头图离开屏幕后无法继续更新，能取得滚动状态时优先用另外两个重载。 */
@Composable
public fun rememberMochiStretchyHeaderState(): MochiStretchyHeaderState = remember { MochiStretchyHeaderState() }

/**
 * 页面顶部的大图，下拉时放大，上滑时比内容移动得慢，适合专辑、文章和个人主页。
 * 放在滚动内容的第一项。需要让顶栏在头图滚走后出现时，配合 [MochiStretchyHeaderDefaults.barProgress] 使用。
 *
 * 标题和按钮放在 [overlay] 里，不会跟着图片放大。
 *
 * @param height 平时的高度。
 * @param state 用来读取滚动程度，不需要时传 `null`。
 * @param overscroll 滚动容器使用的弹性效果。使用 `ProvideMochiOverscroll` 时会自动取得，不需要传。
 * @param parallaxRatio 上滑时图片滞后的程度。`0f` 表示与内容一起移动。
 * @param contentAlignment 图片在容器里的位置。
 * @param overlay 叠在图片上的标题和按钮。
 * @param content 会放大和移动的图片。
 */
@Composable
public fun MochiStretchyHeader(
    modifier: Modifier = Modifier,
    height: Dp = MochiStretchyHeaderDefaults.Height,
    state: MochiStretchyHeaderState? = null,
    overscroll: MochiOverscrollEffect? = null,
    parallaxRatio: Float = MochiStretchyHeaderDefaults.ParallaxRatio,
    contentAlignment: Alignment = Alignment.Center,
    overlay: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val anchor = remember { StretchyAnchor() }
    Box(
        modifier = modifier
            .then(StretchyAnchorElement(anchor, state))
            .fillMaxWidth()
            .height(height),
    ) {
        Box(
            modifier = Modifier
                .then(StretchyHeaderElement(state = state, overscroll = overscroll, parallaxRatio = parallaxRatio, anchor = anchor))
                .fillMaxSize(),
            contentAlignment = contentAlignment,
            content = content,
        )
        overlay?.invoke(this)
    }
}

/**
 * 将任意头图表面变为下拉弹性拉伸、上滑视差移动的修饰符。
 * 放在头图元素尺寸修饰符（如 `fillMaxWidth().height(...)`）的外侧，并使该元素作为滚动容器的首项。
 *
 * @param state 可选状态对象，用于向外暴露折叠进度与拉伸读数
 * @param overscroll 可选的显式越界回弹实例；为 `null` 时自动从滚动视口坐标差读取越界位移
 * @param parallaxRatio 向上正常滚动时的视差系数（`0f..1f`）
 */
public fun Modifier.mochiStretchyHeader(
    state: MochiStretchyHeaderState? = null,
    overscroll: MochiOverscrollEffect? = null,
    parallaxRatio: Float = MochiStretchyHeaderDefaults.ParallaxRatio,
): Modifier = this then StretchyHeaderElement(state = state, overscroll = overscroll, parallaxRatio = parallaxRatio, anchor = null)

/** 有 [MochiStretchyHeader.overlay] 时挂在外层 Box 上直接读取视口相对坐标，避免内层被外层 Box 的尺寸节点挡住 */
internal class StretchyAnchor {
    var pullPx: Float = 0f
    var scrollUpPx: Float = 0f
    var onInvalidate: (() -> Unit)? = null
}

private data class StretchyAnchorElement(val anchor: StretchyAnchor, val state: MochiStretchyHeaderState?) :
    ModifierNodeElement<StretchyAnchorNode>() {
    override fun create(): StretchyAnchorNode = StretchyAnchorNode(anchor, state)

    override fun update(node: StretchyAnchorNode) {
        node.anchor = anchor
        node.state = state
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiStretchyAnchor"
    }
}

private class StretchyAnchorNode(var anchor: StretchyAnchor, var state: MochiStretchyHeaderState?) :
    Modifier.Node(),
    GlobalPositionAwareModifierNode {
    override fun onAttach() {
        state?.attached = true
    }

    override fun onDetach() {
        state?.attached = false
        anchor.pullPx = 0f
        state?.measuredPullPx = 0f
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (!coordinates.isAttached) return
        val viewport = findScrollViewport(coordinates) ?: return
        if (!viewport.isAttached) return
        val y = viewport.localPositionOf(coordinates, Offset.Zero).y
        val nextPull = y.coerceAtLeast(0f)
        val nextScroll = (-y).coerceAtLeast(0f)
        val h = coordinates.size.height.toFloat()
        state?.let { s ->
            if (h > 0f && s.measuredHeightPx != h) s.measuredHeightPx = h
            if (abs(s.measuredPullPx - nextPull) > 0.05f) s.measuredPullPx = nextPull
            if (abs(s.measuredScrollPx - nextScroll) > 0.05f) s.measuredScrollPx = nextScroll
        }
        if (abs(anchor.pullPx - nextPull) > 0.05f || abs(anchor.scrollUpPx - nextScroll) > 0.05f) {
            anchor.pullPx = nextPull
            anchor.scrollUpPx = nextScroll
            anchor.onInvalidate?.invoke()
        }
    }
}

private data class StretchyHeaderElement(
    val state: MochiStretchyHeaderState?,
    val overscroll: MochiOverscrollEffect?,
    val parallaxRatio: Float,
    val anchor: StretchyAnchor?,
) : ModifierNodeElement<StretchyHeaderNode>() {
    override fun create(): StretchyHeaderNode = StretchyHeaderNode(state, overscroll, parallaxRatio, anchor)

    override fun update(node: StretchyHeaderNode) {
        node.update(state, overscroll, parallaxRatio, anchor)
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiStretchyHeader"
        properties["parallaxRatio"] = parallaxRatio
    }
}

private class StretchyHeaderNode(
    private var state: MochiStretchyHeaderState?,
    private var overscroll: MochiOverscrollEffect?,
    private var parallaxRatio: Float,
    private var anchor: StretchyAnchor?,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode,
    CompositionLocalConsumerModifierNode {
    private var localPullPx = 0f
    private var localScrollUpPx = 0f
    private var contentLayer: GraphicsLayer? = null

    private val invalidateCallback: () -> Unit = {
        if (isAttached) invalidateDraw()
    }

    fun update(state: MochiStretchyHeaderState?, overscroll: MochiOverscrollEffect?, parallaxRatio: Float, anchor: StretchyAnchor?) {
        if (this.anchor !== anchor) {
            this.anchor?.onInvalidate = null
            this.anchor = anchor
            if (isAttached) anchor?.onInvalidate = invalidateCallback
        }
        if (this.state !== state) {
            this.state?.attached = false
            this.state = state
            if (isAttached && anchor == null) state?.attached = true
        }
        this.overscroll = overscroll
        this.parallaxRatio = parallaxRatio
        invalidateDraw()
    }

    override fun onAttach() {
        anchor?.onInvalidate = invalidateCallback
        if (anchor == null) state?.attached = true
    }

    override fun onDetach() {
        if (anchor?.onInvalidate === invalidateCallback) anchor?.onInvalidate = null
        if (anchor == null) {
            state?.attached = false
            state?.measuredPullPx = 0f
        }
        localPullPx = 0f
        contentLayer?.let { requireGraphicsContext().releaseGraphicsLayer(it) }
        contentLayer = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (anchor != null || !coordinates.isAttached) return
        val viewport = findScrollViewport(coordinates) ?: return
        if (!viewport.isAttached) return
        val y = viewport.localPositionOf(coordinates, Offset.Zero).y
        val nextPull = y.coerceAtLeast(0f)
        val nextScroll = (-y).coerceAtLeast(0f)
        val h = coordinates.size.height.toFloat()
        state?.let { s ->
            if (h > 0f && s.measuredHeightPx != h) s.measuredHeightPx = h
            if (abs(s.measuredPullPx - nextPull) > 0.05f) s.measuredPullPx = nextPull
            if (abs(s.measuredScrollPx - nextScroll) > 0.05f) s.measuredScrollPx = nextScroll
        }
        if (abs(localPullPx - nextPull) > 0.05f || abs(localScrollUpPx - nextScroll) > 0.05f) {
            localPullPx = nextPull
            localScrollUpPx = nextScroll
            invalidateDraw()
        }
    }

    override fun ContentDrawScope.draw() {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) {
            drawContent()
            return
        }
        state?.let { s ->
            if (s.measuredHeightPx != h) s.measuredHeightPx = h
        }
        val explicitPull = overscroll?.offset?.y?.coerceAtLeast(0f) ?: 0f
        val measuredPull = anchor?.pullPx ?: localPullPx
        val scrollUp = anchor?.scrollUpPx ?: localScrollUpPx
        val pull = if (scrollUp <= 0.5f) max(measuredPull, explicitPull) else 0f
        if (explicitPull > measuredPull) {
            state?.let { s ->
                if (abs(s.measuredPullPx - pull) > 0.05f) s.measuredPullPx = pull
            }
        }

        if (isReduceMotion()) {
            drawContent()
            return
        }

        val ratio = parallaxRatio.coerceIn(0f, 1f)
        val stretching = pull > 0.05f
        val parallaxShift = if (!stretching && scrollUp > 0.05f && ratio > 0f) scrollUp * ratio else 0f
        if (!stretching && parallaxShift <= 0.05f) {
            drawContent()
            return
        }

        val intW = w.roundToInt().coerceAtLeast(1)
        val intH = h.roundToInt().coerceAtLeast(1)
        val layer = contentLayer ?: requireGraphicsContext().createGraphicsLayer().also { contentLayer = it }
        layer.record(IntSize(intW, intH)) {
            this@draw.drawContent()
        }
        if (stretching) {
            val s = (h + pull) / h
            layer.pivotOffset = Offset(w / 2f, h)
            layer.scaleX = s
            layer.scaleY = s
            layer.translationY = 0f
            // 顶边延伸至 -pull（对应滚动视口顶边 0），底边贴紧 h（对应视口 h + pull），左右对齐容器边界
            clipRect(left = 0f, top = -pull, right = w, bottom = h) {
                drawLayer(layer)
            }
        } else {
            layer.pivotOffset = Offset(w / 2f, h / 2f)
            layer.scaleX = 1f
            layer.scaleY = 1f
            layer.translationY = parallaxShift
            // 底边在 h 处裁齐，防止半速视差下移的画面渗入下方分组列表的圆角与水平留白
            clipRect(left = 0f, top = 0f, right = w, bottom = h) {
                drawLayer(layer)
            }
        }
    }
}

/**
 * 向上查找滚动视口外框坐标（位于 `OffsetOverscrollEffect` 与 `ScrollNode` 外侧的 `outerCoordinator`）：
 * 滚动容器自身必挂有裁切与越界 `LayoutModifierNode`（`inner !== outer`），而无修饰符的包裹 `Box` / `Column` 满足 `inner === outer`。
 */
private fun findScrollViewport(coords: LayoutCoordinates): LayoutCoordinates? {
    var cur = coords
    repeat(4) {
        val outer = cur.parentCoordinates ?: return cur.parentLayoutCoordinates
        val inner = cur.parentLayoutCoordinates
        if (inner !== outer) return outer
        cur = outer
    }
    return coords.parentCoordinates ?: coords.parentLayoutCoordinates
}
