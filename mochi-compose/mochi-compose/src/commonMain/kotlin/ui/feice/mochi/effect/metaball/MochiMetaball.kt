// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.metaball

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import ui.feice.mochi.effect.glow.GLOW_AGSL
import ui.feice.mochi.effect.glow.GLOW_UNIFORMS
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.g2Corner
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.RuntimeBrush
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsShaders
import ui.feice.mochi.utils.usesDirectGl

/*
 * 形变连接（融球 / metaball）：两块连续曲率圆角矩形 a、b，靠得够近时像两滴水一样用「颈」连起来。
 * - 颈的粗细由 fuse（smooth-min 半径，px）决定，0 = 不连
 * - 颜色从 a 色按「离谁更近」平滑过渡到 b 色；merge = 1 时 a 整块变成 b 色（按钮长成面板的包裹式展开）
 * - 自带两层柔和投影；可以叠加柔和无描边的按压体积高光
 * - 使用 AGSL、GLSL 或 SkSL。关闭着色器时画两块纯色形状。
 *
 * 性能：只在需要的像素上跑贵的 shader，每一步都不改变画出来的结果——
 * 阴影 / 颈那一层不画 b 的内部（会被不透明的本体盖住）；b 的本体只在靠边一圈跑完整 shader，
 * 内部用不算 SDF 的着色器（那里两个公式结果相同，见 bodyHoleInto）。Path 按尺寸缓存。
 */

/**
 * 一块圆角矩形，单位为像素。
 *
 * @property rect 位置和大小。
 * @property cornerRadius 圆角半径。超过短边的一半时为胶囊形。
 */
@Immutable
public class MochiBlob(public val rect: Rect, public val cornerRadius: Float)

/** 某一帧里两块形状的位置和融合程度，传给 [drawMochiMetaball]。 */
@Immutable
public class MochiMetaballFrame(
    /** 第一块形状。 */
    public val a: MochiBlob,
    /** 第二块形状，画在上面。 */
    public val b: MochiBlob,
    /** 两块之间连接部分的粗细，单位为像素。`0f` 表示不连接。 */
    public val fuse: Float,
    /** 颜色如何过渡：`0f` 时全部使用第一块的颜色，`1f` 时从第一块的颜色渐变到第二块。 */
    public val blend: Float = 1f,
    /** 第一块变成第二块颜色的程度。`1f` 表示完全变成第二块的颜色，用于两块重叠时的展开动画。 */
    public val merge: Float = 0f,
) {
    /** shader 实际需要画的区域（含阴影柔尾和融合膨胀），没必要整屏跑 shader */
    internal fun drawBounds(shadow: MochiMetaballShadow, shadowAlpha: Float = 1f): Rect {
        val out = FloatArray(4)
        fillDrawBounds(shadow, shadowAlpha, out)
        return Rect(out[0], out[1], out[2], out[3])
    }

    /** 零分配写入 [out]（left, top, right, bottom） */
    internal fun fillDrawBounds(shadow: MochiMetaballShadow, shadowAlpha: Float, out: FloatArray) {
        val neckPad = max(fuse, 0f) + 2f
        val minL = min(a.rect.left, b.rect.left)
        val minT = min(a.rect.top, b.rect.top)
        val maxR = max(a.rect.right, b.rect.right)
        val maxB = max(a.rect.bottom, b.rect.bottom)
        val hasShadow = shadowAlpha > 0f && (shadow.ambientAlpha > 0f || shadow.keyAlpha > 0f)
        if (!hasShadow) {
            out[0] = minL - neckPad
            out[1] = minT - neckPad
            out[2] = maxR + neckPad
            out[3] = maxB + neckPad
            return
        }
        val aReach = if (shadow.ambientAlpha > 0f) shadow.ambientSigma * 3f else 0f
        val kReach = if (shadow.keyAlpha > 0f) shadow.keySigma * 3f else 0f
        val sidePad = max(aReach, kReach) + neckPad
        val topPad = maxOf(
            if (shadow.ambientAlpha > 0f) aReach - shadow.ambientOffset else 0f,
            if (shadow.keyAlpha > 0f) kReach - shadow.keyOffset else 0f,
            0f,
        ) + neckPad
        val bottomPad = maxOf(
            if (shadow.ambientAlpha > 0f) aReach + shadow.ambientOffset else 0f,
            if (shadow.keyAlpha > 0f) kReach + shadow.keyOffset else 0f,
            0f,
        ) + neckPad
        out[0] = minL - sidePad
        out[1] = minT - topPad
        out[2] = maxR + sidePad
        out[3] = maxB + bottomPad
    }

    internal val aCoincidesB: Boolean get() = a.rect == b.rect && a.cornerRadius == b.cornerRadius
}

