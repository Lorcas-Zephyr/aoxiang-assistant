// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.scroll

import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import ui.feice.mochi.effect.overscroll.MochiOverscrollEffect
import ui.feice.mochi.shape.MochiCapsule

/** 滚动条在屏幕上的起点和长度，单位为像素。由 [calculateMochiScrollIndicator] 计算得到。 */
@JvmInline
public value class MochiScrollIndicatorGeometry internal constructor(private val packed: Long) {
    /** 指示器沿视口主轴的物理起点坐标（竖向为 `top`，横向为 `left`）。 */
    public val startPx: Float get() = Float.fromBits((packed ushr 32).toInt())

    /** 指示器沿视口主轴的像素长度。 */
    public val lengthPx: Float get() = Float.fromBits(packed.toInt())

    /** 指示器沿视口主轴的物理终点坐标（`startPx + lengthPx`）。 */
    public val endPx: Float get() = startPx + lengthPx

    /** 当前是否需要绘制（`lengthPx > 0f`）。 */
    public val isVisible: Boolean get() = lengthPx > 0f

    /** 提供轨道不足以显示指示器时的空几何。 */
    public companion object {
        /** 不可见空几何（内容未超出视口或轨道空间不足）。 */
        public val Empty: MochiScrollIndicatorGeometry = MochiScrollIndicatorGeometry(0L)

        internal fun of(start: Float, length: Float): MochiScrollIndicatorGeometry = MochiScrollIndicatorGeometry(
            (start.toRawBits().toLong() shl 32) or (length.toRawBits().toLong() and 0xffffffffL),
        )
    }
}

/**
 * 根据滚动位置计算滚动条的起点和长度，用于自己绘制滚动条。一般情况直接用 [mochiScrollIndicator]。
 * 内容几乎不需要滚动时，返回 [MochiScrollIndicatorGeometry.Empty]。
 *
 * @param viewportSizePx 可见区域的长度。
 * @param contentSizePx 全部内容的长度。
 * @param scrollOffsetPx 已经滚动的距离。
 * @param overscrollPx 内容被拉出边界的距离，向下或向右为正。拉出越多，滚动条越短。
 * @param density 屏幕密度，用来计算其他参数的默认值。
 * @param startInsetPx 起始端的留白。
 * @param endInsetPx 末尾端的留白。
 * @param reverseAxis 是否反向，用于从右到左的横向列表。
 * @param minimumLengthPx 滚动条的最短长度。
 * @param minimumOverscrollLengthPx 拉出边界时的最短长度。
 */
public fun calculateMochiScrollIndicator(
    viewportSizePx: Float,
    contentSizePx: Float,
    scrollOffsetPx: Float,
    overscrollPx: Float = 0f,
    density: Float = 1f,
    startInsetPx: Float = 3f * density,
    endInsetPx: Float = 3f * density,
    reverseAxis: Boolean = false,
    minimumLengthPx: Float = 36f * density,
    minimumOverscrollLengthPx: Float = 7f * density,
): MochiScrollIndicatorGeometry {
    if (!viewportSizePx.isFinite() || !contentSizePx.isFinite() || !scrollOffsetPx.isFinite() ||
        !overscrollPx.isFinite() || !density.isFinite() || density <= 0f ||
        !startInsetPx.isFinite() || !endInsetPx.isFinite() ||
        !minimumLengthPx.isFinite() || !minimumOverscrollLengthPx.isFinite() ||
        viewportSizePx <= 0f || contentSizePx <= 0f ||
        minimumLengthPx < 0f || minimumOverscrollLengthPx < 0f
    ) {
        return MochiScrollIndicatorGeometry.Empty
    }

    val viewport = viewportSizePx.toDouble()
    val content = contentSizePx.toDouble()
    val fraction = min(viewport / content, 1.0)
    if (fraction > 0.99) return MochiScrollIndicatorGeometry.Empty
    val insetStart = max(0.0, startInsetPx.toDouble())
    val insetEnd = max(0.0, endInsetPx.toDouble())
    val track = viewport - insetStart - insetEnd
    if (track <= 0.0) return MochiScrollIndicatorGeometry.Empty

    val range = content - viewport
    val logicalTranslation = if (reverseAxis) -overscrollPx.toDouble() else overscrollPx.toDouble()
    val offset = scrollOffsetPx.toDouble().coerceIn(0.0, range) - logicalTranslation
    val base = max(minimumLengthPx.toDouble(), roundPixel(fraction * track)).coerceAtMost(track)
    val overrun = when {
        offset < 0.0 -> -offset
        offset > range -> offset - range
        else -> 0.0
    }
    val length = if (overrun == 0.0) {
        base
    } else {
        max(min(minimumOverscrollLengthPx.toDouble(), base), base - overrun)
    }
    var position = roundPixel(insetStart + (track - base) * (offset / range))
    if (offset > range) position += overrun
    position = position.coerceIn(insetStart, viewport - insetEnd - length)
    if (reverseAxis) position = viewport - position - length
    return MochiScrollIndicatorGeometry.of(position.toFloat(), length.toFloat())
}

