// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import com.kyant.capsule.Continuity
import com.kyant.capsule.ContinuousCapsule
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.capsule.continuities.G1Continuity
import com.kyant.capsule.continuities.G2Continuity
import com.kyant.capsule.continuities.G2ContinuityProfile
import com.kyant.capsule.continuities.lerp
import com.kyant.capsule.core.CubicBezier
import com.kyant.capsule.core.Point
import com.kyant.capsule.path.PathSegment
import com.kyant.capsule.path.PathSegmentsBuilder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * 库里所有圆角使用的平滑曲线，直边与圆弧之间没有生硬的转折。由 [Capsule](https://github.com/Kyant0/Capsule) 提供。
 * 一般直接用 [MochiRoundedRectangle]，需要自己创建 `ContinuousRoundedRectangle` 时再传入它。
 */
@Stable
public object MochiContinuity : Continuity {
    override fun createRoundedRectanglePathSegments(
        width: Double,
        height: Double,
        topLeft: Double,
        topRight: Double,
        bottomRight: Double,
        bottomLeft: Double,
    ): List<PathSegment> = createRoundedRectanglePathSegments(
        width = width,
        height = height,
        topLeft = topLeft,
        topRight = topRight,
        bottomRight = bottomRight,
        bottomLeft = bottomLeft,
        smoothing = 1.0,
    )

    /** smoothing 0 = 普通圆弧，1 = 连续圆角，中间按 Kyant 的曲线参数插值，动画里不会突然换一种轮廓 */
    internal fun createRoundedRectanglePathSegments(
        width: Double,
        height: Double,
        topLeft: Double,
        topRight: Double,
        bottomRight: Double,
        bottomLeft: Double,
        smoothing: Double,
    ): List<PathSegment> {
        if (width <= 0.0 || height <= 0.0 || !width.isFinite() || !height.isFinite()) {
            return emptyList()
        }
        val halfMin = min(width, height) * 0.5
        val tl = cleanCornerRadius(topLeft, halfMin)
        val tr = cleanCornerRadius(topRight, halfMin)
        val br = cleanCornerRadius(bottomRight, halfMin)
        val bl = cleanCornerRadius(bottomLeft, halfMin)
        val s = if (smoothing.isNaN()) 1.0 else smoothing.coerceIn(0.0, 1.0)
        if (s >= 1.0 && tl == tr && tr == br && br == bl) {
            return Continuity.Default.createRoundedRectanglePathSegments(width, height, tl, tl, tl, tl)
        }
        val profile: G2ContinuityProfile
        val capsuleProfile: G2ContinuityProfile
        when {
            s >= 1.0 -> {
                profile = G2ContinuityProfile.RoundedRectangle
                capsuleProfile = G2ContinuityProfile.Capsule
            }

            s <= 0.0 -> {
                profile = G2ContinuityProfile.G1Equivalent
                capsuleProfile = G2ContinuityProfile.G1Equivalent
            }

            else -> {
                profile = lerp(G2ContinuityProfile.G1Equivalent, G2ContinuityProfile.RoundedRectangle, s)
                capsuleProfile = lerp(G2ContinuityProfile.G1Equivalent, G2ContinuityProfile.Capsule, s)
            }
        }
        return buildG2RoundedRectangleSegments(width, height, tl, tr, br, bl, profile, capsuleProfile)
    }

    // 主线程独占无锁 128 项 LRU + 64 槽 2-hit 晋升过滤器：动画形变的一次性尺寸不污染静态卡片缓存
    private val mainOutlineCache = newOutlineLru(OutlineCacheCapacity)
    private val mainProbation = LongArray(ProbationSize)

    // 后台线程与纯 JVM 测试环境专用同步缓存（按需懒加载，与主线程快路径彻底隔离零数据竞争）
    private val bgOutlineCache: LinkedHashMap<OutlineKey, Outline.Generic> by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        newOutlineLru(OutlineCacheCapacity)
    }
    private val bgProbation: LongArray by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        LongArray(ProbationSize)
    }

    // 轮廓按 [toConvexPath] 拼：Kyant 默认拼出来的路径在 Skia 看来不是凸的，见那里的说明。胶囊也走这里（半径 = 短边一半）
    override fun createRoundedRectangleOutline(
        size: Size,
        topLeft: Float,
        topRight: Float,
        bottomRight: Float,
        bottomLeft: Float,
    ): Outline {
        if (topLeft <= 0f && topRight <= 0f && bottomRight <= 0f && bottomLeft <= 0f) {
            return Outline.Rectangle(size.toRect())
        }
        val cacheable = size.width.isFinite() &&
            size.height.isFinite() &&
            size.width > 0f &&
            size.height > 0f &&
            size.width <= MaxCacheableExtentPx &&
            size.height <= MaxCacheableExtentPx
        if (!cacheable) {
            return buildOutline(size, topLeft, topRight, bottomRight, bottomLeft)
        }
        // 尺寸与圆角按 0.5px 量化（误差 <= 0.25px 肉眼不可辨），提高静态元素缓存命中率
        val wQ = (size.width * 2f).roundToInt().coerceAtLeast(1)
        val hQ = (size.height * 2f).roundToInt().coerceAtLeast(1)
        val tlQ = if (topLeft <= 0f) 0 else (topLeft * 2f).roundToInt()
        val trQ = if (topRight <= 0f) 0 else (topRight * 2f).roundToInt()
        val brQ = if (bottomRight <= 0f) 0 else (bottomRight * 2f).roundToInt()
        val blQ = if (bottomLeft <= 0f) 0 else (bottomLeft * 2f).roundToInt()
        if (tlQ == 0 && trQ == 0 && brQ == 0 && blQ == 0) {
            return buildOutline(size, topLeft, topRight, bottomRight, bottomLeft)
        }
        val key = OutlineKey(wQ, hQ, tlQ, trQ, brQ, blQ)
        val fp = outlineFingerprint(wQ, hQ, tlQ, trQ, brQ, blQ)
        val slot = probationSlot(fp)
        val qSize = Size(wQ * 0.5f, hQ * 0.5f)
        val qTl = tlQ * 0.5f
        val qTr = trQ * 0.5f
        val qBr = brQ * 0.5f
        val qBl = blQ * 0.5f
        if (isShapeMainThread()) {
            mainOutlineCache[key]?.let { return it }
            val promote = mainProbation[slot] == fp
            if (!promote) mainProbation[slot] = fp
            val built = buildOutline(qSize, qTl, qTr, qBr, qBl)
            if (promote) mainOutlineCache[key] = built
            return built
        }
        val promote: Boolean
        synchronized(bgOutlineCache) {
            bgOutlineCache[key]?.let { return it }
            promote = bgProbation[slot] == fp
            if (!promote) bgProbation[slot] = fp
        }
        val built = buildOutline(qSize, qTl, qTr, qBr, qBl)
        if (promote) {
            synchronized(bgOutlineCache) {
                bgOutlineCache[key] = built
            }
        }
        return built
    }

    private fun buildOutline(size: Size, topLeft: Float, topRight: Float, bottomRight: Float, bottomLeft: Float): Outline.Generic =
        Outline.Generic(
            createRoundedRectanglePathSegments(
                size.width.toDouble(),
                size.height.toDouble(),
                topLeft.toDouble(),
                topRight.toDouble(),
                bottomRight.toDouble(),
                bottomLeft.toDouble(),
            ).toConvexPath(),
        )

    override fun createCapsuleOutline(size: Size): Outline {
        val r = size.minDimension / 2f
        return createRoundedRectangleOutline(size, r, r, r, r)
    }

    override fun lerp(stop: Continuity, fraction: Double): Continuity {
        val t = if (fraction.isNaN()) 0.0 else fraction.coerceIn(0.0, 1.0)
        if (t <= 0.0 || stop === this || stop == Continuity.Default) return this
        if (t >= 1.0 && stop !is G2Continuity) return stop
        return when (stop) {
            is G1Continuity -> InterpolatedG2Continuity(
                profile = lerp(G2ContinuityProfile.RoundedRectangle, G2ContinuityProfile.G1Equivalent, t),
                capsuleProfile = lerp(G2ContinuityProfile.Capsule, G2ContinuityProfile.G1Equivalent, t),
            )

            is G2Continuity -> InterpolatedG2Continuity(
                profile = lerp(G2ContinuityProfile.RoundedRectangle, stop.profile, t),
                capsuleProfile = lerp(G2ContinuityProfile.Capsule, stop.capsuleProfile, t),
            )

            is InterpolatedG2Continuity -> InterpolatedG2Continuity(
                profile = lerp(G2ContinuityProfile.RoundedRectangle, stop.profile, t),
                capsuleProfile = lerp(G2ContinuityProfile.Capsule, stop.capsuleProfile, t),
            )

            else -> Continuity.Default.lerp(stop, fraction)
        }
    }

    override fun toString(): String = "MochiContinuity"
}

