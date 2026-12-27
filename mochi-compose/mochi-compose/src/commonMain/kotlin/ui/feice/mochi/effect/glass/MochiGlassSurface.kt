// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 公开的玻璃阴影强度 token，和 LocalMochiMaterials 一样是主题级的

package ui.feice.mochi.effect.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.effect.glass.engine.DefaultGlassUnit
import ui.feice.mochi.effect.glass.engine.GlassBody
import ui.feice.mochi.effect.glass.engine.GlassGlowState
import ui.feice.mochi.effect.glass.engine.GlassMerge
import ui.feice.mochi.effect.glass.engine.GlassMergeBuffer
import ui.feice.mochi.effect.glass.engine.glassAccentArgb
import ui.feice.mochi.effect.glass.engine.outlineReach
import ui.feice.mochi.effect.glass.engine.rememberGlassGlow
import ui.feice.mochi.effect.glass.engine.rememberGlassGlowState
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lerp

/**
 * 玻璃阴影的强度，范围 `0f` 到 `1f`。阴影用来表示玻璃浮在内容上方，背后只有纯色时应降为 0。
 * 页面骨架里的顶栏已经随滚动自动调整，自己实现的浮动栏可以用它做同样的处理。
 */
public val LocalMochiGlassShadow: ProvidableCompositionLocal<() -> Float> = compositionLocalOf { NoShadowFade }

private val NoShadowFade: () -> Float = { 1f }

/**
 * 玻璃上的内容应按深色还是浅色显示。玻璃会根据背后的内容改变明暗，可能与主题不同。
 * 文字和图标会自动使用合适的颜色，自己指定颜色的内容才需要读取它。
 */
public val LocalMochiGlassDark: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { false }

/**
 * 玻璃上的文字和细节颜色（网页版 liquid.refract.im 的 CSS：--label-light / --label-dark、--sub、--hair）。
 * 浅玻璃上是黑、深玻璃上是白，按不透明度分三档；蓝色、红色这类强调色不在这里，照主题。
 * 没有染色的玻璃会把它的 [label] 作为 [ui.feice.mochi.theme.LocalContentColor] 提供给里面的内容
 */
public object MochiGlassContent {
    /** 标题、正文、图标：浅玻璃黑 86%，深玻璃白 94% */
    public fun label(dark: Boolean): Color = if (dark) Color(1f, 1f, 1f, 0.94f) else Color(0f, 0f, 0f, 0.86f)

    /** 次要文字、副标题、未选中的标签：浅玻璃黑 50%，深玻璃白 58% */
    public fun secondary(dark: Boolean): Color = if (dark) Color(1f, 1f, 1f, 0.58f) else Color(0f, 0f, 0f, 0.5f)

    /** 分隔线、关着的圆形底块、滑轨：浅玻璃黑 10%，深玻璃白 14% */
    public fun separator(dark: Boolean): Color = if (dark) Color(1f, 1f, 1f, 0.14f) else Color(0f, 0f, 0f, 0.1f)

    /**
     * 玻璃上的强调色字和图标：浅玻璃上把强调色提亮（更浅、更鲜艳：亮度 +0.12、饱和度拉满），
     * 原色在灰白的玻璃上发闷、不好认；深玻璃上原样
     */
    public fun accent(color: Color, dark: Boolean): Color {
        if (dark) return color
        return Color(glassAccentArgb(color.toArgb(), AccentLift)).copy(alpha = color.alpha)
    }
}

private const val AccentLift = 0.12f

/** 传给 [LocalMochiGlassShadow]，表示不显示阴影。 */
public val MochiNoGlassShadow: () -> Float = { 0f }

/**
 * 当前主题的玻璃阴影会超出组件边界多远。给包含玻璃的内容加模糊或淡入淡出时，
 * 把它传给 [ui.feice.mochi.effect.content.MochiBlurTransition.overflow] 或 [ui.feice.mochi.effect.content.mochiBlur]，避免阴影被切掉。
 * 没有使用玻璃时返回 0。
 */
