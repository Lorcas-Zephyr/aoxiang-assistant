// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.PathSegment
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.mochiSpring
import ui.feice.mochi.theme.LocalContentColor

/** 图标原位变形的默认参数 */
public object MochiMorphIconDefaults {
    /** 图标变形的默认动画。 */
    public val Spring: AnimationSpec<Float> = mochiSpring(440, bounce = 0.10, visibilityThreshold = 0.001f)

    /** 变形到一半时的峰值连续模糊（柔化中间几何过渡形态） */
    public val Blur: Dp = 1.75.dp
}

/**
 * 更换图标时，线条从旧图标平滑变形成新图标，适合播放与暂停、菜单与关闭这类含义相关的切换。
 * 两个图标差别很大时，中间形状会显得杂乱，改用 [MochiBlurCrossfade]。
 *
 * @param icon 当前图标，改变时播放变形。
 * @param tint 图标颜色，整个图标只使用一种颜色。
 * @param size 图标边长。
 * @param spec 变形使用的动画。
 * @param blur 变形途中的最大模糊半径。`0.dp` 表示不模糊。
 */
@Composable
public fun MochiMorphIcon(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: Dp = 24.dp,
    spec: AnimationSpec<Float> = MochiMorphIconDefaults.Spring,
    blur: Dp = MochiMorphIconDefaults.Blur,
) {
    val target = remember(icon) { MorphShape.of(icon) }
    val state = remember { MorphState(target) }
    val reduceMotion = mochiReduceMotion()
    LaunchedEffect(target, reduceMotion) { state.morphTo(target, spec, reduceMotion) }
    val settled by remember(state) { derivedStateOf { state.settled } }
    val blurModifier = if (settled) {
        Modifier
    } else {
        Modifier.mochiBlur(continuous = true) { blur * state.blurFraction }
    }
    Canvas(modifier.size(size).then(blurModifier)) {
        state.draw(this, tint)
    }
}

/** 沿一条轮廓均匀取的点（视口坐标） */
private class Contour(
    val xs: FloatArray,
    val ys: FloatArray,
    val closed: Boolean,
    val filled: Boolean,
    val width: Float,
    val cap: StrokeCap,
    val join: StrokeJoin,
) {
    val cx: Float = xs.average().toFloat()
    val cy: Float = ys.average().toFloat()

    val length: Float by lazy {
        var l = 0f
        for (i in 1 until xs.size) l += dist(xs[i - 1], ys[i - 1], xs[i], ys[i])
        l
    }

    /** 缩成自己中心的一个点（对不上的笔画从这里长出来 / 缩回去） */
    fun collapsed(): Contour = Contour(
        FloatArray(xs.size) { cx },
        FloatArray(ys.size) { cy },
        closed,
        filled,
        0f,
        cap,
        join,
    )
}

/** 一个图标拆成的轮廓 */
private class MorphShape(val contours: List<Contour>, val viewportWidth: Float, val viewportHeight: Float, val fillType: PathFillType) {
    companion object {
        const val N = 96
        private const val CacheSize = 32
        private val cache = object : LinkedHashMap<ImageVector, MorphShape>(CacheSize, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<ImageVector, MorphShape>?): Boolean = size > CacheSize
        }

        fun of(icon: ImageVector): MorphShape {
            synchronized(cache) { cache[icon]?.let { return it } }
            val out = ArrayList<Contour>()
            var evenOdd = false
            fun walk(g: VectorGroup, parent: Matrix) {
                val m = Matrix().apply {
                    setFrom(parent)
                    translate(g.translationX + g.pivotX, g.translationY + g.pivotY)
                    rotateZ(g.rotation)
                    scale(g.scaleX, g.scaleY)
                    translate(-g.pivotX, -g.pivotY)
                }
                val k = sqrt(abs(m[0, 0] * m[1, 1] - m[0, 1] * m[1, 0]))
                for (node in g) {
                    when (node) {
                        is VectorGroup -> walk(node, m)

                        is VectorPath -> {
                            val p = PathParser().addPathNodes(node.pathData).toPath()
                            p.transform(m)
                            if (node.pathFillType == PathFillType.EvenOdd) evenOdd = true
                            val closed = singleContourClosed(node.pathData)
                            if (node.fill != null) sample(p, closed, true, 0f, node.strokeLineCap, node.strokeLineJoin, out)
                            if (node.stroke != null && node.strokeLineWidth > 0f) {
                                sample(p, closed, false, node.strokeLineWidth * k, node.strokeLineCap, node.strokeLineJoin, out)
                            }
                        }
                    }
                }
            }
            walk(icon.root, Matrix())
            return MorphShape(out, icon.viewportWidth, icon.viewportHeight, if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero)
                .also { synchronized(cache) { cache[icon] = it } }
        }

