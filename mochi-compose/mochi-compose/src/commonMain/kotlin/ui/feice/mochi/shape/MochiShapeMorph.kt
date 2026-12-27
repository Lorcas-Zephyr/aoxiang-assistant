// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.shape

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.MutableCubic
import androidx.graphics.shapes.RoundedPolygon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.anim.mochiReduceMotion

/** 形状变形的默认动画。 */
public object MochiShapeMorphDefaults {
    /** 在两个形状之间变形的默认动画。 */
    public val Spring: FiniteAnimationSpec<Float> = MochiSprings.snappy(300)

    /** 按下时变形的默认动画。 */
    public val PressDownSpring: FiniteAnimationSpec<Float> = MochiMotionTokens.PressDown

    /** 松手后恢复的默认动画。 */
    public val PressReleaseSpring: FiniteAnimationSpec<Float> = MochiMotionTokens.PressRelease

    /** 选中状态变化时的默认动画。 */
    public val SelectSpring: FiniteAnimationSpec<Float> = MochiMotionTokens.Control

    /** 圆角大小变化的默认动画。 */
    public val CornerSpring: AnimationSpec<Dp> = spring(dampingRatio = 0.8f, stiffness = 380f)
}

/**
 * 在两个形状之间变形，由调用方控制进度。需要自动播放动画时用 [rememberMochiMorphShape]。
 *
 * @property start 进度为 `0f` 时的形状。
 * @property end 进度为 `1f` 时的形状。
 */
@Stable
public class MochiShapeMorph(public val start: MochiPolygon, public val end: MochiPolygon) {
    private val morph: Morph = obtainCachedMorph(start.polygon, end.polygon)

    /**
     * 把某个进度的形状写入已有的 [path]，用于自己绘制。原有内容会被清除。
     *
     * @param progress 变形进度，`0f` 到 `1f`。略微超出时会放大或缩小，用来表现回弹。
     * @param path 用来接收结果。
     * @param size 目标大小，单位为像素。
     * @param rotationDegrees 旋转角度。
     * @param aspectFit 是否保持原本的宽高比。为 `false` 时拉伸填满。
     * @param scaleFactor 缩放倍数。
     */
    public fun writePath(
        progress: Float,
        path: Path,
        size: Size,
        rotationDegrees: Float = 0f,
        scaleFactor: Float = 1f,
        aspectFit: Boolean = false,
    ) {
        path.rewind()
        if (size.width <= 0f || size.height <= 0f || scaleFactor <= 0f) return
        val clean = when {
            progress.isNaN() -> 0f
            progress == Float.POSITIVE_INFINITY -> 1f
            progress == Float.NEGATIVE_INFINITY -> 0f
            else -> progress
        }
        val clamped = clean.coerceIn(0f, 1f)
        val overshoot = (clean - clamped).coerceIn(-MaxOvershoot, MaxOvershoot)
        val effectiveScale = (scaleFactor * (1f + overshoot * OvershootScaleFactor)).coerceAtLeast(0.05f)
        writeMorphedCubics(morph, clamped, path, size, rotationDegrees, effectiveScale, aspectFit)
    }

    /**
     * 返回某个进度的形状，可以传给 `Modifier.clip` 或 `Modifier.background`。
     *
     * @param progress 变形进度，`0f` 到 `1f`。
     * @param rotationDegrees 旋转角度。
     * @param aspectFit 是否保持原本的宽高比。为 `false` 时拉伸填满。
     */
    public fun shape(progress: Float, rotationDegrees: Float = 0f, aspectFit: Boolean = false): Shape {
        val clean = when {
            progress.isNaN() -> 0f
            progress == Float.POSITIVE_INFINITY -> 1f
            progress == Float.NEGATIVE_INFINITY -> 0f
            else -> progress
        }
        if (clean == 0f) {
            return start.withTransform(rotationDegrees, aspectFit)
        }
        if (clean == 1f) {
            return end.withTransform(rotationDegrees, aspectFit)
        }
        return MorphFrameShape(this, clean, cleanAngle(rotationDegrees), aspectFit)
    }

    override fun equals(other: Any?): Boolean = other is MochiShapeMorph && other.start == start && other.end == end

