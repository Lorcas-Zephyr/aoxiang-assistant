// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.layerBlurEffect
import ui.feice.mochi.effect.elastic.rubberBand
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.drawFilteredLayer
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.recordClipped

/** 光学散焦放大镜与焦点镜头状态控制器。 */
@Stable
public class MochiFocusLensState internal constructor(initialPinned: Boolean, initialCenter: Offset) {
    /** 镜头是否常驻显示在画布上。 */
    public var pinned: Boolean by mutableStateOf(initialPinned)

    /** 当前是否处于按住激活态。 */
    public var pressing: Boolean by mutableStateOf(false)
        internal set

    /** 镜头在容器坐标系中的目标中心像素位置。 */
    public var center: Offset by mutableStateOf(initialCenter)

    /** 镜头当前是否应当可见。 */
    public val isVisible: Boolean
        get() = pinned || pressing

    /** 移动焦点镜头到指定像素坐标并显示。 */
    public fun focusAt(position: Offset, keepPinned: Boolean = pinned) {
        center = position
        if (keepPinned) {
            pinned = true
        } else {
            pressing = true
        }
    }

    /** 收起镜头（常驻模式下同时取消常驻）。 */
    public fun dismiss() {
        pressing = false
        pinned = false
    }
}

/**
 * 创建并记住放大镜的状态。
 *
 * @param pinned 是否一直显示放大镜。为 `false` 时只在按住期间显示。
 * @param initialCenter 放大镜最初的中心位置。不指定时在内容正中间。
 */
@Composable
public fun rememberMochiFocusLensState(pinned: Boolean = false, initialCenter: Offset = Offset.Unspecified): MochiFocusLensState =
    remember { MochiFocusLensState(pinned, initialCenter) }

/**
 * 按住内容时出现放大镜，看清手指附近的细节，周围内容变模糊。适合地图、照片和图表。
 * 需要全屏查看并缩放图片时用 [MochiLightbox]。
 *
 * @param state 放大镜的位置和是否固定显示。
 * @param lensSize 放大镜的大小。
 * @param cornerRadius 放大镜的圆角半径。
 * @param magnification 放大倍数。
 * @param backdropBlur 周围内容的模糊程度。`0.dp` 表示不模糊。
 * @param fingerOffset 放大镜中心在手指上方多远，避免被手指挡住。
 * @param progressOverride 用外部数值控制显示程度，范围 `0f` 到 `1f`。传 `null` 时由手势控制。
 * @param content 要放大的内容。
 */
