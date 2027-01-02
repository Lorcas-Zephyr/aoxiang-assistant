package cn.nwpu.campus.shared.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

// ───────────────────────── Continuous Mochi Physics (ported from MochiElastic.kt) ─────────────────────────

/**
 * Continuous 2D spring that smoothly tracks a moving target every display frame without restarting animations.
 */
@Stable
class MochiFollowSpring(
    var response: Float,
    var dampingRatio: Float,
) {
    var value: Offset = Offset.Zero
        private set
    var velocity: Offset = Offset.Zero
        private set
    private var lastNanos: Long = 0L

    fun snapTo(v: Offset, resetClock: Boolean = true) {
        value = v
        velocity = Offset.Zero
        if (resetClock) lastNanos = 0L
    }

    fun step(target: Offset, dt: Float): Offset {
        val omega = (2f * PI.toFloat()) / response.coerceAtLeast(0.02f)
        val zeta = dampingRatio
        var x = value
        var v = velocity
        val steps = (dt / (1f / 240f)).toInt().coerceAtLeast(1)
        val h = dt / steps
        repeat(steps) {
            val a = (target - x) * (omega * omega) - v * (2f * zeta * omega)
            v += a * h
            x += v * h
        }
        value = x
        velocity = v
        return x
    }

    suspend fun awaitFrameDelta(): Float = withFrameNanos { now ->
        val dt = if (lastNanos == 0L) 1f / 120f else ((now - lastNanos) / 1e9f).coerceIn(0f, 1f / 20f)
        lastNanos = now
        dt
    }

    fun isSettled(target: Offset, posEps: Float = 0.002f, velEps: Float = 0.01f): Boolean =
        abs(value.x - target.x) < posEps &&
            abs(value.y - target.y) < posEps &&
            abs(velocity.x) < velEps &&
            abs(velocity.y) < velEps
}

/** Smooth velocity-based jelly stretch (from MochiElastic.kt). */
fun mochiJellyStretch(velocity: Float): Float = (velocity * 0.045f).coerceIn(-0.10f, 0.16f)

/** Volume-preserving cross-axis squash (from MochiElastic.kt). */
fun mochiJellyCrossScale(stretch: Float): Float = 1f / (1f + stretch * 0.6f)

/** Linear interpolation helper. */
fun mochiLerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** Hermite smoothstep helper (matching mochi-compose utils.smoothstep). */
fun mochiSmoothstep(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0).coerceAtLeast(1e-5f)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** Exact Rect scaling around its center (verbatim from TabBarState.kt). */
fun Rect.mochiScaleAround(sx: Float, sy: Float): Rect {
    val c = center
    val hw = width * sx * 0.5f
    val hh = height * sy * 0.5f
    return Rect(c.x - hw, c.y - hh, c.x + hw, c.y + hh)
}

/** Distance-based metaball proximity factor (1 when touching/overlapping, 0 beyond range). */
fun mochiProximityFuse(a: Rect, b: Rect, range: Float): Float {
    val dx = max(0f, max(a.left - b.right, b.left - a.right))
    val dy = max(0f, max(a.top - b.bottom, b.top - a.bottom))
    val dist = sqrt(dx * dx + dy * dy)
    return 1f - mochiSmoothstep(0f, range.coerceAtLeast(1f), dist)
}

fun Rect.mochiRubberStretched(pull: Offset): Rect {
    var l = left + pull.x * 0.6f
    var r = right + pull.x * 0.6f
    var t = top + pull.y * 0.6f
    var b = bottom + pull.y * 0.6f
    if (pull.x > 0f) r += pull.x * 0.4f else l += pull.x * 0.4f
    if (pull.y > 0f) b += pull.y * 0.4f else t += pull.y * 0.4f
    val nx = abs(pull.y) * 0.08f
    val ny = abs(pull.x) * 0.08f
    return Rect(l + nx, t + ny, r - nx, b - ny)
}

// ───────────────────────── Geometric Liquid Metaball Fallback (Android <13 & OHOS) ─────────────────────────