        // 单笔图标直接测量变换后的路径，省去平台迭代器和逐段重建。中途另起或闭合的路径仍需分段。
        private fun singleContourClosed(nodes: List<PathNode>): Boolean? {
            for (i in nodes.indices) {
                when (nodes[i]) {
                    is PathNode.MoveTo, is PathNode.RelativeMoveTo -> if (i != 0) return null
                    PathNode.Close -> if (i != nodes.lastIndex) return null
                    else -> Unit
                }
            }
            return nodes.lastOrNull() == PathNode.Close
        }

        private fun sample(
            p: Path,
            singleClosed: Boolean?,
            filled: Boolean,
            width: Float,
            cap: StrokeCap,
            join: StrokeJoin,
            out: MutableList<Contour>,
        ) {
            val pm = PathMeasure()
            fun measure(path: Path, closed: Boolean) {
                if (path.isEmpty) return
                pm.setPath(path, false)
                val len = pm.length
                if (len > 0f) {
                    val xs = FloatArray(N)
                    val ys = FloatArray(N)
                    val intervals = if (closed) N else N - 1
                    for (i in 0 until N) {
                        val pos = pm.getPosition(len * i / intervals)
                        xs[i] = pos.x
                        ys[i] = pos.y
                    }
                    out += Contour(xs, ys, closed, filled, width, cap, join)
                }
            }
            if (singleClosed != null) {
                measure(p, singleClosed)
                return
            }
            // Compose PathMeasure 只测第一条轮廓。按 Move 和 Close 分段，保留每笔的闭合状态。
            val path = Path()
            fun emit(closed: Boolean) {
                if (closed) path.close()
                measure(path, closed)
                path.rewind()
            }
            val iterator = p.iterator()
            val v = FloatArray(8)
            while (iterator.hasNext()) {
                when (iterator.next(v)) {
                    PathSegment.Type.Move -> {
                        emit(false)
                        path.moveTo(v[0], v[1])
                    }

                    PathSegment.Type.Line -> path.lineTo(v[2], v[3])

                    PathSegment.Type.Quadratic, PathSegment.Type.Conic -> path.quadraticTo(v[2], v[3], v[4], v[5])

                    PathSegment.Type.Cubic -> path.cubicTo(v[2], v[3], v[4], v[5], v[6], v[7])

                    PathSegment.Type.Close -> emit(true)

                    PathSegment.Type.Done -> break
                }
            }
            emit(false)
        }
    }
}

/** 一对正在互相变形的轮廓。每帧插值写进自己的缓冲和 Path，变形期间每帧不分配新对象 */
private class Pair2(val a: Contour, val b: Contour, val ghost: Boolean) {
    val path = Path()
    private var cachedStroke: Stroke? = null
    private var cachedWidth = -1f
    private var cachedCap: StrokeCap? = null
    private var cachedJoin: StrokeJoin? = null

    fun stroke(width: Float, cap: StrokeCap, join: StrokeJoin): Stroke {
        val cur = cachedStroke
        if (cur != null && cachedWidth == width && cachedCap == cap && cachedJoin == join) return cur
        return Stroke(width = width, cap = cap, join = join).also {
            cachedStroke = it
            cachedWidth = width
            cachedCap = cap
            cachedJoin = join
        }
    }
}

private class MorphState(initial: MorphShape) {
    private var t by mutableStateOf(MochiSpringState(1f))
    private var target: MorphShape by mutableStateOf(initial)
    private var source: MorphShape? = null
    private var startBlur = 0f
    val blurFraction: Float
        get() {
            val x = t.value.coerceIn(0f, 1f)
            return maxOf(startBlur * (1f - x), sin(PI.toFloat() * x).coerceAtLeast(0f))
        }

    private var pairs: List<Pair2> = initial.contours.map { Pair2(it, it, false) }

    private var cachedSettledTarget: MorphShape? = null
    private var cachedSettledK: Float = Float.NaN
    private var cachedHasFill: Boolean = false