/**
 * 融合形状的颜色。
 *
 * @property a 第一块的颜色。
 * @property b 第二块的颜色。
 * @property shadow 阴影的颜色。
 */
@Immutable
public data class MochiMetaballColors(val a: Color, val b: Color, val shadow: Color)

/**
 * 融合形状的阴影，由大而淡的一层和小而贴近的一层组成。距离和模糊的单位都是像素。
 *
 * @property ambientOffset 大阴影向下偏移的距离。
 * @property ambientSigma 大阴影的模糊程度。
 * @property ambientAlpha 大阴影的不透明度。
 * @property keyOffset 小阴影向下偏移的距离。
 * @property keySigma 小阴影的模糊程度。
 * @property keyAlpha 小阴影的不透明度。
 * @property ambientInset 大阴影向内收缩多少，数值越大，边缘处的阴影越淡。
 */
@Immutable
public data class MochiMetaballShadow(
    val ambientOffset: Float,
    val ambientSigma: Float,
    val ambientAlpha: Float,
    val keyOffset: Float,
    val keySigma: Float,
    val keyAlpha: Float,
    val ambientInset: Float = 0f,
) {
    /** 可关闭阴影或按浮起程度生成阴影参数。 */
    public companion object {
        /** 没有阴影。 */
        public val None: MochiMetaballShadow = MochiMetaballShadow(0f, 0.5f, 0f, 0f, 0.5f, 0f)

        /**
         * 按浮起的高度计算阴影，越高越大越柔和。制作组件时，优先使用 [ui.feice.mochi.theme.MochiShadows] 里的阴影。
         *
         * @param density 屏幕密度。
         * @param elevation 浮起的高度，范围 `0f` 到 `1f`。
         * @param dark 是否为深色。
         * @param visibility 显示程度，范围 `0f` 到 `1f`。
         */
        public fun elevated(density: Density, elevation: Float, dark: Boolean, visibility: Float = 1f): MochiMetaballShadow =
            ui.feice.mochi.theme.elevation(elevation.coerceIn(0f, 1f)).resolve(density, dark, visibility)
    }
}

/** 绘制融合形状需要的缓存，每处融合使用一个，用 [rememberMochiMetaballRenderer] 创建。 */
@Stable
public class MochiMetaballRenderer internal constructor() {
    // 所有融球共用一套 shader，第一次真的要画融球时才编译（一页几十个按钮，每个都编译 3 个 AGSL 会让打开新页卡一下）。
    // 共用是安全的：设好 uniform 后立刻画，录制时 Android 会给 shader 拍一份当时的 uniform 快照
    internal val shaders: MetaballShaders? get() = SharedMetaballShaders.get()
    internal val singlePassShader: SinglePassMetaballShader? get() = SharedSinglePassMetaballShader.get()
    internal val pathA = G2PathCache()
    internal val pathB = G2PathCache()
    internal val layerPaint = Paint()
    internal val boundsScratch = FloatArray(4)
    internal val holeScratch = FloatArray(4)
}

private object SharedMetaballShaders : ThreadLocal<MetaballShaders?>() {
    override fun initialValue(): MetaballShaders? = if (supportsShaders || usesDirectGl) MetaballShaders() else null
}

private object SharedSinglePassMetaballShader : ThreadLocal<SinglePassMetaballShader?>() {
    override fun initialValue(): SinglePassMetaballShader? = if (supportsShaders || usesDirectGl) SinglePassMetaballShader() else null
}

/** 仅供桌面逐帧对比测试切换渲染 46584e4c^ 原始融球行为；常规运行恒为 false。 */
internal var render46584e4cMetaballForTest: Boolean = false

/** 创建并记住融合形状的绘制缓存，传给 [drawMochiMetaball]。 */
@Composable
public fun rememberMochiMetaballRenderer(): MochiMetaballRenderer = remember { MochiMetaballRenderer() }

/**
 * 画出两块会互相融合的形状，用于自定义动画。需要玻璃外观时用 `MochiGlassBlobs`。
 *
 * @param renderer 绘制缓存，不要在每一帧重新创建。
 * @param frame 这一帧两块形状的位置和融合程度。
 * @param colors 形状和阴影的颜色。
 * @param shadow 阴影。
 * @param smoothing 圆角的平滑程度。`0f` 为普通圆角，`1f` 最平滑。
 * @param glow 叠加在上面的按压亮光。
 * @param glowOrigin 绘制区域左上角在 [glow] 坐标里的位置。
 */
