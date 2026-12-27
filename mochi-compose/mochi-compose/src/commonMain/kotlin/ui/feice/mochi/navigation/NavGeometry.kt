// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import ui.feice.mochi.effect.glass.GlassBackdropStripCapture
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.utils.BackEventCompat
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/** 一帧里来源变形页或前景页的几何状态 */
internal class TopFrame(
    val rect: Rect,
    val tl: Float,
    val tr: Float,
    val br: Float,
    val bl: Float,
    val alpha: Float,
    val sourceAlpha: Float,
    val pageAlpha: Float,
    val bgMix: Float,
    val srcColor: Color,
    val mix: Float,
    val underScale: Float,
    val source: SourceInfo?,
) {
    val outline: NavPageOutline = NavPageOutline(rect, tl, tr, br, bl)
}

/** 来源元素此刻在屏幕上的位置、圆角与底色 */
internal class SourceInfo(val rect: Rect, val radius: Float, val color: Color)

@Stable
internal class NavGeometry(val nav: MochiNavigator) {
    var size by mutableStateOf(Size.Zero)
    var hostCoords: LayoutCoordinates? = null
    lateinit var spec: MochiNavSpec
    var defaultCorners by mutableStateOf(MochiScreenCorners.None)
    var enclosingCorners: (() -> MochiScreenCorners)? = null

    /** 在玻璃面板里：面板此刻的不透明度（0 = 玻璃，1 = 不透明），见 [MochiNavSurface.glass] */
    var glassOpaque: (() -> Float)? = null

    val activeCorners: MochiScreenCorners get() = enclosingCorners?.invoke() ?: defaultCorners

    /** 侧推时屏幕没有物理圆角（模拟器、直角屏）用的圆角（px），保证转场中始终是圆角 */
    var fallbackCorner: Float = 0f

    /** 在面板（底部面板等 [LocalMochiNavSurface]）里：侧推子页时下层页不压暗，只保留圆角轮廓 */
    var inPanel: Boolean = false

    /** 当前宿主布局方向是否为 RTL（供水平共享轴与侧推镜像使用） */
    var isRtl: Boolean = false

    private val layerPaint = Paint()
    private val sharedScratch = SharedFlightScratch()
    private val placedLayers = ArrayList<GraphicsLayer>(4)
    private val placedRects = ArrayList<Rect>(4)
    private val slideScrimPath = Path()
    private var cachedScrimSize = Size.Unspecified
    private var cachedScrimX = Float.NaN
    private var cachedScrimOutline: NavPageOutline? = null
    private val underBuf = NavSlideTransformBuf()
    private val overBuf = NavSlideTransformBuf()
    private val maskBuf = NavSlideTransformBuf()
    private val scrimLayerBuf = NavSlideTransformBuf()
    private val scrimDrawBuf = NavSlideTransformBuf()

    // 单帧 TopFrame 缓存
    private var cachedEntry: MochiNavEntry? = null
    private var cachedTransition: MochiPageTransition? = null
    private var cachedProgress = Float.NaN
    private var cachedMove = Float.NaN
    private var cachedClip = Float.NaN
    private var cachedFade = Float.NaN
    private var cachedFadeClosing = false
    private var cachedBack = Float.NaN
    private var cachedBackDy = Float.NaN
    private var cachedBackEdge = Int.MIN_VALUE
    private var cachedSize = Size.Unspecified
    private var cachedCorners = MochiScreenCorners.None
    private var cachedUnderScale = Float.NaN
    private var cachedAnimPos = Offset.Unspecified
    private var cachedSrcRect: Rect? = null
    private var cachedSrcRadius = Float.NaN
    private var cachedSrcColor = Color.Unspecified
    private var cachedTopFrame: TopFrame? = null

    private var cachedSlideSize = Size.Unspecified
    private var cachedSlideCorners = MochiScreenCorners.None
    private var cachedSlideFallback = Float.NaN
    private var cachedSlideOutline: NavPageOutline? = null
    private var cachedSlideShape: Shape? = null

    private fun slideCorner(c: Float): Float = if (c > 0.5f) c else fallbackCorner

    private val full get() = Rect(Offset.Zero, size)

    private fun top(): MochiNavEntry? = nav.entries.lastOrNull()

    /** 当前条目是否正作为来源变形容器渲染 */
    fun isSourceMorphing(e: MochiNavEntry): Boolean =
        size.width > 0f && e.source != null && nav.under(e) != null && e.inTransition && nav.above(e) == null

    /** 按需为来源条目建立 [NavCallerSnapshot]（进程重建恢复后返回或首帧同步捕获） */
    fun ensureCallerSnapshot(e: MochiNavEntry): NavCallerSnapshot? {
        val key = e.source ?: return null
        e.callerSnapshot?.let { return it }
        val h = nav.source(key) ?: return null
        val under = nav.under(e)
        if (h.entry != null && under != null && h.entry !== under) return null
        if (!h.placed) return null
        val c = h.coords?.takeIf { it.isAttached } ?: return null
        val bounds = hostCoords?.takeIf { it.isAttached }?.localBoundingBoxOf(c, clipBounds = false)
            ?: under?.contentCoords?.takeIf { it.isAttached }?.localBoundingBoxOf(c, clipBounds = false)
                ?.let { mapUnder(it, underScale(e)) }
            ?: return null
        if (bounds.width <= 0f || bounds.height <= 0f) return null
        return NavCallerSnapshot(
            initialBounds = bounds,
            cornerRadiusPx = h.radius,
            backgroundColor = h.color,
            liveHandle = h,
            hostCoordsProvider = { hostCoords },
        ).also { e.callerSnapshot = it }
    }

    fun currentVisualTopLeft(e: MochiNavEntry): Offset {
        val snap = e.callerSnapshot ?: ensureCallerSnapshot(e)
        if (snap != null) {
            val anim = snap.animatedPosition(e.move.value)
            return snap.presentation(anim)?.position ?: anim
        }
        return frame(e).rect.topLeft
    }

    fun applyLayer(e: MochiNavEntry, layer: androidx.compose.ui.graphics.GraphicsLayerScope) {
        layer.scaleX = 1f
        layer.scaleY = 1f
        layer.translationX = 0f
        layer.translationY = 0f
        layer.rotationZ = 0f
        layer.transformOrigin = TransformOrigin.Center
        layer.alpha = 1f
        layer.renderEffect = null
        layer.clip = false
        layer.shape = RectangleShape
        val top = top() ?: return
        if (size.width <= 0f) return
        if ((top.source == null && nav.under(top) != null) || (e.source == null && nav.under(e) != null && e.inTransition)) {
            applySlide(e, layer)
            return
        }
        val above = nav.above(e)
        if (above != null && above.source != null) {
            val u = underScale(above)
            layer.scaleX = u
            layer.scaleY = u
            layer.transformOrigin = TransformOrigin.Center
            return
        }
        if (e.source != null && nav.under(e) != null && e.inTransition) {
            // 由 EntryLayer 的 Cirro 容器图层链直接接管
            return
        }
        if (isHidden(e)) {
            layer.alpha = 0f
        }
    }