private fun roundPixel(value: Double): Double = if (value >= 0.0) floor(value + 0.5) else -floor(abs(value) + 0.5)

/**
 * 滚动指示器在绘制与拖拽阶段按帧读取的度量源。
 */
public interface MochiScrollIndicatorMetrics {
    /** 视口沿主轴方向的像素尺寸；尚未完成测量时返回 `Int.MAX_VALUE`。 */
    public val viewportSize: Int

    /** 内容总长（含两端 `contentPadding`）的像素尺寸；尚未就绪时返回 `Int.MAX_VALUE`。 */
    public val contentSize: Int

    /** 自视觉起点的有界滚动像素偏移；尚未就绪时返回 `Int.MAX_VALUE`。 */
    public val scrollOffset: Int
}

/**
 * 滚动条的外观、显示时间和拖动方式。
 *
 * @property shape 滚动条形状。
 * @property color 滚动条颜色。不指定时跟随主题。
 * @property thickness 平时的粗细。
 * @property expandedThickness 按住拖动时的粗细。
 * @property startPadding 起始端的留白，竖向滚动条为顶部。
 * @property endPadding 末尾端的留白。
 * @property edgePadding 滚动条到屏幕边缘的距离。
 * @property insets 四周的留白。设置后代替上面三项。
 * @property minimumLength 滚动条的最短长度。
 * @property minimumOverscrollLength 内容拉出边界时的最短长度。
 * @property fadeInMillis 开始滚动时淡入的时长，单位为毫秒。
 * @property fadeOutMillis 淡出的时长，单位为毫秒。
 * @property autoHideMillis 停止滚动多久后开始淡出，单位为毫秒。
 * @property draggable 是否可以长按滚动条拖动。
 * @property longPressMillis 按住多久后可以拖动，单位为毫秒。
 * @property dragHitSlop 滚动条周围也能按住的范围，数值越大越容易按中。
 */
@Immutable
public data class MochiScrollIndicatorSpec(
    val shape: Shape = MochiScrollIndicatorDefaults.Shape,
    val color: Color = Color.Unspecified,
    val thickness: Dp = MochiScrollIndicatorDefaults.Thickness,
    val expandedThickness: Dp = MochiScrollIndicatorDefaults.ExpandedThickness,
    val startPadding: Dp = MochiScrollIndicatorDefaults.StartPadding,
    val endPadding: Dp = MochiScrollIndicatorDefaults.EndPadding,
    val edgePadding: Dp = MochiScrollIndicatorDefaults.EdgePadding,
    val insets: PaddingValues? = null,
    val minimumLength: Dp = MochiScrollIndicatorDefaults.MinimumLength,
    val minimumOverscrollLength: Dp = MochiScrollIndicatorDefaults.MinimumOverscrollLength,
    val fadeInMillis: Int = MochiScrollIndicatorDefaults.FadeInMillis,
    val fadeOutMillis: Int = MochiScrollIndicatorDefaults.FadeOutMillis,
    val autoHideMillis: Long = MochiScrollIndicatorDefaults.AutoHideMillis,
    val draggable: Boolean = true,
    val longPressMillis: Long = MochiScrollIndicatorDefaults.LongPressMillis,
    val dragHitSlop: Dp = MochiScrollIndicatorDefaults.DragHitSlop,
) {
    init {
        require(thickness.value.isFinite() && thickness.value >= 0f) { "thickness must be finite and non-negative" }
        require(expandedThickness.value.isFinite() && expandedThickness.value >= 0f) {
            "expandedThickness must be finite and non-negative"
        }
        require(startPadding.value.isFinite() && startPadding.value >= 0f) {
            "startPadding must be finite and non-negative"
        }
        require(endPadding.value.isFinite() && endPadding.value >= 0f) {
            "endPadding must be finite and non-negative"
        }
        require(edgePadding.value.isFinite() && edgePadding.value >= 0f) {
            "edgePadding must be finite and non-negative"
        }
        require(minimumLength.value.isFinite() && minimumLength.value >= 0f) {
            "minimumLength must be finite and non-negative"
        }
        require(minimumOverscrollLength.value.isFinite() && minimumOverscrollLength.value >= 0f) {
            "minimumOverscrollLength must be finite and non-negative"
        }
        require(fadeInMillis >= 0 && fadeOutMillis >= 0 && autoHideMillis >= 0L) {
            "Indicator timing must be non-negative"
        }
        require(longPressMillis > 0L) { "longPressMillis must be positive" }
        require(dragHitSlop.value.isFinite() && dragHitSlop.value >= 0f) {
            "dragHitSlop must be finite and non-negative"
        }
    }

    /** 提供多个滚动容器可共用的指示器规格。 */
    public companion object {
        /** 默认滚动指示器规格。 */
        public val Default: MochiScrollIndicatorSpec = MochiScrollIndicatorSpec()
    }
}

