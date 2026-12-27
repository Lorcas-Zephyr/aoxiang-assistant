// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.lerpRect
import ui.feice.mochi.utils.smoothstep

internal inline fun sortIndicesBy(indices: IntArray, count: Int, keyOf: (Int) -> Float) {
    for (i in 1 until count) {
        val idx = indices[i]
        val k = keyOf(idx)
        var j = i - 1
        while (j >= 0 && keyOf(indices[j]) > k) {
            indices[j + 1] = indices[j]
            j--
        }
        indices[j + 1] = idx
    }
}

/**
 * 从当前形状变向目标页的形状（支持快速连续多步推入与中途折返）：
 * - 形状按屏幕外缘配对，主按钮的宽度变化决定内侧按钮何时接入或分离。
 * - 推入和返回共用几何，转场中途折返只改变进度，不重新选择轨迹。
 * - 连续多页链式变形时，[MorphShape.swell]、[MorphShape.cohesionShiftX] 与 [MorphShape.neckRadiusDp] 均跨步连续传递，
 *   任意时刻打断或快速连击推入均保持 C0 连续无跳变
 */
internal fun morphStep(
    cur: List<MorphShape>,
    target: List<MorphTarget>,
    m: Float,
    mid: Float,
    reverse: Boolean = false,
    pose: SharedBarPose = SharedBarPose(m),
): MorphStep = morphStepCore(
    cur = cur,
    target = target,
    pose = pose,
    mid = mid,
    reverse = reverse,
    out = ArrayList(maxOf(cur.size, target.size)),
    fromOld = IntArray(cur.size),
    fromNew = IntArray(target.size),
    aBuf = IntArray(cur.size),
    bBuf = IntArray(target.size),
    dyingBuf = IntArray(cur.size),
)