    fun visibleHeight(e: MochiNavEntry): Float {
        if (e.source == null || size.width <= 0f) return size.height
        val r = frame(e).rect
        return r.height * size.width / r.width.coerceAtLeast(1e-3f)
    }

    /** 仅 [MochiPageTransition.MaterialFade] 分离实色背景层与内容缩放层（`0.80x -> 1.0x`），其余预设恒为 `1f`。 */
    fun slideContentScale(e: MochiNavEntry): Float {
        if (e.source != null || nav.under(e) == null) return 1f
        if (nav.effectiveTransition(e) != MochiPageTransition.MaterialFade) return 1f
        val p = slideProgress(e).coerceIn(0f, 1f)
        val scalePhase = ((p - 0.24f) / 0.76f).coerceIn(0f, 1f)
        val easedScale = 1f - (1f - scalePhase) * (1f - scalePhase)
        return lerp(0.80f, 1f, easedScale)
    }

    /** 仅 [MochiPageTransition.MaterialFade] 让顶层实色背景先于内容不透明以消除文字重影，其余预设恒为 `1f`。 */
    fun slideContentAlpha(e: MochiNavEntry): Float {
        if (e.source != null || nav.under(e) == null) return 1f
        if (nav.effectiveTransition(e) != MochiPageTransition.MaterialFade) return 1f
        val p = slideProgress(e).coerceIn(0f, 1f)
        return ((p - 0.32f) / 0.43f).coerceIn(0f, 1f)
    }

    private fun applySlide(e: MochiNavEntry, layer: androidx.compose.ui.graphics.GraphicsLayerScope) {
        val above = nav.above(e)?.takeIf { it.source == null }
        val selfMoving = nav.under(e) != null && e.source == null
        val selfTr = if (selfMoving) nav.effectiveTransition(e) else null
        val aboveTr = above?.let { nav.effectiveTransition(it) }

        if ((selfTr == null || selfTr == MochiPageTransition.IosPush) &&
            (aboveTr == null || aboveTr == MochiPageTransition.IosPush)
        ) {
            layer.translationX = slideX(e)
            val outline = slideOutline(e)
            if (outline != null && !outline.isRectangular) {
                layer.shape = cachedSlideShape ?: SlideOutlineShape(outline)
                layer.clip = true
            }
            val opaque = glassOpaque ?: return
            layer.alpha = 1f - nav.slideCoverOf(e) * (1f - opaque())
            return
        }

        if (above != null && aboveTr != null) {
            computeUnderSlideTransform(
                aboveTr = aboveTr,
                rawCover = nav.slideCoverOf(e),
                aboveReverse = above.slideReverse,
                size = size,
                isRtl = isRtl,
                density = layer,
                out = underBuf,
            )
        } else {
            underBuf.reset(size)
        }

        if (selfMoving && selfTr != null) {
            computeOverSlideTransform(
                selfTr = selfTr,
                rawProgress = slideProgress(e),
                selfReverse = e.slideReverse,
                size = size,
                activeCorners = activeCorners,
                fallbackCornerPx = fallbackCorner,
                isRtl = isRtl,
                density = layer,
                out = overBuf,
            )
        } else {
            overBuf.reset(size)
        }

        val tx = underBuf.tx + overBuf.tx
        val ty = underBuf.ty + overBuf.ty
        val scale = underBuf.scale * overBuf.scale
        val origin = when {
            selfMoving && overBuf.origin != TransformOrigin.Center -> overBuf.origin
            above != null && underBuf.origin != TransformOrigin.Center -> underBuf.origin
            else -> TransformOrigin.Center
        }
        val layerAlpha = underBuf.alpha * overBuf.alpha
        val blurEffect = mochiPageClampBlur(max(underBuf.blurPx, overBuf.blurPx))
        val customOutline: NavPageOutline? = when {
            selfMoving && selfTr == MochiPageTransition.IosPush -> slideOutline(e)

            selfMoving && (overBuf.hasCustomClipRect || overBuf.hasRoundedCorners) ->
                NavPageOutline(overBuf.clipRect, overBuf.tl, overBuf.tr, overBuf.br, overBuf.bl)

            above != null && (underBuf.hasCustomClipRect || underBuf.hasRoundedCorners) ->
                NavPageOutline(underBuf.clipRect, underBuf.tl, underBuf.tr, underBuf.br, underBuf.bl)

            else -> null
        }

        val glassFade = glassOpaque?.let { 1f - nav.slideCoverOf(e) * (1f - it()) } ?: 1f
        val finalAlpha = (layerAlpha * glassFade).coerceIn(0f, 1f)
        layer.transformOrigin = origin
        layer.translationX = tx
        layer.translationY = ty
        layer.scaleX = scale
        layer.scaleY = scale
        layer.alpha = finalAlpha
        layer.renderEffect = blurEffect
        if ((finalAlpha > 0.001f && finalAlpha < 0.999f) ||
            blurEffect != null ||
            (customOutline != null && !customOutline.isRectangular)
        ) {
            layer.compositingStrategy = CompositingStrategy.Offscreen
        }
        if (customOutline != null && customOutline.rect != full) {
            layer.shape = SlideOutlineShape(customOutline.copyRectOnly())
            layer.clip = true
        }
        if (isHidden(e)) {
            layer.alpha = 0f
            layer.renderEffect = null
        }
    }

    /** 返回需要在离屏层末尾通过抗锯齿真 G2 连续曲率遮罩擦除四角的轮廓（含 IosModal 运动态与 100% 静止态）。 */
    fun slideG2CornerOutline(e: MochiNavEntry, density: Density): NavPageOutline? {
        if (size.width <= 0f || size.height <= 0f) return null
        val above = nav.above(e)?.takeIf { it.source == null }
        val selfMoving = nav.under(e) != null && e.source == null
        val selfTr = if (selfMoving) nav.effectiveTransition(e) else null
        val aboveTr = above?.let { nav.effectiveTransition(it) }

        if (selfMoving && selfTr != null &&
            selfTr != MochiPageTransition.IosPush &&
            selfTr != MochiPageTransition.DesktopVertical &&
            selfTr != MochiPageTransition.IosCover
        ) {
            val rawP = slideProgress(e)
            val p = rawP.coerceIn(0f, 1f)
            if (p < 0.999f || !selfTr.hidesUnderlyingAtRest) {
                computeOverSlideTransform(
                    selfTr = selfTr,
                    rawProgress = rawP,
                    selfReverse = e.slideReverse,
                    size = size,
                    activeCorners = activeCorners,
                    fallbackCornerPx = fallbackCorner,
                    isRtl = isRtl,
                    density = density,
                    out = maskBuf,
                )
                if (maskBuf.hasRoundedCorners) {
                    return NavPageOutline(maskBuf.clipRect, maskBuf.tl, maskBuf.tr, maskBuf.br, maskBuf.bl)
                }
            }
        }

        if (above != null && aboveTr != null && aboveTr != MochiPageTransition.IosPush) {
            val cover = nav.slideCoverOf(e).coerceIn(0f, 1f)
            if (cover > 0.001f && (above.inTransition || !aboveTr.hidesUnderlyingAtRest)) {
                computeUnderSlideTransform(
                    aboveTr = aboveTr,
                    rawCover = cover,
                    aboveReverse = above.slideReverse,
                    size = size,
                    isRtl = isRtl,
                    density = density,
                    out = maskBuf,
                )
                if (maskBuf.hasRoundedCorners) {
                    return NavPageOutline(full, maskBuf.tl, maskBuf.tr, maskBuf.br, maskBuf.bl)
                }
            }
        }
        return null
    }

