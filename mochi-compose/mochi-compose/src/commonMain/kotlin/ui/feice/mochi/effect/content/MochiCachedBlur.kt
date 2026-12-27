// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.CompositingStrategy as AlphaStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.invalidateMeasurement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.drawFilteredLayer
import ui.feice.mochi.utils.needsGlBlur

/**
 * 让内容变模糊。内容不变时，移动、缩放和淡化都不需要重新计算模糊，比直接在 `graphicsLayer` 里设置更流畅。
 * 半径为 0 或设备不支持模糊时没有额外开销。
 *
 * 改变位置、大小和透明度的 `graphicsLayer` 写在它前面。需要裁掉模糊的边缘时，把裁切也写在它前面。
 *
 * @param continuous 半径是否会逐帧平滑变化。为 `false` 时按档位变化，性能更好。
 * @param overflow 内容画出自身边界多远。内容带有阴影时需要设置，否则阴影会被切掉。
 * @param radius 返回模糊半径，可以逐帧变化。
 */
public fun Modifier.mochiBlur(continuous: Boolean = false, overflow: Dp = 0.dp, radius: () -> Dp): Modifier =
    mochiBlurLayer(continuous = continuous, overflow = overflow, alpha = null, radius = radius)

/**
 * 供内部过渡容器把不透明度直接合入带 3σ + [overflow] 留白的离屏模糊层，避免桌面端外层紧贴内容尺寸的 saveLayerAlpha 把模糊柔边裁成直角。
 */
internal fun Modifier.mochiBlurLayer(
    continuous: Boolean = false,
    overflow: Dp = 0.dp,
    alpha: (() -> Float)? = null,
    radius: () -> Dp,
): Modifier {
    // 连续模式下每帧半径都在变，省去内层独立硬件图层；仅分档模式在模糊生效时给子内容垫一层独立图层（换档重画只录图层引用）
    val base = this then CachedBlurElement(radius, continuous, overflow, alpha)
    return if (continuous) base else base then BlurContentLayerElement(radius)
}

private class BlurContentLayerElement(val radius: () -> Dp) : ModifierNodeElement<BlurContentLayerNode>() {
    override fun create(): BlurContentLayerNode = BlurContentLayerNode(radius)

    override fun update(node: BlurContentLayerNode) {
        if (node.radius !== radius) {
            node.radius = radius
            node.invalidateActive()
        }
    }

    override fun hashCode(): Int = radius.hashCode()

    override fun equals(other: Any?): Boolean = other is BlurContentLayerElement && other.radius === radius

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiBlurContentLayer"
    }
}

private class BlurContentLayerNode(var radius: () -> Dp) :
    Modifier.Node(),
    LayoutModifierNode {
    private var cachedDensity by mutableFloatStateOf(1f)
    private var activeState: State<Boolean>? = null

    fun invalidateActive() {
        activeState = null
        invalidateMeasurement()
    }

    private fun isActive(density: Density): Boolean {
        val d = density.density
        if (cachedDensity != d) cachedDensity = d
        val st = activeState ?: derivedStateOf {
            scaledBlurRadius(this@BlurContentLayerNode.radius().value * cachedDensity) > 0f
        }.also { activeState = it }
        return st.value
    }

    override fun onDetach() {
        activeState = null
    }

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val p = measurable.measure(constraints)
        val density = this
        return layout(p.width, p.height) {
            // GL 捕获的是像素。把子内容隔到独立层会让颜色和文字变化只刷新子层，外面的模糊仍是旧帧。
            if (!needsGlBlur && isActive(density)) {
                p.placeWithLayer(0, 0) {}
            } else {
                p.place(0, 0)
            }
        }
    }
}

private class CachedBlurElement(val radius: () -> Dp, val continuous: Boolean, val overflow: Dp, val alpha: (() -> Float)?) :
    ModifierNodeElement<CachedBlurNode>() {
    override fun create(): CachedBlurNode = CachedBlurNode(radius, continuous, overflow, alpha)

    override fun update(node: CachedBlurNode) {
        val radiusChanged = node.radius !== radius
        val alphaChanged = node.alpha !== alpha
        val structuralChanged = node.continuous != continuous || node.overflow != overflow
        node.radius = radius
        node.continuous = continuous
        node.overflow = overflow
        node.alpha = alpha
        if (radiusChanged || structuralChanged) {
            node.invalidatePlan()
        } else if (alphaChanged) {
            node.invalidateDraw()
        }
    }

    override fun hashCode(): Int {
        var result = radius.hashCode()
        result = result * 31 + continuous.hashCode()
        result = result * 31 + overflow.hashCode()
        result = result * 31 + (alpha?.hashCode() ?: 0)
        return result
    }

    override fun equals(other: Any?): Boolean = other is CachedBlurElement &&
        other.radius === radius &&
        other.continuous == continuous &&
        other.overflow == overflow &&
        other.alpha === alpha

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiBlur"
        properties["continuous"] = continuous
        properties["overflow"] = overflow
    }
}

/** 这一刻的目标模糊半径 [radius]（原分辨率 px）及分档序号 [level]（连续模式为 -1） */
internal data class BlurPlan(val radius: Float, val level: Int = -1)