/** 滚动条的默认尺寸和时间。 */
public object MochiScrollIndicatorDefaults {
    /** 滚动条的默认形状。 */
    public val Shape: Shape = MochiCapsule

    /** 四边等距内缩快捷值。 */
    public val Insets: PaddingValues = PaddingValues(3.dp)

    /** 常规滚动时的指示器粗细。 */
    public val Thickness: Dp = 3.dp

    /** 长按抓住进入直接操控时的展宽粗细。 */
    public val ExpandedThickness: Dp = 8.dp

    /** 轨道起始端默认留白。 */
    public val StartPadding: Dp = 3.dp

    /** 轨道末尾端默认留白。 */
    public val EndPadding: Dp = 3.dp

    /** 指示器距视口贴靠边缘的默认间距。 */
    public val EdgePadding: Dp = 3.dp

    /** 与 [EdgePadding] 相同，新代码使用 [EdgePadding]。 */
    public val EdgeInset: Dp = EdgePadding

    /** 可见滑块四周的拖拽命中外扩半径。 */
    public val DragHitSlop: Dp = 12.dp

    /** 常规滚动时的最短胶囊长度。 */
    public val MinimumLength: Dp = 36.dp

    /** 与 [MinimumLength] 相同，新代码使用 [MinimumLength]。 */
    public val MinLength: Dp = MinimumLength

    /** 越界拉动压短时的最短胶囊长度。 */
    public val MinimumOverscrollLength: Dp = 7.dp

    /** 与 [MinimumOverscrollLength] 相同，新代码使用 [MinimumOverscrollLength]。 */
    public val CompressedMinLength: Dp = MinimumOverscrollLength

    /** 默认颜色相对主题 `onSurface` 的不透明度。 */
    public const val Alpha: Float = 0.35f

    /** 开始滚动时的淡入时长（毫秒，`0` 表示立即显示）。 */
    public const val FadeInMillis: Int = 0

    /** 静置超时后的淡出时长（毫秒）。 */
    public const val FadeOutMillis: Int = 250

    /** 停止滚动后开始淡出前的保持时长（毫秒）。 */
    public const val AutoHideMillis: Long = 1000L

    /** 与 [AutoHideMillis] 相同，新代码使用 [AutoHideMillis]。 */
    public const val HideDelayMillis: Long = AutoHideMillis

    /** 按住可见滑块触发拖拽所需的静止时长（毫秒）。 */
    public const val LongPressMillis: Long = 250L

    /** 抓住滑块时的粗细展宽时长（毫秒）。 */
    public const val ExpandMillis: Int = 200

    /** 松开滑块时的粗细收回时长（毫秒）。 */
    public const val RetractMillis: Int = 300
}

/**
 * 只画出滚动条，不会自动隐藏，也不能拖动。需要完整功能时用 [mochiScrollIndicator]。
 *
 * @param metrics 滚动位置和内容长度。传 `null` 时不绘制。
 * @param orientation 滚动方向。
 * @param spec 滚动条的外观。
 * @param overscroll 返回内容拉出边界的距离，单位为像素。
 * @param alpha 返回透明度，范围 `0f` 到 `1f`。
 * @param expansion 返回变粗的程度，范围 `0f` 到 `1f`。
 */