private data class InterpolatedG2Continuity(val profile: G2ContinuityProfile, val capsuleProfile: G2ContinuityProfile) : Continuity {
    override fun createRoundedRectanglePathSegments(
        width: Double,
        height: Double,
        topLeft: Double,
        topRight: Double,
        bottomRight: Double,
        bottomLeft: Double,
    ): List<PathSegment> {
        if (width <= 0.0 || height <= 0.0 || !width.isFinite() || !height.isFinite()) return emptyList()
        val halfMin = min(width, height) * 0.5
        return buildG2RoundedRectangleSegments(
            width = width,
            height = height,
            tl = cleanCornerRadius(topLeft, halfMin),
            tr = cleanCornerRadius(topRight, halfMin),
            br = cleanCornerRadius(bottomRight, halfMin),
            bl = cleanCornerRadius(bottomLeft, halfMin),
            profile = profile,
            capsuleProfile = capsuleProfile,
        )
    }

    override fun createRoundedRectangleOutline(
        size: Size,
        topLeft: Float,
        topRight: Float,
        bottomRight: Float,
        bottomLeft: Float,
    ): Outline {
        if (topLeft <= 0f && topRight <= 0f && bottomRight <= 0f && bottomLeft <= 0f) {
            return Outline.Rectangle(size.toRect())
        }
        return Outline.Generic(
            createRoundedRectanglePathSegments(
                size.width.toDouble(),
                size.height.toDouble(),
                topLeft.toDouble(),
                topRight.toDouble(),
                bottomRight.toDouble(),
                bottomLeft.toDouble(),
            ).toConvexPath(),
        )
    }

    override fun lerp(stop: Continuity, fraction: Double): Continuity {
        val t = if (fraction.isNaN()) 0.0 else fraction.coerceIn(0.0, 1.0)
        if (t <= 0.0 || stop == this) return this
        if (t >= 1.0 && stop !is G2Continuity) return stop
        return when (stop) {
            is MochiContinuity -> InterpolatedG2Continuity(
                profile = lerp(profile, G2ContinuityProfile.RoundedRectangle, t),
                capsuleProfile = lerp(capsuleProfile, G2ContinuityProfile.Capsule, t),
            )

            is G1Continuity -> InterpolatedG2Continuity(
                profile = lerp(profile, G2ContinuityProfile.G1Equivalent, t),
                capsuleProfile = lerp(capsuleProfile, G2ContinuityProfile.G1Equivalent, t),
            )

            is G2Continuity -> InterpolatedG2Continuity(
                profile = lerp(profile, stop.profile, t),
                capsuleProfile = lerp(capsuleProfile, stop.capsuleProfile, t),
            )

            is InterpolatedG2Continuity -> InterpolatedG2Continuity(
                profile = lerp(profile, stop.profile, t),
                capsuleProfile = lerp(capsuleProfile, stop.capsuleProfile, t),
            )

            else -> G2Continuity(profile, capsuleProfile).lerp(stop, fraction)
        }
    }
}

/** 轮廓 LRU 缓存上限 */
private const val OutlineCacheCapacity = 128

/** 2-hit 晋升过滤器槽位数（2 的幂） */
internal const val ProbationSize = 64
private const val ProbationMask = ProbationSize - 1