public fun DrawScope.drawMochiMetaball(
    renderer: MochiMetaballRenderer,
    frame: MochiMetaballFrame,
    colors: MochiMetaballColors,
    shadow: MochiMetaballShadow = MochiMetaballShadow.None,
    smoothing: Float = 1f,
    glow: MochiGlowState? = null,
    glowOrigin: Offset = Offset.Zero,
) {
    val hasShadow = colors.shadow.alpha > 0f && (shadow.ambientAlpha > 0f || shadow.keyAlpha > 0f)
    val glowVal = glow?.intensity ?: 0f
    val hasGlow = glowVal > 0.001f
    if (colors.a.alpha <= 0.001f && colors.b.alpha <= 0.001f && !hasShadow && !hasGlow) return
    val f = if (colors.a.alpha > 0.001f && colors.b.alpha <= 0.001f && frame.merge <= 0.001f) {
        if (frame.aCoincidesB && frame.fuse <= 0f && frame.blend <= 0f && frame.merge <= 0f) {
            frame
        } else {
            MochiMetaballFrame(frame.a, frame.a, fuse = 0f, blend = 0f, merge = 0f)
        }
    } else {
        frame
    }

    val canShade = MochiGraphics.shaders || (usesDirectGl && MochiGraphics.level >= ui.feice.mochi.theme.MochiGraphicsLevel.High)
    val shaders = if (canShade) renderer.shaders else null
    val singlePass = if (canShade) renderer.singlePassShader else null
    // 相同几何必须得到相同轮廓。移动时由 G2PathCache 平移本地路径，尺寸改变时才重建。
    if (!hasShadow) {
        if (colors.b.alpha <= 0.001f) {
            val colorA = if (f.merge <= 0.001f) colors.a else lerpColor(colors.a, colors.b, f.merge)
            if (colorA.alpha <= 0.001f && !hasGlow) return
            if (!hasGlow || shaders == null) {
                if (colorA.alpha > 0.001f) {
                    drawPath(renderer.pathA.get(f.a.rect, f.a.cornerRadius, smoothing), colorA)
                }
            } else {
                val pathA = renderer.pathA.get(f.a.rect, f.a.cornerRadius, smoothing)
                shaders.updateSingle(
                    blob = f.a,
                    smoothing = smoothing,
                    color = colorA,
                    touch = (glow?.center ?: Offset.Zero) - glowOrigin,
                    glow = glowVal,
                    glowRadius = glow?.radius ?: 1f,
                    glowColor = glow?.spec?.color ?: Color.Transparent,
                )
                val brush = shaders.bodyBrush.forBounds(this, f.a.rect) ?: return drawPath(pathA, colorA)
                drawPath(pathA, brush)
            }
            return
        }
        val uniformForSingle = colors.a == colors.b || f.merge >= 1f || f.blend <= 0f
        if (colors.a.alpha <= 0.001f || (f.aCoincidesB && uniformForSingle)) {
            val colorB = lerpColor(colors.a, colors.b, if (f.blend <= 0f) f.merge else max(f.blend, f.merge))
            if (colorB.alpha <= 0.001f && !hasGlow) return
            if (!hasGlow || shaders == null) {
                if (colorB.alpha > 0.001f) {
                    drawPath(renderer.pathB.get(f.b.rect, f.b.cornerRadius, smoothing), colorB)
                }
            } else {
                val pathB = renderer.pathB.get(f.b.rect, f.b.cornerRadius, smoothing)
                shaders.updateSingle(
                    blob = f.b,
                    smoothing = smoothing,
                    color = colorB,
                    touch = (glow?.center ?: Offset.Zero) - glowOrigin,
                    glow = glowVal,
                    glowRadius = glow?.radius ?: 1f,
                    glowColor = glow?.spec?.color ?: Color.Transparent,
                )
                val brush = shaders.bodyBrush.forBounds(this, f.b.rect) ?: return drawPath(pathB, colorB)
                drawPath(pathB, brush)
            }
            return
        }
    }

    val opaque = colors.a.alpha >= 1f && colors.b.alpha >= 1f
    val uniformColor = colors.a == colors.b || f.merge >= 1f || f.blend <= 0f
    val bounds = renderer.boundsScratch
    f.fillDrawBounds(shadow, colors.shadow.alpha, bounds)

    // 半透明本体需要单遍合成以避免重叠处变深。不透明本体即使正在融合也沿用 G2 路径。
    if (singlePass != null && (!opaque || (render46584e4cMetaballForTest && f.fuse > 0.5f))) {
        val blendWidth = min(f.fuse, 10.dp.toPx()).coerceAtLeast(5.dp.toPx())
        val effColors = if (render46584e4cMetaballForTest && colors.a.alpha >= 0.999f && colors.b.alpha < 0.999f) {
            colors.copy(a = colors.a.copy(alpha = 0.998f))
        } else {
            colors
        }
        singlePass.update(
            f = f,
            smoothing = smoothing,
            blendWidth = blendWidth,
            shadow = shadow,
            colors = effColors,
            touch = (glow?.center ?: Offset.Zero) - glowOrigin,
            glow = glowVal,
            glowRadius = glow?.radius ?: 1f,
            glowColor = glow?.spec?.color ?: Color.Transparent,
        )
        val oL = floor(bounds[0])
        val oT = floor(bounds[1])
        val oR = ceil(bounds[2])
        val oB = ceil(bounds[3])
        val brush = singlePass.brush.forBounds(this, oL, oT, oR, oB)
        if (brush != null) {
            drawRect(brush, Offset(oL, oT), Size(oR - oL, oB - oT))
            return
        }
    }

    val pathA = renderer.pathA.get(f.a.rect, f.a.cornerRadius, smoothing)
    val pathB = renderer.pathB.get(f.b.rect, f.b.cornerRadius, smoothing)
    fun drawPlain() {
        val colorA = lerpColor(colors.a, colors.b, f.merge)
        val colorB = lerpColor(colors.a, colors.b, if (f.blend <= 0f) f.merge else max(f.blend, f.merge))
        val keepOpaqueAnchor = !render46584e4cMetaballForTest && !opaque && colorA.alpha >= 0.999f && !f.aCoincidesB
        val canvas = drawContext.canvas
        if (!opaque && !keepOpaqueAnchor) canvas.saveLayer(Rect(bounds[0], bounds[1], bounds[2], bounds[3]), renderer.layerPaint)
        try {
            val mode = if (opaque || keepOpaqueAnchor) BlendMode.SrcOver else BlendMode.Src
            drawPath(pathA, colorA, blendMode = mode)
            drawPath(pathB, colorB, blendMode = mode)
        } finally {
            if (!opaque && !keepOpaqueAnchor) canvas.restore()
        }
    }
    if (shaders == null || !opaque) return drawPlain()
    val disconnected = !render46584e4cMetaballForTest && f.fuse <= 0.01f && !f.aCoincidesB
    val needUnder = hasShadow || !disconnected
    val blendWidth = min(f.fuse, 10.dp.toPx()).coerceAtLeast(5.dp.toPx())
    val hole = renderer.holeScratch
    val hasHole = !disconnected && !uniformColor && bodyHoleInto(f, smoothing, blendWidth, hole)
    val needBody = (!disconnected && !uniformColor) || (hasGlow && !disconnected)
    val needFill = hasHole
    if (needUnder || needBody || needFill) {
        shaders.update(
            f = f,
            smoothing = smoothing,
            blendWidth = blendWidth,
            shadow = shadow,
            colors = colors,
            touch = (glow?.center ?: Offset.Zero) - glowOrigin,
            glow = glowVal,
            glowRadius = glow?.radius ?: 1f,
            glowColor = glow?.spec?.color ?: Color.Transparent,
            needUnder = needUnder,
            needBody = needBody,
            needFill = needFill,
        )
    }
    if (needUnder) {
        // b 的内部会被不透明的本体整块盖住，这一层只画四周一圈（零 Rect 分配）
        val under = shaders.brush.forBounds(this, bounds[0], bounds[1], bounds[2], bounds[3]) ?: return drawPlain()
        val br = f.b.rect
        val r = f.b.cornerRadius.coerceIn(0f, min(br.width, br.height) / 2f)
        val inset = r * 0.5f + 2f
        if (br.width > inset * 2f && br.height > inset * 2f) {
            drawRingBounds(
                under,
                bounds[0], bounds[1], bounds[2], bounds[3],
                br.left + inset, br.top + inset, br.right - inset, br.bottom - inset,
            )
        } else {
            drawRingBounds(under, bounds[0], bounds[1], bounds[2], bounds[3], 0f, 0f, 0f, 0f)
        }
    }
    if (disconnected) {
        val colorA = lerpColor(colors.a, colors.b, f.merge)
        val colorB = lerpColor(colors.a, colors.b, if (f.blend <= 0f) f.merge else max(f.blend, f.merge))
        if (!hasGlow) {
            drawPath(pathA, colorA)
            drawPath(pathB, colorB)
        } else {
            val touchLocal = (glow?.center ?: Offset.Zero) - glowOrigin
            val glowR = glow?.radius ?: 1f
            val glowCol = glow?.spec?.color ?: Color.Transparent
            shaders.updateSingle(f.a, smoothing, colorA, touchLocal, glowVal, glowR, glowCol)
            val brushA = shaders.bodyBrush.forBounds(this, f.a.rect)
            if (brushA != null) drawPath(pathA, brushA) else drawPath(pathA, colorA)
            shaders.updateSingle(f.b, smoothing, colorB, touchLocal, glowVal, glowR, glowCol)
            val brushB = shaders.bodyBrush.forBounds(this, f.b.rect)
            if (brushB != null) drawPath(pathB, brushB) else drawPath(pathB, colorB)
        }
        return
    }
    if (uniformColor && !hasGlow) {
        val flat = lerpColor(colors.a, colors.b, if (f.blend <= 0f) f.merge else max(f.blend, f.merge))
        if (!f.aCoincidesB) drawPath(pathA, flat)
        drawPath(pathB, flat)
        return
    }
    if (!f.aCoincidesB) drawPath(pathA, shaders.bodyBrush.forBounds(this, f.a.rect) ?: return drawPlain())
    val body = shaders.bodyBrush.forBounds(this, f.b.rect) ?: return drawPlain()
    if (!hasHole) {
        drawPath(pathB, body)
    } else {
        // 靠边一圈：同一条（凸的）Path 画四次，每次用整像素的矩形裁一条边带。
        // 整像素矩形裁剪在 GPU 上就是 scissor，带外的像素根本不跑 shader；不做 Path 布尔运算（凹 Path 会退化成 CPU 光栅化）
        val r0 = f.b.rect
        val l = floor(r0.left) - 1f
        val t = floor(r0.top) - 1f
        val r = ceil(r0.right) + 1f
        val bt = ceil(r0.bottom) + 1f
        val hl = hole[0]
        val ht = hole[1]
        val hr = hole[2]
        val hb = hole[3]
        val fill = shaders.fillBrush.forBounds(this, hl, ht, hr, hb) ?: return drawPlain()
        clipRect(l, t, r, ht) { drawPath(pathB, body) }
        clipRect(l, hb, r, bt) { drawPath(pathB, body) }
        clipRect(l, ht, hl, hb) { drawPath(pathB, body) }
        clipRect(hr, ht, r, hb) { drawPath(pathB, body) }
        drawRect(fill, Offset(hl, ht), Size(hr - hl, hb - ht))
    }
}