@Composable
public fun mochiGlassOverflow(): Dp {
    val materials = MochiTheme.materials
    val dark = MochiTheme.colorScheme.isDark
    val barReach = materials.bar?.outlineReach(dark) ?: 0.dp
    val ctrlReach = materials.controlGlass?.outlineReach(dark) ?: 0.dp
    return if (barReach >= ctrlReach) barReach else ctrlReach
}

/**
 * 玻璃背景的容器，用来制作库里没有的浮动控件。只需要胶囊形时可以用 [MochiGlassCapsule]，多块玻璃需要融合时用 [MochiGlassGroup]。
 *
 * 正文里的卡片应保持实色，玻璃只用在浮于内容上方的控件。不能放在 [backdrop] 对应的内容里面，原因见 [MochiBackdrop]。
 *
 * @param material 玻璃材质。传 `null` 时使用纯色。
 * @param backdrop 玻璃背后的内容，通常由外层页面自动提供。为 `null` 时使用纯色。
 * @param cornerRadius 圆角半径。传 `null` 时为胶囊形。
 * @param interactionSource 传入与 `clickable` 相同的对象，按下时玻璃会发亮。
 * @param contentAlignment 内容在容器里的位置。
 * @param content 玻璃上的内容。
 */
@Composable
public fun MochiGlassSurface(
    modifier: Modifier = Modifier,
    material: MochiGlass? = MochiTheme.materials.controlGlass,
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
    cornerRadius: Dp? = null,
    interactionSource: InteractionSource? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val engine = material.resolved()
    val fill = rememberGlassFill(engine, backdrop?.source)
    if (fill == null) {
        val shape = remember(cornerRadius) { cornerRadius?.let { MochiRoundedRectangle(it) } ?: MochiCapsule }
        Box(
            modifier.background(material?.fallbackColor(MochiTheme.colorScheme.isDark) ?: MochiButtonDefaults.barColors().container, shape),
            contentAlignment,
            content = content,
        )
        return
    }
    val glow = rememberGlassGlow(interactionSource)
    GlassSurface(fill, cornerRadius, glow, modifier, contentAlignment = contentAlignment, content = content)
}

/**
 * 位置、大小和圆角可以逐帧变化的玻璃，用来制作一个容器变成另一个容器的动画，例如顶部胶囊展开成侧栏。
 * 形状固定的玻璃用 [MochiGlassSurface]。
 *
 * 组件本身要铺满动画经过的整个区域，玻璃画在 [bounds] 指定的位置。
 *
 * @param bounds 返回玻璃当前的位置和大小，单位为像素。
 * @param cornerRadiusPx 返回当前圆角半径，单位为像素。
 * @param partnerBounds 返回另一块与它融合的玻璃的位置，例如展开前的按钮。不需要时传 `null`。
 * @param partnerCornerRadiusPx 返回另一块的圆角半径。不指定时为胶囊形。
 * @param smoothBlendPx 返回两块开始融合的距离，单位为像素。`0f` 表示不融合。
 * @param hold 返回整个动画经过的最大范围。设置后动画更流畅，玻璃也不会闪烁。
 * @param recipeSidePx 返回计算玻璃效果使用的参考尺寸。不指定时取当前短边。
 * @param holdRecipeSidePx 返回动画结束时的参考尺寸，用来提前留出模糊所需的边缘。
 * @param recipeThick 返回玻璃厚度，范围 `0f` 到 `1f`。
 * @param shadowScale 返回阴影强度的倍数。
 * @param inMotion 动画是否正在进行。进行时会降低一些精度来保持流畅。
 * @param interactiveGlow 按住玻璃时手指处是否发亮。
 * @param material 玻璃材质。
 * @param backdrop 玻璃背后的内容，通常由外层页面自动提供。
 * @param alpha 返回整体透明度。
 * @param partnerContent 另一块玻璃上的内容，不会被 [bounds] 裁切。
 * @param content 玻璃上的内容，会按 [bounds] 裁切。
 */