/** 允许进入 0.5px 量化缓存的最大边长（px） */
internal const val MaxCacheableExtentPx = 32768f

internal fun isShapeMainThread(): Boolean = isOutlineCacheOwner()

internal expect fun isOutlineCacheOwner(): Boolean

internal fun probationSlot(fp: Long): Int = (fp.toInt() xor (fp ushr 32).toInt()) and ProbationMask

internal fun mixShapeLong(v: Long): Long {
    var x = v
    x = (x xor (x ushr 30)) * -4658895280553007687L
    x = (x xor (x ushr 27)) * -7723592293110705685L
    x = x xor (x ushr 31)
    return if (x == 0L) 1L else x
}

private fun outlineFingerprint(wQ: Int, hQ: Int, tlQ: Int, trQ: Int, brQ: Int, blQ: Int): Long {
    var h = (wQ.toLong() shl 32) xor (hQ.toLong() and 0xFFFFFFFFL)
    h = mixShapeLong(h xor ((tlQ.toLong() shl 32) xor (trQ.toLong() and 0xFFFFFFFFL)))
    return mixShapeLong(h xor ((brQ.toLong() shl 32) xor (blQ.toLong() and 0xFFFFFFFFL)))
}

private fun newOutlineLru(capacity: Int): LinkedHashMap<OutlineKey, Outline.Generic> =
    object : LinkedHashMap<OutlineKey, Outline.Generic>(capacity, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<OutlineKey, Outline.Generic>?): Boolean = size > capacity
    }

private data class OutlineKey(val wQ: Int, val hQ: Int, val tlQ: Int, val trQ: Int, val brQ: Int, val blQ: Int)

/**
 * 圆角平滑的矩形，库里的卡片和按钮都使用它。半径达到短边一半时变成胶囊形。
 *
 * @param radius 圆角半径。
 */
@Stable
@Suppress("FunctionName")
public fun MochiRoundedRectangle(radius: Dp): ContinuousRoundedRectangle = ContinuousRoundedRectangle(radius, MochiContinuity)

/** 胶囊：和 [MochiRoundedRectangle] 半径拉满时一致 */
public val MochiCapsule: Shape = ContinuousCapsule(MochiContinuity)

/**
 * 把 G2 轮廓的分段拼成一条 Skia 认得出「凸」的闭合路径。
 *
 * Kyant 自带的 toPath 拼出来的卡片、胶囊路径，在 Skia 看来大多不是凸的（真机实测 `isConvex` = false）：
 * G2 曲线在两段之间的接口处切线完全共线（这正是曲率连续的做法），换成 float 后两边控制线的叉积
 * 落在 ±1e-3 附近，算出一个微小的反向转角，Skia 就判成凹的。不是凸的大路径 GPU 走不了快速的凸多边形抗锯齿：
 * 小的进路径图集，大的退到 CPU 上画遮罩再上传纹理，滚动时位置带小数，遮罩每帧重新生成
 * （主题页一张 1104 宽的卡片，每帧约一张遮罩上传）。
 *
 * 做法：圆弧按不超过 90° 一段换成三次贝塞尔（和圆的径向误差约 0.03%），整条轮廓只用直线和三次贝塞尔；
 * 每个接口两边的切线几乎共线时，把两边的控制点沿内法线挪 [JointNudge]（远小于一个像素），
 * 接口处的转角稳定落在凸的一侧，浮点误差翻不过来。长度近乎为 0 的段跳过，最后 close。整圈的 Circle 段直接加圆
 */
internal fun List<PathSegment>.toConvexPath(): Path = Path().also { buildConvexPathInto(it, 0f, 0f) }

/**
 * 直接把 G2 轮廓的分段写入 [path]（平移 [offsetX], [offsetY]），复用线程局部原生数组工作区，
 * 避免每帧自绘圆角时创建临时 [Path]、[DoubleArray] 与装箱对象。
 */