/**
 * 根据两块的距离计算融合程度，贴在一起时为 `1f`，相距达到 [restGap] 时为 `0f`。
 * 乘以最大融合距离后，就是 [MochiMetaballFrame.fuse]。
 *
 * @param a 第一块的位置和大小。
 * @param b 第二块的位置和大小。
 * @param restGap 相距多远时完全断开，单位为像素。
 */
public fun proximityFuse(a: Rect, b: Rect, restGap: Float): Float {
    if (restGap <= 0f || restGap.isNaN()) return 0f
    val dx = max(0f, max(a.left - b.right, b.left - a.right))
    val dy = max(0f, max(a.top - b.bottom, b.top - a.bottom))
    val dist = sqrt(dx * dx + dy * dy)
    if (dist.isNaN()) return 0f
    return 1f - smoothstep(0f, restGap, dist)
}

/**
 * 把 b 里可以省略 SDF 的整像素矩形写入 out，没有就返回 false。
 * 洞里任一像素 p：离 b 的边超过「角区长度 + 2px」且离 a 的包围盒（切比雪夫距离）≥ 过渡带宽 + 2 →
 * da − db > 过渡带宽，融色系数恒为 max(blend, merge)（merge ≥ blend 时不论离 a 多近都成立）。
 * 所以便宜公式和完整公式在洞里结果一样。
 */