public fun Modifier.drawMochiScrollIndicator(
    metrics: MochiScrollIndicatorMetrics?,
    orientation: Orientation = Orientation.Vertical,
    spec: MochiScrollIndicatorSpec = MochiScrollIndicatorSpec.Default,
    overscroll: () -> Float = ZeroFloat,
    alpha: () -> Float = UnitFloat,
    expansion: () -> Float = ZeroFloat,
): Modifier = this then DrawScrollIndicatorElement(metrics, orientation, spec, overscroll, alpha, expansion)

/**
 * 给滚动容器加上滚动条，滚动时出现，停止后淡出，长按可以拖动定位。
 * 列表、网格和分页各有更简单的重载，自定义滚动容器才需要这个版本。
 *
 * 加在滚动容器上，不要加在随内容移动的子项上。
 *
 * @param state 容器的滚动状态。
 * @param orientation 滚动方向。
 * @param spec 滚动条的外观和行为。
 * @param reverseScrolling 滚动方向是否相反。传 `null` 时自动判断。
 * @param overscroll 返回内容拉出边界的距离，单位为像素。
 * @param overscrollEffect 与滚动容器相同的弹性效果，让拖动滚动条到尽头时也能拉出回弹。
 * @param onDraggingChanged 开始或结束拖动滚动条时调用。
 */
public fun Modifier.mochiScrollIndicator(
    state: ScrollableState,
    orientation: Orientation = Orientation.Vertical,
    spec: MochiScrollIndicatorSpec = MochiScrollIndicatorSpec.Default,
    reverseScrolling: Boolean? = null,
    overscroll: (() -> Float)? = null,
    overscrollEffect: OverscrollEffect? = null,
    onDraggingChanged: (Boolean) -> Unit = NoOpDragging,
): Modifier = this then ScrollIndicatorElement(
    state = state,
    orientation = orientation,
    spec = spec,
    extraInsets = null,
    reverseScrolling = reverseScrolling,
    overscroll = overscroll,
    overscrollEffect = overscrollEffect,
    onDraggingChanged = onDraggingChanged,
)

/**
 * 用于 `verticalScroll` 和 `horizontalScroll` 的滚动条，写在滚动修饰符前面。
 *
 * @param state 容器的滚动状态。
 * @param vertical 是否为竖向滚动。
 * @param insets 滚动条四周的留白，例如避开顶栏。
 * @param overscroll 与滚动容器相同的弹性效果。传入后，滚动条在尽头会跟着缩短。
 * @param interactive 是否可以长按滚动条拖动。
 * @param color 滚动条颜色。不指定时跟随主题。
 */
public fun Modifier.mochiScrollIndicator(
    state: ScrollState,
    vertical: Boolean = true,
    insets: PaddingValues = PaddingValues(),
    overscroll: MochiOverscrollEffect? = null,
    interactive: Boolean = true,
    color: Color = Color.Unspecified,
): Modifier = this then ScrollIndicatorElement(
    state = state,
    orientation = if (vertical) Orientation.Vertical else Orientation.Horizontal,
    spec = MochiScrollIndicatorSpec(color = color, draggable = interactive),
    extraInsets = insets,
    reverseScrolling = false,
    overscroll = null,
    overscrollEffect = overscroll,
    onDraggingChanged = NoOpDragging,
)

/**
 * 用于 [androidx.compose.foundation.lazy.LazyColumn] 和 [androidx.compose.foundation.lazy.LazyRow] 的滚动条，方向自动跟随列表。
 *
 * @param state 容器的滚动状态。
 * @param insets 滚动条四周的留白，例如避开顶栏。
 * @param overscroll 与滚动容器相同的弹性效果。传入后，滚动条在尽头会跟着缩短。
 * @param interactive 是否可以长按滚动条拖动。
 * @param color 滚动条颜色。不指定时跟随主题。
 */
public fun Modifier.mochiScrollIndicator(
    state: LazyListState,
    insets: PaddingValues = PaddingValues(),
    overscroll: MochiOverscrollEffect? = null,
    interactive: Boolean = true,
    color: Color = Color.Unspecified,
): Modifier = this then ScrollIndicatorElement(
    state = state,
    orientation = null,
    spec = MochiScrollIndicatorSpec(color = color, draggable = interactive),
    extraInsets = insets,
    reverseScrolling = null,
    overscroll = null,
    overscrollEffect = overscroll,
    onDraggingChanged = NoOpDragging,
)