internal fun List<PathSegment>.buildConvexPathInto(path: Path, offsetX: Float = 0f, offsetY: Float = 0f) {
    if (isEmpty()) return
    first().let { s ->
        if (s is PathSegment.Circle) {
            path.addOval(Rect(Offset(s.center.x.toFloat() + offsetX, s.center.y.toFloat() + offsetY), s.radius.toFloat()))
            return
        }
    }
    val scratch = convexScratch.get()!!
    var count = 0
    var x0 = first().from.x
    var y0 = first().from.y

    fun pushLine(tx: Double, ty: Double) {
        scratch.ensureCapacity(count)
        val base = count * 8
        val pts = scratch.pts
        pts[base] = x0
        pts[base + 1] = y0
        pts[base + 2] = x0
        pts[base + 3] = y0
        pts[base + 4] = tx
        pts[base + 5] = ty
        pts[base + 6] = tx
        pts[base + 7] = ty
        scratch.lines[count] = true
        count++
        x0 = tx
        y0 = ty
    }

    fun cubic(x1: Double, y1: Double, x2: Double, y2: Double, x3: Double, y3: Double) {
        if (abs(x3 - x0) < Epsilon && abs(y3 - y0) < Epsilon && abs(x1 - x0) < Epsilon && abs(y1 - y0) < Epsilon) return
        scratch.ensureCapacity(count)
        val base = count * 8
        val pts = scratch.pts
        pts[base] = x0
        pts[base + 1] = y0
        pts[base + 2] = x1
        pts[base + 3] = y1
        pts[base + 4] = x2
        pts[base + 5] = y2
        pts[base + 6] = x3
        pts[base + 7] = y3
        scratch.lines[count] = false
        count++
        x0 = x3
        y0 = y3
    }

    for (i in indices) {
        when (val s = this[i]) {
            is PathSegment.Line -> {
                if (abs(s.to.x - x0) < Epsilon && abs(s.to.y - y0) < Epsilon) continue
                pushLine(s.to.x, s.to.y)
            }

            is PathSegment.Cubic -> cubic(s.p1.x, s.p1.y, s.p2.x, s.p2.y, s.p3.x, s.p3.y)

            is PathSegment.Arc -> {
                if (abs(s.sweepAngle) < 1e-9 || s.radius < Epsilon) continue
                // MochiContinuity 已修复上游 capsule:2.1.3 右上角圆弧起点错位，此处仅对外部传入的分段做与 arcTo 一致的防御衔接
                if (abs(s.from.x - x0) >= Epsilon || abs(s.from.y - y0) >= Epsilon) {
                    pushLine(s.from.x, s.from.y)
                }
                val n = ceil(abs(s.sweepAngle) / (PI / 2) - 1e-9).toInt().coerceAtLeast(1)
                val step = s.sweepAngle / n
                val k = 4.0 / 3.0 * tan(step / 4) * s.radius
                var a = s.startAngle
                for (seg in 0 until n) {
                    val b = a + step
                    // 终点按角度算，和 Kyant 用 arcTo 画到的位置一致（下一段贝塞尔从当前点接着画，它自己记的起点不用）
                    val ex = s.center.x + s.radius * cos(b)
                    val ey = s.center.y + s.radius * sin(b)
                    cubic(x0 - k * sin(a), y0 + k * cos(a), ex + k * sin(b), ey - k * cos(b), ex, ey)
                    a = b
                }
            }

            else -> {
                if (offsetX == 0f && offsetY == 0f) {
                    for (seg in this) seg.drawTo(path)
                } else {
                    val tmp = Path()
                    for (seg in this) seg.drawTo(tmp)
                    path.addPath(tmp, Offset(offsetX, offsetY))
                }
                return
            }
        }
    }
    if (count == 0) return
    val pts = scratch.pts
    val lines = scratch.lines
    nudgeJoints(pts, lines, count)
    if (offsetX == 0f && offsetY == 0f) {
        path.moveTo(pts[0].toFloat(), pts[1].toFloat())
        for (i in 0 until count) {
            val base = i * 8
            if (lines[i]) {
                path.lineTo(pts[base + 6].toFloat(), pts[base + 7].toFloat())
            } else {
                path.cubicTo(
                    pts[base + 2].toFloat(),
                    pts[base + 3].toFloat(),
                    pts[base + 4].toFloat(),
                    pts[base + 5].toFloat(),
                    pts[base + 6].toFloat(),
                    pts[base + 7].toFloat(),
                )
            }
        }
    } else {
        path.moveTo(pts[0].toFloat() + offsetX, pts[1].toFloat() + offsetY)
        for (i in 0 until count) {
            val base = i * 8
            if (lines[i]) {
                path.lineTo(pts[base + 6].toFloat() + offsetX, pts[base + 7].toFloat() + offsetY)
            } else {
                path.cubicTo(
                    pts[base + 2].toFloat() + offsetX,
                    pts[base + 3].toFloat() + offsetY,
                    pts[base + 4].toFloat() + offsetX,
                    pts[base + 5].toFloat() + offsetY,
                    pts[base + 6].toFloat() + offsetX,
                    pts[base + 7].toFloat() + offsetY,
                )
            }
        }
    }
    path.close()
}

private class ConvexScratch {
    var pts = DoubleArray(32 * 8)
    var lines = BooleanArray(32)

    fun ensureCapacity(segIndex: Int) {
        if (segIndex >= lines.size) {
            val next = lines.size * 2
            pts = pts.copyOf(next * 8)
            lines = lines.copyOf(next)
        }
    }
}

private val convexScratch = object : ThreadLocal<ConvexScratch>() {
    override fun initialValue(): ConvexScratch = ConvexScratch()
}

/** 接口两边切线几乎共线时，两边贝塞尔的控制点沿内法线挪一点（直线没有控制点，不动；Kyant 的直线都正好沿坐标轴，本身没有误差） */
private fun nudgeJoints(pts: DoubleArray, lines: BooleanArray, count: Int) {
    // 走向：按控制多边形的有向面积，>0 是屏幕坐标里的顺时针，内法线 = 切线顺时针转 90°
    var area = 0.0
    for (i in 0 until count) {
        val base = i * 8
        for (j in 0 until 3) {
            val k = base + j * 2
            area += pts[k] * pts[k + 3] - pts[k + 2] * pts[k + 1]
        }
    }
    val turn = if (area >= 0) 1.0 else -1.0
    for (i in 0 until count) {
        val next = (i + 1) % count
        val aBase = i * 8
        val bBase = next * 8
        // 进来的切线：终点减去最后一个不重合的控制点；出去的切线：第一个不重合的控制点减去起点
        var ux = 0.0
        var uy = 0.0
        for (j in 2 downTo 0) {
            val dx = pts[aBase + 6] - pts[aBase + j * 2]
            val dy = pts[aBase + 7] - pts[aBase + j * 2 + 1]
            if (abs(dx) >= Epsilon || abs(dy) >= Epsilon) {
                ux = dx
                uy = dy
                break
            }
        }
        var vx = 0.0
        var vy = 0.0
        for (j in 1..3) {
            val dx = pts[bBase + j * 2] - pts[bBase]
            val dy = pts[bBase + j * 2 + 1] - pts[bBase + 1]
            if (abs(dx) >= Epsilon || abs(dy) >= Epsilon) {
                vx = dx
                vy = dy
                break
            }
        }
        val lu = hypot(ux, uy)
        val lv = hypot(vx, vy)
        if (lu < Epsilon || lv < Epsilon) continue
        val cross = (ux * vy - uy * vx) / (lu * lv)
        val dot = (ux * vx + uy * vy) / (lu * lv)
        // 两边都正好沿同一条坐标轴（直边和贴边的控制点）：换成 float 也还是严格共线，不用挪，挪了反而把贴边的控制点拐出凹角。
        // 斜着共线的（比如胶囊 45° 处）在 double 里叉积可能正好是 0，换成 float 就不是了，照样要挪
        if ((ux == 0.0 && vx == 0.0) || (uy == 0.0 && vy == 0.0) || abs(cross) > JointCollinear || dot < 0) continue
        // 内法线（单位向量）：切线方向转 90°，转向跟着轮廓走向
        val nx = -uy / lu * turn
        val ny = ux / lu * turn
        // 至少挪过几个 float 的最小间隔：坐标大、控制柄短时按比例挪的量会被 float 舍掉
        val floor = JointUlps * Math.ulp(maxOf(abs(pts[aBase + 6]), abs(pts[aBase + 7])).toFloat()).toDouble()
        if (!lines[i]) {
            val d = maxOf(JointNudge * lu, floor)
            pts[aBase + 4] += nx * d
            pts[aBase + 5] += ny * d
        }
        if (!lines[next]) {
            val d = maxOf(JointNudge * lv, floor)
            pts[bBase + 2] += nx * d
            pts[bBase + 3] += ny * d
        }
    }
}