private class CachedBlurNode(radius: () -> Dp, var continuous: Boolean, var overflow: Dp, var alpha: (() -> Float)?) :
    Modifier.Node(),
    DrawModifierNode {
    // lambda 变更时由 Element.update 重置 plan 并重绘，避免捕获非 State 参数的旧值滞留
    var radius: () -> Dp = radius

    private var cachedDensity by mutableFloatStateOf(1f)

    // 只在模糊方案变了时才变，绘制读它：同一档里半径怎么变都不重画
    private var plan: State<BlurPlan?>? = null
    private var inner: GraphicsLayer? = null
    private var outer: GraphicsLayer? = null
    private var effect: RenderEffect? = null
    private var effectLow: Float = -1f

    fun invalidatePlan() {
        plan = null
        invalidateDraw()
    }

    private fun planState(density: Density): State<BlurPlan?> {
        val d = density.density
        if (cachedDensity != d) cachedDensity = d
        return plan ?: derivedStateOf {
            val px = this@CachedBlurNode.radius().value * cachedDensity
            if (continuous) continuousPlan(px) else steppedPlan(px)
        }.also { plan = it }
    }

    override fun ContentDrawScope.draw() {
        val p = planState(requireDensity()).value
        val a = alpha?.invoke()?.coerceIn(0f, 1f) ?: 1f
        if (a <= 0.001f) {
            release()
            return
        }
        if (p == null || size.width < 1f || size.height < 1f) {
            releaseCache()
            val overPx = overflow.toPx().coerceAtLeast(0f)
            if (alpha != null && !needsGlBlur && overPx > 0f && a < 0.999f && size.width >= 1f && size.height >= 1f) {
                val pad = ceil(overPx).toInt() + 1
                val w = ceil(size.width).toInt() + pad * 2
                val h = ceil(size.height).toInt() + pad * 2
                val i = inner ?: requireGraphicsContext().createGraphicsLayer().also { inner = it }
                i.compositingStrategy = CompositingStrategy.Auto
                i.renderEffect = null
                i.alpha = a
                i.record(IntSize(w, h)) {
                    translate(pad.toFloat(), pad.toFloat()) { this@draw.drawContent() }
                }
                translate(-pad.toFloat(), -pad.toFloat()) { drawLayer(i) }
                return
            }
            release()
            drawContent()
            return
        }
        val k = blurDownsample(p.radius, size.width, size.height)
        val low = if (continuous) {
            val raw = lowRadius(p.radius, k)
            if (raw < 2f) (raw * 8f).roundToInt() / 8f else (raw * 4f).roundToInt() / 4f
        } else {
            lowRadius(p.radius, k)
        }
        // 外溢阴影与 3σ 高斯扩散一并录进离屏层范围，避免 Android RenderNode 或桌面端 saveLayerAlpha 将柔边切成直角
        val overPx = overflow.toPx().coerceAtLeast(0f)
        val haloPx = 3f * blurSigma(p.radius)
        val pad = ceil((overPx + haloPx) / k).toInt().coerceAtLeast(0) + 1
        val shift = pad.toFloat() * k
        val w = ceil(size.width / k).toInt() + pad * 2
        val h = ceil(size.height / k).toInt() + pad * 2

        val ctx = requireGraphicsContext()
        val i = inner ?: ctx.createGraphicsLayer().also { inner = it }
        // continuous && k > 1 时给 inner 设 Offscreen，隔离外层 scale(k) CTM 穿透 RenderEffect；
        // 分档全分辨率（!continuous && k == 1）同样用单层 Offscreen 缓存模糊纹理，平移或外层 ModulateAlpha 淡化期间不重算高斯模糊
        val wantInnerStrategy = if ((continuous && k > 1) || (!continuous && k == 1 && !needsGlBlur)) {
            CompositingStrategy.Offscreen
        } else {
            CompositingStrategy.Auto
        }
        if (i.compositingStrategy != wantInnerStrategy) {
            i.compositingStrategy = wantInnerStrategy
        }
        val e = if (!continuous && p.level >= 0 && k == 1) {
            mochiCachedBlur(p.radius) ?: layerBlurEffect(low, low, TileMode.Decal)
        } else if (low == effectLow && effect != null) {
            effect!!
        } else {
            layerBlurEffect(low, low, TileMode.Decal).also {
                effect = it
                effectLow = low
            }
        }
        val layerAlpha = if (!needsGlBlur && alpha != null) a else 1f
        i.record(IntSize(w, h)) {
            translate(pad.toFloat(), pad.toFloat()) {
                if (k == 1) {
                    this@draw.drawContent()
                } else {
                    scale(1f / k, pivot = Offset.Zero) { this@draw.drawContent() }
                }
            }
        }
        if (continuous || k == 1 || needsGlBlur) {
            // 连续模式、全分辨率小节点与 GL 直接合成单层结果，省去二次离屏烘焙与 8-bit 预乘放大暗边
            releaseCache()
            i.alpha = layerAlpha
            translate(-shift, -shift) {
                if (k == 1) drawFilteredLayer(i, e) else scale(k.toFloat(), pivot = Offset.Zero) { drawFilteredLayer(i, e) }
            }
            return
        }
        // 分档且大面积降采样（k > 1）：烘焙到 outer 供平移 / 缩放 / 淡化直接复用纹理
        i.alpha = 1f
        val o = outer ?: ctx.createGraphicsLayer().also {
            it.compositingStrategy = CompositingStrategy.Offscreen
            outer = it
        }
        o.alpha = layerAlpha
        o.record(IntSize(w, h)) {
            drawFilteredLayer(i, e)
        }
        withTransform({
            translate(-shift, -shift)
            scale(k.toFloat(), k.toFloat(), pivot = Offset.Zero)
        }) { drawLayer(o) }
    }

    private fun releaseCache() {
        val o = outer ?: return
        if (isAttached) requireGraphicsContext().releaseGraphicsLayer(o)
        outer = null
    }

    private fun release() {
        val ctx = if (isAttached) requireGraphicsContext() else return
        inner?.let { ctx.releaseGraphicsLayer(it) }
        outer?.let { ctx.releaseGraphicsLayer(it) }
        inner = null
        outer = null
    }

    override fun onDetach() {
        release()
        plan = null
        effect = null
        effectLow = -1f
    }
}

