// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.collection.LruCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.kyant.capsule.path.PathSegment
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan
import ui.feice.mochi.shape.MochiContinuity

internal const val CornerMaskPadding = 4f

/**
 * 真 G2 连续曲率左上角外楔形遮罩缓存（移植自 Cirro `CornerMaskCache` 并对接 [MochiContinuity]）。
 * G2 圆角控制点对半径严格线性齐次，形状仅取决于无量纲比 `(tW, tH)`；
 * 使用固定基准半径 [BASE_RADIUS] 生成 `ALPHA_8` 离屏纹理并按 `clampedRadius / BASE_RADIUS` 缩放擦除，
 * 标准区间全局仅生成唯一 1 张纹理，彻底消除动态圆角转场期间主线程逐帧 `Bitmap.createBitmap` 分配风暴。
 */
internal object NavCornerMaskCache {
    internal const val BASE_RADIUS = 128f
    private const val T_STEPS = 32
    private const val MAX_PIXELS = 512 * 1024

    private val cache = object : LruCache<Int, ImageBitmap>(MAX_PIXELS) {
        override fun sizeOf(key: Int, value: ImageBitmap): Int = value.width * value.height
    }

    internal val cachedCount: Int
        get() = synchronized(cache) { cache.snapshot().size }

    internal fun clearForTest() {
        synchronized(cache) { cache.evictAll() }
    }

    fun obtain(radiusPx: Float, width: Float, height: Float): ImageBitmap? {
        if (radiusPx <= 0f || width <= 0f || height <= 0f || !radiusPx.isFinite()) return null
        val clampedRadius = min(radiusPx, min(width, height) * 0.5f)
        if (clampedRadius <= 0f) return null
        val tW = ((width * 0.5f - clampedRadius) / clampedRadius).coerceIn(0f, 1f)
        val tH = ((height * 0.5f - clampedRadius) / clampedRadius).coerceIn(0f, 1f)
        return obtainCanonical(tW, tH)
    }

    fun obtainCanonical(tW: Float, tH: Float): ImageBitmap? {
        val tWKey = (tW.coerceIn(0f, 1f) * T_STEPS).roundToInt()
        val tHKey = (tH.coerceIn(0f, 1f) * T_STEPS).roundToInt()
        val key = (tWKey shl 8) or tHKey

        synchronized(cache) {
            cache[key]?.let { return it }
        }

        val bitmap = createCornerMask(
            radius = BASE_RADIUS,
            tW = tWKey.toFloat() / T_STEPS,
            tH = tHKey.toFloat() / T_STEPS,
        ) ?: return null
        synchronized(cache) {
            cache[key]?.let { return it }
            cache.put(key, bitmap)
        }
        return bitmap
    }
}

internal fun DrawScope.drawG2CornerMasks(bounds: Rect, tl: Float, tr: Float, br: Float, bl: Float, colorFilter: ColorFilter? = null) {
    val w = bounds.width
    val h = bounds.height
    if (w <= 0f || h <= 0f) return
    val halfMin = min(w, h) * 0.5f
    if (halfMin <= 0f) return

    fun drawOne(rawRadius: Float, mirrorX: Boolean, mirrorY: Boolean) {
        if (rawRadius <= 0f || !rawRadius.isFinite()) return
        val clampedRadius = min(rawRadius, halfMin)
        if (clampedRadius <= 0f) return
        val tW = ((w * 0.5f - clampedRadius) / clampedRadius).coerceIn(0f, 1f)
        val tH = ((h * 0.5f - clampedRadius) / clampedRadius).coerceIn(0f, 1f)
        val mask = NavCornerMaskCache.obtainCanonical(tW, tH) ?: return
        val scale = clampedRadius / NavCornerMaskCache.BASE_RADIUS
        drawCornerMask(mask, bounds, mirrorX = mirrorX, mirrorY = mirrorY, colorFilter = colorFilter, scale = scale)
    }

    drawOne(tl, mirrorX = false, mirrorY = false)
    drawOne(tr, mirrorX = true, mirrorY = false)
    drawOne(br, mirrorX = true, mirrorY = true)
    drawOne(bl, mirrorX = false, mirrorY = true)
}

private fun DrawScope.drawCornerMask(
    mask: ImageBitmap,
    bounds: Rect,
    mirrorX: Boolean,
    mirrorY: Boolean,
    colorFilter: ColorFilter?,
    scale: Float = 1f,
) {
    val blend = if (colorFilter == null) BlendMode.DstOut else BlendMode.SrcOver
    if (!mirrorX && !mirrorY && scale == 1f) {
        drawImage(
            image = mask,
            topLeft = bounds.topLeft - Offset(CornerMaskPadding, CornerMaskPadding),
            colorFilter = colorFilter,
            blendMode = blend,
        )
        return
    }
    val canvas = drawContext.canvas
    canvas.save()
    try {
        canvas.translate(
            if (mirrorX) bounds.right else bounds.left,
            if (mirrorY) bounds.bottom else bounds.top,
        )
        canvas.scale(
            if (mirrorX) -scale else scale,
            if (mirrorY) -scale else scale,
        )
        drawImage(
            image = mask,
            topLeft = Offset(-CornerMaskPadding, -CornerMaskPadding),
            colorFilter = colorFilter,
            blendMode = blend,
        )
    } finally {
        canvas.restore()
    }
}