/** 接口两边切线夹角的正弦小于这个就算共线 */
private const val JointCollinear = 1e-3

/** 共线接口处控制点往里挪的量（占控制柄长度的比例），见 [toConvexPath] */
private const val JointNudge = 1e-4

/** 共线接口处控制点至少往里挪几个 float 最小间隔 */
private const val JointUlps = 8

/** 小于这个距离（px）的点当成同一个点 */
private const val Epsilon = 1e-3

/** 判定单角达到半短边胶囊象限的浮点容差 */
private const val CornerCapsuleEps = 1e-6

private const val HalfPi = PI * 0.5
private val InvSqrt2 = 1.0 / sqrt(2.0)

private fun cleanCornerRadius(radius: Double, halfMin: Double): Double = when {
    radius.isNaN() || radius <= 0.0 -> 0.0
    radius == Double.POSITIVE_INFINITY -> halfMin
    else -> radius.coerceIn(0.0, halfMin)
}

private fun lerpDouble(start: Double, stop: Double, fraction: Double): Double = start + (stop - start) * fraction

/**
 * 按四角各自钳制后的半径独立生成对应象限的 G2 曲线段并用轴对齐直线连接：
 * 1. `r == 0` 退化为直角顶点；
 * 2. `0 < r < min(w, h) / 2` 与 Kyant `G2Continuity.createStandardRoundedRectanglePathSegments` 对称公式一致，
 *    并修正右上角圆弧 `startAngle` / `center` 误引左下角 `arcFraction` 的上游 bug；
 * 3. `r == min(w, h) / 2` 切出与 Kyant `createCapsulePathSegments`（横胶囊 / 竖胶囊 / 正圆）严格一致的单象限曲线。
 */
private fun buildG2RoundedRectangleSegments(
    width: Double,
    height: Double,
    tl: Double,
    tr: Double,
    br: Double,
    bl: Double,
    profile: G2ContinuityProfile,
    capsuleProfile: G2ContinuityProfile,
): List<PathSegment> {
    val halfW = width * 0.5
    val halfH = height * 0.5
    val halfMin = min(halfW, halfH)
    if (
        width == height &&
        tl >= halfMin - CornerCapsuleEps &&
        tr >= halfMin - CornerCapsuleEps &&
        br >= halfMin - CornerCapsuleEps &&
        bl >= halfMin - CornerCapsuleEps
    ) {
        return listOf(PathSegment.Circle(Point(halfMin, halfMin), halfMin))
    }
    val builder = PathSegmentsBuilder()
    emitTopLeftCorner(builder, width, height, halfW, halfH, halfMin, tl, profile, capsuleProfile)
    emitTopRightCorner(builder, width, height, halfW, halfH, halfMin, tr, profile, capsuleProfile)
    emitBottomRightCorner(builder, width, height, halfW, halfH, halfMin, br, profile, capsuleProfile)
    emitBottomLeftCorner(builder, width, height, halfW, halfH, halfMin, bl, profile, capsuleProfile)
    builder.close()
    return builder.build()
}

private fun emitTopLeftCorner(
    builder: PathSegmentsBuilder,
    width: Double,
    height: Double,
    halfW: Double,
    halfH: Double,
    halfMin: Double,
    r: Double,
    profile: G2ContinuityProfile,
    capsuleProfile: G2ContinuityProfile,
) {
    if (r <= 0.0) {
        builder.moveTo(0.0, 0.0)
        return
    }
    if (r >= halfMin - CornerCapsuleEps) {
        val rCap = halfMin
        if (width == height) {
            builder.moveTo(0.0, rCap)
            builder.arcTo(Point(rCap, rCap), rCap, PI, HalfPi)
            return
        }
        val extC = capsuleProfile.extendedFraction
        val arcC = capsuleProfile.arcFraction
        val phi = (HalfPi - HalfPi * arcC) * 0.5
        val quadSweep = HalfPi - phi
        if (width > height) {
            val frac = if (extC <= 0.0) 1.0 else ((halfW / rCap - 1.0) / extC).coerceIn(0.0, 1.0)
            val ext = extC * frac
            val offset = -rCap * ext
            val curv = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, frac)
            builder.moveTo(0.0, rCap)
            if (quadSweep > 0.0) builder.arcTo(Point(rCap, rCap), rCap, PI, quadSweep)
            if (phi > 1e-9 || ext > 1e-9) {
                val bez = computeBaseBezier(ext, arcC, curv, 1.0)
                builder.cubicTo(
                    rCap - bez.p2.x * rCap,
                    bez.p2.y * rCap,
                    rCap - bez.p1.x * rCap,
                    bez.p1.y * rCap,
                    rCap - max(bez.p0.x * rCap, offset),
                    bez.p0.y * rCap,
                )
            }
        } else {
            val frac = if (extC <= 0.0) 1.0 else ((halfH / rCap - 1.0) / extC).coerceIn(0.0, 1.0)
            val ext = extC * frac
            val offset = -rCap * ext
            val curv = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, frac)
            builder.moveTo(0.0, rCap - offset)
            if (phi > 1e-9 || ext > 1e-9) {
                val bez = computeBaseBezier(ext, arcC, curv, 1.0)
                builder.cubicTo(
                    bez.p1.y * rCap,
                    rCap - bez.p1.x * rCap,
                    bez.p2.y * rCap,
                    rCap - bez.p2.x * rCap,
                    bez.p3.y * rCap,
                    rCap - bez.p3.x * rCap,
                )
            }
            if (quadSweep > 0.0) builder.arcTo(Point(rCap, rCap), rCap, -(PI - phi), quadSweep)
        }
        return
    }
    val extP = profile.extendedFraction
    val fracV = if (extP <= 0.0) 1.0 else ((halfH / r - 1.0) / extP).coerceIn(0.0, 1.0)
    val fracH = if (extP <= 0.0) 1.0 else ((halfW / r - 1.0) / extP).coerceIn(0.0, 1.0)
    val minF = min(fracV, fracH)
    val baseExt = lerpDouble(capsuleProfile.extendedFraction, extP, minF)
    val extV = baseExt * fracV
    val extH = baseExt * fracH
    val offsetV = -r * extV
    val offsetH = -r * extH
    val curvV = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, fracV)
    val curvH = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, fracH)
    val arcFrac = lerpDouble(capsuleProfile.arcFraction, profile.arcFraction, minF)
    val arcCurv = lerpDouble(capsuleProfile.arcCurvatureScale, profile.arcCurvatureScale, minF)
    val bezV = computeBaseBezier(extV, arcFrac, curvV, arcCurv)
    val bezH = computeBaseBezier(extH, arcFrac, curvH, arcCurv)
    builder.moveTo(0.0, r - offsetV)
    builder.cubicTo(bezV.p1.y * r, r - bezV.p1.x * r, bezV.p2.y * r, r - bezV.p2.x * r, bezV.p3.y * r, r - bezV.p3.x * r)
    arcToWithScaledRadius(builder, Point(r, r), r, 1.0 / arcCurv, PI + HalfPi * (1.0 - arcFrac) * 0.5, HalfPi * arcFrac)
    builder.cubicTo(
        r - bezH.p2.x * r,
        bezH.p2.y * r,
        r - bezH.p1.x * r,
        bezH.p1.y * r,
        r - max(bezH.p0.x * r, offsetH),
        bezH.p0.y * r,
    )
}