fun DrawScope.drawGeometricMetaballFallback(
    rectA: Rect,
    radiusA: Float,
    rectB: Rect,
    radiusB: Float,
    fusePx: Float,
    colorA: Color,
    colorB: Color,
    shadowColor: Color,
    shadowAlpha: Float,
    merge: Float,
) {
    val colA = lerp(colorA, colorB, merge.coerceIn(0f, 1f))
    if (shadowAlpha > 0.01f) {
        val sh = shadowColor.copy(alpha = (0.14f * shadowAlpha).coerceIn(0f, 0.3f))
        val dy = 4f * density
        drawRoundRect(
            color = sh,
            topLeft = Offset(rectB.left, rectB.top + dy),
            size = rectB.size,
            cornerRadius = CornerRadius(min(radiusB, min(rectB.width, rectB.height) / 2f)),
        )
    }

    // Concave cubic-Bézier liquid bridge neck when fusePx > 0 and blobs are close
    if (fusePx > 1f) {
        val dx = rectB.center.x - rectA.center.x
        val dy = rectB.center.y - rectA.center.y
        val midColor = lerp(colA, colorB, 0.5f)
        if (abs(dy) >= abs(dx)) {
            val topRect = if (rectA.center.y <= rectB.center.y) rectA else rectB
            val botRect = if (rectA.center.y <= rectB.center.y) rectB else rectA
            val gap = botRect.top - topRect.bottom
            if (gap < fusePx * 1.6f) {
                val overlapL = max(topRect.left, botRect.left)
                val overlapR = min(topRect.right, botRect.right)
                val neckL = min(topRect.left + topRect.width * 0.15f, botRect.left + botRect.width * 0.15f)
                val neckR = max(topRect.right - topRect.width * 0.15f, botRect.right - botRect.width * 0.15f)
                val midY = (topRect.bottom + botRect.top) * 0.5f
                val pinch = ((gap / (fusePx * 1.6f)).coerceIn(0f, 1f)) * min(topRect.width, botRect.width) * 0.22f
                val leftPinch = (if (overlapR > overlapL) overlapL else neckL) + pinch
                val rightPinch = (if (overlapR > overlapL) overlapR else neckR) - pinch
                if (rightPinch > leftPinch) {
                    val path = Path().apply {
                        moveTo(topRect.left + min(radiusA, topRect.width * 0.35f), topRect.center.y)
                        lineTo(topRect.right - min(radiusA, topRect.width * 0.35f), topRect.center.y)
                        quadraticBezierTo(rightPinch, midY, botRect.right - min(radiusB, botRect.width * 0.35f), botRect.center.y)
                        lineTo(botRect.left + min(radiusB, botRect.width * 0.35f), botRect.center.y)
                        quadraticBezierTo(leftPinch, midY, topRect.left + min(radiusA, topRect.width * 0.35f), topRect.center.y)
                        close()
                    }
                    drawPath(path, midColor)
                }
            }
        } else {
            val leftRect = if (rectA.center.x <= rectB.center.x) rectA else rectB
            val rightRect = if (rectA.center.x <= rectB.center.x) rectB else rectA
            val gap = rightRect.left - leftRect.right
            if (gap < fusePx * 1.6f) {
                val midX = (leftRect.right + rightRect.left) * 0.5f
                val pinch = ((gap / (fusePx * 1.6f)).coerceIn(0f, 1f)) * min(leftRect.height, rightRect.height) * 0.20f
                val path = Path().apply {
                    moveTo(leftRect.center.x, leftRect.top)
                    quadraticBezierTo(midX, max(leftRect.top, rightRect.top) + pinch, rightRect.center.x, rightRect.top)
                    lineTo(rightRect.center.x, rightRect.bottom)
                    quadraticBezierTo(midX, min(leftRect.bottom, rightRect.bottom) - pinch, leftRect.center.x, leftRect.bottom)
                    close()
                }
                drawPath(path, midColor)
            }
        }
    }

    drawRoundRect(
        color = colA,
        topLeft = rectA.topLeft,
        size = rectA.size,
        cornerRadius = CornerRadius(min(radiusA, min(rectA.width, rectA.height) / 2f).coerceAtLeast(0f)),
    )
    drawRoundRect(
        color = colorB,
        topLeft = rectB.topLeft,
        size = rectB.size,
        cornerRadius = CornerRadius(min(radiusB, min(rectB.width, rectB.height) / 2f).coerceAtLeast(0f)),
    )
}

// ───────────────────────── Mochi Dropdown Morph Math (First-version exact DropdownMorph.kt choreography) ─────────────────────────