internal fun morphStepCore(
    cur: List<MorphShape>,
    target: List<MorphTarget>,
    pose: SharedBarPose,
    mid: Float,
    reverse: Boolean,
    out: ArrayList<MorphShape>,
    fromOld: IntArray,
    fromNew: IntArray,
    aBuf: IntArray,
    bBuf: IntArray,
    dyingBuf: IntArray,
): MorphStep {
    fromOld.fill(-1)
    fromNew.fill(-1)
    val m = pose.visibility.coerceIn(0f, 1f)
    val phase = if (reverse) 1f - m else m
    val outer = if (reverse) 1f - pose.outer else pose.outer
    val inner = if (reverse) 1f - pose.inner else pose.inner
    val stretch = ((outer - inner) * 1.58f).coerceIn(-0.25f, 1f)
    val tension = (if (reverse) -pose.pull else pose.pull) * 2f
    if (pose.atStart()) {
        for (i in cur.indices) fromOld[i] = i
        for (side in 0..1) {
            val leading = side == 0
            fun order(r: Rect) = if (leading) r.left else -r.right
            var aCount = 0
            for (i in 0 until cur.size) {
                val s = cur[i]
                if (s.leading == leading && !s.absorbing) aBuf[aCount++] = i
            }
            sortIndicesBy(aBuf, aCount) { order(cur[it].baseRect) }
            if (aCount > 0) {
                var bCount = 0
                for (i in 0 until target.size) {
                    if ((target[i].rect.center.x < mid) == leading) bBuf[bCount++] = i
                }
                sortIndicesBy(bBuf, bCount) { order(target[it].rect) }
                for (i in 0 until bCount) {
                    fromNew[bBuf[i]] = aBuf[minOf(i, aCount - 1)]
                }
            }
        }
        return MorphStep(cur, fromOld, fromNew)
    }

    val carryFade = 1f - pose.outer.coerceIn(0f, 1f)

    for (side in 0..1) {
        val leading = side == 0
        val dirToInner = if (leading) 1f else -1f
        fun order(r: Rect) = if (leading) r.left else -r.right
        var aCount = 0
        var dyingCount = 0
        for (i in 0 until cur.size) {
            val s = cur[i]
            if (s.leading != leading) continue
            if (!s.absorbing) aBuf[aCount++] = i else dyingBuf[dyingCount++] = i
        }
        sortIndicesBy(aBuf, aCount) { order(cur[it].baseRect) }
        var bCount = 0
        for (i in 0 until target.size) {
            if ((target[i].rect.center.x < mid) == leading) bBuf[bCount++] = i
        }
        sortIndicesBy(bBuf, bCount) { order(target[it].rect) }
        val n = minOf(aCount, bCount)
        val extraOnTarget = bCount > aCount
        val changingCount = aCount != bCount && n > 0
        val splitting = extraOnTarget != reverse

        // 用单按钮一端相对双按钮外侧的宽度增量区分圆变胶囊、圆变圆和胶囊收窄。
        // 以实测高度归一化，字号变化或按压形变不会切换到另一条离散轨迹。
        val widthDelta = if (changingCount) {
            val a = cur[aBuf[n - 1]].baseRect
            val b = target[bBuf[n - 1]].rect
            (if (extraOnTarget) a.width - b.width else b.width - a.width) / maxOf(a.height, b.height, 1f)
        } else {
            0f
        }
        val widening = smoothstep(0f, 0.5f, widthDelta)
        val narrowing = smoothstep(0f, 0.5f, -widthDelta)
        // 外侧变宽时更早带动内侧按钮。位移保留弹簧的超调，只有透明度和融球权重需要截断。
        val flight = lerp(inner, outer, widening)
        val separation = lerp(inner, outer, 0.24f + 0.62f * widening + 0.28f * narrowing)
        val neckRadius = if (splitting) {
            splitNeckRadiusDp(separation) * lerp(0.60f, 1f, narrowing)
        } else {
            CoalesceFuseRadius.value * smoothstep(0f, 0.25f, flight)
        }
        val neckReach = if (splitting) SplitFuseReach.value else CoalesceFuseReach.value
        val restPairGap: Float = when {
            aCount > bCount && n > 0 -> pairEdgeGap(cur[aBuf[n - 1]].baseRect, cur[aBuf[n]].baseRect)
            bCount > aCount && n > 0 -> pairEdgeGap(target[bBuf[n - 1]].rect, target[bBuf[n]].rect)
            else -> 0f
        }

        for (i in 0 until n) {
            val ai = aBuf[i]
            val bi = bBuf[i]
            val from = cur[ai]
            val to = target[bi]
            val dpUnit = (to.rect.height.coerceAtLeast(1f)) / 44f
            val parent = changingCount && i == n - 1
            val stepNeckRad = if (parent) neckRadius else 0f
            val stepNeckReach = if (parent) neckReach else PairedFuseReach.value
            val tugX = when {
                !parent -> 0f
                splitting -> dirToInner * minOf(restPairGap * 0.58f, 7f * dpUnit) * tension
                else -> -dirToInner * 1.5f * dpUnit * tension
            }
            // 大胶囊收成圆时只让中心越过终点，避免宽度小于高度或尺寸反转。
            val posT = pose.outer.coerceIn(0f, 1f)
            val overShiftX = ((to.rect.center.x - from.baseRect.center.x) * (pose.outer - posT)).coerceIn(-6f * dpUnit, 6f * dpUnit)
            val base = lerpRect(from.baseRect, to.rect, posT).translate(overShiftX, 0f)
            val corner = if (from.corner < 0f && to.cornerRadius < 0f) -1f else lerp(from.baseRadius, to.radiusFor(to.rect), posT)
            val glass = if (m >= 0.5f) (to.glass ?: from.glass) else (from.glass ?: to.glass)
            val pulse = if (parent) stretch else stretch * shapeChange(from.baseRect, to.rect)
            val swell = blendSwell(from.swell * (1f - m), pulse)
            val combinedShiftX = from.cohesionShiftX * (1f - m) + tugX
            val combinedNeckRad = maxOf(from.neckRadiusDp * carryFade, stepNeckRad)
            val combinedNeckReach = if (from.neckRadiusDp > 0.05f) lerp(from.neckReachDp, stepNeckReach, 1f - carryFade) else stepNeckReach
            fromOld[ai] = out.size
            fromNew[bi] = out.size
            out += MorphShape(
                baseRect = base,
                rect = base,
                corner = corner,
                color = lerp(from.color, to.color, m),
                alpha = lerp(from.alpha, 1f, m),
                leading = leading,
                glass = glass,
                shadow = lerp(from.shadow, to.shadow, m),
                swell = swell,
                cohesionShiftX = combinedShiftX,
                neckRadiusDp = combinedNeckRad,
                neckReachDp = combinedNeckReach,
                coalesceProgress = if (parent && !splitting) phase else 0f,
                splitting = parent && splitting && phase < 0.999f,
                darkAmount = lerpDarkAmount(from.darkAmount, to.darkAmount, m),
            )
        }

        // 多出的按钮来自哪一页只影响源矩形和索引。两种方向沿同一条轨迹走，避免回退时尺寸或位置不对称。
        for (j in n until maxOf(aCount, bCount)) {
            val idx = if (extraOnTarget) bBuf[j] else aBuf[j]
            val map = if (extraOnTarget) fromNew else fromOld
            if (n == 0) {
                val unpaired = if (extraOnTarget) {
                    appearShape(target[idx], phase, stretch, entering = !reverse, leading = leading)
                } else {
                    vanishShape(cur[idx], m, phase, stretch, entering = reverse)
                }
                if (unpaired != null) {
                    map[idx] = out.size
                    out += unpaired
                }
                continue
            }

            val parentIdx = fromOld[aBuf[n - 1]]
            val parent = out[parentIdx]
            val from = cur[if (extraOnTarget) aBuf[n - 1] else idx]
            val to = target[if (extraOnTarget) idx else bBuf[n - 1]]
            val satellite = if (extraOnTarget) to.rect else from.baseRect
            val single = if (extraOnTarget) from.baseRect else to.rect
            val unit = satellite.height.coerceAtLeast(1f) / 44f
            // 被吸纳的按钮只在已经完全藏进主按钮后移除。回弹时不会再从圆心里闪出来。
            val towardSingle = if (splitting) 1f - separation else flight
            if (towardSingle >= (if (splitting) 1f else AbsorbCut)) {
                map[idx] = parentIdx
                continue
            }
            val inset = dirToInner * 6.2f * unit
            val anchor = if (splitting) single else parent.baseRect
            val cx = lerp(satellite.center.x, anchor.center.x + inset, towardSingle)
            val cy = lerp(satellite.center.y, anchor.center.y, towardSingle)
            val initial = minOf(BudMinScale, single.width * 0.60f / satellite.width.coerceAtLeast(1f))
            val scale = lerp(1f, initial, towardSingle.coerceIn(0f, 1f))
            val shift = if (splitting) 0f else dirToInner * narrowing * 2.4f * unit * stretch
            val swell = if (splitting) tension * 0.65f * scale else 0f
            val half = Offset(satellite.width, satellite.height) * (scale * 0.5f)
            val center = Offset(cx, cy)
            val base = Rect(center - half, center + half)
            val corner = if (from.corner < 0f && to.cornerRadius < 0f) {
                -1f
            } else {
                val t = (if (extraOnTarget) 1f - towardSingle else towardSingle).coerceIn(0f, 1f)
                lerp(from.baseRadius, to.radiusFor(to.rect), t) * scale
            }
            map[idx] = out.size
            out += MorphShape(
                baseRect = base,
                rect = base,
                corner = corner,
                color = if (extraOnTarget && splitting) to.color else lerp(from.color, to.color, m),
                alpha = if (extraOnTarget) lerp(from.alpha, 1f, m) else from.alpha,
                leading = leading,
                glass = if (extraOnTarget && (!splitting || m >= 0.5f)) to.glass ?: from.glass else from.glass ?: to.glass,
                shadow = lerp(from.shadow, to.shadow, m),
                swell = blendSwell(from.swell * (1f - m), swell),
                cohesionShiftX = from.cohesionShiftX * (1f - m) + shift,
                contentScale = scale,
                neckRadiusDp = if (extraOnTarget) neckRadius else maxOf(from.neckRadiusDp * carryFade, neckRadius),
                neckReachDp = if (!extraOnTarget && from.neckRadiusDp > 0.05f) lerp(neckReach, from.neckReachDp, carryFade) else neckReach,
                absorbProgress = if (splitting) 0f else flight.coerceIn(0f, 1f),
                coalesceProgress = if (splitting) 0f else phase,
                splitting = splitting && phase < 0.999f,
                absorbing = !splitting,
                absorbInto = parentIdx,
                darkAmount = lerpDarkAmount(from.darkAmount, to.darkAmount, m),
            )
        }

        // 前序步骤遗留的吸纳中水滴：在后续快速连推步中迅速向宿主圆心收拢，绝不与新萌芽水滴反向对穿粘连
        for (di in 0 until dyingCount) {
            val oldIdx = dyingBuf[di]
            val from = cur[oldIdx]
            val mappedParent = from.absorbInto.takeIf { it in fromOld.indices }?.let { fromOld[it] } ?: -1
            if (mappedParent in out.indices) {
                if (m >= AbsorbCut) {
                    fromOld[oldIdx] = mappedParent
                } else {
                    val parent = out[mappedParent]
                    val pSat = 1f - carryFade
                    val shrink = lerp(1f, 0.22f, pSat)
                    val sSat = from.contentScale * shrink
                    val cx = lerp(from.baseRect.center.x, parent.baseRect.center.x, pSat)
                    val cy = lerp(from.baseRect.center.y, parent.baseRect.center.y, pSat)
                    val w = from.baseRect.width * shrink
                    val h = from.baseRect.height * shrink
                    val base = Rect(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f)
                    fromOld[oldIdx] = out.size
                    out += MorphShape(
                        baseRect = base,
                        rect = base,
                        corner = if (from.corner < 0f && parent.corner < 0f) -1f else lerp(from.baseRadius, parent.baseRadius, pSat),
                        color = lerp(from.color, parent.color, m),
                        alpha = from.alpha,
                        leading = leading,
                        glass = from.glass ?: parent.glass,
                        shadow = lerp(from.shadow, parent.shadow, m),
                        swell = from.swell * (1f - m),
                        cohesionShiftX = lerp(from.cohesionShiftX, parent.cohesionShiftX, pSat),
                        contentScale = sSat,
                        neckRadiusDp = from.neckRadiusDp * carryFade,
                        neckReachDp = from.neckReachDp,
                        absorbProgress = maxOf(from.absorbProgress, pSat),
                        coalesceProgress = maxOf(from.coalesceProgress, m),
                        absorbing = true,
                        absorbInto = mappedParent,
                        darkAmount = lerpDarkAmount(from.darkAmount, parent.darkAmount, m),
                    )
                }
            } else {
                val vanished = vanishShape(from, m)
                if (vanished != null) {
                    fromOld[oldIdx] = out.size
                    out += vanished
                }
            }
        }
    }
    return MorphStep(out, fromOld, fromNew)
}