@Composable
public fun MochiMorphGlassSurface(
    bounds: () -> Rect,
    cornerRadiusPx: () -> Float,
    modifier: Modifier = Modifier,
    partnerBounds: (() -> Rect?)? = null,
    partnerCornerRadiusPx: (() -> Float)? = null,
    smoothBlendPx: (() -> Float)? = null,
    hold: (() -> Rect?)? = null,
    recipeSidePx: (() -> Float?)? = null,
    holdRecipeSidePx: (() -> Float?)? = null,
    recipeThick: (() -> Float)? = null,
    shadowScale: () -> Float = DefaultGlassUnit,
    inMotion: Boolean = false,
    interactiveGlow: Boolean = true,
    material: MochiGlass? = MochiTheme.materials.bar,
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
    alpha: () -> Float = DefaultGlassUnit,
    partnerContent: (@Composable BoxScope.() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val engine = material.resolved()
    val fill = rememberGlassFill(engine, backdrop?.source)
    val clipPair = remember { MorphClipShapePair() }
    val glow = if (fill != null && interactiveGlow) rememberGlassGlowState() else null
    if (fill != null) {
        GlassMotionWhile(inMotion)
    }

    @Composable
    fun ForegroundClipBox() {
        Box(
            Modifier
                .layout { measurable, _ ->
                    val b = bounds()
                    val w = b.width.roundToInt().coerceAtLeast(0)
                    val h = b.height.roundToInt().coerceAtLeast(0)
                    val p = measurable.measure(Constraints.fixed(w, h))
                    layout(w, h) { p.place(0, 0) }
                }
                .graphicsLayer {
                    // 位置不取整，否则慢下来时内容会一格一格地跳
                    val b = bounds()
                    translationX = b.left
                    translationY = b.top
                    val r = cornerRadiusPx().coerceAtLeast(0f)
                    shape = clipPair.shapeFor(size, r)
                    clip = true
                }
                // 仅在前景实际 bounds 矩形内挂载按压光晕与空白区防穿透手势，不给外层 fillMaxSize 挂任何 PointerInputModifierNode，
                // 确保横屏分栏时右侧主内容区的点击与滚动 100% 正常命中下层兄弟节点。
                .then(if (glow != null) Modifier.glassGlowLocalInput(glow, bounds) else Modifier)
                .pointerInput(Unit) {
                    detectTapGestures { }
                },
            contentAlignment = Alignment.TopStart,
            content = content,
        )
    }

    if (fill == null) {
        val isDark = MochiTheme.colorScheme.isDark
        val fallbackColor = material?.fallbackColor(isDark) ?: MochiButtonDefaults.barColors().container
        val shadows = MochiTheme.shadows
        val shadowColor = MochiTheme.colorScheme.shadow
        val renderer = rememberMochiMetaballRenderer()
        Box(
            modifier
                .fillMaxSize()
                .graphicsLayer {
                    val a = alpha()
                    this.alpha = if (a >= 0.999f) 1f else a.coerceIn(0f, 1f)
                }
                .drawBehind {
                    val main = blobOf(bounds(), cornerRadiusPx())
                    val partner = partnerBounds?.invoke()?.let { blobOf(it, partnerCornerRadiusPx?.invoke() ?: Float.MAX_VALUE) }
                    val body = main ?: partner ?: return@drawBehind
                    val other = partner ?: body
                    // 两块还差不多大时用栏的阴影，主体展开后逐渐变成浮层的阴影，两头都能和静止时接上
                    val lifted =
                        1f - (min(other.shortSide, body.shortSide) / body.shortSide).takeIf { partner != null && main != null }.orZero()
                    drawMochiMetaball(
                        renderer,
                        MochiMetaballFrame(
                            a = other,
                            b = body,
                            fuse = if (other === body) 0f else (smoothBlendPx?.invoke() ?: 0f).coerceAtLeast(0f),
                        ),
                        MochiMetaballColors(
                            a = fallbackColor,
                            b = fallbackColor,
                            shadow = shadowColor.copy(alpha = shadowColor.alpha * shadowScale().coerceIn(0f, 1f)),
                        ),
                        lerp(shadows.raised, shadows.floating, lifted).resolve(this, isDark),
                    )
                },
            contentAlignment = Alignment.TopStart,
        ) {
            ForegroundClipBox()
            partnerContent?.invoke(this)
        }
    } else {
        GlassSurface(
            fill = fill,
            cornerRadius = null,
            glow = glow,
            modifier = modifier.fillMaxSize(),
            alpha = alpha,
            hold = hold,
            recipeSide = recipeSidePx,
            holdRecipeSide = holdRecipeSidePx,
            recipeThick = recipeThick,
            shadowScale = shadowScale,
            fillMerge = { buf ->
                val b = bounds()
                val p = partnerBounds?.invoke()
                val hasMain = b.width > 0.5f && b.height > 0.5f
                val hasPartner = p != null && p.width > 0.5f && p.height > 0.5f
                when {
                    !hasMain && !hasPartner -> false

                    hasMain -> {
                        val r = cornerRadiusPx().coerceIn(0f, min(b.width, b.height) * 0.5f)
                        buf.setMain(b.left, b.top, b.right, b.bottom, r)
                        if (hasPartner && p != null) {
                            val maxPr = min(p.width, p.height) * 0.5f
                            val pr = (partnerCornerRadiusPx?.invoke() ?: maxPr).coerceIn(0f, maxPr)
                            val sm = (smoothBlendPx?.invoke() ?: 0f).coerceAtLeast(0f)
                            buf.addPartner(p.left, p.top, p.right, p.bottom, pr, sm)
                        }
                        true
                    }

                    else -> {
                        val pb = p!!
                        val maxPr = min(pb.width, pb.height) * 0.5f
                        val pr = (partnerCornerRadiusPx?.invoke() ?: maxPr).coerceIn(0f, maxPr)
                        buf.setMain(pb.left, pb.top, pb.right, pb.bottom, pr)
                        true
                    }
                }
            },
            contentAlignment = Alignment.TopStart,
        ) {
            ForegroundClipBox()
            partnerContent?.invoke(this)
        }
    }
}

private fun blobOf(rect: Rect, cornerRadius: Float): MochiBlob? {
    if (rect.width <= 0.5f || rect.height <= 0.5f) return null
    return MochiBlob(rect, cornerRadius.coerceIn(0f, min(rect.width, rect.height) * 0.5f))
}

private val MochiBlob.shortSide: Float get() = min(rect.width, rect.height)

private fun Float?.orZero(): Float = this ?: 0f

private class MutableG2ClipShape : Shape {
    var cachedSize: Size = Size.Unspecified
    var cachedRadius: Float = Float.NaN
    private val pathCache = G2PathCache()
    private var cachedOutline: Outline = Outline.Rectangle(Rect.Zero)

    fun update(size: Size, radiusPx: Float) {
        if (cachedSize == size && cachedRadius == radiusPx) return
        cachedSize = size
        cachedRadius = radiusPx
        val r = radiusPx.coerceIn(0f, min(size.width, size.height) * 0.5f)
        cachedOutline = if (r <= 0.5f) {
            Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        } else {
            Outline.Generic(pathCache.get(Rect(0f, 0f, size.width, size.height), r, 1f))
        }
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = cachedOutline
}

private class MorphClipShapePair {
    private val first = MutableG2ClipShape()
    private val second = MutableG2ClipShape()
    private var useSecond = false

    fun shapeFor(size: Size, radiusPx: Float): Shape {
        val current = if (useSecond) second else first
        if (current.cachedSize == size && current.cachedRadius == radiusPx) return current
        useSecond = !useSecond
        val next = if (useSecond) second else first
        next.update(size, radiusPx)
        return next
    }
}

private fun Modifier.glassGlowLocalInput(glow: GlassGlowState, bounds: () -> Rect): Modifier = pointerInput(glow) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        glow.press(bounds().topLeft + down.position)
        val slop = viewConfiguration.touchSlop
        var moved = false
        try {
            while (true) {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                val changes = e.changes
                var c: androidx.compose.ui.input.pointer.PointerInputChange? = null
                for (i in changes.indices) {
                    val item = changes[i]
                    if (item.id == down.id) {
                        c = item
                        break
                    }
                }
                if (c == null || !c.pressed) break
                if (!moved && (c.position - down.position).getDistance() > slop) moved = true
                if (moved) glow.drag(bounds().topLeft + c.position)
            }
        } finally {
            glow.release()
        }
    }
}