    /** 变完了：直接画目标形状，不再模糊 */
    val settled: Boolean get() = !t.isRunning && (t.value == 1f || (source != null && t.value == 0f))

    suspend fun morphTo(next: MorphShape, spec: AnimationSpec<Float>, reduceMotion: Boolean) {
        cachedSettledTarget = null
        if (reduceMotion) {
            pairs = next.contours.map { Pair2(it, it, false) }
            source = null
            target = next
            startBlur = 0f
            t.snapTo(1f)
            return
        }
        if (next === target || next === source) {
            // 两图之间来回切换时复用整条轨迹，保留采样点的对应关系、瞬时速度和模糊量。
            val goal = if (next === target) 1f else 0f
            if (t.value != goal || t.velocity != 0f) t.animateTo(goal, spec)
            return
        }
        val now = t.value
        val ratio = maxOf(next.viewportWidth, next.viewportHeight) / maxOf(target.viewportWidth, target.viewportHeight)
        val incoming = pairs.filter { !(it.ghost && now >= 1f) }.associateBy { lerp(it.a, it.b, now, ratio) }
        val matched = match(incoming.keys.toList(), next.contours)
        val speed = if (t.velocity == 0f) 0f else projectedVelocity(matched, incoming, t.velocity * ratio)
        source = when (now) {
            1f -> target
            0f -> source
            else -> null
        }
        startBlur = blurFraction
        pairs = matched
        target = next
        t = MochiSpringState(0f)
        t.animateTo(1f, spec, initialVelocity = speed)
    }

    private val fill = Path()