private fun bodyHoleInto(f: MochiMetaballFrame, smoothing: Float, blendWidth: Float, out: FloatArray): Boolean {
    val p = f.b.rect
    if (p.width <= 0f || p.height <= 0f) return false
    val e = g2Corner(f.b.cornerRadius, p.width / 2f, p.height / 2f, smoothing).extent
    val inset = e + 2f
    if (p.width <= inset * 2f + 2f || p.height <= inset * 2f + 2f) return false
    val hl = ceil(p.left + inset)
    val ht = ceil(p.top + inset)
    val hr = floor(p.right - inset)
    val hb = floor(p.bottom - inset)
    if (hr <= hl || hb <= ht) return false
    if (f.merge < f.blend) {
        val btn = f.a.rect
        val gx = max(btn.left - hr, hl - btn.right)
        val gy = max(btn.top - hb, ht - btn.bottom)
        if (max(gx, gy) < max(blendWidth, 0.5f) + 2f) return false
    }
    out[0] = hl
    out[1] = ht
    out[2] = hr
    out[3] = hb
    return true
}

/**
 * 在 outer 里画一圈（不画 hole），用四个不重叠的矩形，hole 为空就整块画。
 * 边都对齐到整像素：相邻矩形的抗锯齿边不会叠出一条接缝（hole 往里取整，外框往外取整）
 */