private fun emitTopRightCorner(
    builder: PathSegmentsBuilder,
    width: Double,
    height: Double,
    halfW: Double,
    halfH: Double,
    halfMin: Double,
    r: Double,
    profile: G2ContinuityProfile,
    capsuleProfile: G2ContinuityProfile,
) {
    if (r <= 0.0) {
        builder.lineTo(width, 0.0)
        return
    }
    if (r >= halfMin - CornerCapsuleEps) {
        val rCap = halfMin
        val ox = width - rCap
        if (width == height) {
            builder.lineTo(ox, 0.0)
            builder.arcTo(Point(ox, rCap), rCap, -HalfPi, HalfPi)
            return
        }
        val extC = capsuleProfile.extendedFraction
        val arcC = capsuleProfile.arcFraction
        val phi = (HalfPi - HalfPi * arcC) * 0.5
        val quadSweep = HalfPi - phi
        if (width > height) {
            val frac = if (extC <= 0.0) 1.0 else ((halfW / rCap - 1.0) / extC).coerceIn(0.0, 1.0)
            val ext = extC * frac
            val offset = -rCap * ext
            val curv = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, frac)
            builder.lineTo(ox + offset, 0.0)
            if (phi > 1e-9 || ext > 1e-9) {
                val bez = computeBaseBezier(ext, arcC, curv, 1.0)
                builder.cubicTo(
                    ox + bez.p1.x * rCap,
                    bez.p1.y * rCap,
                    ox + bez.p2.x * rCap,
                    bez.p2.y * rCap,
                    ox + bez.p3.x * rCap,
                    bez.p3.y * rCap,
                )
            }
            if (quadSweep > 0.0) builder.arcTo(Point(ox, rCap), rCap, -quadSweep, quadSweep)
        } else {
            val frac = if (extC <= 0.0) 1.0 else ((halfH / rCap - 1.0) / extC).coerceIn(0.0, 1.0)
            val ext = extC * frac
            val offset = -rCap * ext
            val curv = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, frac)
            builder.lineTo(ox, 0.0)
            if (quadSweep > 0.0) builder.arcTo(Point(ox, rCap), rCap, -HalfPi, quadSweep)
            if (phi > 1e-9 || ext > 1e-9) {
                val bez = computeBaseBezier(ext, arcC, curv, 1.0)
                builder.cubicTo(
                    width - bez.p2.y * rCap,
                    rCap - bez.p2.x * rCap,
                    width - bez.p1.y * rCap,
                    rCap - bez.p1.x * rCap,
                    width - bez.p0.y * rCap,
                    rCap - max(bez.p0.x * rCap, offset),
                )
            }
        }
        return
    }
    val extP = profile.extendedFraction
    val fracH = if (extP <= 0.0) 1.0 else ((halfW / r - 1.0) / extP).coerceIn(0.0, 1.0)
    val fracV = if (extP <= 0.0) 1.0 else ((halfH / r - 1.0) / extP).coerceIn(0.0, 1.0)
    val minF = min(fracH, fracV)
    val baseExt = lerpDouble(capsuleProfile.extendedFraction, extP, minF)
    val extH = baseExt * fracH
    val extV = baseExt * fracV
    val offsetH = -r * extH
    val offsetV = -r * extV
    val curvH = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, fracH)
    val curvV = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, fracV)
    val arcFrac = lerpDouble(capsuleProfile.arcFraction, profile.arcFraction, minF)
    val arcCurv = lerpDouble(capsuleProfile.arcCurvatureScale, profile.arcCurvatureScale, minF)
    val bezH = computeBaseBezier(extH, arcFrac, curvH, arcCurv)
    val bezV = computeBaseBezier(extV, arcFrac, curvV, arcCurv)
    val ox = width - r
    builder.lineTo(ox + offsetH, 0.0)
    builder.cubicTo(ox + bezH.p1.x * r, bezH.p1.y * r, ox + bezH.p2.x * r, bezH.p2.y * r, ox + bezH.p3.x * r, bezH.p3.y * r)
    arcToWithScaledRadius(builder, Point(ox, r), r, 1.0 / arcCurv, -HalfPi + HalfPi * (1.0 - arcFrac) * 0.5, HalfPi * arcFrac)
    builder.cubicTo(
        width - bezV.p2.y * r,
        r - bezV.p2.x * r,
        width - bezV.p1.y * r,
        r - bezV.p1.x * r,
        width - bezV.p0.y * r,
        r - max(bezV.p0.x * r, offsetV),
    )
}