private fun createCornerMask(radius: Float, tW: Float, tH: Float): ImageBitmap? {
    val boxW = 2.0 * radius * (1.0 + tW)
    val boxH = 2.0 * radius * (1.0 + tH)
    val segments = MochiContinuity.createRoundedRectanglePathSegments(
        width = boxW,
        height = boxH,
        topLeft = radius.toDouble(),
        topRight = 0.0,
        bottomRight = 0.0,
        bottomLeft = 0.0,
    )
    if (segments.isEmpty()) return null

    // 提取左上角曲线段：从左直边 (0, maxY) 顺时针行进至顶直边 (maxX, 0)，遇到顶直边轴向连接线即停止
    var cornerEndIndex = 0
    var maxX = 0f
    var maxY = 0f
    for (i in segments.indices) {
        val seg = segments[i]
        if (i > 0 && seg is PathSegment.Line && abs(seg.from.y) < 1e-4 && abs(seg.to.y) < 1e-4) {
            break
        }
        cornerEndIndex = i + 1
        maxX = maxOf(maxX, seg.from.x.toFloat(), seg.to.x.toFloat())
        maxY = maxOf(maxY, seg.from.y.toFloat(), seg.to.y.toFloat())
    }
    if (cornerEndIndex == 0 || maxX <= 0f || maxY <= 0f) return null

    val bmpW = ceil(maxX + CornerMaskPadding + 1f).toInt()
    val bmpH = ceil(maxY + CornerMaskPadding + 1f).toInt()
    if (bmpW <= 0 || bmpH <= 0) return null

    val pad = CornerMaskPadding
    val path = Path()
    val first = segments[0]
    var curX = first.from.x
    var curY = first.from.y
    path.moveTo(curX.toFloat() + pad, curY.toFloat() + pad)

    for (i in 0 until cornerEndIndex) {
        when (val s = segments[i]) {
            is PathSegment.Line -> {
                curX = s.to.x
                curY = s.to.y
                path.lineTo(curX.toFloat() + pad, curY.toFloat() + pad)
            }

            is PathSegment.Cubic -> {
                curX = s.p3.x
                curY = s.p3.y
                path.cubicTo(
                    s.p1.x.toFloat() + pad,
                    s.p1.y.toFloat() + pad,
                    s.p2.x.toFloat() + pad,
                    s.p2.y.toFloat() + pad,
                    curX.toFloat() + pad,
                    curY.toFloat() + pad,
                )
            }

            is PathSegment.Arc -> {
                if (abs(s.sweepAngle) >= 1e-9 && s.radius >= 1e-4) {
                    if (abs(s.from.x - curX) >= 1e-3 || abs(s.from.y - curY) >= 1e-3) {
                        curX = s.from.x
                        curY = s.from.y
                        path.lineTo(curX.toFloat() + pad, curY.toFloat() + pad)
                    }
                    val n = ceil(abs(s.sweepAngle) / (PI / 2.0) - 1e-9).toInt().coerceAtLeast(1)
                    val step = s.sweepAngle / n
                    val k = 4.0 / 3.0 * tan(step / 4.0) * s.radius
                    var a = s.startAngle
                    for (segIdx in 0 until n) {
                        val b = a + step
                        val ex = s.center.x + s.radius * cos(b)
                        val ey = s.center.y + s.radius * sin(b)
                        path.cubicTo(
                            (curX - k * sin(a)).toFloat() + pad,
                            (curY + k * cos(a)).toFloat() + pad,
                            (ex + k * sin(b)).toFloat() + pad,
                            (ey - k * cos(b)).toFloat() + pad,
                            ex.toFloat() + pad,
                            ey.toFloat() + pad,
                        )
                        curX = ex
                        curY = ey
                        a = b
                    }
                }
            }

            else -> Unit
        }
    }

    // 延伸越过相邻两条直边 CornerMaskPadding，防止亚像素偏移或双线性过滤在裁切边缘残留 1px 接缝
    path.lineTo(maxX + pad, 0f)
    path.lineTo(0f, 0f)
    path.lineTo(0f, maxY + pad)
    path.close()

    return rasterizeCornerMask(bmpW, bmpH, path)
}

internal expect fun rasterizeCornerMask(width: Int, height: Int, path: Path): ImageBitmap
