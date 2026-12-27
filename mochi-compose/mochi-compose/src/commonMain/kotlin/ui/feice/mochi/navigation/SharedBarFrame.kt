// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

/**
 * 一帧里的一个形状：
 * - [baseRect] 是未加呼吸膨胀与毛细牵引的基础矩形，供连续链式转场下一步继续插值（膨胀与牵引不会随步数叠加）
 * - [rect] 是最终绘制矩形（只在链末尾按 [swell] 与 [cohesionShiftX] 一次性合成）
 * - [neckRadiusDp] / [neckReachDp] 为连续标量的融球液桥半径与作用间距（链式连推时连续衰减衔接，绝不在新步首帧瞬断）
 * - [absorbing] 为 true 表示该形状正在被并入 [absorbInto] 或原地淡出，不抢占后续链式步骤的配对，并在槽位中排在主形状之后
 */
internal class MorphShape(
    val baseRect: Rect,
    val rect: Rect,
    val corner: Float,
    val color: Color,
    val alpha: Float,
    val leading: Boolean,
    val glass: GlassFill? = null,
    val shadow: Float = 1f,
    val swell: Float = 0f,
    val cohesionShiftX: Float = 0f,
    val contentScale: Float = 1f,
    val neckRadiusDp: Float = 0f,
    val neckReachDp: Float = 3.5f,
    val absorbProgress: Float = 0f,
    val coalesceProgress: Float = 0f,
    val splitting: Boolean = false,
    val absorbing: Boolean = false,
    val unpaired: Boolean = false,
    val absorbInto: Int = -1,
    val darkAmount: Float = Float.NaN,
) {
    val radius: Float
        get() = radiusFor(rect)

    val baseRadius: Float
        get() = radiusFor(baseRect)

    private fun radiusFor(r: Rect): Float {
        val half = minOf(r.width, r.height) / 2f
        return if (corner < 0f) half else corner.coerceAtMost(half)
    }

    fun withFinalSwell(): MorphShape {
        val swelled = applySwell(baseRect, swell).let {
            if (abs(cohesionShiftX) > 0.001f) it.translate(cohesionShiftX, 0f) else it
        }
        if (swelled == rect) return this
        return MorphShape(
            baseRect = baseRect,
            rect = swelled,
            corner = corner,
            color = color,
            alpha = alpha,
            leading = leading,
            glass = glass,
            shadow = shadow,
            swell = swell,
            cohesionShiftX = cohesionShiftX,
            contentScale = contentScale,
            neckRadiusDp = neckRadiusDp,
            neckReachDp = neckReachDp,
            absorbProgress = absorbProgress,
            coalesceProgress = coalesceProgress,
            splitting = splitting,
            absorbing = absorbing,
            unpaired = unpaired,
            absorbInto = absorbInto,
            darkAmount = darkAmount,
        )
    }
}

/** 一步变形的目标形状快照（解耦 LayoutCoordinates，便于链式计算与单测验证） */
internal class MorphTarget(
    val rect: Rect,
    val cornerRadius: Float,
    val color: Color,
    val glass: GlassFill? = null,
    val shadow: Float = 1f,
    val darkAmount: Float = Float.NaN,
) {
    fun radiusFor(r: Rect): Float = if (cornerRadius < 0f) minOf(r.width, r.height) / 2f else cornerRadius
}

/**
 * 一帧里的一项内容：此刻的中心、透明度、模糊、缩放，以及在所在形状里的相对位置。
 * [exiting] 为 true 表示该项在更早一步中未在新页找到对应项、已进入退场淡出轨迹；后续快速连推步不会将其误配给新页同名按钮。
 */
internal class MorphContent(
    val handle: BarContentHandle,
    var center: Offset,
    var alpha: Float,
    var blur: Float,
    var scaleX: Float = handle.flex?.scaleX ?: 1f,
    var scaleY: Float = handle.flex?.scaleY ?: 1f,
) {
    var shape: Int = -1
    var fx: Float = 0.5f
    var fy: Float = 0.5f
    var usedInStep: Boolean = false
    var carriedInStep: Boolean = false
    var exiting: Boolean = false

    fun anchorTo(shapes: List<MorphShape>) {
        if (shape !in shapes.indices) return
        val r = shapes[shape].baseRect
        center = Offset(r.left + fx * r.width, r.top + fy * r.height)
    }

    fun applyFinalSwellOffset(shapes: List<MorphShape>) {
        if (shape !in shapes.indices) return
        val s = shapes[shape]
        val dc = s.rect.center - s.baseRect.center
        val dw = s.rect.width - s.baseRect.width
        val dh = s.rect.height - s.baseRect.height
        if (dc != Offset.Zero || dw != 0f || dh != 0f) {
            center = Offset(
                x = center.x + dc.x + (fx - 0.5f) * dw,
                y = center.y + dc.y + (fy - 0.5f) * dh,
            )
        }
    }
}