private fun DrawScope.drawRingBounds(
    brush: Brush,
    outLeft: Float,
    outTop: Float,
    outRight: Float,
    outBottom: Float,
    holeLeft: Float,
    holeTop: Float,
    holeRight: Float,
    holeBottom: Float,
) {
    val oL = floor(outLeft)
    val oT = floor(outTop)
    val oR = ceil(outRight)
    val oB = ceil(outBottom)
    val oW = oR - oL
    val oH = oB - oT
    if (holeRight <= holeLeft || holeBottom <= holeTop) {
        drawRect(brush, Offset(oL, oT), Size(oW, oH))
        return
    }
    val hL = max(oL, ceil(holeLeft))
    val hT = max(oT, ceil(holeTop))
    val hR = min(oR, floor(holeRight))
    val hB = min(oB, floor(holeBottom))
    if (hR <= hL || hB <= hT) {
        drawRect(brush, Offset(oL, oT), Size(oW, oH))
        return
    }
    val hH = hB - hT
    if (hT > oT) drawRect(brush, Offset(oL, oT), Size(oW, hT - oT))
    if (oB > hB) drawRect(brush, Offset(oL, hB), Size(oW, oB - hB))
    if (hL > oL) drawRect(brush, Offset(oL, hT), Size(hL - oL, hH))
    if (oR > hR) drawRect(brush, Offset(hR, hT), Size(oR - hR, hH))
}

private fun lerpColor(a: Color, b: Color, t: Float) = Color(
    red = lerp(a.red, b.red, t),
    green = lerp(a.green, b.green, t),
    blue = lerp(a.blue, b.blue, t),
    alpha = lerp(a.alpha, b.alpha, t),
)

/**
 * 单 Pass 融球着色器（阴影 + 颈 + 本体 + 解析 1px AA）：
 * 用于半透明本体（!opaque），一次 drawRect 完成全部绘制，
 * 避免重建路径、在 CPU 上栅格化凹路径或额外调用 saveLayer。
 */
internal const val MOCHI_SINGLE_PASS_AGSL = """
uniform float2 uBtnCenter;
uniform float2 uBtnHalf;
uniform float2 uBtnCorner;
uniform float2 uPanCenter;
uniform float2 uPanHalf;
uniform float2 uPanCorner;
uniform float2 uHullCenter;
uniform float2 uHullHalf;
uniform float2 uHullCorner;
uniform float3 uShadowRadii;
uniform float uK;
uniform float uBlendWidth;
uniform float3 uShadowA;
uniform float3 uShadowK;
uniform float uShadowInset;
layout(color) uniform half4 uBtnColor;
layout(color) uniform half4 uPanColor;
layout(color) uniform half4 uShadowColor;
uniform float uBlend;
uniform float uCover;
uniform float uTranslucent;
uniform float uCoincide;
""" + GLOW_UNIFORMS + """
float sdG2(float2 p, float2 c, float2 h, float2 corner) {
    float e = corner.x;
    float n = corner.y;
    float2 q = abs(p - c) - h + e;
    if (min(q.x, q.y) <= 0.0) return max(q.x, q.y) - e + 0.0001;
    float2 m = max(q, 0.0) + 0.0001;
    float cd = pow(pow(m.x, n) + pow(m.y, n), 1.0 / n);
    return cd + min(max(q.x, q.y), 0.0) - e;
}

float smin(float a, float b, float k) {
    float h = max(k - abs(a - b), 0.0) / k;
    return min(a, b) - h * h * k * 0.25;
}

float sdRoundRect(float2 p, float2 c, float2 h, float r) {
    float2 q = abs(p - c) - h + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float shapeShadow(float2 p) {
    float b = sdRoundRect(p, uPanCenter, uPanHalf, uShadowRadii.y);
    if (uCoincide > 0.5) return b;
    float a = sdRoundRect(p, uBtnCenter, uBtnHalf, uShadowRadii.x);
    if (uK <= 0.02) return min(a, b);
    float hu = sdRoundRect(p, uHullCenter, uHullHalf, uShadowRadii.z);
    return max(smin(a, b, uK), hu);
}

float soft(float d, float sigma) {
    return 1.0 / (1.0 + exp(1.702 * d / sigma));
}
""" + GLOW_AGSL + """
half4 main(float2 fc) {
    float dp = sdG2(fc, uPanCenter, uPanHalf, uPanCorner);
    float db;
    float d;
    if (uCoincide > 0.5) {
        db = dp;
        d = dp;
    } else {
        db = sdG2(fc, uBtnCenter, uBtnHalf, uBtnCorner);
        d = (uK <= 0.02) ? min(db, dp) : max(smin(db, dp, uK), sdG2(fc, uHullCenter, uHullHalf, uHullCorner));
    }

    float cov = clamp(0.5 - d, 0.0, 1.0);
    float4 ca = float4(uBtnColor);
    float4 cb = float4(uPanColor);
    if (uCoincide < 0.5 && ca.a >= 0.999 && cb.a < 0.999) {
        float covA = clamp(0.5 - db, 0.0, 1.0) * (1.0 - uCover);
        cb = mix(cb, float4(mix(ca.rgb, cb.rgb, cb.a), ca.a), covA);
    }
    if (uTranslucent <= 0.5 && cov >= 1.0) {
        float w = max(smoothstep(-uBlendWidth, uBlendWidth, db - dp) * uBlend, uCover);
        float4 fill = mix(ca, cb, w);
        return half4(glowOver(fill, fc, d));
    }

    float4 shc = float4(uShadowColor);
    float4 shadow = float4(0.0);
    if (shc.a > 0.0 && (uShadowA.z > 0.0 || uShadowK.z > 0.0)) {
        float sa = 0.0;
        if (uShadowA.z > 0.0) {
            float2 pa = fc - float2(0.0, uShadowA.x);
            float2 qa = abs(pa - uHullCenter) - uHullHalf;
            if (max(qa.x, qa.y) + uShadowInset < uShadowA.y * 4.5) {
                sa += soft(shapeShadow(pa) + uShadowInset, uShadowA.y) * uShadowA.z;
            }
        }
        if (uShadowK.z > 0.0) {
            float2 pk = fc - float2(0.0, uShadowK.x);
            float2 qk = abs(pk - uHullCenter) - uHullHalf;
            if (max(qk.x, qk.y) < uShadowK.y * 4.5) {
                sa += soft(shapeShadow(pk), uShadowK.y) * uShadowK.z;
            }
        }
        if (sa > 0.0) {
            float n = fract(52.9829189 * fract(dot(fc, float2(0.06711056, 0.00583715)))) - 0.5;
            sa = clamp(sa * shc.a + n / 255.0, 0.0, 1.0);
            shadow = float4(shc.rgb * sa, sa);
            if (uTranslucent > 0.5) shadow *= 1.0 - cov;
        }
    }

    if (cov <= 0.0) return half4(shadow);
    float w = max(smoothstep(-uBlendWidth, uBlendWidth, db - dp) * uBlend, uCover);
    float4 fill = mix(ca, cb, w);
    float4 fillP = glowOver(fill, fc, d) * cov;
    return (uTranslucent > 0.5) ? half4(fillP + shadow) : half4(fillP + shadow * (1.0 - fillP.a));
}
"""