@Composable
public fun MochiFocusLens(
    state: MochiFocusLensState,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    lensSize: DpSize = MochiFocusLensDefaults.LensSize,
    cornerRadius: Dp = MochiFocusLensDefaults.CornerRadius,
    magnification: Float = MochiFocusLensDefaults.Magnification,
    backdropBlur: Dp = MochiFocusLensDefaults.BackdropBlur,
    fingerOffset: Dp = MochiFocusLensDefaults.FingerOffset,
    colors: MochiFocusLensColors = MochiFocusLensDefaults.colors(),
    progressOverride: (() -> Float)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val reduceMotion by rememberUpdatedState(mochiReduceMotion())
    val currentEnabled by rememberUpdatedState(enabled)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    val presence = remember { MochiSpringState(if (state.isVisible) 1f else 0f) }
    var hostSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(state.isVisible, reduceMotion, progressOverride != null) {
        if (progressOverride != null) return@LaunchedEffect
        val goal = if (state.isVisible) 1f else 0f
        if (reduceMotion) {
            presence.snapTo(goal)
        } else {
            val spec = if (state.isVisible) MochiMotionTokens.Pop else MochiMotionTokens.Settle
            presence.animateTo(goal, spec)
        }
    }

    val fingerOffsetPx = with(density) { fingerOffset.toPx() }
    val gestureModifier = if (enabled) {
        Modifier.pointerInput(state, fingerOffsetPx) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!currentEnabled) return@awaitEachGesture
                down.consume()
                val wasPinned = state.pinned
                if (!wasPinned) {
                    state.pressing = true
                    state.center = Offset(down.position.x, down.position.y - fingerOffsetPx)
                } else {
                    val cur = resolvedLensCenter(state.center, size)
                    // 常驻模式下点在镜头外也直接移焦过去并开始跟手
                    if ((down.position - cur).getDistance() > 64.dp.toPx()) {
                        state.center = down.position
                    }
                }
                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val delta = change.positionChange()
                        change.consume()
                        if (wasPinned) {
                            val prev = resolvedLensCenter(state.center, size)
                            state.center = prev + delta
                        } else {
                            state.center = Offset(change.position.x, change.position.y - fingerOffsetPx)
                        }
                    }
                } catch (e: CancellationException) {
                    state.pressing = false
                    throw e
                }
                state.pressing = false
                if (wasPinned && hostSize.width > 0 && hostSize.height > 0) {
                    val clamped = clampLensInside(resolvedLensCenter(state.center, size), size)
                    state.center = clamped
                }
            }
        }
    } else {
        Modifier
    }

    val dark = MochiTheme.colorScheme.isDark
    val shadowColor = MochiTheme.colorScheme.shadow
    val floatingSpec = MochiTheme.shadows.floating
    val floatingShadow = remember(floatingSpec, density, dark) { floatingSpec.resolve(density, dark) }

    Box(
        modifier = modifier
            .onSizeChanged {
                hostSize = it
                if (!state.center.isSpecified && it.width > 0 && it.height > 0) {
                    state.center = Offset(it.width * 0.5f, it.height * 0.5f)
                }
            }
            .then(gestureModifier)
            .then(
                FocusLensDrawElement(
                    state = state,
                    presence = { progressOverride?.invoke() ?: presence.value },
                    lensSize = lensSize,
                    cornerRadius = cornerRadius,
                    magnification = magnification,
                    backdropBlur = backdropBlur,
                    colors = colors,
                    shadow = floatingShadow,
                    shadowColor = shadowColor,
                    reduceMotion = reduceMotion,
                ),
            ),
        content = content,
    )
}

private fun resolvedLensCenter(raw: Offset, size: IntSize): Offset = if (raw.isSpecified) {
    raw
} else {
    Offset(size.width * 0.5f, size.height * 0.5f)
}

private fun clampLensInside(pt: Offset, size: IntSize): Offset {
    val mx = min(24f, size.width * 0.15f)
    val my = min(24f, size.height * 0.15f)
    return Offset(
        x = pt.x.coerceIn(mx, (size.width - mx).coerceAtLeast(mx)),
        y = pt.y.coerceIn(my, (size.height - my).coerceAtLeast(my)),
    )
}

private data class FocusLensDrawElement(
    val state: MochiFocusLensState,
    val presence: () -> Float,
    val lensSize: DpSize,
    val cornerRadius: Dp,
    val magnification: Float,
    val backdropBlur: Dp,
    val colors: MochiFocusLensColors,
    val shadow: MochiMetaballShadow,
    val shadowColor: Color,
    val reduceMotion: Boolean,
) : ModifierNodeElement<FocusLensDrawNode>() {
    override fun create(): FocusLensDrawNode = FocusLensDrawNode(
        state, presence, lensSize, cornerRadius, magnification, backdropBlur, colors, shadow, shadowColor, reduceMotion,
    )

    override fun update(node: FocusLensDrawNode) {
        node.state = state
        node.presence = presence
        node.lensSize = lensSize
        node.cornerRadius = cornerRadius
        node.magnification = magnification
        node.backdropBlur = backdropBlur
        node.colors = colors
        node.shadow = shadow
        node.shadowColor = shadowColor
        node.reduceMotion = reduceMotion
        node.invalidateDraw()
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiFocusLens"
        properties["magnification"] = magnification
        properties["backdropBlur"] = backdropBlur
    }
}