/**
 * 用于网格的滚动条，方向自动跟随网格。
 *
 * @param state 容器的滚动状态。
 * @param insets 滚动条四周的留白，例如避开顶栏。
 * @param overscroll 与滚动容器相同的弹性效果。传入后，滚动条在尽头会跟着缩短。
 * @param interactive 是否可以长按滚动条拖动。
 * @param color 滚动条颜色。不指定时跟随主题。
 */
public fun Modifier.mochiScrollIndicator(
    state: LazyGridState,
    insets: PaddingValues = PaddingValues(),
    overscroll: MochiOverscrollEffect? = null,
    interactive: Boolean = true,
    color: Color = Color.Unspecified,
): Modifier = this then ScrollIndicatorElement(
    state = state,
    orientation = null,
    spec = MochiScrollIndicatorSpec(color = color, draggable = interactive),
    extraInsets = insets,
    reverseScrolling = null,
    overscroll = null,
    overscrollEffect = overscroll,
    onDraggingChanged = NoOpDragging,
)

/**
 * 用于瀑布流的滚动条，方向自动跟随布局。
 *
 * @param state 容器的滚动状态。
 * @param insets 滚动条四周的留白，例如避开顶栏。
 * @param overscroll 与滚动容器相同的弹性效果。传入后，滚动条在尽头会跟着缩短。
 * @param interactive 是否可以长按滚动条拖动。
 * @param color 滚动条颜色。不指定时跟随主题。
 */
public fun Modifier.mochiScrollIndicator(
    state: LazyStaggeredGridState,
    insets: PaddingValues = PaddingValues(),
    overscroll: MochiOverscrollEffect? = null,
    interactive: Boolean = true,
    color: Color = Color.Unspecified,
): Modifier = this then ScrollIndicatorElement(
    state = state,
    orientation = null,
    spec = MochiScrollIndicatorSpec(color = color, draggable = interactive),
    extraInsets = insets,
    reverseScrolling = null,
    overscroll = null,
    overscrollEffect = overscroll,
    onDraggingChanged = NoOpDragging,
)

/**
 * 用于分页容器的滚动条，方向自动跟随翻页方向。
 *
 * @param state 容器的滚动状态。
 * @param insets 滚动条四周的留白，例如避开顶栏。
 * @param overscroll 与滚动容器相同的弹性效果。传入后，滚动条在尽头会跟着缩短。
 * @param interactive 是否可以长按滚动条拖动。
 * @param color 滚动条颜色。不指定时跟随主题。
 */
public fun Modifier.mochiScrollIndicator(
    state: PagerState,
    insets: PaddingValues = PaddingValues(),
    overscroll: MochiOverscrollEffect? = null,
    interactive: Boolean = true,
    color: Color = Color.Unspecified,
): Modifier = this then ScrollIndicatorElement(
    state = state,
    orientation = null,
    spec = MochiScrollIndicatorSpec(color = color, draggable = interactive),
    extraInsets = insets,
    reverseScrolling = null,
    overscroll = null,
    overscrollEffect = overscroll,
    onDraggingChanged = NoOpDragging,
)

internal class IndicatorInsets(val left: Float, val right: Float, val top: Float, val bottom: Float)

internal fun MochiScrollIndicatorSpec.resolveInsets(
    density: Density,
    direction: LayoutDirection,
    vertical: Boolean,
    extraInsets: PaddingValues? = null,
): IndicatorInsets {
    val override = insets
    val base = if (override != null) {
        with(density) {
            IndicatorInsets(
                left = override.calculateLeftPadding(direction).toPx(),
                right = override.calculateRightPadding(direction).toPx(),
                top = override.calculateTopPadding().toPx(),
                bottom = override.calculateBottomPadding().toPx(),
            )
        }
    } else {
        val start = with(density) { startPadding.toPx() }
        val end = with(density) { endPadding.toPx() }
        val edge = with(density) { edgePadding.toPx() }
        if (vertical) {
            IndicatorInsets(left = edge, right = edge, top = start, bottom = end)
        } else {
            val rtl = direction == LayoutDirection.Rtl
            IndicatorInsets(
                left = if (rtl) end else start,
                right = if (rtl) start else end,
                top = edge,
                bottom = edge,
            )
        }
    }
    if (extraInsets == null) return base
    return with(density) {
        IndicatorInsets(
            left = base.left + extraInsets.calculateLeftPadding(direction).toPx(),
            right = base.right + extraInsets.calculateRightPadding(direction).toPx(),
            top = base.top + extraInsets.calculateTopPadding().toPx(),
            bottom = base.bottom + extraInsets.calculateBottomPadding().toPx(),
        )
    }
}