    override fun hashCode(): Int = start.hashCode() * 31 + end.hashCode()
}

private fun MochiPolygon.withTransform(rotationDegrees: Float, aspectFit: Boolean): MochiPolygon {
    var result = if (this.aspectFit != aspectFit) aspectFitted(aspectFit) else this
    val delta = rotationDegrees - this.rotationDegrees
    if (abs(delta) > 1e-4f) {
        result = result.rotated(delta)
    }
    return result
}

private fun cleanAngle(deg: Float): Float {
    if (!deg.isFinite()) return 0f
    val m = deg % 360f
    return if (m == 0f) 0f else m
}

@Immutable
private class MorphFrameShape(
    private val morph: MochiShapeMorph,
    private val progress: Float,
    private val rotationDegrees: Float,
    private val aspectFit: Boolean,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (size.width <= 0f || size.height <= 0f) return Outline.Generic(Path())
        val path = Path()
        morph.writePath(
            progress = progress,
            path = path,
            size = size,
            rotationDegrees = rotationDegrees,
            scaleFactor = 1f,
            aspectFit = aspectFit,
        )
        return Outline.Generic(path)
    }

    override fun equals(other: Any?): Boolean = other is MorphFrameShape &&
        other.morph == morph &&
        other.progress.toRawBits() == progress.toRawBits() &&
        other.rotationDegrees.toRawBits() == rotationDegrees.toRawBits() &&
        other.aspectFit == aspectFit

    override fun hashCode(): Int {
        var h = morph.hashCode()
        h = h * 31 + progress.toRawBits()
        h = h * 31 + rotationDegrees.toRawBits()
        return h * 31 + aspectFit.hashCode()
    }
}

/**
 * 返回会平滑变化的形状，[target] 改变时自动播放变形动画。
 * 同时需要底色和内容的容器，用 [ui.feice.mochi.basic.MochiMorphBox]。
 *
 * @param target 当前形状。
 * @param spec 变形使用的动画。
 * @param rotationDegrees 旋转角度。
 * @param aspectFit 是否保持原本的宽高比。为 `false` 时拉伸填满。
 */
@Composable
public fun rememberMochiMorphShape(
    target: MochiPolygon,
    spec: AnimationSpec<Float> = MochiShapeMorphDefaults.Spring,
    rotationDegrees: Float = 0f,
    aspectFit: Boolean = false,
): Shape {
    val controller = remember { MorphShapeController(target) }
    val reduceMotion = mochiReduceMotion()
    val latestSpec by rememberUpdatedState(spec)
    LaunchedEffect(target, reduceMotion) {
        controller.animateTo(target, latestSpec, reduceMotion)
    }
    return controller.currentShape(rotationDegrees, aspectFit)
}

/**
 * 返回会随按下和选中状态变化的形状。同时按下和选中时，使用按下的形状。
 *
 * @param pressed 是否按下。
 * @param selected 是否选中。
 * @param restShape 平时的形状。
 * @param pressedShape 按下时的形状。
 * @param selectedShape 选中时的形状。
 * @param rotationDegrees 旋转角度。
 * @param aspectFit 是否保持原本的宽高比。为 `false` 时拉伸填满。
 */
@Composable
public fun rememberMochiInteractivePolygonShape(
    pressed: Boolean,
    selected: Boolean = false,
    restShape: MochiPolygon = MochiExpressiveShapes.Circle,
    pressedShape: MochiPolygon = MochiExpressiveShapes.Cookie4Sided,
    selectedShape: MochiPolygon = MochiExpressiveShapes.Square,
    rotationDegrees: Float = 0f,
    aspectFit: Boolean = false,
): Shape {
    val target = when {
        pressed -> pressedShape
        selected -> selectedShape
        else -> restShape
    }
    var wasPressed by remember { mutableStateOf(pressed) }
    val activeSpec: AnimationSpec<Float> = when {
        pressed -> MochiShapeMorphDefaults.PressDownSpring
        wasPressed -> MochiShapeMorphDefaults.PressReleaseSpring
        else -> MochiShapeMorphDefaults.SelectSpring
    }
    LaunchedEffect(pressed) {
        wasPressed = pressed
    }
    return rememberMochiMorphShape(
        target = target,
        spec = activeSpec,
        rotationDegrees = rotationDegrees,
        aspectFit = aspectFit,
    )
}