    fun clipsSlide(e: MochiNavEntry): Boolean {
        val top = top() ?: return false
        return size.width > 0f && top.source == null && nav.under(top) != null &&
            (
                e.inTransition ||
                    nav.above(e)?.inTransition == true ||
                    (e === top && nav.effectiveTransition(e) == MochiPageTransition.IosModal) ||
                    (nav.above(e)?.let { nav.effectiveTransition(it) == MochiPageTransition.IosModal } == true)
                )
    }

    fun slideOutline(e: MochiNavEntry): NavPageOutline? {
        if (!clipsSlide(e)) return null
        val tr = if (nav.under(e) != null && e.source == null) {
            nav.effectiveTransition(e)
        } else {
            nav.above(e)?.takeIf { it.source == null }?.let { nav.effectiveTransition(it) } ?: MochiPageTransition.PlatformDefault
        }
        val useFallback = tr == MochiPageTransition.IosPush
        val effFallback = if (useFallback) fallbackCorner else 0f
        val c = activeCorners
        val existing = cachedSlideOutline
        if (existing != null && cachedSlideSize == size && cachedSlideCorners == c && cachedSlideFallback == effFallback) {
            return existing
        }
        fun resolveCorner(raw: Float): Float = if (raw > 0.5f) raw else effFallback
        val outline = NavPageOutline(
            full,
            resolveCorner(c.topLeft),
            resolveCorner(c.topRight),
            resolveCorner(c.bottomRight),
            resolveCorner(c.bottomLeft),
        )
        cachedSlideSize = size
        cachedSlideCorners = c
        cachedSlideFallback = effFallback
        cachedSlideOutline = outline
        cachedSlideShape = if (outline.isRectangular) RectangleShape else SlideOutlineShape(outline)
        return outline
    }

    fun sourceOutline(e: MochiNavEntry): NavPageOutline? {
        if (size.width <= 0f) return null
        if (e.source != null && nav.under(e) != null && e.inTransition) {
            return frame(e).outline
        }
        val above = nav.above(e)
        if (above != null && above.source != null) {
            val u = underScale(above)
            if (u < 1f) {
                val c = activeCorners
                return NavPageOutline(mapUnder(full, u), c.topLeft, c.topRight, c.bottomRight, c.bottomLeft)
            }
        }
        return null
    }

    /** 绘制顺序上方已有完全打开且静止的整屏遮盖页面时，这一页完全被盖住，不用画 */
    fun isHidden(e: MochiNavEntry): Boolean {
        val entries = nav.entries
        val idx = entries.indexOf(e)
        if (idx < 0) return false
        for (i in idx + 1 until entries.size) {
            val higher = entries[i]
            val hidesAtRest = higher.source != null || nav.effectiveTransition(higher).hidesUnderlyingAtRest
            if (hidesAtRest && !higher.inTransition && !higher.closing && !higher.callerTargetLost) return true
        }
        return false
    }

    /** 侧推里这一页此刻的横向位置（屏幕坐标） */
    fun slideX(e: MochiNavEntry): Float {
        val x = if (nav.under(e) != null) size.width * (1f - slideProgress(e)) else 0f
        return x - SlideUnderShift * size.width * nav.slideCoverOf(e)
    }

    /** 下层页面上方是否有正在转场的子页面需要绘制独立压暗层 */
    fun hasActiveSlideScrimOver(e: MochiNavEntry): Boolean {
        val top = top() ?: return false
        if (top.source != null || inPanel) return false
        val above = nav.above(e) ?: return false
        if (above.source != null) return false
        val tr = nav.effectiveTransition(above)
        if (!tr.usesUnderScrimOverlay) return false
        return above.inTransition || !tr.hidesUnderlyingAtRest
    }

    /** 将独立压暗兄弟层对齐到被覆盖下层页面的当前可见表面与圆角轮廓 */
    fun applySlideScrimLayer(e: MochiNavEntry, layer: androidx.compose.ui.graphics.GraphicsLayerScope) {
        val above = nav.above(e)?.takeIf { it.source == null }
        val tr = above?.let { nav.effectiveTransition(it) } ?: MochiPageTransition.IosPush
        layer.scaleX = 1f
        layer.scaleY = 1f
        layer.translationX = 0f
        layer.translationY = 0f
        layer.transformOrigin = TransformOrigin.Center
        layer.shape = RectangleShape
        layer.clip = false

        when (tr) {
            MochiPageTransition.IosPush -> {
                layer.translationX = slideX(e)
                val outline = slideOutline(e)
                if (outline != null && !outline.isRectangular) {
                    layer.shape = cachedSlideShape ?: SlideOutlineShape(outline)
                    layer.clip = true
                }
            }

            else -> {
                computeUnderSlideTransform(
                    aboveTr = tr,
                    rawCover = nav.slideCoverOf(e),
                    aboveReverse = above?.slideReverse ?: false,
                    size = size,
                    isRtl = isRtl,
                    density = layer,
                    out = scrimLayerBuf,
                )
                layer.transformOrigin = scrimLayerBuf.origin
                layer.scaleX = scrimLayerBuf.scale
                layer.scaleY = scrimLayerBuf.scale
                layer.translationX = scrimLayerBuf.tx
                layer.translationY = scrimLayerBuf.ty
                if (scrimLayerBuf.hasRoundedCorners) {
                    layer.compositingStrategy = CompositingStrategy.Offscreen
                }
            }
        }
    }