internal const val MORPH_OPEN_SECONDS = 0.45f
internal const val MORPH_CLOSE_SECONDS = 0.46f
private const val PLATTER_IN_CONTROL = 0.41f
private const val CORNERS_DELAY = 0.07f
private const val CORNERS_REACH_PER_WIDTH = 0.48f
private const val OPEN_CONTENT_BLUR = 4.5f
private const val OPEN_BLUR_BUMP = 2.0f
private const val MAX_CONTENT_BLUR = 8.0f
private const val CONTENT_OUT = 0.11f
private const val BLEND_RAMP_SECONDS = 0.11f
private const val MORPH_BLEND_DP = 28f

private val EaseIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)
private val EaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
private val EaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private fun dampedSpring(stiffness: Float, ratio: Float, t: Float): Float {
    if (t <= 0f) return 0f
    val w = sqrt(stiffness)
    val zw = ratio * w
    val wd = w * sqrt(1f - ratio * ratio)
    return 1f - exp(-zw * t) * (cos(wd * t) + zw / wd * sin(wd * t))
}

private fun morphOpenSpring(t: Float) = dampedSpring(400f, 0.72f, t)
private fun morphCornersLeft(t: Float) = 1f - dampedSpring(324f, 0.75f, t)
private fun morphDropletSpring(t: Float) = dampedSpring(175f, 0.78f, t)

private fun riseAndFall(t: Float, peak: Float, sharpness: Float): Float {
    if (t <= 0f) return 0f
    val x = t / peak
    return x.pow(sharpness) * exp(sharpness * (1f - x))
}

private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun beyondRound(anchor: Rect) = Size(max(0f, anchor.width - anchor.height), max(0f, anchor.height - anchor.width))
private fun rectAt(center: Offset, w: Float, h: Float) = Rect(center.x - w / 2f, center.y - h / 2f, center.x + w / 2f, center.y + h / 2f)

internal data class MochiDropdownMorphFrame(
    val platter: Rect,
    val radius: Float,
    val droplet: Rect,
    val dropletScale: Float,
    val blend: Float,
    val settled: Float,
    val reveal: Float,
    val blurDp: Float,
    val contentScale: Float,
    val merge: Float,
)

private fun insideGap(outer: Rect, outerR: Float, inner: Rect): Float {
    val r = min(outerR, min(outer.width, outer.height) / 2f)
    fun dist(p: Offset): Float {
        val qx = abs(p.x - outer.center.x) - (outer.width / 2f - r)
        val qy = abs(p.y - outer.center.y) - (outer.height / 2f - r)
        val ox = max(qx, 0f)
        val oy = max(qy, 0f)
        return sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f) - r
    }
    return -maxOf(dist(inner.topLeft), dist(inner.topRight), dist(inner.bottomLeft), dist(inner.bottomRight))
}

private fun containedBlend(blend: Float, platter: Rect, radius: Float, droplet: Rect): Float {
    if (blend <= 0f) return 0f
    val pill = min(droplet.width, droplet.height) / 2f
    val c = max(insideGap(droplet, pill, platter), insideGap(platter, radius, droplet))
    return min(blend, abs(c))
}

private fun isMerged(platter: Rect, radius: Float, droplet: Rect, blend: Float): Boolean {
    val r = min(radius, min(platter.width, platter.height) / 2f)
    fun dist(p: Offset): Float {
        val qx = abs(p.x - platter.center.x) - (platter.width / 2f - r)
        val qy = abs(p.y - platter.center.y) - (platter.height / 2f - r)
        val ox = max(qx, 0f)
        val oy = max(qy, 0f)
        return sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f) - r
    }
    val outermost = maxOf(dist(droplet.topLeft), dist(droplet.topRight), dist(droplet.bottomLeft), dist(droplet.bottomRight))
    return -outermost - blend >= 0f
}

/**
 * First-version Mochi liquid-droplet detach open (with signature downward/upward dip impulse,
 * delayed corner tightening, and smooth liquid metaball neck separation).
 */