/**
 * 返回圆角会平滑变化的矩形，适合卡片展开或按下时改变圆角。
 *
 * @param radius 当前圆角半径，改变时播放动画。
 * @param spec 使用的动画。
 */
@Composable
public fun rememberMochiAnimatedCornerShape(radius: Dp, spec: AnimationSpec<Dp> = MochiShapeMorphDefaults.CornerSpring): Shape {
    val reduce = mochiReduceMotion()
    val effectiveSpec = if (reduce) snap() else spec
    val cleanRadius = sanitizeCornerDp(radius)
    val r by animateDpAsState(cleanRadius, effectiveSpec, label = "mochiCorner")
    return remember(r) {
        if (r == cleanRadius && !reduce && r.value.isFinite()) MochiRoundedRectangle(r) else DynamicG2RoundedShape(r, r, r, r)
    }
}

/**
 * 返回四个角可以分别变化的矩形，适合相连的一组按钮。
 *
 * @param topLeft 左上角的半径。
 * @param topRight 右上角的半径。
 * @param bottomRight 右下角的半径。
 * @param bottomLeft 左下角的半径。
 * @param spec 使用的动画。
 */
@Composable
public fun rememberMochiAnimatedCornerShape(
    topLeft: Dp,
    topRight: Dp,
    bottomRight: Dp,
    bottomLeft: Dp,
    spec: AnimationSpec<Dp> = MochiShapeMorphDefaults.CornerSpring,
): Shape {
    val reduce = mochiReduceMotion()
    val effectiveSpec = if (reduce) snap() else spec
    val tl by animateDpAsState(sanitizeCornerDp(topLeft), effectiveSpec, label = "mochiCornerTl")
    val tr by animateDpAsState(sanitizeCornerDp(topRight), effectiveSpec, label = "mochiCornerTr")
    val br by animateDpAsState(sanitizeCornerDp(bottomRight), effectiveSpec, label = "mochiCornerBr")
    val bl by animateDpAsState(sanitizeCornerDp(bottomLeft), effectiveSpec, label = "mochiCornerBl")
    return remember(tl, tr, br, bl) { DynamicG2RoundedShape(tl, tr, br, bl) }
}

private fun sanitizeCornerDp(corner: Dp): Dp = if (corner.value.isNaN() || corner.value <= 0f) 0.dp else corner

@Immutable
internal class DynamicG2RoundedShape(
    private val topLeft: Dp,
    private val topRight: Dp,
    private val bottomRight: Dp,
    private val bottomLeft: Dp,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (size.width <= 0f || size.height <= 0f || !size.width.isFinite() || !size.height.isFinite()) {
            return Outline.Generic(Path())
        }
        val rtl = layoutDirection == LayoutDirection.Rtl
        val half = min(size.width, size.height) * 0.5f
        val tlPx: Float
        val trPx: Float
        val brPx: Float
        val blPx: Float
        with(density) {
            tlPx = resolveCornerPx(if (rtl) topRight else topLeft, half)
            trPx = resolveCornerPx(if (rtl) topLeft else topRight, half)
            brPx = resolveCornerPx(if (rtl) bottomLeft else bottomRight, half)
            blPx = resolveCornerPx(if (rtl) bottomRight else bottomLeft, half)
        }
        if (tlPx <= 0f && trPx <= 0f && brPx <= 0f && blPx <= 0f) {
            return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        val path = Path()
        path.addG2RoundRect(Rect(0f, 0f, size.width, size.height), tlPx, trPx, brPx, blPx)
        return Outline.Generic(path)
    }

    private fun Density.resolveCornerPx(corner: Dp, half: Float): Float = when {
        corner.value.isNaN() || corner.value <= 0f -> 0f
        !corner.value.isFinite() -> half
        else -> corner.toPx().coerceIn(0f, half)
    }

    override fun equals(other: Any?): Boolean = other is DynamicG2RoundedShape &&
        other.topLeft == topLeft &&
        other.topRight == topRight &&
        other.bottomRight == bottomRight &&
        other.bottomLeft == bottomLeft

    override fun hashCode(): Int {
        var h = topLeft.hashCode()
        h = h * 31 + topRight.hashCode()
        h = h * 31 + bottomRight.hashCode()
        return h * 31 + bottomLeft.hashCode()
    }
}