    fun draw(scope: DrawScope, tint: Color): Unit = with(scope) {
        val k = minOf(size.width / target.viewportWidth, size.height / target.viewportHeight)
        if (settled && t.value == 1f) {
            if (cachedSettledTarget !== target || cachedSettledK != k) {
                fill.rewind()
                fill.fillType = target.fillType
                var hasFill = false
                for (pr in pairs) {
                    if (pr.ghost) continue
                    val b = pr.b
                    b.writeFullPath(pr.path, k)
                    if (b.filled) {
                        fill.addPath(pr.path)
                        hasFill = true
                    }
                }
                cachedSettledTarget = target
                cachedSettledK = k
                cachedHasFill = hasFill
            }
            for (pr in pairs) {
                if (pr.ghost) continue
                val b = pr.b
                if (!b.filled) {
                    val w = b.width * k
                    if (w > 0f) {
                        val st = pr.stroke(w, b.cap, b.join)
                        drawPath(pr.path, color = tint, style = st)
                    }
                }
            }
            if (cachedHasFill) {
                drawPath(fill, color = tint)
            }
            return
        }
        cachedSettledTarget = null
        val tt = t.value
        fill.rewind()
        fill.fillType = target.fillType
        var hasFill = false
        val half = tt >= 0.5f
        for (pr in pairs) {
            val a = pr.a
            val b = pr.b
            val path = pr.path
            path.rewind()
            val n = a.xs.size
            for (i in 0 until n) {
                val x = (a.xs[i] + (b.xs[i] - a.xs[i]) * tt) * k
                val y = (a.ys[i] + (b.ys[i] - a.ys[i]) * tt) * k
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            if (if (half) b.closed else a.closed) path.close()
            if (a.filled) {
                fill.addPath(path)
                hasFill = true
            } else {
                val w = (a.width + (b.width - a.width) * tt) * k
                if (w > 0f) {
                    val cap = if (half) b.cap else a.cap
                    val join = if (half) b.join else a.join
                    val st = pr.stroke(w, cap, join)
                    drawPath(path, color = tint, style = st)
                }
            }
        }
        if (hasFill) {
            drawPath(fill, color = tint)
        }
    }
}

private fun Contour.writeFullPath(out: Path, k: Float) {
    out.rewind()
    out.moveTo(xs[0] * k, ys[0] * k)
    for (i in 1 until xs.size) out.lineTo(xs[i] * k, ys[i] * k)
    if (closed) out.close()
}

// 第三个图标打断时方向可能已变，只把原速度沿新轨迹的分量交给弹簧。
private fun projectedVelocity(pairs: List<Pair2>, incoming: Map<Contour, Pair2>, speed: Float): Float {
    var dot = 0.0
    var length2 = 0.0
    for (pair in pairs) {
        val a = pair.a
        val b = pair.b
        val old = incoming[a] ?: continue
        for (i in a.xs.indices) {
            val dx = b.xs[i] - a.xs[i]
            val dy = b.ys[i] - a.ys[i]
            dot += dx * (old.b.xs[i] - old.a.xs[i]) + dy * (old.b.ys[i] - old.a.ys[i])
            length2 += dx * dx + dy * dy
        }
    }
    return if (length2 > 0.0) (speed * dot / length2).toFloat() else 0f
}

private fun lerp(a: Contour, b: Contour, t: Float, ratio: Float): Contour {
    val xs = FloatArray(a.xs.size) { (a.xs[it] + (b.xs[it] - a.xs[it]) * t) * ratio }
    val ys = FloatArray(a.ys.size) { (a.ys[it] + (b.ys[it] - a.ys[it]) * t) * ratio }
    val w = (a.width + (b.width - a.width) * t).coerceAtLeast(0f) * ratio
    val half = t >= 0.5f
    return Contour(
        xs,
        ys,
        if (half) b.closed else a.closed,
        a.filled,
        w,
        if (half) b.cap else a.cap,
        if (half) b.join else a.join,
    )
}

/**
 * 两组轮廓配对：同类（填充 / 描边）里按「中心距离 + 长度差」从最像的一对开始贪心配；
 * 剩下的跟一个缩成点的自己配（从中心长出来 / 缩回去）。配好后再把点的起点对齐，免得变形时整圈打转
 */
private fun match(from: List<Contour>, to: List<Contour>): List<Pair2> {
    val result = ArrayList<Pair2>()
    val usedA = BooleanArray(from.size)
    val usedB = BooleanArray(to.size)
    val candidates = ArrayList<Triple<Float, Int, Int>>()
    for (i in from.indices) {
        for (j in to.indices) {
            if (from[i].filled != to[j].filled) continue
            val d = dist(from[i].cx, from[i].cy, to[j].cx, to[j].cy)
            val dl = abs(from[i].length - to[j].length)
            candidates += Triple(d + dl * 0.25f, i, j)
        }
    }
    candidates.sortBy { it.first }
    for ((_, i, j) in candidates) {
        if (usedA[i] || usedB[j]) continue
        usedA[i] = true
        usedB[j] = true
        result += Pair2(from[i], align(from[i], to[j]), false)
    }
    for (i in from.indices) if (!usedA[i]) result += Pair2(from[i], from[i].collapsed(), true)
    for (j in to.indices) if (!usedB[j]) result += Pair2(to[j].collapsed(), to[j], false)
    return result
}

/**
 * 把 b 的点重新排一下顺序，让它和 a 一一对应时挪动的总距离最小：
 * 闭合的轮廓转起点（不翻方向，保住填充的绕向，挖空的洞才不会被填上），开放的轮廓试一下反过来
 */
private fun align(a: Contour, b: Contour): Contour {
    val n = a.xs.size
    fun cost(shift: Int, reverse: Boolean): Float {
        var s = 0f
        for (i in 0 until n) {
            val j = if (reverse) n - 1 - i else (i + shift) % n
            val dx = a.xs[i] - b.xs[j]
            val dy = a.ys[i] - b.ys[j]
            s += dx * dx + dy * dy
        }
        return s
    }
    var bestShift = 0
    var bestReverse = false
    var best = cost(0, false)
    if (a.closed && b.closed) {
        for (s in 1 until n) {
            val c = cost(s, false)
            if (c < best) {
                best = c
                bestShift = s
            }
        }
    } else if (!b.closed) {
        if (cost(0, true) < best) bestReverse = true
    }
    if (bestShift == 0 && !bestReverse) return b
    val xs = FloatArray(n) { i -> b.xs[if (bestReverse) n - 1 - i else (i + bestShift) % n] }
    val ys = FloatArray(n) { i -> b.ys[if (bestReverse) n - 1 - i else (i + bestShift) % n] }
    return Contour(xs, ys, b.closed, b.filled, b.width, b.cap, b.join)
}

private fun dist(x0: Float, y0: Float, x1: Float, y1: Float): Float {
    val dx = x1 - x0
    val dy = y1 - y0
    return sqrt(dx * dx + dy * dy)
}

/** 图标「描绘」动画的默认参数 */
public object MochiDrawIconDefaults {
    /** 绘制图标线条的默认动画。 */
    public val Spring: AnimationSpec<Float> = MochiMotions.responseSpring(0.7f, 1f)