/** 一处玻璃要的东西：材质和取样的背景；任何一个没有就画纯色 */
@Stable
internal class GlassFill(val material: MochiGlass, val source: GlassSource) {
    override fun equals(other: Any?): Boolean = other is GlassFill && material == other.material && source == other.source

    override fun hashCode(): Int = 31 * material.hashCode() + source.hashCode()
}

@Composable
internal fun rememberGlassFill(material: MochiGlass?, source: GlassSource?): GlassFill? =
    if (material == null || source == null) null else remember(material, source) { GlassFill(material, source) }

/**
 * 按 [fill] 画玻璃本体；[scaleX] / [scaleY] 是绕中心的按压形变（背景不跟着放大），平移挂在 [modifier] 的图层上。
 * [cornerRadiusPx] 每帧读的圆角（见 [GlassBody]）；[merge] 几块融成一块（见 [GlassBody]）；[content] 放在玻璃上面，
 * 玻璃自适应时它的内容色跟着翻
 */
@Composable
internal fun GlassSurface(
    fill: GlassFill,
    cornerRadius: Dp?,
    glow: GlassGlowState?,
    modifier: Modifier = Modifier,
    scaleX: () -> Float = DefaultGlassUnit,
    scaleY: () -> Float = DefaultGlassUnit,
    alpha: () -> Float = DefaultGlassUnit,
    cornerRadiusPx: (() -> Float)? = null,
    merge: (() -> GlassMerge?)? = null,
    hold: (() -> Rect?)? = null,
    recipeSide: (() -> Float?)? = null,
    holdRecipeSide: (() -> Float?)? = null,
    recipeThick: (() -> Float)? = null,
    shadowScale: () -> Float = DefaultGlassUnit,
    freezeBackdrop: (() -> Boolean)? = null,
    fillMerge: ((GlassMergeBuffer) -> Boolean)? = null,
    darkAmount: (() -> Float)? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit = {},
) {
    GlassBody(
        backdrop = fill.source.layer,
        glass = fill.material,
        modifier = modifier,
        scaleX = scaleX,
        scaleY = scaleY,
        faceBackdrop = fill.source.face,
        alpha = alpha,
        cornerRadius = cornerRadius,
        glow = glow,
        cornerRadiusPx = cornerRadiusPx,
        merge = merge,
        hold = hold,
        recipeSide = recipeSide,
        holdRecipeSide = holdRecipeSide,
        recipeThick = recipeThick,
        shadowScale = shadowScale,
        freezeBackdrop = freezeBackdrop,
        fillMerge = fillMerge,
        darkAmount = darkAmount,
        contentAlignment = contentAlignment,
        content = content,
    )
}

/**
 * 不拦手势地看着这块区域里的手指，点亮 [glow]：按下处淡入，挪出触摸阈值后跟手并放大，抬起或被滚动接管时散开。
 * 用在按钮组这种由子项各自处理点击的容器上
 */
internal fun Modifier.glassGlowInput(glow: GlassGlowState?): Modifier = if (glow == null) {
    this
} else {
    pointerInput(glow) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            glow.press(down.position)
            val slop = viewConfiguration.touchSlop
            var moved = false
            try {
                while (true) {
                    val e = awaitPointerEvent(PointerEventPass.Initial)
                    val changes = e.changes
                    var c: androidx.compose.ui.input.pointer.PointerInputChange? = null
                    for (i in changes.indices) {
                        val item = changes[i]
                        if (item.id == down.id) {
                            c = item
                            break
                        }
                    }
                    if (c == null || !c.pressed) break
                    if (!moved && (c.position - down.position).getDistance() > slop) moved = true
                    if (moved) glow.drag(c.position)
                }
            } finally {
                glow.release()
            }
        }
    }
}