private fun emitBottomRightCorner(
    builder: PathSegmentsBuilder,
    width: Double,
    height: Double,
    halfW: Double,
    halfH: Double,
    halfMin: Double,
    r: Double,
    profile: G2ContinuityProfile,
    capsuleProfile: G2ContinuityProfile,
) {
    if (r <= 0.0) {
        builder.lineTo(width, height)
        return
    }
    if (r >= halfMin - CornerCapsuleEps) {
        val rCap = halfMin
        val ox = width - rCap
        val oy = height - rCap
        if (width == height) {
            builder.lineTo(width, oy)
            builder.arcTo(Point(ox, oy), rCap, 0.0, HalfPi)
            return
        }
        val extC = capsuleProfile.extendedFraction
        val arcC = capsuleProfile.arcFraction
        val phi = (HalfPi - HalfPi * arcC) * 0.5
        val quadSweep = HalfPi - phi
        if (width > height) {
            val frac = if (extC <= 0.0) 1.0 else ((halfW / rCap - 1.0) / extC).coerceIn(0.0, 1.0)
            val ext = extC * frac
            val offset = -rCap * ext
            val curv = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, frac)
            builder.lineTo(width, oy)
            if (quadSweep > 0.0) builder.arcTo(Point(ox, oy), rCap, 0.0, quadSweep)
            if (phi > 1e-9 || ext > 1e-9) {
                val bez = computeBaseBezier(ext, arcC, curv, 1.0)
                builder.cubicTo(
                    ox + bez.p2.x * rCap,
                    height - bez.p2.y * rCap,
                    ox + bez.p1.x * rCap,
                    height - bez.p1.y * rCap,
                    ox + max(bez.p0.x * rCap, offset),
                    height - bez.p0.y * rCap,
                )
            }
        } else {
            val frac = if (extC <= 0.0) 1.0 else ((halfH / rCap - 1.0) / extC).coerceIn(0.0, 1.0)
            val ext = extC * frac
            val offset = -rCap * ext
            val curv = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, frac)
            builder.lineTo(width, oy + offset)
            if (phi > 1e-9 || ext > 1e-9) {
                val bez = computeBaseBezier(ext, arcC, curv, 1.0)
                builder.cubicTo(
                    width - bez.p1.y * rCap,
                    oy + bez.p1.x * rCap,
                    width - bez.p2.y * rCap,
                    oy + bez.p2.x * rCap,
                    width - bez.p3.y * rCap,
                    oy + bez.p3.x * rCap,
                )
            }
            if (quadSweep > 0.0) builder.arcTo(Point(ox, oy), rCap, phi, quadSweep)
        }
        return
    }
    val extP = profile.extendedFraction
    val fracV = if (extP <= 0.0) 1.0 else ((halfH / r - 1.0) / extP).coerceIn(0.0, 1.0)
    val fracH = if (extP <= 0.0) 1.0 else ((halfW / r - 1.0) / extP).coerceIn(0.0, 1.0)
    val minF = min(fracV, fracH)
    val baseExt = lerpDouble(capsuleProfile.extendedFraction, extP, minF)
    val extV = baseExt * fracV
    val extH = baseExt * fracH
    val offsetV = -r * extV
    val offsetH = -r * extH
    val curvV = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, fracV)
    val curvH = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, fracH)
    val arcFrac = lerpDouble(capsuleProfile.arcFraction, profile.arcFraction, minF)
    val arcCurv = lerpDouble(capsuleProfile.arcCurvatureScale, profile.arcCurvatureScale, minF)
    val bezV = computeBaseBezier(extV, arcFrac, curvV, arcCurv)
    val bezH = computeBaseBezier(extH, arcFrac, curvH, arcCurv)
    val ox = width - r
    val oy = height - r
    builder.lineTo(width, oy + offsetV)
    builder.cubicTo(
        width - bezV.p1.y * r,
        oy + bezV.p1.x * r,
        width - bezV.p2.y * r,
        oy + bezV.p2.x * r,
        width - bezV.p3.y * r,
        oy + bezV.p3.x * r,
    )
    arcToWithScaledRadius(builder, Point(ox, oy), r, 1.0 / arcCurv, HalfPi * (1.0 - arcFrac) * 0.5, HalfPi * arcFrac)
    builder.cubicTo(
        ox + bezH.p2.x * r,
        height - bezH.p2.y * r,
        ox + bezH.p1.x * r,
        height - bezH.p1.y * r,
        ox + max(bezH.p0.x * r, offsetH),
        height - bezH.p0.y * r,
    )
}