internal class SinglePassMetaballShader {
    private val shader = MochiRuntimeShader(MOCHI_SINGLE_PASS_AGSL)
    private val brushCache = RuntimeBrush(shader)
    val brush get() = brushCache

    private val floats = FloatArray(32) { Float.NaN }
    private val colors = IntArray(4)
    private val scratch = FloatArray(32)
    private var initialized = false

    fun update(
        f: MochiMetaballFrame,
        smoothing: Float,
        blendWidth: Float,
        shadow: MochiMetaballShadow,
        colors: MochiMetaballColors,
        touch: Offset,
        glow: Float,
        glowRadius: Float,
        glowColor: Color,
    ) {
        val a = f.a.rect
        val b = f.b.rect
        val bc = g2Corner(f.a.cornerRadius, a.width / 2f, a.height / 2f, smoothing)
        val pc = g2Corner(f.b.cornerRadius, b.width / 2f, b.height / 2f, smoothing)
        val btnCx = a.center.x
        val btnCy = a.center.y
        val btnHw = max(a.width / 2f, 0.5f)
        val btnHh = max(a.height / 2f, 0.5f)
        val panCx = b.center.x
        val panCy = b.center.y
        val panHw = max(b.width / 2f, 0.5f)
        val panHh = max(b.height / 2f, 0.5f)
        val bw = max(blendWidth, 0.5f)
        val k = max(f.fuse, 0.01f)
        val effectiveBlend = if (colors.a.alpha > 0.001f && colors.b.alpha <= 0.001f && f.merge <= 0.001f) 0f else f.blend
        val trans = if (colors.a.alpha < 1f || colors.b.alpha < 1f) 1f else 0f
        val coincide = if (f.aCoincidesB) 1f else 0f
        val saSigma = max(shadow.ambientSigma, 0.5f)
        val skSigma = max(shadow.keySigma, 0.5f)
        val clampedGlow = glow.coerceIn(0f, 1f)
        val clampedGlowR = max(glowRadius, 1f)
        val btnArgb = colors.a.toArgb()
        val panArgb = colors.b.toArgb()
        val shArgb = colors.shadow.toArgb()
        val glowArgb = glowColor.toArgb()

        val hullLoX = min(btnCx - btnHw, panCx - panHw)
        val hullLoY = min(btnCy - btnHh, panCy - panHh)
        val hullHiX = max(btnCx + btnHw, panCx + panHw)
        val hullHiY = max(btnCy + btnHh, panCy + panHh)
        val hullCx = (hullLoX + hullHiX) * 0.5f
        val hullCy = (hullLoY + hullHiY) * 0.5f
        val hullHw = (hullHiX - hullLoX) * 0.5f
        val hullHh = (hullHiY - hullLoY) * 0.5f
        val useBtnCorner = bc.extent < pc.extent
        val hullCornerExt = min(if (useBtnCorner) bc.extent else pc.extent, min(hullHw, hullHh))
        val hullCornerExp = if (useBtnCorner) bc.exponent else pc.exponent
        val btnShadowR = f.a.cornerRadius.coerceIn(0f, min(btnHw, btnHh))
        val panShadowR = f.b.cornerRadius.coerceIn(0f, min(panHw, panHh))
        val hullShadowR = min(min(btnShadowR, panShadowR), min(hullHw, hullHh))

        val s = scratch
        s[0] = btnCx
        s[1] = btnCy
        s[2] = btnHw
        s[3] = btnHh
        s[4] = bc.extent
        s[5] = bc.exponent
        s[6] = panCx
        s[7] = panCy
        s[8] = panHw
        s[9] = panHh
        s[10] = pc.extent
        s[11] = pc.exponent
        s[12] = k
        s[13] = effectiveBlend
        s[14] = f.merge
        s[15] = trans
        s[16] = bw
        s[17] = shadow.ambientOffset
        s[18] = saSigma
        s[19] = shadow.ambientAlpha
        s[20] = shadow.keyOffset
        s[21] = skSigma
        s[22] = shadow.keyAlpha
        s[23] = shadow.ambientInset
        s[24] = touch.x
        s[25] = touch.y
        s[26] = clampedGlow
        s[27] = clampedGlowR
        s[28] = btnShadowR
        s[29] = panShadowR
        s[30] = hullShadowR
        s[31] = coincide

        val colorsMatch = initialized &&
            this.colors[0] == btnArgb &&
            this.colors[1] == panArgb &&
            this.colors[2] == shArgb &&
            this.colors[3] == glowArgb
        var floatsMatch = true
        for (i in 0 until 32) {
            if (floats[i] != s[i]) {
                floatsMatch = false
                floats[i] = s[i]
            }
        }
        if (colorsMatch && floatsMatch) return

        initialized = true
        this.colors[0] = btnArgb
        this.colors[1] = panArgb
        this.colors[2] = shArgb
        this.colors[3] = glowArgb
        shader.setFloatUniform("uBtnCenter", btnCx, btnCy)
        shader.setFloatUniform("uBtnHalf", btnHw, btnHh)
        shader.setFloatUniform("uBtnCorner", bc.extent, bc.exponent)
        shader.setFloatUniform("uPanCenter", panCx, panCy)
        shader.setFloatUniform("uPanHalf", panHw, panHh)
        shader.setFloatUniform("uPanCorner", pc.extent, pc.exponent)
        shader.setFloatUniform("uHullCenter", hullCx, hullCy)
        shader.setFloatUniform("uHullHalf", hullHw, hullHh)
        shader.setFloatUniform("uHullCorner", hullCornerExt, hullCornerExp)
        shader.setFloatUniform("uShadowRadii", btnShadowR, panShadowR, hullShadowR)
        shader.setFloatUniform("uK", k)
        shader.setFloatUniform("uBlend", effectiveBlend)
        shader.setFloatUniform("uCover", f.merge)
        shader.setFloatUniform("uTranslucent", trans)
        shader.setFloatUniform("uCoincide", coincide)
        shader.setFloatUniform("uBlendWidth", bw)
        shader.setFloatUniform("uShadowA", shadow.ambientOffset, saSigma, shadow.ambientAlpha)
        shader.setFloatUniform("uShadowK", shadow.keyOffset, skSigma, shadow.keyAlpha)
        shader.setFloatUniform("uShadowInset", shadow.ambientInset)
        shader.setFloatUniform("uTouch", touch.x, touch.y)
        shader.setFloatUniform("uGlow", clampedGlow)
        shader.setFloatUniform("uGlowR", clampedGlowR)
        shader.setColorUniform("uBtnColor", btnArgb)
        shader.setColorUniform("uPanColor", panArgb)
        shader.setColorUniform("uShadowColor", shArgb)
        shader.setColorUniform("uGlowColor", glowArgb)
    }
}