@Stable
private class MorphShapeController(initial: MochiPolygon) {
    private var settled by mutableStateOf(initial)
    private var activeMorph by mutableStateOf<MochiShapeMorph?>(null)
    private val progress = MochiSpringState(1f)

    suspend fun animateTo(next: MochiPolygon, spec: AnimationSpec<Float>, reduceMotion: Boolean) {
        val active = activeMorph
        if (active == null && settled == next) return
        if (reduceMotion) {
            settled = next
            activeMorph = null
            progress.snapTo(1f)
            return
        }
        // 协程取消时 isRunning 已经为 false。以仍在显示的轮廓为准，包括第一帧和弹簧过冲。
        when (next) {
            active?.start -> progress.animateTo(0f, spec)

            active?.end -> progress.animateTo(1f, spec)

            else -> {
                val p = progress.value.coerceIn(0f, 1f)
                val start = when {
                    active == null -> settled
                    p == 0f -> active.start
                    p == 1f -> active.end
                    else -> snapshotPolygon(active.start.polygon, active.end.polygon, p)
                }
                // 切到第三种轮廓时重设的是插值坐标。上一段若在反向播放，速度也要换向。
                val speed = if (progress.targetValue == 0f) -progress.velocity else progress.velocity
                activeMorph = MochiShapeMorph(start, next)
                progress.snapTo(0f)
                progress.animateTo(1f, spec, initialVelocity = speed)
            }
        }
        settled = next
        activeMorph = null
    }

    fun currentShape(rotationDegrees: Float, aspectFit: Boolean): Shape {
        val m = activeMorph ?: return settled.withTransform(rotationDegrees, aspectFit)
        return m.shape(progress.value, m.end.rotationDegrees + rotationDegrees, aspectFit || m.end.aspectFit)
    }
}

private fun snapshotPolygon(start: RoundedPolygon, end: RoundedPolygon, t: Float): MochiPolygon {
    val cubics = obtainCachedMorph(start, end).asCubics(t)
    if (cubics.size < 3) return MochiPolygon(end)
    val step = (cubics.size / 24).coerceAtLeast(1)
    val count = (cubics.size + step - 1) / step
    if (count < 3) return MochiPolygon(end)
    val pts = FloatArray(count * 2)
    var outIdx = 0
    var i = 0
    while (i < cubics.size && outIdx < pts.size) {
        val c = cubics[i]
        pts[outIdx++] = c.anchor0X
        pts[outIdx++] = c.anchor0Y
        i += step
    }
    return try {
        MochiPolygon(
            RoundedPolygon(
                vertices = if (outIdx == pts.size) pts else pts.copyOf(outIdx),
                rounding = CornerRounding(radius = 0.06f, smoothing = 0.5f),
            ).normalized(),
        )
    } catch (_: IllegalArgumentException) {
        MochiPolygon(end)
    }
}

private data class MorphCacheKey(val a: RoundedPolygon, val b: RoundedPolygon)

private const val MorphCacheCapacity = 32
private const val MaxOvershoot = 0.35f
private const val OvershootScaleFactor = 0.16f
private const val DegToRad = (PI / 180.0).toFloat()

private val MorphCache = object : LinkedHashMap<MorphCacheKey, Morph>(MorphCacheCapacity, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<MorphCacheKey, Morph>?): Boolean = size > MorphCacheCapacity
}

internal fun obtainCachedMorph(start: RoundedPolygon, end: RoundedPolygon): Morph {
    val key = MorphCacheKey(start, end)
    synchronized(MorphCache) {
        MorphCache[key]?.let { return it }
    }
    val built = Morph(start, end)
    synchronized(MorphCache) {
        return MorphCache.getOrPut(key) { built }
    }
}

private class MorphScratch {
    val cubic = MutableCubic()
    var coords = FloatArray(64 * 8)