private val ZeroFloat: () -> Float = { 0f }
private val UnitFloat: () -> Float = { 1f }
private val NoOpDragging: (Boolean) -> Unit = {}

private class DrawScrollIndicatorElement(
    val metrics: MochiScrollIndicatorMetrics?,
    val orientation: Orientation,
    val spec: MochiScrollIndicatorSpec,
    val overscroll: () -> Float,
    val alpha: () -> Float,
    val expansion: () -> Float,
) : ModifierNodeElement<DrawOnlyScrollIndicatorNode>() {
    override fun create(): DrawOnlyScrollIndicatorNode =
        DrawOnlyScrollIndicatorNode(metrics, orientation, spec, overscroll, alpha, expansion)

    override fun update(node: DrawOnlyScrollIndicatorNode) {
        node.update(metrics, orientation, spec, overscroll, alpha, expansion)
    }

    override fun equals(other: Any?): Boolean = other is DrawScrollIndicatorElement &&
        other.metrics == metrics &&
        other.orientation == orientation &&
        other.spec == spec &&
        other.overscroll === overscroll &&
        other.alpha === alpha &&
        other.expansion === expansion

    override fun hashCode(): Int {
        var h = metrics?.hashCode() ?: 0
        h = 31 * h + orientation.hashCode()
        h = 31 * h + spec.hashCode()
        h = 31 * h + overscroll.hashCode()
        h = 31 * h + alpha.hashCode()
        h = 31 * h + expansion.hashCode()
        return h
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "drawMochiScrollIndicator"
        properties["orientation"] = orientation
        properties["spec"] = spec
    }
}

private class ScrollIndicatorElement(
    val state: ScrollableState,
    val orientation: Orientation?,
    val spec: MochiScrollIndicatorSpec,
    val extraInsets: PaddingValues?,
    val reverseScrolling: Boolean?,
    val overscroll: (() -> Float)?,
    val overscrollEffect: OverscrollEffect?,
    val onDraggingChanged: (Boolean) -> Unit,
) : ModifierNodeElement<ScrollIndicatorNode>() {
    override fun create(): ScrollIndicatorNode = ScrollIndicatorNode(
        state = state,
        explicitOrientation = orientation,
        spec = spec,
        extraInsets = extraInsets,
        reverseScrolling = reverseScrolling,
        overscroll = overscroll,
        overscrollEffect = overscrollEffect,
        onDraggingChanged = onDraggingChanged,
    )

    override fun update(node: ScrollIndicatorNode) {
        node.update(
            state = state,
            explicitOrientation = orientation,
            spec = spec,
            extraInsets = extraInsets,
            reverseScrolling = reverseScrolling,
            overscroll = overscroll,
            overscrollEffect = overscrollEffect,
            onDraggingChanged = onDraggingChanged,
        )
    }

    override fun equals(other: Any?): Boolean = other is ScrollIndicatorElement &&
        other.state == state &&
        other.orientation == orientation &&
        other.spec == spec &&
        other.extraInsets == extraInsets &&
        other.reverseScrolling == reverseScrolling &&
        other.overscroll === overscroll &&
        other.overscrollEffect === overscrollEffect &&
        other.onDraggingChanged === onDraggingChanged

    override fun hashCode(): Int {
        var h = state.hashCode()
        h = 31 * h + (orientation?.hashCode() ?: 0)
        h = 31 * h + spec.hashCode()
        h = 31 * h + (extraInsets?.hashCode() ?: 0)
        h = 31 * h + (reverseScrolling?.hashCode() ?: 0)
        h = 31 * h + (overscroll?.hashCode() ?: 0)
        h = 31 * h + (overscrollEffect?.hashCode() ?: 0)
        h = 31 * h + onDraggingChanged.hashCode()
        return h
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiScrollIndicator"
        properties["orientation"] = orientation
        properties["spec"] = spec
        properties["extraInsets"] = extraInsets
    }
}