internal fun computeMorphOpenFrame(
    t: Float,
    anchor: Rect,
    card: Rect,
    cardRadius: Float,
    density: Float,
): MochiDropdownMorphFrame {
    val progress = morphOpenSpring(t)
    val scale = lerpF(PLATTER_IN_CONTROL * min(anchor.width, anchor.height) / card.width.coerceAtLeast(1f), 1f, progress)
    val height = lerpF(card.width, card.height, progress)
    val toCard = card.center.y - anchor.center.y
    val distance = abs(toCard) / density.coerceAtLeast(1e-3f)
    val dip = sign(toCard) * (min(1f, distance / 30f) * 23f + 0.124f * distance) * density * riseAndFall(t, 0.098f, 3.3f)
    val beyond = beyondRound(anchor)
    val left = (1f - progress).coerceIn(0f, 1f)
    val platterW = max(2f, card.width * scale + beyond.width * left)
    val platterH = max(2f, height * scale + beyond.height * left)
    val center = Offset(lerpF(anchor.center.x, card.center.x, progress), lerpF(anchor.center.y, card.center.y, progress) + dip)
    val platter = rectAt(center, platterW, platterH)
    val corners = cardRadius + card.width * CORNERS_REACH_PER_WIDTH * morphCornersLeft(max(0f, t - CORNERS_DELAY))
    val radius = max(0f, min(height / 2f, corners) * scale)

    val blendPx = MORPH_BLEND_DP * density
    val dropletExtent = lerpF(1f, 0.96f, progress.coerceIn(0f, 1f))
    val droplet = rectAt(anchor.center, anchor.width * dropletExtent, anchor.height * dropletExtent)

    val settled = progress.coerceIn(0f, 1f)
    val reveal = mochiSmoothstep(0.16f, 0.74f, settled)
    val ramp = EaseOut.transform((t / BLEND_RAMP_SECONDS).coerceIn(0f, 1f))
    val separationFade = 1f - EaseInOut.transform(((t - 0.16f) / 0.22f).coerceIn(0f, 1f))
    val rawBlend = blendPx * ramp * separationFade
    val blend = if (isMerged(platter, radius, droplet, rawBlend)) 0f else containedBlend(rawBlend, platter, radius, droplet)
    val blur = sqrt((OPEN_CONTENT_BLUR * (1f - reveal)).pow(2) + (OPEN_BLUR_BUMP * riseAndFall(t, 0.069f, 2.1f)).pow(2))

    return MochiDropdownMorphFrame(
        platter = platter,
        radius = radius,
        droplet = droplet,
        dropletScale = dropletExtent,
        blend = blend,
        settled = settled,
        reveal = reveal,
        blurDp = blur,
        contentScale = (platter.width / card.width.coerceAtLeast(1f)).coerceIn(0.3f, 1.15f),
        merge = 0f,
    )
}

/**
 * First-version Mochi liquid-droplet detach close (pulls smoothly back into live anchor with reverse liquid re-fusion).
 * Always converges strictly inside the live [anchor] bounds (even when the trigger label changed from long to short!).
 */
internal fun computeMorphCloseFrame(
    t: Float,
    anchor: Rect,
    card: Rect,
    cardRadius: Float,
    density: Float,
): MochiDropdownMorphFrame {
    val ringing = 1f - EaseIn.transform(((t - 0.36f) / 0.10f).coerceIn(0f, 1f))
    val progress = 1f + (morphDropletSpring(t) - 1f) * ringing
    val pc = progress.coerceIn(0f, 1f)
    val toCard = card.center.y - anchor.center.y
    val away = sign(toCard)
    val dist = abs(toCard) / density.coerceAtLeast(1e-3f)
    val dip = min(0.21f * dist, 22f) * density * riseAndFall(t, 0.072f, 2.4f)

    // Converge dimensions directly to a nested capsule strictly inside the live anchor
    // so long->short option switches NEVER leave a thin horizontal stick protruding out the side.
    val endW = max(2f, anchor.width * PLATTER_IN_CONTROL)
    val endH = max(2f, anchor.height * PLATTER_IN_CONTROL)
    val rawW = max(2f, lerpF(card.width, endW, pc))
    val rawH = max(2f, lerpF(card.height, endH, pc))
    val clampBlend = mochiSmoothstep(0.72f, 0.96f, pc)
    val platterW = min(rawW, lerpF(rawW, anchor.width * 0.92f, clampBlend)).coerceAtLeast(2f)
    val platterH = min(rawH, lerpF(rawH, anchor.height * 0.92f, clampBlend)).coerceAtLeast(2f)

    val centerX = lerpF(card.center.x, anchor.center.x, pc)
    val centerY = lerpF(card.center.y, anchor.center.y, progress) + away * dip * ringing
    val platter = rectAt(Offset(centerX, centerY), platterW, platterH)
    val radius = lerpF(cardRadius, min(platterW, platterH) * 0.5f, pc)
        .coerceIn(0f, min(platterW, platterH) * 0.5f)
    val droplet = anchor

    val absorbed = EaseInOut.transform(((t / MORPH_CLOSE_SECONDS - 0.62f) / 0.30f).coerceIn(0f, 1f))
    val rawBlend = MORPH_BLEND_DP * density * min(1f, t / 0.06f) * (1f - absorbed)
    val blend = if (isMerged(droplet, min(droplet.width, droplet.height) * 0.5f, platter, rawBlend)) {
        0f
    } else {
        containedBlend(rawBlend, platter, radius, droplet)
    }
    val out = EaseOut.transform((t / CONTENT_OUT).coerceIn(0f, 1f))
    val reveal = (1f - out).coerceIn(0f, 1f)
    val blur = MAX_CONTENT_BLUR * (1f - reveal)

    return MochiDropdownMorphFrame(
        platter = platter,
        radius = radius,
        droplet = droplet,
        dropletScale = 1f,
        blend = blend,
        settled = (1f - pc).coerceIn(0f, 1f),
        reveal = reveal,
        blurDp = blur,
        contentScale = (platter.width / card.width.coerceAtLeast(1f)).coerceIn(0.3f, 1.1f),
        merge = absorbed,
    )
}