internal fun SharedBarPose.atStart(): Boolean = visibility == 0f && outer == 0f && inner == 0f && pull == 0f

// 液桥随实际伸展量变细。是否连通由两个轮廓的间隙决定。
private fun splitNeckRadiusDp(separation: Float): Float =
    SplitFuseRadius.value * (1f - separation.coerceIn(0f, 1f) * separation.coerceIn(0f, 1f))

private fun blendSwell(previous: Float, next: Float): Float = when {
    previous * next < 0f -> previous + next
    abs(previous) > abs(next) -> previous
    else -> next
}

private fun pairEdgeGap(a: Rect, b: Rect): Float = maxOf(0f, a.left - b.right, b.left - a.right)

private fun lerpDarkAmount(a: Float, b: Float, t: Float): Float = when {
    !a.isNaN() && !b.isNaN() -> lerp(a, b, t)
    !a.isNaN() -> a
    !b.isNaN() -> b
    else -> Float.NaN
}

internal fun sideVisibility(phase: Float, entering: Boolean): Float =
    if (entering) smoothstep(0f, 0.85f, phase) else 1f - smoothstep(0f, 0.77f, phase)

private fun appearShape(to: MorphTarget, phase: Float, stretch: Float, entering: Boolean, leading: Boolean): MorphShape? {
    val e = sideVisibility(phase, entering)
    if (e <= ShapeAlphaCut) return null
    val rr = to.rect
    return MorphShape(
        baseRect = rr,
        rect = rr,
        corner = to.cornerRadius,
        unpaired = true,
        swell = stretch * 0.48f,
        color = to.color,
        alpha = e,
        leading = leading,
        glass = to.glass,
        shadow = to.shadow,
        darkAmount = to.darkAmount,
    )
}