    fun ensure(cubicIndex: Int) {
        val needed = (cubicIndex + 1) * 8
        if (needed > coords.size) {
            coords = coords.copyOf(maxOf(coords.size * 2, needed))
        }
    }
}

private val morphScratch = object : ThreadLocal<MorphScratch>() {
    override fun initialValue(): MorphScratch = MorphScratch()
}

private fun writeMorphedCubics(
    morph: Morph,
    clampedProgress: Float,
    path: Path,
    size: Size,
    rotationDegrees: Float,
    scaleFactor: Float,
    aspectFit: Boolean,
) {
    val scratch = morphScratch.get()!!
    var count = 0
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY

    morph.forEachCubic(clampedProgress, scratch.cubic) { c ->
        scratch.ensure(count)
        val base = count * 8
        val arr = scratch.coords
        val a0x = c.anchor0X
        val a0y = c.anchor0Y
        val c0x = c.control0X
        val c0y = c.control0Y
        val c1x = c.control1X
        val c1y = c.control1Y
        val a1x = c.anchor1X
        val a1y = c.anchor1Y
        arr[base] = a0x
        arr[base + 1] = a0y
        arr[base + 2] = c0x
        arr[base + 3] = c0y
        arr[base + 4] = c1x
        arr[base + 5] = c1y
        arr[base + 6] = a1x
        arr[base + 7] = a1y
        minX = minOf(minX, a0x, c0x, c1x, a1x)
        minY = minOf(minY, a0y, c0y, c1y, a1y)
        maxX = maxOf(maxX, a0x, c0x, c1x, a1x)
        maxY = maxOf(maxY, a0y, c0y, c1y, a1y)
        count++
    }
    if (count == 0 || !minX.isFinite() || !minY.isFinite() || !maxX.isFinite() || !maxY.isFinite()) return

    val bcx = (minX + maxX) * 0.5f
    val bcy = (minY + maxY) * 0.5f
    val sx: Float
    val sy: Float
    if (aspectFit) {
        val d = min(size.width, size.height) * scaleFactor
        sx = d
        sy = d
    } else {
        sx = size.width * scaleFactor
        sy = size.height * scaleFactor
    }
    val cx = size.width * 0.5f
    val cy = size.height * 0.5f
    val arr = scratch.coords
    val deg = cleanAngle(rotationDegrees)
    if (deg == 0f) {
        path.moveTo((arr[0] - bcx) * sx + cx, (arr[1] - bcy) * sy + cy)
        for (i in 0 until count) {
            val base = i * 8
            path.cubicTo(
                (arr[base + 2] - bcx) * sx + cx,
                (arr[base + 3] - bcy) * sy + cy,
                (arr[base + 4] - bcx) * sx + cx,
                (arr[base + 5] - bcy) * sy + cy,
                (arr[base + 6] - bcx) * sx + cx,
                (arr[base + 7] - bcy) * sy + cy,
            )
        }
        path.close()
        return
    }
    val rad = deg * DegToRad
    val cosA = cos(rad)
    val sinA = sin(rad)
    val m00 = cosA * sx
    val m01 = -sinA * sx
    val m10 = sinA * sy
    val m11 = cosA * sy
    val dx0 = arr[0] - bcx
    val dy0 = arr[1] - bcy
    path.moveTo(dx0 * m00 + dy0 * m01 + cx, dx0 * m10 + dy0 * m11 + cy)
    for (i in 0 until count) {
        val base = i * 8
        val c0dx = arr[base + 2] - bcx
        val c0dy = arr[base + 3] - bcy
        val c1dx = arr[base + 4] - bcx
        val c1dy = arr[base + 5] - bcy
        val a1dx = arr[base + 6] - bcx
        val a1dy = arr[base + 7] - bcy
        path.cubicTo(
            c0dx * m00 + c0dy * m01 + cx,
            c0dx * m10 + c0dy * m11 + cy,
            c1dx * m00 + c1dy * m01 + cx,
            c1dx * m10 + c1dy * m11 + cy,
            a1dx * m00 + a1dy * m01 + cx,
            a1dx * m10 + a1dy * m11 + cy,
        )
    }
    path.close()
}