// ───────────────────────── Mochi Gaussian Blur Crossfade (ported from MochiBlurTransition.kt) ─────────────────────────

/**
 * Hardware-accelerated Gaussian blur + scale + fade crossfade (works on Android 12+ and HarmonyOS Skiko).
 */
@Composable
fun <T> MochiKmpBlurCrossfade(
    targetState: T,
    modifier: Modifier = Modifier,
    blurRadius: Dp = 6.dp,
    hiddenScale: Float = 0.90f,
    slideFraction: Float = 0f,
    direction: Int = 1,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable (T) -> Unit,
) {
    val density = LocalDensity.current
    val maxBlurPx = with(density) { blurRadius.toPx() }
    val animScope = rememberCoroutineScope()

    class BlurSlot(
        val state: T,
        val progress: Animatable<Float, *>,
        var slideSign: Float,
        var isExiting: Boolean = false,
        var job: kotlinx.coroutines.Job? = null,
    )

    val slots = remember { mutableStateListOf<BlurSlot>() }
    if (slots.isEmpty()) {
        slots.add(BlurSlot(targetState, progress = Animatable(1f), slideSign = 0f))
    }

    LaunchedEffect(targetState) {
        val active = slots.lastOrNull { !it.isExiting }
        if (active != null && active.state == targetState) return@LaunchedEffect
        val dir = if (direction >= 0) 1f else -1f

        // Drop any already-exiting ghosts immediately on rapid switches so at most
        // one outgoing item and one incoming item are ever animating at once.
        val staleExiting = slots.filter { it.isExiting }
        staleExiting.forEach { stale ->
            stale.job?.cancel()
            slots.remove(stale)
        }

        if (active != null) {
            active.job?.cancel()
            active.isExiting = true
            // Flip exit sign opposite to the incoming slide direction so old exits cleanly
            // while new enters from the other side instead of colliding.
            active.slideSign = -dir
            active.job = animScope.launch {
                try {
                    active.progress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
                    )
                } finally {
                    slots.remove(active)
                }
            }
        }

        val incoming = BlurSlot(targetState, progress = Animatable(0f), slideSign = dir)
        slots.add(incoming)
        incoming.job = animScope.launch {
            incoming.progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f),
            )
        }
    }

    Box(modifier = modifier, contentAlignment = contentAlignment) {
        slots.forEach { slot ->
            key(slot) {
                Box(
                    modifier = Modifier.graphicsLayer {
                        val p = slot.progress.value.coerceIn(0f, 1f)
                        val raw = slot.progress.value
                        val b = maxBlurPx * (1f - p) * (1f - p)
                        alpha = p
                        val k = hiddenScale + (1f - hiddenScale) * raw
                        scaleX = k
                        scaleY = k
                        if (slideFraction != 0f) {
                            translationY = slot.slideSign * (1f - raw) * slideFraction * size.height
                        }
                        if (b > 0.6f) {
                            renderEffect = BlurEffect(b, b, TileMode.Decal)
                        }
                    },
                    contentAlignment = contentAlignment,
                ) {
                    content(slot.state)
                }
            }
        }
    }
}