/** 一帧的共享顶栏：此刻的形状、内容和融球颈包络 */
internal class SharedBarFrame(val shapes: List<MorphShape>, val contents: List<MorphContent>, val envelope: Float)

/** 一步变形的结果：此刻的形状，以及旧形状 / 新页形状各自变成了结果里的第几个 */
internal class MorphStep(val shapes: List<MorphShape>, val fromOld: IntArray, val fromNew: IntArray)

/** 共享顶栏每帧复用的工作缓冲，避免侧推转场 120Hz 帧率下频繁分配 ArrayList / IntArray */
internal class SharedBarScratch {
    val shapesA = ArrayList<MorphShape>(6)
    val shapesB = ArrayList<MorphShape>(6)
    val finalShapes = ArrayList<MorphShape>(6)
    val contentsA = ArrayList<MorphContent>(6)
    val contentsB = ArrayList<MorphContent>(6)
    val targetShapes = ArrayList<MorphTarget>(4)
    val targetRects = ArrayList<Rect>(4)
    var aBuf = IntArray(8)
    var bBuf = IntArray(8)
    var dyingBuf = IntArray(8)
    var fromOld = IntArray(8)
    var fromNew = IntArray(8)

    fun ensureSizes(curSize: Int, targetSize: Int) {
        if (aBuf.size < curSize) aBuf = IntArray(maxOf(curSize, aBuf.size * 2))
        if (dyingBuf.size < curSize) dyingBuf = IntArray(maxOf(curSize, dyingBuf.size * 2))
        if (fromOld.size < curSize) fromOld = IntArray(maxOf(curSize, fromOld.size * 2))
        if (bBuf.size < targetSize) bBuf = IntArray(maxOf(targetSize, bBuf.size * 2))
        if (fromNew.size < targetSize) fromNew = IntArray(maxOf(targetSize, fromNew.size * 2))
    }
}

/** 尚未启动弹簧（首帧排版或外部直接控制）时以页面位置为准。 */
internal fun slideBarProgress(e: MochiNavEntry): Float = e.barMotion.pose?.visibility ?: slideProgress(e)