    /** 在独立压暗兄弟层内绘制压暗色，底层复杂页面本身保持 0 次 invalidateDraw 重绘 */
    fun drawSlideScrimOverlay(e: MochiNavEntry, scope: DrawScope) {
        if (inPanel || GlassBackdropStripCapture.depth > 0) return
        val top = top() ?: return
        if (top.source != null || size.width <= 0f) return
        val above = nav.above(e) ?: return
        if (above.source != null) return
        val tr = nav.effectiveTransition(above)
        if (!tr.usesUnderScrimOverlay || (!above.inTransition && tr.hidesUnderlyingAtRest)) return
        val p = nav.slideCoverOf(e).coerceIn(0f, 1f)
        if (p <= 0.001f) return
        val baseScrim = if (tr == MochiPageTransition.IosModal) spec.sourceScrim else spec.scrim
        scope.drawRect(baseScrim.copy(alpha = baseScrim.alpha * p))
        computeUnderSlideTransform(
            aboveTr = tr,
            rawCover = p,
            aboveReverse = above.slideReverse,
            size = size,
            isRtl = isRtl,
            density = scope,
            out = scrimDrawBuf,
        )
        if (scrimDrawBuf.hasRoundedCorners) {
            scope.drawG2CornerMasks(full, scrimDrawBuf.tl, scrimDrawBuf.tr, scrimDrawBuf.br, scrimDrawBuf.bl)
        }
    }

    fun drawSlideScrim(e: MochiNavEntry, scope: DrawScope) {
        val top = top() ?: return
        if (top.source != null || size.width <= 0f || inPanel) return
        val above = nav.above(e) ?: return
        if (above.source != null || !above.inTransition) return
        val p = nav.slideCoverOf(e)
        if (p <= 0.001f || GlassBackdropStripCapture.depth > 0) return
        val color = spec.scrim.copy(alpha = spec.scrim.alpha * p)
        val dx = slideX(e)
        val outline = slideOutline(e)
        if (outline == null || outline.isRectangular) {
            scope.drawRect(color, topLeft = Offset(dx, 0f), size = size)
            return
        }
        if (dx != cachedScrimX || size != cachedScrimSize || outline != cachedScrimOutline) {
            slideScrimPath.rewind()
            slideScrimPath.addG2RoundRect(
                Rect(dx, 0f, dx + size.width, size.height),
                outline.tl,
                outline.tr,
                outline.br,
                outline.bl,
            )
            cachedScrimSize = size
            cachedScrimX = dx
            cachedScrimOutline = outline
        }
        scope.drawPath(slideScrimPath, color)
    }

    private fun sourceScrimScale(e: MochiNavEntry): Float = when (nav.effectiveTransition(e)) {
        MochiPageTransition.MaterialContainerTransform -> 0.35f
        MochiPageTransition.MochiCardLift -> 0.38f
        else -> 1f
    }

    private fun rawSourceDim(e: MochiNavEntry): Float {
        if (e.source == null || e.callerTargetLost) return 0f
        val side = e.callerSideExit
        val clipP = if (side != null) {
            side.clipProgress * (1f - side.progress.value)
        } else {
            effectiveClip(e)
        }
        return navUnderDim(clipP, e.back.value) * sourceScrimScale(e)
    }