private val SteppedPlans: Array<BlurPlan?> = arrayOfNulls(MaxBlurLevel + 1)

/** 分档：半径落到 1.5 倍一档的预计算档位上 */
private fun steppedPlan(px: Float): BlurPlan? {
    val level = steppedBlurLevel(px)
    if (level < 0) return null
    return SteppedPlans[level] ?: BlurPlan(StepRatio.pow(level), level).also { SteppedPlans[level] = it }
}

/** 连续模式下的有效模糊半径：收尾细化至 0.15px（sigma ≈ 0.59px），避免在 0.75px（sigma ≈ 0.93px）单帧突跳回锐利原图 */
internal fun continuousBlurRadius(px: Float): Float {
    if (!MochiGraphics.blur) return 0f
    val radius = px * MochiGraphics.blurScale
    return if (radius.isFinite() && radius >= 0.15f) radius else 0f
}

/** 连续：半径按细粒度取整，兼顾对焦平滑度与同帧滤镜复用 */
private fun continuousPlan(px: Float): BlurPlan? {
    val r = continuousBlurRadius(px)
    if (r == 0f) return null
    val q = if (r < 2f) (r * 8f).roundToInt() / 8f else (r * 4f).roundToInt() / 4f
    return if (q >= 0.125f) BlurPlan(q) else null
}

/** 系统把模糊半径换成高斯 sigma 的方式 */
internal fun blurSigma(r: Float): Float = 0.57735f * r + 0.5f

/**
 * 降采样 k 倍后的等效半径：最终的模糊 = 低分辨率上的高斯 + 放大回去时双线性插值带来的那一点（相当于 sigma ≈ k / 2.45），
 * 两者平方相加。低分辨率上的 sigma 从目标里扣掉插值那一份，放大后的整体模糊和原分辨率直接模糊一样
 */
private fun lowRadius(r: Float, k: Int): Float {
    if (k == 1) return r
    val sigma = blurSigma(r)
    val interp = k / 2.45f
    val low = sqrt((sigma * sigma - interp * interp).coerceAtLeast(0f)) / k
    return ((low - 0.5f) / 0.57735f).coerceAtLeast(0.5f)
}

/**
 * 降采样倍数：
 * - 文字、图标、角标、数位滚轮等中小尺寸节点（短边 < 128px 或面积 < 120000px²）固定 k = 1 原分辨率光栅化，
 *   避免字形在 1/4、1/8 缩放下微调坍缩发灰，以及放大时出现双线性网格马赛克与 8-bit 预乘低透明度暗边。
 * - 大面积面板仅在低分辨率 sigma >= 3.25（避免插值网格）时降采样至 1/2 或 1/4，不使用 1/8。
 */
private fun blurDownsample(r: Float, width: Float, height: Float): Int {
    if (minOf(width, height) < 128f || width * height < 120_000f) return 1
    val sigma = blurSigma(r)
    return when {
        sigma >= 14f -> 4
        sigma >= 6.5f -> 2
        else -> 1
    }
}

/**
 * 给使用 [mochiBlur] 的内容设置透明度，在它外面的 `graphicsLayer` 里调用，避免模糊画面和原画面叠在一起。
 *
 * @param alpha 透明度，范围 `0f` 到 `1f`。
 * @param blur 与 [mochiBlur] 相同的模糊半径。
 * @param continuous 与 [mochiBlur] 相同的设置。
 */
public fun GraphicsLayerScope.mochiBlurAlpha(alpha: Float, blur: Dp, continuous: Boolean = false) {
    this.alpha = alpha
    val px = blur.toPx()
    val active = if (continuous) continuousBlurRadius(px) > 0f else scaledBlurRadius(px) > 0f
    compositingStrategy = if (active && alpha < 1f) nestedLayerAlphaStrategy else AlphaStrategy.Auto
}