internal fun sharedBarFrame(nav: MochiNavigator, width: Float, blurMax: Float, scratch: SharedBarScratch? = null): SharedBarFrame? {
    if (width <= 0f) return null
    val chainStart = nav.slideChainStartIndex()
    if (chainStart < 0) return null
    val entries = nav.entries
    val chainEnd = entries.size
    val base = entries[chainStart]
    val bc = base.contentCoords?.takeIf { it.isAttached } ?: return null
    val mid = width / 2f
    val allBars = nav.barHandles

    var shapes: List<MorphShape> = (scratch?.shapesA?.apply { clear() } ?: ArrayList(4)).also { list ->
        for (i in 0 until allBars.size) {
            val h = allBars[i]
            if (h !is BarShapeHandle || h.entry !== base || !h.shown()) continue
            val r = h.restRect(bc) ?: continue
            list += MorphShape(
                baseRect = r,
                rect = r,
                corner = h.cornerRadius,
                color = h.color,
                alpha = 1f,
                leading = r.center.x < mid,
                glass = h.glass,
                shadow = h.shadow().coerceIn(0f, 1f),
                darkAmount = h.darkAmount(),
            )
        }
    }
    var contents = (scratch?.contentsA?.apply { clear() } ?: ArrayList(4)).also { list ->
        for (i in 0 until allBars.size) {
            val h = allBars[i]
            if (h !is BarContentHandle || h.entry !== base || !h.shown()) continue
            val r = h.restRect(bc) ?: continue
            list += MorphContent(h, r.center, 1f, 0f).also { it.attach(r, shapes) }
        }
    }
    var envelope = 0f
    val targetShapes = scratch?.targetShapes ?: ArrayList(4)
    val targetRects = scratch?.targetRects ?: ArrayList(4)
    for (k in chainStart + 1 until chainEnd) {
        val page = entries[k]
        val pc = page.contentCoords?.takeIf { it.isAttached } ?: continue
        val pose = page.barMotion.pose ?: SharedBarPose(slideProgress(page))
        val m = pose.visibility.coerceIn(0f, 1f)
        // 新推入页面尚处于 awaitFrameSettle（m == 0）时严格保持前序步骤的形状与内容，避免套用前序步骤标记造成首帧闪烁
        if (pose.atStart()) continue
        val reverse = page.morphReverse
        envelope = maxOf(envelope, fuseEnvelope(m))
        targetShapes.clear()
        targetRects.clear()
        for (i in 0 until allBars.size) {
            val h = allBars[i]
            if (h !is BarShapeHandle || h.entry !== page || !h.shown()) continue
            val r = h.restRect(pc) ?: continue
            targetShapes += MorphTarget(
                rect = r,
                cornerRadius = h.cornerRadius,
                color = h.color,
                glass = h.glass,
                shadow = h.shadow().coerceIn(0f, 1f),
                darkAmount = h.darkAmount(),
            )
            targetRects += r
        }
        val step = if (scratch != null) {
            val outShapes = if (shapes === scratch.shapesA) scratch.shapesB else scratch.shapesA
            outShapes.clear()
            scratch.ensureSizes(shapes.size, targetShapes.size)
            morphStepCore(
                cur = shapes,
                target = targetShapes,
                pose = pose,
                mid = mid,
                reverse = reverse,
                out = outShapes,
                fromOld = scratch.fromOld,
                fromNew = scratch.fromNew,
                aBuf = scratch.aBuf,
                bBuf = scratch.bBuf,
                dyingBuf = scratch.dyingBuf,
            )
        } else {
            morphStep(shapes, targetShapes, m, mid, reverse, pose)
        }
        for (i in 0 until contents.size) {
            val c = contents[i]
            c.usedInStep = false
            c.carriedInStep = false
            c.shape = if (c.shape in step.fromOld.indices) step.fromOld[c.shape] else -1
            c.anchorTo(step.shapes)
        }
        val next = if (scratch != null) {
            (if (contents === scratch.contentsA) scratch.contentsB else scratch.contentsA).apply { clear() }
        } else {
            ArrayList(contents.size + 4)
        }
        for (i in 0 until allBars.size) {
            val h = allBars[i]
            if (h !is BarContentHandle || h.entry !== page || !h.shown()) continue
            val r = h.restRect(pc) ?: continue
            val inc = MorphContent(h, r.center, 0f, 0f)
            inc.attach(r, targetRects, step.fromNew)
            inc.anchorTo(step.shapes)
            val hostShape = step.shapes.getOrNull(inc.shape)
            var old: MorphContent? = null
            for (ci in 0 until contents.size) {
                val cand = contents[ci]
                // 已在更早一步失配进入退场（exiting）的旧页残影不可再与后续新页同名内容配对，防止 A → B → A 连推时半途断配跳变
                if (!cand.usedInStep && !cand.exiting && cand.handle.id == h.id && (old == null || cand.alpha > old.alpha)) {
                    old = cand
                }
            }
            if (old != null) {
                old.usedInStep = true
                val anchored = inc.center
                val blendedCenter = lerp(old.center, anchored, m)
                if (h.contentKey != null && h.contentKey == old.handle.contentKey) {
                    val chosen = when {
                        m >= 0.5f && h.recorded && h.size.width >= 1f -> h
                        old.handle.recorded && old.handle.size.width >= 1f -> old.handle
                        else -> h
                    }
                    val moving = (old.center - anchored).getDistance() > 0.5f
                    val droplet = hostShape?.contentScale ?: 1f
                    val carriedItem = MorphContent(
                        handle = chosen,
                        center = blendedCenter,
                        alpha = lerp(old.alpha, 1f, m),
                        blur = old.blur * (1f - m) + if (moving) blurMax * 0.45f * pop(m) else 0f,
                        scaleX = lerp(old.scaleX, h.flex?.scaleX ?: 1f, m) * droplet,
                        scaleY = lerp(old.scaleY, h.flex?.scaleY ?: 1f, m) * droplet,
                    ).apply {
                        shape = inc.shape
                        fx = inc.fx
                        fy = inc.fy
                    }
                    old.carriedInStep = true
                    next += carriedItem
                    continue
                }
                inc.center = blendedCenter
                old.center = blendedCenter
            }
            inc.alpha = 1f
            inc.applyTransition(hostShape, m, reverse, incoming = true, blurMax = blurMax)
            if (inc.alpha > ContentAlphaCut || m > MorphEpsilon) next += inc
        }
        for (i in 0 until contents.size) {
            val c = contents[i]
            if (c.carriedInStep) continue
            val wasAlreadyExiting = c.exiting
            if (!c.usedInStep) c.exiting = true
            val hostShape = step.shapes.getOrNull(c.shape)
            if (wasAlreadyExiting) {
                // 更早一步已在退场的残影不能再因新一步的分裂而恢复亮度。
                val fade = 1f - smoothstep(0.02f, 0.32f, m)
                c.alpha *= fade
                c.blur = maxOf(c.blur, blurMax * smoothstep(0f, 0.26f, m))
                val s = lerp(0.88f, 1f, fade)
                c.scaleX *= s
                c.scaleY *= s
            } else {
                c.applyTransition(hostShape, m, reverse, incoming = false, blurMax = blurMax)
            }
            if (c.alpha > ContentAlphaCut) next += c
        }
        shapes = step.shapes
        contents = next
    }
    var anyFinalTransform = false
    for (i in 0 until shapes.size) {
        val s = shapes[i]
        if (abs(s.swell) > 0.0005f || abs(s.cohesionShiftX) > 0.001f) {
            anyFinalTransform = true
            break
        }
    }
    val finalShapes = if (!anyFinalTransform) {
        shapes
    } else {
        (scratch?.finalShapes?.apply { clear() } ?: ArrayList(shapes.size)).also { out ->
            for (i in 0 until shapes.size) out += shapes[i].withFinalSwell()
        }
    }
    if (anyFinalTransform) {
        for (i in 0 until contents.size) contents[i].applyFinalSwellOffset(finalShapes)
    }
    if (contents.size > 1) {
        for (i in 1 until contents.size) {
            val key = contents[i]
            var j = i - 1
            while (j >= 0 && contents[j].alpha > key.alpha) {
                contents[j + 1] = contents[j]
                j--
            }
            contents[j + 1] = key
        }
    }
    return SharedBarFrame(finalShapes, contents, envelope)
}