    /**
     * 在来源变形条目 [e] 紧下方绘制背景压暗层（位于更早的退出卡片之上，保证新卡片的压暗层压住正在退出的旧卡片，
     * 同时通过残差合成使底层宿主页面不会因多卡片叠加而双重变黑或在点击瞬间跳变）。
     */
    fun drawSourceScrimUnder(e: MochiNavEntry, scope: DrawScope) {
        if (e.source == null || e.callerTargetLost || GlassBackdropStripCapture.depth > 0) return
        val under = nav.under(e) ?: return
        // 如果 e 已经被更上层完全静止打开的页面盖住，无需绘制
        if (isHidden(e)) return
        val selfDim = rawSourceDim(e)
        if (selfDim <= 0.001f) return
        val entries = nav.entries
        val selfIndex = entries.indexOf(e)
        var aboveMaxDim = 0f
        if (selfIndex >= 0) {
            for (i in selfIndex + 1 until entries.size) {
                val other = entries[i]
                if (other.source != null && !other.callerTargetLost && nav.under(other) === under) {
                    aboveMaxDim = max(aboveMaxDim, rawSourceDim(other))
                }
            }
        }
        val baseAlpha = spec.sourceScrim.alpha
        val effectiveAlpha = if (aboveMaxDim <= 0.001f) {
            baseAlpha * selfDim
        } else {
            val target = baseAlpha * max(selfDim, aboveMaxDim)
            val aAbove = baseAlpha * aboveMaxDim
            ((target - aAbove) / (1f - aAbove).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
        }
        if (effectiveAlpha > 0.001f) {
            scope.drawRect(spec.sourceScrim.copy(alpha = effectiveAlpha))
        }
    }

    fun underScale(top: MochiNavEntry): Float = openUnderScale(top)

    /**
     * 从来源打开的转场里，下层页和目标页同 key 的共享元素（[mochiNavSharedElement]）绘制为连续飞行的元素：
     * - 去掉二次缓出，直接对齐容器的 `move` 与 `progress` 通道并叠加以对称抛物线微弧度 `dip`；
     * - 当 `followCaller` 激活时同步应用相同的 2D 仿射呈现矩阵；
     * - 在单次离屏层内使用真 G2 圆角遮罩裁切，消除多共享元素全局缓存互踩。
     */
    fun drawShared(scope: DrawScope) {
        val handles = nav.sharedHandles
        val entries = nav.entries
        if (size.width <= 0f) return
        for (eIdx in entries.indices) {
            val morph = entries[eIdx]
            if (morph.source == null || !morph.inTransition || morph.callerTargetLost || morph.callerSideExit != null) {
                continue
            }
            val moveP = morph.move.value.coerceAtMost(1f)
            val scaleClamped = morph.progress.value.coerceIn(0f, 1f)
            if (handles.isEmpty()) continue
            val under = nav.under(morph) ?: continue
            val f = frame(morph)
            val src = f.source ?: continue
            val topRoot = morph.contentCoords?.takeIf { it.isAttached } ?: continue
            val underRoot = under.contentCoords?.takeIf { it.isAttached } ?: continue
            val snap = morph.callerSnapshot
            val pres = snap?.presentation(f.rect.topLeft)
            val s = (f.rect.width / size.width).coerceAtLeast(1e-3f)
            val u = f.underScale
            val moveClamped = moveP.coerceIn(0f, 1f)
            val containerLocalBounds = Rect(Offset.Zero, f.rect.size)
            if (containerLocalBounds.width <= 0.5f || containerLocalBounds.height <= 0.5f) continue

            for (idx in 0 until handles.size) {
                val a = handles[idx]
                if (a.entry !== under || !a.placed) continue
                val b = nav.sharedFor(a.key, morph)?.takeIf { it.placed } ?: continue
                val ac = a.coords?.takeIf { it.isAttached } ?: continue
                val bc = b.coords?.takeIf { it.isAttached } ?: continue
                val from = mapUnder(underRoot.localBoundingBoxOf(ac, clipBounds = false), u)
                val local = topRoot.localBoundingBoxOf(bc, clipBounds = false)
                val relFrom = Offset(from.left - src.rect.left, from.top - src.rect.top)
                val relTo = Offset(local.left * s, local.top * s)

                // 对齐容器 move 线性插值，并加入 Cirro 风格轻量对称抛物线微弧度 dip
                val arcAmp = minOf(
                    abs(relTo.x - relFrom.x) * 0.08f + abs(relTo.y - relFrom.y) * 0.03f,
                    size.height * 0.025f,
                )
                val dip = arcAmp * 4f * moveClamped * (1f - moveClamped)
                val elemTopLeft = Offset(
                    lerp(relFrom.x, relTo.x, moveP),
                    lerp(relFrom.y, relTo.y, moveP) + dip,
                )
                val elemSize = Size(
                    lerp(from.width, local.width * s, scaleClamped).coerceAtLeast(1f),
                    lerp(from.height, local.height * s, scaleClamped).coerceAtLeast(1f),
                )
                val localElemRect = Rect(elemTopLeft, elemSize)
                if (!localElemRect.overlaps(containerLocalBounds)) continue

                val tx = pres?.position?.x ?: f.rect.left
                val ty = pres?.position?.y ?: f.rect.top
                val sx = pres?.scaleX ?: 1f
                val sy = pres?.scaleY ?: 1f
                val rz = pres?.rotationZ ?: 0f

                scope.translate(tx, ty) {
                    rotate(rz, pivot = Offset.Zero) {
                        scale(sx, sy, pivot = Offset.Zero) {
                            clipRect(0f, 0f, containerLocalBounds.width, containerLocalBounds.height) {
                                if (f.outline.isRectangular) {
                                    drawSharedFlight(a, b, localElemRect, u, s, moveClamped, sharedScratch)
                                } else {
                                    drawIntoCanvas { canvas ->
                                        layerPaint.alpha = 1f
                                        layerPaint.blendMode = BlendMode.SrcOver
                                        canvas.saveLayer(containerLocalBounds, layerPaint)
                                        try {
                                            drawSharedFlight(a, b, localElemRect, u, s, moveClamped, sharedScratch)
                                            drawG2CornerMasks(containerLocalBounds, f.tl, f.tr, f.br, f.bl)
                                        } finally {
                                            canvas.restore()
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** 被「从来源打开」的页盖着时，代画这一页里收起的栏（[mochiHideWhenCovered]） */
    fun drawCarriedBars(e: MochiNavEntry, scope: DrawScope) {
        nav.carriedLayerVersion
        val handles = nav.hiddenHandles
        if (!nav.isCarriedUnderSource(e)) return
        val root = e.contentCoords?.takeIf { it.isAttached }
        for (i in 0 until handles.size) {
            val h = handles[i]
            if (h.entry !== e || !h.shown()) continue
            val dy = nav.hideOffset(h)
            val layer = h.layer ?: continue
            val rRoot = root ?: continue
            val c = h.coords?.takeIf { it.isAttached } ?: continue
            if (dy >= h.height + h.below - 0.5f) {
                scope.clipRect(0f, 0f, 0f, 0f) { drawLayer(layer) }
                continue
            }
            val r = rRoot.localBoundingBoxOf(c, clipBounds = false)
            scope.translate(r.left, r.top + dy) { drawLayer(layer) }
        }
    }

    private fun carriedOffset(under: MochiNavEntry, c: LayoutCoordinates): Float {
        val handles = nav.hiddenHandles
        for (i in 0 until handles.size) {
            val h = handles[i]
            if (h.entry !== under || !h.shown()) continue
            val hc = h.coords ?: continue
            var p: LayoutCoordinates? = c
            while (p != null) {
                if (p === hc) return nav.hideOffset(h)
                p = p.parentCoordinates
            }
        }
        return 0f
    }

    /** 下层页有活跃玻璃取样方、且下层浮动栏副本尚未完全淡出时需要录制容器给 NavCoverBackdrop */
    fun needsCover(e: MochiNavEntry): Boolean =
        e === top() && e.source != null && nav.under(e)?.coverReaderCount?.let { it > 0 } == true && occluderAlpha(e) > 0.004f

    private fun occluderAlpha(top: MochiNavEntry): Float {
        val side = top.callerSideExit
        val clipP = (if (side != null) side.clipProgress else effectiveClip(top)).coerceIn(0f, 1f)
        val t = top.fade.value.coerceIn(0f, 1f)
        return if (top.fadeClosing) {
            lerp(top.fadeFromOccluder, 1f, smoothstep(0f, 1f, t))
        } else {
            lerp(top.fadeFromOccluder, 1f - smoothstep(0f, OccluderFadeTo, clipP), t)
        }
    }

    /** 淡化换方向：记下此刻源卡片、目标页与下层栏副本的透明度，之后沿 MochiMotionTokens.Fade 连续过渡 */
    fun turnFade(e: MochiNavEntry, closing: Boolean) {
        val f = frame(e)
        e.fadeFromSource = f.sourceAlpha.coerceIn(0f, 1f)
        e.fadeFromPage = f.pageAlpha.coerceIn(0f, 1f)
        e.fadeFromOccluder = occluderAlpha(e).coerceIn(0f, 1f)
        e.fadeClosing = closing
    }

    fun drawOccluders(scope: DrawScope) {
        val handles = nav.occluderHandles
        val top = top() ?: return
        if (top.source == null || !top.inTransition || top.callerTargetLost || top.callerSideExit != null || size.width <= 0f) return
        val a = occluderAlpha(top)
        if (handles.isEmpty() || a <= 0.004f) return
        val under = nav.under(top) ?: return
        val root = under.contentCoords?.takeIf { it.isAttached } ?: return
        val u = openUnderScale(top)
        val page = mapUnder(full, u)
        placedLayers.clear()
        placedRects.clear()
        var bounds = Rect.Zero
        for (i in 0 until handles.size) {
            val h = handles[i]
            if (h.entry !== under || !h.shown()) continue
            val layer = h.layer ?: continue
            val c = h.coords?.takeIf { it.isAttached } ?: continue
            val r = mapUnder(root.localBoundingBoxOf(c, clipBounds = false).translate(0f, carriedOffset(under, c)), u)
            if (!r.overlaps(page)) continue
            placedLayers += layer
            placedRects += r
            bounds = if (bounds.isEmpty) {
                r
            } else {
                Rect(minOf(bounds.left, r.left), minOf(bounds.top, r.top), maxOf(bounds.right, r.right), maxOf(bounds.bottom, r.bottom))
            }
        }
        if (placedLayers.isEmpty()) return
        val f = frame(top)
        val pres = top.callerSnapshot?.presentation(f.rect.topLeft)
        val tx = pres?.position?.x ?: f.rect.left
        val ty = pres?.position?.y ?: f.rect.top
        val sx = pres?.scaleX ?: 1f
        val sy = pres?.scaleY ?: 1f
        val rz = pres?.rotationZ ?: 0f
        val hasAffine = sx != 1f || sy != 1f || rz != 0f
        val containerAabb = if (!hasAffine) {
            Rect(Offset(tx, ty), f.rect.size)
        } else {
            transformedBounds(tx, ty, f.rect.width, f.rect.height, sx, sy, rz)
        }
        val reach = with(scope) { OccluderShadowReach.toPx() }
        val layerBounds = bounds.inflate(reach).intersect(page).intersect(containerAabb)
        if (layerBounds.isEmpty) return
        val k = rawSourceDim(top)
        scope.clipRect(layerBounds.left, layerBounds.top, layerBounds.right, layerBounds.bottom) {
            drawIntoCanvas { canvas ->
                layerPaint.alpha = a
                layerPaint.blendMode = BlendMode.SrcOver
                canvas.saveLayer(layerBounds, layerPaint)
                try {
                    for (i in 0 until placedLayers.size) {
                        val r = placedRects[i]
                        translate(r.left, r.top) {
                            if (u < 1f) scale(u, pivot = Offset.Zero) { drawLayer(placedLayers[i]) } else drawLayer(placedLayers[i])
                        }
                    }
                    if (k > 0.001f) {
                        drawRect(spec.sourceScrim.copy(alpha = spec.sourceScrim.alpha * k), blendMode = BlendMode.SrcAtop)
                    }
                    // 与 EntryLayer 容器完全同构的真 G2 连续曲率遮罩擦除，消除四角圆弧与 G2 曲线月牙缝隙处的 carriedBars 重影
                    if (!hasAffine) {
                        clearOutsideRectG2(containerAabb, f.tl, f.tr, f.br, f.bl, f.outline.isRectangular, layerBounds)
                    } else {
                        val localBounds = Rect(Offset.Zero, f.rect.size)
                        val far = maxOf(size.width, size.height, localBounds.width, localBounds.height) * 4f + 1024f
                        translate(tx, ty) {
                            rotate(rz, pivot = Offset.Zero) {
                                scale(sx, sy, pivot = Offset.Zero) {
                                    drawRect(
                                        Color.Black,
                                        Offset(-far, -far),
                                        Size(far * 2f + localBounds.width, far),
                                        blendMode = BlendMode.DstOut,
                                    )
                                    drawRect(
                                        Color.Black,
                                        Offset(-far, localBounds.height),
                                        Size(far * 2f + localBounds.width, far),
                                        blendMode = BlendMode.DstOut,
                                    )
                                    drawRect(Color.Black, Offset(-far, 0f), Size(far, localBounds.height), blendMode = BlendMode.DstOut)
                                    drawRect(
                                        Color.Black,
                                        Offset(localBounds.width, 0f),
                                        Size(far, localBounds.height),
                                        blendMode = BlendMode.DstOut,
                                    )
                                    if (!f.outline.isRectangular) {
                                        drawG2CornerMasks(localBounds, f.tl, f.tr, f.br, f.bl)
                                    }
                                }
                            }
                        }
                    }
                    if (u < 1f) {
                        val c = activeCorners
                        val pageOutline = NavPageOutline(page, c.topLeft, c.topRight, c.bottomRight, c.bottomLeft)
                        clearOutsideRectG2(page, c.topLeft, c.topRight, c.bottomRight, c.bottomLeft, pageOutline.isRectangular, layerBounds)
                    }
                } finally {
                    canvas.restore()
                }
            }
        }
    }

    private fun DrawScope.clearOutsideRectG2(
        r: Rect,
        tl: Float,
        tr: Float,
        br: Float,
        bl: Float,
        isRectangular: Boolean,
        clipBounds: Rect,
    ) {
        if (r.width <= 0f || r.height <= 0f || !r.overlaps(clipBounds)) {
            drawRect(Color.Black, topLeft = clipBounds.topLeft, size = clipBounds.size, blendMode = BlendMode.DstOut)
            return
        }
        if (r.top > clipBounds.top) {
            drawRect(
                Color.Black,
                topLeft = clipBounds.topLeft,
                size = Size(clipBounds.width, (r.top - clipBounds.top).coerceAtMost(clipBounds.height)),
                blendMode = BlendMode.DstOut,
            )
        }
        if (r.bottom < clipBounds.bottom) {
            val top = maxOf(r.bottom, clipBounds.top)
            drawRect(
                Color.Black,
                topLeft = Offset(clipBounds.left, top),
                size = Size(clipBounds.width, clipBounds.bottom - top),
                blendMode = BlendMode.DstOut,
            )
        }
        val midTop = r.top.coerceIn(clipBounds.top, clipBounds.bottom)
        val midBottom = r.bottom.coerceIn(clipBounds.top, clipBounds.bottom)
        val midH = midBottom - midTop
        if (midH > 0f) {
            if (r.left > clipBounds.left) {
                drawRect(
                    Color.Black,
                    topLeft = Offset(clipBounds.left, midTop),
                    size = Size((r.left - clipBounds.left).coerceAtMost(clipBounds.width), midH),
                    blendMode = BlendMode.DstOut,
                )
            }
            if (r.right < clipBounds.right) {
                val left = maxOf(r.right, clipBounds.left)
                drawRect(
                    Color.Black,
                    topLeft = Offset(left, midTop),
                    size = Size(clipBounds.right - left, midH),
                    blendMode = BlendMode.DstOut,
                )
            }
        }
        if (!isRectangular) {
            drawG2CornerMasks(r, tl, tr, br, bl)
        }
    }

    private fun transformedBounds(tx: Float, ty: Float, w: Float, h: Float, sx: Float, sy: Float, rzDeg: Float): Rect {
        val rad = Math.toRadians(rzDeg.toDouble())
        val c = cos(rad).toFloat()
        val s = sin(rad).toFloat()
        val ux = w * sx * c
        val uy = w * sx * s
        val vx = -h * sy * s
        val vy = h * sy * c
        val x1 = tx + ux
        val y1 = ty + uy
        val x2 = tx + vx
        val y2 = ty + vy
        val x3 = tx + ux + vx
        val y3 = ty + uy + vy
        return Rect(
            left = minOf(tx, x1, x2, x3),
            top = minOf(ty, y1, y2, y3),
            right = maxOf(tx, x1, x2, x3),
            bottom = maxOf(ty, y1, y2, y3),
        )
    }

    private fun openUnderScale(top: MochiNavEntry): Float {
        val side = top.callerSideExit
        val p = (if (side != null) side.clipProgress * (1f - side.progress.value) else effectiveClip(top)).coerceIn(0f, 1f)
        val opened = lerp(1f, spec.underScale, p)
        return lerp(opened, lerp(spec.underScale, 1f, 0.5f), top.back.value)
    }

    private fun source(top: MochiNavEntry, u: Float): SourceInfo? {
        val key = top.source ?: return null
        val h = nav.source(key) ?: return null
        val under = nav.under(top) ?: return null
        if (h.entry !== null && h.entry !== under) return null
        if (!h.placed) return null
        val c = h.coords?.takeIf { it.isAttached } ?: return null
        val local = hostCoords?.takeIf { it.isAttached }?.localBoundingBoxOf(c, clipBounds = false)
            ?: under.contentCoords?.takeIf { it.isAttached }?.localBoundingBoxOf(c, clipBounds = false)?.let { mapUnder(it, u) }
            ?: return null
        if (local.width <= 0f || !local.overlaps(full)) return null
        return SourceInfo(local, h.radius * u, h.color)
    }

    private fun mapUnder(r: Rect, u: Float): Rect {
        if (u == 1f) return r
        val c = full.center
        return Rect(c + (r.topLeft - c) * u, c + (r.bottomRight - c) * u)
    }

    /** 仅在外部单元测试直接改 e.back.value > 0f 时生效，保持向后兼容 */
    private fun gestureRect(base: Rect, e: MochiNavEntry): Rect {
        val g = e.back.value
        if (g == 0f) return base
        val sc = lerp(1f, spec.backScale, g)
        val dir = if (e.backEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
        val maxDy = size.height * 0.04f
        val dy = (e.backDy * 0.1f).coerceIn(-maxDy, maxDy) * (g * 4f).coerceAtMost(1f)
        val c = base.center + Offset(dir * size.width * 0.03f * g, dy)
        val half = Offset(base.width * sc / 2f, base.height * sc / 2f)
        return Rect(c - half, c + half)
    }

    fun frame(e: MochiNavEntry): TopFrame {
        val side = e.callerSideExit
        val scaleP = side?.scaleProgress ?: e.progress.value
        val moveP = side?.moveProgress ?: e.move.value
        val clipP = side?.clipProgress ?: effectiveClip(e)
        val fadeV = e.fade.value
        val fadeCl = e.fadeClosing
        val bk = e.back.value
        val bkDy = if (bk != 0f) e.backDy else 0f
        val bkEdge = if (bk != 0f) e.backEdge else 0
        val cns = activeCorners
        val u = openUnderScale(e)
        val snap = e.callerSnapshot ?: ensureCallerSnapshot(e)
        val animPos = snap?.animatedPosition(moveP) ?: Offset.Unspecified
        val src = if (snap != null) {
            SourceInfo(snap.currentOrInitialBounds(), snap.cornerRadiusPx, snap.backgroundColor)
        } else {
            source(e, u)
        }

        val tr = nav.effectiveTransition(e)
        val existing = cachedTopFrame
        if (existing != null &&
            cachedEntry === e &&
            cachedTransition == tr &&
            cachedProgress == scaleP &&
            cachedMove == moveP &&
            cachedClip == clipP &&
            cachedFade == fadeV &&
            cachedFadeClosing == fadeCl &&
            cachedBack == bk &&
            cachedBackDy == bkDy &&
            cachedBackEdge == bkEdge &&
            cachedSize == size &&
            cachedCorners == cns &&
            cachedUnderScale == u &&
            cachedAnimPos == animPos &&
            cachedSrcRect == src?.rect &&
            cachedSrcRadius == (src?.radius ?: -1f) &&
            cachedSrcColor == (src?.color ?: Color.Unspecified)
        ) {
            return existing
        }

        var alpha = 1f
        val sourceAlpha: Float
        val pageAlpha: Float
        val bgMix: Float
        val baseRect: Rect
        val cf = clipP.coerceIn(0f, 1f)
        val p = scaleP.coerceIn(0f, 1f)
        val fadeP = min(scaleP, moveP).coerceIn(0f, 1f)
        val useSmoothContainerHandoff = tr == MochiPageTransition.MaterialContainerTransform ||
            tr == MochiPageTransition.MochiCardLift
        if (snap != null) {
            baseRect = snap.revealFrame(size, moveP, scaleP, clipP)
            if (useSmoothContainerHandoff) {
                sourceAlpha = 1f - smoothstep(0.06f, 0.36f, fadeP)
                pageAlpha = smoothstep(0.24f, 0.68f, fadeP)
                bgMix = smoothstep(0.10f, 0.50f, fadeP)
            } else {
                val fades = resolveCallerFades(e, src, baseRect, p, fadeV, fadeCl)
                sourceAlpha = fades.first
                pageAlpha = fades.second
                bgMix = navCallerBgMix(pageAlpha)
            }
        } else if (src != null) {
            val mf = moveP.coerceAtMost(1f)
            val sf = scaleP.coerceAtMost(1f)
            val left = lerp(src.rect.left, 0f, mf)
            val top = lerp(src.rect.top, 0f, mf)
            val w = lerp(src.rect.width, size.width, sf).coerceAtLeast(1f)
            val h = lerp(src.rect.height, size.height, cf).coerceAtLeast(1f)
            baseRect = Rect(left, top, left + w, top + h)
            if (useSmoothContainerHandoff) {
                sourceAlpha = 1f - smoothstep(0.06f, 0.36f, fadeP)
                pageAlpha = smoothstep(0.24f, 0.68f, fadeP)
                bgMix = smoothstep(0.10f, 0.50f, fadeP)
            } else {
                val fades = resolveCallerFades(e, src, baseRect, p, fadeV, fadeCl)
                sourceAlpha = fades.first
                pageAlpha = fades.second
                bgMix = navCallerBgMix(pageAlpha)
            }
        } else {
            alpha = p
            sourceAlpha = 0f
            pageAlpha = 1f
            bgMix = 1f
            val c = full.center
            val k = lerp(0.84f, 1f, scaleP)
            baseRect = Rect(
                c - Offset(size.width * k / 2f, size.height * k / 2f),
                c + Offset(size.width * k / 2f, size.height * k / 2f),
            )
        }
        val rect = gestureRect(baseRect, e)
        val sr = src?.radius ?: 0f
        val cornerFrac = if (src != null) cf else 1f
        return TopFrame(
            rect = rect,
            tl = lerp(sr, cns.topLeft, cornerFrac),
            tr = lerp(sr, cns.topRight, cornerFrac),
            br = lerp(sr, cns.bottomRight, cornerFrac),
            bl = lerp(sr, cns.bottomLeft, cornerFrac),
            alpha = alpha,
            sourceAlpha = sourceAlpha,
            pageAlpha = pageAlpha,
            bgMix = bgMix,
            srcColor = src?.color ?: Color.Transparent,
            mix = scaleP,
            underScale = u,
            source = src,
        ).also { computed ->
            cachedEntry = e
            cachedTransition = tr
            cachedProgress = scaleP
            cachedMove = moveP
            cachedClip = clipP
            cachedFade = fadeV
            cachedFadeClosing = fadeCl
            cachedBack = bk
            cachedBackDy = bkDy
            cachedBackEdge = bkEdge
            cachedSize = size
            cachedCorners = cns
            cachedUnderScale = u
            cachedAnimPos = animPos
            cachedSrcRect = src?.rect
            cachedSrcRadius = src?.radius ?: -1f
            cachedSrcColor = src?.color ?: Color.Unspecified
            cachedTopFrame = computed
        }
    }

    private fun resolveCallerFades(
        e: MochiNavEntry,
        src: SourceInfo?,
        baseRect: Rect,
        openProgress: Float,
        fadeValue: Float,
        closing: Boolean,
    ): Pair<Float, Float> {
        val srcRect = src?.rect
        val wide = srcRect != null && size.width > 0f && srcRect.width / size.width > WideSourceFrom
        val heightRatio = if (srcRect != null && size.height > 0f) {
            val span = (size.height - srcRect.height).coerceAtLeast(1f)
            ((baseRect.height - srcRect.height) / span).coerceIn(0f, 1f)
        } else {
            openProgress
        }
        val t = fadeValue.coerceIn(0f, 1f)
        if (closing) {
            val pageA = (e.fadeFromPage * (1f - smoothstep(0f, ClosePageOutTo, t))).coerceIn(0f, 1f)
            val srcA = if (wide) {
                if (pageA > 0.004f) 0f else navCallerSourceAlpha(openProgress, wide = true, heightRatio = heightRatio)
            } else {
                lerp(e.fadeFromSource, 1f, smoothstep(CloseCardInFrom, 1f, t)).coerceIn(0f, 1f)
            }
            return srcA to pageA
        }
        val targetSrc = navCallerSourceAlpha(openProgress, wide = wide, heightRatio = heightRatio)
        val targetPage = navCallerPageAlpha(openProgress, wide = wide)
        if (t >= 0.999f) {
            return targetSrc to targetPage
        }
        if (e.fadeFromSource > 0.004f) {
            val firstHalf = (t * 2f).coerceIn(0f, 1f)
            val secondHalf = ((t - 0.5f) * 2f).coerceIn(0f, 1f)
            val srcA = lerp(e.fadeFromSource, targetSrc, firstHalf)
            val pageA = if (t <= 0.5f) 0f else lerp(0f, targetPage, secondHalf)
            return srcA to pageA
        }
        return lerp(e.fadeFromSource, targetSrc, t) to lerp(e.fadeFromPage, targetPage, t)
    }
}

internal fun underSequentialAlpha(cover: Float, reverse: Boolean): Float = if (!reverse) {
    1f - smoothstep(0.04f, 0.35f, cover)
} else {
    smoothstep(0.35f, 0.68f, 1f - cover)
}

internal fun topSequentialAlpha(p: Float, reverse: Boolean): Float = if (!reverse) {
    smoothstep(0.35f, 0.68f, p)
} else {
    1f - smoothstep(0.04f, 0.35f, 1f - p)
}

internal fun underSequentialShift(cover: Float, reverse: Boolean): Float = if (!reverse) {
    smoothstep(0f, 0.35f, cover)
} else {
    1f - smoothstep(0.35f, 1f, 1f - cover)
}

internal fun topSequentialShift(p: Float, reverse: Boolean): Float = if (!reverse) {
    1f - smoothstep(0.35f, 1f, p)
} else {
    smoothstep(0f, 0.35f, 1f - p)
}

/** 桌面纵向共享轴转场中当前条目正文的纵向微移像素量（旧页向下 `+24.dp`，新页自上方 `-24.dp` 下落，返回对称反向）。 */
internal fun desktopVerticalContentShiftY(nav: MochiNavigator, e: MochiNavEntry, shiftPx: Float): Float {
    if (shiftPx <= 0f) return 0f
    val top = nav.entries.lastOrNull() ?: return 0f
    val slideChainActive = (top.source == null && nav.under(top) != null) ||
        (e.source == null && nav.under(e) != null && e.inTransition)
    if (!slideChainActive) return 0f
    var ty = 0f
    val above = nav.above(e)?.takeIf { it.source == null }
    if (above != null && nav.effectiveTransition(above) == MochiPageTransition.DesktopVertical) {
        val cover = nav.slideCoverOf(e).coerceIn(0f, 1f)
        ty += shiftPx * underSequentialShift(cover, above.slideReverse)
    }
    if (nav.under(e) != null && e.source == null && nav.effectiveTransition(e) == MochiPageTransition.DesktopVertical) {
        val p = slideProgress(e).coerceIn(0f, 1f)
        ty -= shiftPx * topSequentialShift(p, e.slideReverse)
    }
    return ty
}

/** 桌面纵向共享轴转场中当前条目的显影进度 `0..1`，供静止顶栏标题执行同步模糊过渡。 */
internal fun desktopVerticalLayerVisibility(nav: MochiNavigator, e: MochiNavEntry): Float {
    val top = nav.entries.lastOrNull() ?: return 1f
    val slideChainActive = (top.source == null && nav.under(top) != null) ||
        (e.source == null && nav.under(e) != null && e.inTransition)
    if (!slideChainActive) return 1f
    var vis = 1f
    val above = nav.above(e)?.takeIf { it.source == null }
    if (above != null && nav.effectiveTransition(above) == MochiPageTransition.DesktopVertical) {
        val cover = nav.slideCoverOf(e).coerceIn(0f, 1f)
        vis *= underSequentialAlpha(cover, above.slideReverse)
    }
    if (nav.under(e) != null && e.source == null && nav.effectiveTransition(e) == MochiPageTransition.DesktopVertical) {
        val p = slideProgress(e).coerceIn(0f, 1f)
        vis *= topSequentialAlpha(p, e.slideReverse)
    }
    return vis.coerceIn(0f, 1f)
}

private const val OccluderFadeTo = 0.5f

private val OccluderShadowReach = 40.dp

private fun NavPageOutline.copyRectOnly(): NavPageOutline = NavPageOutline(rect, 0f, 0f, 0f, 0f)

private data class SlideOutlineShape(private val outline: NavPageOutline) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val r = if (outline.rect.width > 0f || outline.rect.height > 0f) {
            outline.rect
        } else {
            Rect(0f, 0f, size.width, size.height)
        }
        if (outline.isRectangular) {
            return Outline.Rectangle(r)
        }
        // 使用硬件 Outline.Rounded 替代全屏 Outline.Generic(Path)，避免转场每帧退化为软/模板 clipPath 导致掉帧。
        val uniform = (outline.tl == outline.tr && outline.tr == outline.br && outline.br == outline.bl)
        val roundRect = if (uniform) {
            RoundRect(r, CornerRadius(outline.tl))
        } else {
            RoundRect(
                rect = r,
                topLeft = CornerRadius(outline.tl),
                topRight = CornerRadius(outline.tr),
                bottomRight = CornerRadius(outline.br),
                bottomLeft = CornerRadius(outline.bl),
            )
        }
        return Outline.Rounded(roundRect)
    }
}