    /** 后一笔比前一笔晚多少开始（占整段进度的比例） */
    public const val Stagger: Float = 0.12f
}

/**
 * 像手写一样把图标的线条依次画出来，适合完成时的对勾等需要强调的时刻。填充部分会淡入。
 *
 * @param icon 要绘制的图标。
 * @param drawn 是否画出来。改为 `false` 时按相反方向擦除。
 * @param tint 图标颜色。
 * @param size 图标边长。
 * @param initiallyDrawn 第一次显示时是否已经画好。传 `false` 时，一出现就播放绘制动画。
 * @param spec 绘制使用的动画。
 * @param stagger 各笔画依次开始的间隔程度。`0f` 表示同时开始。
 */
@Composable
public fun MochiDrawIcon(
    icon: ImageVector,
    drawn: Boolean,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    size: Dp = 24.dp,
    initiallyDrawn: Boolean = drawn,
    spec: AnimationSpec<Float> = MochiDrawIconDefaults.Spring,
    stagger: Float = MochiDrawIconDefaults.Stagger,
) {
    val shape = remember(icon) { MorphShape.of(icon) }
    val p = remember { MochiSpringState(if (initiallyDrawn) 1f else 0f) }
    val reduceMotion = mochiReduceMotion()
    val cache = remember(shape) { DrawIconCache(shape.contours.size) }
    LaunchedEffect(drawn, reduceMotion) {
        val target = if (drawn) 1f else 0f
        if (reduceMotion) p.snapTo(target) else p.animateTo(target, spec)
    }
    Canvas(modifier.size(size)) {
        val k = minOf(this.size.width / shape.viewportWidth, this.size.height / shape.viewportHeight)
        val n = shape.contours.size
        if (n == 0) return@Canvas
        val st = stagger.coerceIn(0f, 0.9f / n.coerceAtLeast(1))
        val span = 1f - st * (n - 1)
        val fill = cache.fill.apply {
            rewind()
            fillType = shape.fillType
        }
        var fillAlpha = 0f
        for (i in 0 until n) {
            val c = shape.contours[i]
            val local = ((p.value - st * i) / span).coerceIn(0f, 1f)
            if (local <= 0f) continue
            val contourPath = cache.paths[i]
            if (c.filled) {
                c.writeFullPath(contourPath, k)
                fill.addPath(contourPath)
                fillAlpha = maxOf(fillAlpha, local)
            } else {
                c.writePartialPath(contourPath, k, local)
                val stroke = cache.stroke(i, c.width * k, c.join)
                drawPath(contourPath, color = tint, style = stroke)
            }
        }
        if (fillAlpha > 0f) {
            drawPath(fill, color = tint, alpha = fillAlpha)
        }
    }
}

private class DrawIconCache(count: Int) {
    val fill = Path()
    val paths = Array(count) { Path() }
    private val strokes = arrayOfNulls<Stroke>(count)
    private val widths = FloatArray(count) { -1f }

    fun stroke(index: Int, width: Float, join: StrokeJoin): Stroke {
        val cur = strokes[index]
        if (cur != null && widths[index] == width && cur.join == join) return cur
        return Stroke(width = width, cap = StrokeCap.Round, join = join).also {
            strokes[index] = it
            widths[index] = width
        }
    }
}

/** 沿轮廓从起点画到 t（0..1）处的那一段，复写进 [out] 零分配 */
private fun Contour.writePartialPath(out: Path, k: Float, t: Float) {
    out.rewind()
    val count = if (closed) xs.size else xs.size - 1
    val pos = t * count
    val whole = pos.toInt().coerceAtMost(count)
    out.moveTo(xs[0] * k, ys[0] * k)
    for (i in 1..whole) {
        val j = i % xs.size
        out.lineTo(xs[j] * k, ys[j] * k)
    }
    val frac = pos - whole
    if (whole < count && frac > 0f) {
        val a = whole % xs.size
        val b = (whole + 1) % xs.size
        out.lineTo((xs[a] + (xs[b] - xs[a]) * frac) * k, (ys[a] + (ys[b] - ys[a]) * frac) * k)
    }
}