/**
 * incoming 只表示来自栈中较高的一页。返回时这页正在退场，用起步方向统一两侧的显影曲线。
 * 模糊只盖住符号交接，文字恢复清晰时外壳仍能沿原来的进度继续收尾。
 */
private fun MorphContent.applyTransition(host: MorphShape?, m: Float, reverse: Boolean, incoming: Boolean, blurMax: Float) {
    val entering = incoming != reverse
    val phase = if (reverse) 1f - m else m
    val visibility: Float
    val defocus: Float
    when {
        host?.unpaired == true -> {
            // 整侧消失时没有吸纳目标。内容随底板一起失焦，不能沿用吸纳进度（始终为零）。
            visibility = sideVisibility(phase, entering)
            defocus = if (entering) {
                0.44f * (1f - smoothstep(0.32f, 0.82f, phase))
            } else {
                0.50f * smoothstep(0f, 0.55f, phase)
            }
        }

        host?.absorbing == true && !entering -> {
            val flight = host.absorbProgress
            visibility = 1f - smoothstep(0.12f, 0.90f, flight)
            defocus = 0.5f * smoothstep(0.12f, 0.82f, flight)
        }

        host != null && (host.splitting || host.coalesceProgress > 0f) -> {
            if (entering) {
                visibility = smoothstep(0.18f, 0.72f, phase)
                defocus = 0.4f * (1f - smoothstep(0.36f, 0.83f, phase))
            } else {
                visibility = 1f - smoothstep(0.04f, 0.52f, phase)
                defocus = 0.48f * smoothstep(0f, 0.44f, phase)
            }
        }

        entering -> {
            visibility = smoothstep(0.34f, 0.78f, phase)
            defocus = 1f - smoothstep(0.32f, 0.82f, phase)
        }

        else -> {
            visibility = 1f - smoothstep(0.04f, 0.44f, phase)
            defocus = smoothstep(0f, 0.40f, phase)
        }
    }
    alpha *= visibility
    blur = maxOf(blur, blurMax * defocus)
    val scale = (host?.contentScale ?: 1f) * lerp(if (host?.unpaired == true) 1f else 0.86f, 1f, visibility)
    scaleX *= scale
    scaleY *= scale
}

/** 内容挂到所在的形状上：找包含它中心的那个形状，记下相对位置 */
private fun MorphContent.attach(rest: Rect, shapes: List<MorphShape>) {
    var idx = -1
    for (i in 0 until shapes.size) {
        val s = shapes[i]
        if (!s.absorbing && s.baseRect.contains(rest.center)) {
            idx = i
            break
        }
    }
    if (idx < 0) {
        for (i in 0 until shapes.size) {
            if (shapes[i].baseRect.contains(rest.center)) {
                idx = i
                break
            }
        }
    }
    if (idx < 0) return
    shape = idx
    val r = shapes[idx].baseRect
    fx = if (r.width > 0f) (rest.center.x - r.left) / r.width else 0.5f
    fy = if (r.height > 0f) (rest.center.y - r.top) / r.height else 0.5f
}

/** 新页的内容挂到新页的形状上（形状在这一步结果里的序号由 indexMap 给出） */
private fun MorphContent.attach(rest: Rect, restShapes: List<Rect>, indexMap: IntArray) {
    var idx = -1
    for (i in 0 until restShapes.size) {
        if (restShapes[i].contains(rest.center)) {
            idx = i
            break
        }
    }
    if (idx < 0 || idx !in indexMap.indices) return
    shape = indexMap[idx]
    val r = restShapes[idx]
    fx = if (r.width > 0f) (rest.center.x - r.left) / r.width else 0.5f
    fy = if (r.height > 0f) (rest.center.y - r.top) / r.height else 0.5f
}

private const val ContentAlphaCut = 0.003f