private class FocusLensDrawNode(
    var state: MochiFocusLensState,
    var presence: () -> Float,
    var lensSize: DpSize,
    var cornerRadius: Dp,
    var magnification: Float,
    var backdropBlur: Dp,
    var colors: MochiFocusLensColors,
    var shadow: MochiMetaballShadow,
    var shadowColor: Color,
    var reduceMotion: Boolean,
) : Modifier.Node(),
    DrawModifierNode {
    private var contentLayer: GraphicsLayer? = null
    private var blurredLayer: GraphicsLayer? = null
    private var cachedBlurEffect: RenderEffect? = null
    private var lastLowRadius: Float = -1f
    private val pathCache = G2PathCache()
    private val innerPathCache = G2PathCache()

    private fun releaseLayers() {
        val ctx = if (isAttached) requireGraphicsContext() else null
        contentLayer?.let { ctx?.releaseGraphicsLayer(it) }
        blurredLayer?.let { ctx?.releaseGraphicsLayer(it) }
        contentLayer = null
        blurredLayer = null
    }

    override fun onDetach() {
        releaseLayers()
        cachedBlurEffect = null
        lastLowRadius = -1f
    }

    override fun ContentDrawScope.draw() {
        val rawP = presence()
        val pClamped = rawP.coerceIn(0f, 1f)
        if (pClamped <= 0.002f || size.width < 2f || size.height < 2f) {
            releaseLayers()
            drawContent()
            return
        }

        val ctx = requireGraphicsContext()
        val fullW = ceil(size.width).toInt()
        val fullH = ceil(size.height).toInt()

        val sharp = contentLayer ?: ctx.createGraphicsLayer().also { contentLayer = it }
        sharp.record(IntSize(fullW, fullH)) {
            this@draw.drawContent()
        }

        val blurPx = backdropBlur.toPx() * MochiGraphics.blurScale
        val activeBlurPx = blurPx * pClamped
        val canBlur = MochiGraphics.blur && activeBlurPx >= 0.75f
        if (canBlur) {
            val k = if (blurPx >= 8f) 2 else 1
            val bw = ceil(size.width / k).toInt().coerceAtLeast(1)
            val bh = ceil(size.height / k).toInt().coerceAtLeast(1)
            val lowR = lensLowRadius(activeBlurPx, k)
            val qLowR = (lowR * 2f).roundToInt() * 0.5f
            val eff = if (qLowR == lastLowRadius && cachedBlurEffect != null) {
                cachedBlurEffect!!
            } else {
                // 使用 Clamp 保证画布四边无透明向内渗漏暗边；常驻拖动期间半径恒定，零重建 BlurEffect
                layerBlurEffect(qLowR, qLowR, TileMode.Clamp).also {
                    cachedBlurEffect = it
                    lastLowRadius = qLowR
                }
            }
            val blurred = blurredLayer ?: ctx.createGraphicsLayer().also {
                it.compositingStrategy = CompositingStrategy.Offscreen
                it.clip = true
                blurredLayer = it
            }
            recordClipped(blurred, IntSize(bw, bh)) {
                if (k == 1) {
                    drawLayer(sharp)
                } else {
                    scale(1f / k, 1f / k, pivot = Offset.Zero) {
                        drawLayer(sharp)
                    }
                }
            }
            blurred.alpha = 1f
            if (k == 1) {
                drawFilteredLayer(blurred, eff)
            } else {
                scale(k.toFloat(), k.toFloat(), pivot = Offset.Zero) {
                    drawFilteredLayer(blurred, eff)
                }
            }
            if (colors.scrimColor.alpha > 0f) {
                drawRect(colors.scrimColor, alpha = pClamped)
            }
        } else {
            blurredLayer?.let { ctx.releaseGraphicsLayer(it) }
            blurredLayer = null
            drawLayer(sharp)
            if (colors.fallbackScrimColor.alpha > 0f) {
                drawRect(colors.fallbackScrimColor, alpha = pClamped)
            }
        }

        // 计算镜头橡皮筋约束位置与弹出几何
        val targetCenter = if (state.center.isSpecified) {
            state.center
        } else {
            Offset(size.width * 0.5f, size.height * 0.5f)
        }
        val lensW = lensSize.width.toPx().coerceAtMost(size.width * 0.85f)
        val lensH = lensSize.height.toPx().coerceAtMost(size.height * 0.85f)
        val halfW = lensW * 0.5f
        val halfH = lensH * 0.5f
        val minX = min(halfW * 0.65f, size.width * 0.5f)
        val maxX = (size.width - minX).coerceAtLeast(minX)
        val minY = min(halfH * 0.65f, size.height * 0.5f)
        val maxY = (size.height - minY).coerceAtLeast(minY)

        val cx = softClampCoord(targetCenter.x, minX, maxX, 24.dp.toPx(), reduceMotion)
        val cy = softClampCoord(targetCenter.y, minY, maxY, 24.dp.toPx(), reduceMotion)
        val scaleAnim = if (reduceMotion) 1f else lerp(0.62f, 1f, rawP).coerceAtLeast(0.1f)
        val curW = lensW * scaleAnim
        val curH = lensH * scaleAnim
        val curR = min(cornerRadius.toPx() * scaleAnim, min(curW, curH) * 0.5f)
        val lensRect = Rect(cx - curW * 0.5f, cy - curH * 0.5f, cx + curW * 0.5f, cy + curH * 0.5f)

        drawMochiShadow(
            rect = lensRect,
            cornerRadius = curR,
            shadow = shadow,
            color = shadowColor.copy(alpha = shadowColor.alpha * pClamped),
            opaqueInterior = true,
        )

        val outerPath = pathCache.get(Rect(0f, 0f, curW, curH), curR, 1f)
        val zoom = lerp(1f, magnification.coerceAtLeast(1f), pClamped)
        withTransform({
            translate(lensRect.left, lensRect.top)
        }) {
            clipPath(outerPath) {
                drawRect(colors.lensBackgroundColor)
                withTransform({
                    // 将局部原点移回画布坐标并在焦点 (cx, cy) 处放大
                    translate(-lensRect.left, -lensRect.top)
                    scale(zoom, zoom, pivot = Offset(cx, cy))
                }) {
                    sharp.alpha = 1f
                    drawLayer(sharp)
                }
            }
            val outerStroke = 1.dp.toPx()
            drawPath(
                path = outerPath,
                color = colors.outerRimColor,
                alpha = pClamped,
                style = Stroke(width = outerStroke),
            )
            val inset = 1.25.dp.toPx()
            if (curW > inset * 4f && curH > inset * 4f) {
                val innerR = (curR - inset).coerceAtLeast(1f)
                val innerPath = innerPathCache.get(Rect(0f, 0f, curW - inset * 2f, curH - inset * 2f), innerR, 1f)
                withTransform({ translate(inset, inset) }) {
                    drawPath(
                        path = innerPath,
                        color = colors.innerRimColor,
                        alpha = pClamped,
                        style = Stroke(width = 1.25.dp.toPx()),
                    )
                }
            }
        }
    }
}

private fun softClampCoord(v: Float, minVal: Float, maxVal: Float, limitPx: Float, reduceMotion: Boolean): Float = when {
    v < minVal -> if (reduceMotion) minVal else minVal - rubberBand(minVal - v, limitPx * 3f, limitPx)
    v > maxVal -> if (reduceMotion) maxVal else maxVal + rubberBand(v - maxVal, limitPx * 3f, limitPx)
    else -> v
}

private fun lensLowRadius(r: Float, k: Int): Float {
    if (k == 1) return r.coerceAtLeast(0.5f)
    val sigma = 0.57735f * r + 0.5f
    val interp = k / 2.45f
    val lowSigma = sqrt((sigma * sigma - interp * interp).coerceAtLeast(0f)) / k
    return ((lowSigma - 0.5f) / 0.57735f).coerceAtLeast(0.5f)
}