private fun vanishShape(from: MorphShape, m: Float, phase: Float = m, stretch: Float = 0f, entering: Boolean = false): MorphShape? {
    val e = sideVisibility(phase, entering)
    val alpha = from.alpha * e
    if (alpha <= ShapeAlphaCut) return null
    val rr = from.baseRect
    return MorphShape(
        baseRect = rr,
        rect = rr,
        corner = from.corner,
        unpaired = true,
        swell = blendSwell(from.swell * (1f - m), stretch * 0.48f),
        cohesionShiftX = from.cohesionShiftX * (1f - m),
        color = from.color,
        alpha = alpha,
        leading = from.leading,
        glass = from.glass,
        shadow = from.shadow,
        absorbing = true,
        darkAmount = from.darkAmount,
    )
}

internal fun shapeChange(from: Rect, to: Rect): Float {
    val delta = maxOf(
        abs(from.left - to.left),
        abs(from.right - to.right),
        abs(from.top - to.top),
        abs(from.bottom - to.bottom),
    )
    if (delta <= 0.01f) return 0f
    val ref = minOf(from.minDimension, to.minDimension).coerceAtLeast(1f) * 0.5f
    return smoothstep(0f, ref, delta)
}

internal fun applySwell(base: Rect, swell: Float): Rect {
    if (abs(swell) <= 0.0005f) return base
    val s = swell.coerceIn(-0.25f, 1f)
    val sign = if (s < 0f) -1f else 1f
    val absS = abs(s)
    val dh = base.height * SwellY * absS * 0.5f
    val dw = min(base.width * SwellY * absS * 0.5f, dh * SwellMaxWidthRatio)
    return Rect(base.left - dw * sign, base.top - dh * sign, base.right + dw * sign, base.bottom + dh * sign)
}

internal fun pop(t: Float): Float = 4f * t * (1f - t)

internal fun fuseEnvelope(m: Float): Float = smoothstep(0f, 0.02f, m) * (1f - smoothstep(0.97f, 1f, m))

internal val ContentBlur = 15.dp

internal const val SwellY: Float = 0.175f
private const val SwellMaxWidthRatio: Float = 1.35f

private const val BudMinScale = 0.42f

private const val AbsorbCut = 0.97f

internal const val MorphEpsilon = 0.001f
internal const val ShapeAlphaCut = 0.003f
internal const val GroupAlphaTolerance = 0.02f