private fun emitBottomLeftCorner(
    builder: PathSegmentsBuilder,
    width: Double,
    height: Double,
    halfW: Double,
    halfH: Double,
    halfMin: Double,
    r: Double,
    profile: G2ContinuityProfile,
    capsuleProfile: G2ContinuityProfile,
) {
    if (r <= 0.0) {
        builder.lineTo(0.0, height)
        return
    }
    if (r >= halfMin - CornerCapsuleEps) {
        val rCap = halfMin
        val oy = height - rCap
        if (width == height) {
            builder.lineTo(rCap, height)
            builder.arcTo(Point(rCap, oy), rCap, HalfPi, HalfPi)
            return
        }
        val extC = capsuleProfile.extendedFraction
        val arcC = capsuleProfile.arcFraction
        val phi = (HalfPi - HalfPi * arcC) * 0.5
        val quadSweep = HalfPi - phi
        if (width > height) {
            val frac = if (extC <= 0.0) 1.0 else ((halfW / rCap - 1.0) / extC).coerceIn(0.0, 1.0)
            val ext = extC * frac
            val offset = -rCap * ext
            val curv = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, frac)
            builder.lineTo(rCap - offset, height)
            if (phi > 1e-9 || ext > 1e-9) {
                val bez = computeBaseBezier(ext, arcC, curv, 1.0)
                builder.cubicTo(
                    rCap - bez.p1.x * rCap,
                    height - bez.p1.y * rCap,
                    rCap - bez.p2.x * rCap,
                    height - bez.p2.y * rCap,
                    rCap - bez.p3.x * rCap,
                    height - bez.p3.y * rCap,
                )
            }
            if (quadSweep > 0.0) builder.arcTo(Point(rCap, oy), rCap, HalfPi + phi, quadSweep)
        } else {
            val frac = if (extC <= 0.0) 1.0 else ((halfH / rCap - 1.0) / extC).coerceIn(0.0, 1.0)
            val ext = extC * frac
            val offset = -rCap * ext
            val curv = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, frac)
            builder.lineTo(rCap, height)
            if (quadSweep > 0.0) builder.arcTo(Point(rCap, oy), rCap, HalfPi, quadSweep)
            if (phi > 1e-9 || ext > 1e-9) {
                val bez = computeBaseBezier(ext, arcC, curv, 1.0)
                builder.cubicTo(
                    bez.p2.y * rCap,
                    oy + bez.p2.x * rCap,
                    bez.p1.y * rCap,
                    oy + bez.p1.x * rCap,
                    bez.p0.y * rCap,
                    oy + max(bez.p0.x * rCap, offset),
                )
            }
        }
        return
    }
    val extP = profile.extendedFraction
    val fracH = if (extP <= 0.0) 1.0 else ((halfW / r - 1.0) / extP).coerceIn(0.0, 1.0)
    val fracV = if (extP <= 0.0) 1.0 else ((halfH / r - 1.0) / extP).coerceIn(0.0, 1.0)
    val minF = min(fracH, fracV)
    val baseExt = lerpDouble(capsuleProfile.extendedFraction, extP, minF)
    val extH = baseExt * fracH
    val extV = baseExt * fracV
    val offsetH = -r * extH
    val offsetV = -r * extV
    val curvH = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, fracH)
    val curvV = lerpDouble(capsuleProfile.bezierCurvatureScale, profile.bezierCurvatureScale, fracV)
    val arcFrac = lerpDouble(capsuleProfile.arcFraction, profile.arcFraction, minF)
    val arcCurv = lerpDouble(capsuleProfile.arcCurvatureScale, profile.arcCurvatureScale, minF)
    val bezH = computeBaseBezier(extH, arcFrac, curvH, arcCurv)
    val bezV = computeBaseBezier(extV, arcFrac, curvV, arcCurv)
    val oy = height - r
    builder.lineTo(r - offsetH, height)
    builder.cubicTo(
        r - bezH.p1.x * r,
        height - bezH.p1.y * r,
        r - bezH.p2.x * r,
        height - bezH.p2.y * r,
        r - bezH.p3.x * r,
        height - bezH.p3.y * r,
    )
    arcToWithScaledRadius(builder, Point(r, oy), r, 1.0 / arcCurv, HalfPi + HalfPi * (1.0 - arcFrac) * 0.5, HalfPi * arcFrac)
    builder.cubicTo(
        bezV.p2.y * r,
        oy + bezV.p2.x * r,
        bezV.p1.y * r,
        oy + bezV.p1.x * r,
        bezV.p0.y * r,
        oy + max(bezV.p0.x * r, offsetV),
    )
}

private fun arcToWithScaledRadius(
    builder: PathSegmentsBuilder,
    center: Point,
    radius: Double,
    radiusScale: Double,
    startAngle: Double,
    sweepAngle: Double,
) {
    val midAngle = startAngle + sweepAngle * 0.5
    val shift = radius * (1.0 - radiusScale)
    val scaledCenter = Point(center.x + cos(midAngle) * shift, center.y + sin(midAngle) * shift)
    builder.arcTo(scaledCenter, radius * radiusScale, startAngle, sweepAngle)
}

/** 与 `G2ContinuityProfile.createBaseBezier` 完全一致的单位圆角 G2 过渡三次贝塞尔生成 */
private fun computeBaseBezier(
    extendedFraction: Double,
    arcFraction: Double,
    bezierCurvatureScale: Double,
    arcCurvatureScale: Double,
): CubicBezier {
    val arcAngle = HalfPi * arcFraction
    val phi = (HalfPi - arcAngle) * 0.5
    val sinPhi = sin(phi)
    val cosPhi = cos(phi)
    if (bezierCurvatureScale == 1.0 && arcCurvatureScale == 1.0) {
        val k = sinPhi / (1.0 + cosPhi)
        return CubicBezier(
            Point(-extendedFraction, 0.0),
            Point((1.0 - 1.5 / (1.0 + cosPhi)) * k, 0.0),
            Point(k, 0.0),
            Point(sinPhi, 1.0 - cosPhi),
        )
    }
    val radiusScale = 1.0 / arcCurvatureScale
    val shift = 1.0 - radiusScale
    val p0x = -extendedFraction
    val p3x = InvSqrt2 * shift + sinPhi * radiusScale
    val p3y = 1.0 - InvSqrt2 * shift - cosPhi * radiusScale
    if (abs(sinPhi) < 1e-12) {
        return CubicBezier(Point(p0x, 0.0), Point(p0x, 0.0), Point(p3x, p3y), Point(p3x, p3y))
    }
    val c = 1.5 * bezierCurvatureScale
    val det = sinPhi
    val dx = p3x - p0x
    val dy = p3y
    val u = -dy
    val v = dy * cosPhi - dx * sinPhi
    val len0 = -v / det - c * u * u / det / det / det
    val len1 = -u / det
    return CubicBezier(
        Point(p0x, 0.0),
        Point(p0x + len0.coerceAtLeast(0.0), 0.0),
        Point(p3x - (len1 * cosPhi).coerceAtLeast(0.0), p3y - (len1 * sinPhi).coerceAtLeast(0.0)),
        Point(p3x, p3y),
    )
}
