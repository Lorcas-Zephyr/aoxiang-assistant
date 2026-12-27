// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glass.blobExposure
import ui.feice.mochi.effect.glass.blobPairFuse
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.proximityFuse

/** 一个稳定玻璃槽位在一帧里的渲染数据 */
internal class GlassSlotGroup(
    val blobs: List<MochiBlob>,
    val shapes: List<MorphShape>,
    var alpha: Float,
    var shadow: Float,
    var fill: GlassFill,
    var splitting: Boolean = false,
    var absorbing: Boolean = false,
    var darkAmount: Float = Float.NaN,
)

/** 玻璃槽位分配的帧级复用缓冲 */
internal class GlassSlotScratch {
    val slots: Array<GlassSlotGroup?> = arrayOfNulls(SharedGlassSlots)
    var order: IntArray = IntArray(8)
    val blobLists: Array<ArrayList<MochiBlob>> = Array(SharedGlassSlots) { ArrayList(2) }
    val shapeLists: Array<ArrayList<MorphShape>> = Array(SharedGlassSlots) { ArrayList(2) }
    val groups: Array<GlassSlotGroup?> = arrayOfNulls(SharedGlassSlots)
    var lastFrame: SharedBarFrame? = null
    var lastFill: GlassFill? = null
}

/**
 * 把一帧里的玻璃形状分配到固定槽位（0 = 左侧主组，1 = 右侧主组，2..3 = 其余不同材质或不同透明度的溢出组）。
 * 同一槽位内严格按「非吸纳主形状自屏幕外缘向内优先、吸纳中水滴置后」排序，
 * 确保 AGSL `groupD` 中 `uEl[0]` 恒定为主按钮，快速连推交叉时绝不翻转主次顺序或误串融球半径。
 */
internal fun assignGlassSlots(frame: SharedBarFrame?, fill: GlassFill?): Array<GlassSlotGroup?> =
    fillGlassSlots(frame, fill, GlassSlotScratch())

private fun slotShapeOrderKey(s: MorphShape): Float {
    val sideBase = if (s.leading) 0f else 1_000_000f
    val absorbPenalty = if (s.absorbing) 100_000f else 0f
    val outerToInner = if (s.leading) s.rect.left else -s.rect.right
    return sideBase + absorbPenalty + outerToInner
}

/**
 * 零分配槽位填充：复用 [out] 中的槽位数组、排序索引缓冲、blob 列表与 [GlassSlotGroup]，
 * 同帧多次读取时命中 `frame === out.lastFrame && fill === out.lastFill` 直接 O(1) 返回
 */
internal fun fillGlassSlots(frame: SharedBarFrame?, fill: GlassFill?, out: GlassSlotScratch): Array<GlassSlotGroup?> {
    if (frame === out.lastFrame && fill === out.lastFill && frame != null) {
        return out.slots
    }
    out.lastFrame = frame
    out.lastFill = fill
    val slots = out.slots
    for (s in 0 until SharedGlassSlots) slots[s] = null
    val shapes = frame?.shapes ?: return slots
    val n = shapes.size
    if (n == 0) return slots
    if (out.order.size < n) out.order = IntArray(maxOf(n, out.order.size * 2))
    val order = out.order
    for (idx in 0 until n) order[idx] = idx
    sortIndicesBy(order, n) { slotShapeOrderKey(shapes[it]) }
    var overflow = 2
    var i = 0
    while (i < n) {
        val first = shapes[order[i]]
        val glass = first.glass
        if (glass == null || first.alpha <= ShapeAlphaCut) {
            i++
            continue
        }
        val slot = when {
            first.leading && slots[0] == null -> 0
            !first.leading && slots[1] == null -> 1
            overflow < SharedGlassSlots -> overflow++
            else -> -1
        }
        val blobs = if (slot >= 0) out.blobLists[slot].apply { clear() } else null
        val slotShapes = if (slot >= 0) out.shapeLists[slot].apply { clear() } else null
        blobs?.add(MochiBlob(first.rect, first.radius))
        slotShapes?.add(first)
        var count = 1
        var sumAlpha = first.alpha
        var sumShadow = first.shadow
        var sumDark = if (first.darkAmount.isNaN()) 0f else first.darkAmount
        var darkCount = if (first.darkAmount.isNaN()) 0 else 1
        var anySplitting = first.splitting
        var anyAbsorbing = first.absorbing
        var prev = first
        var j = i + 1
        while (j < n) {
            val cand = shapes[order[j]]
            val cg = cand.glass
            if (cg == null || cand.alpha <= ShapeAlphaCut) {
                j++
                continue
            }
            val darkCompatible = prev.darkAmount.isNaN() ||
                cand.darkAmount.isNaN() ||
                abs(prev.darkAmount - cand.darkAmount) <= GroupDarkTolerance
            val compatible = prev.leading == cand.leading &&
                abs(prev.alpha - cand.alpha) <= GroupAlphaTolerance &&
                darkCompatible &&
                glass.material == cg.material &&
                (fill != null || glass.source === cg.source)
            if (!compatible) break
            blobs?.add(MochiBlob(cand.rect, cand.radius))
            slotShapes?.add(cand)
            count++
            sumAlpha += cand.alpha
            sumShadow += cand.shadow
            if (!cand.darkAmount.isNaN()) {
                sumDark += cand.darkAmount
                darkCount++
            }
            if (cand.splitting) anySplitting = true
            if (cand.absorbing) anyAbsorbing = true
            prev = cand
            j++
        }
        if (slot >= 0 && blobs != null && slotShapes != null) {
            val avgAlpha = sumAlpha / count
            val avgShadow = sumShadow / count
            val avgDark = if (darkCount > 0) sumDark / darkCount else Float.NaN
            val existing = out.groups[slot]
            if (existing != null) {
                existing.alpha = avgAlpha
                existing.shadow = avgShadow
                existing.fill = glass
                existing.splitting = anySplitting
                existing.absorbing = anyAbsorbing
                existing.darkAmount = avgDark
                slots[slot] = existing
            } else {
                val created = GlassSlotGroup(blobs, slotShapes, avgAlpha, avgShadow, glass, anySplitting, anyAbsorbing, avgDark)
                out.groups[slot] = created
                slots[slot] = created
            }
        }
        i = j
    }
    return slots
}

/**
 * 连续标量驱动的成对液桥半径计算（供 [SharedBarGlass] 与纯色回退共用）：
 * - 当一块正在吸纳（[sa.absorbing]）而另一块是新一步萌芽的新按钮（`sb.splitting && sbIndex != sa.absorbInto`）时，
 *   两者属于相反方向的独立步骤，严格返回 0 防止对穿粘连；
 * - 其余相邻配对直接读取 [MorphShape.neckRadiusDp] 与 [MorphShape.neckReachDp]，跨链式步骤连续衔接无跳变。
 */
internal fun sharedBarShapePairFuse(sa: MorphShape?, sb: MorphShape?, aRect: Rect, bRect: Rect, envelope: Float, density: Float): Float {
    if (envelope <= 0.001f || density <= 0f) return 0f
    if (sa != null && sb != null) {
        if ((sa.absorbing && sb.splitting) || (sb.absorbing && sa.splitting)) return 0f
        if (sa.absorbing && sb.absorbing) return 0f
        val radDp = when {
            sa.absorbing -> sa.neckRadiusDp
            sb.absorbing -> sb.neckRadiusDp
            else -> min(sa.neckRadiusDp, sb.neckRadiusDp).takeIf { it > 0.01f } ?: maxOf(sa.neckRadiusDp, sb.neckRadiusDp)
        }
        if (radDp > 0.01f) {
            val reachDp = when {
                sa.absorbing -> sa.neckReachDp
                sb.absorbing -> sb.neckReachDp
                else -> maxOf(sa.neckReachDp, sb.neckReachDp)
            }
            return bridgeFuse(aRect, bRect, radDp, reachDp, density, envelope)
        }
        // 分离或汇合已经把半径收至零，不能在同一帧又靠普通相邻按钮的距离重新接上。
        if (sa.splitting || sb.splitting || sa.absorbing || sb.absorbing) return 0f
        return blobPairFuse(aRect, bRect, PairedFuseRadius.value * density * envelope, PairedFuseReach.value * density)
    }
    return blobPairFuse(aRect, bRect, PairedFuseRadius.value * density * envelope, PairedFuseReach.value * density)
}

// 两个轮廓接近包含时，超过露出宽度的平滑半径会把圆头鼓到外接框上，留下直边。
private fun bridgeFuse(a: Rect, b: Rect, radiusDp: Float, reachDp: Float, density: Float, envelope: Float): Float {
    val exposure = blobExposure(a, b)
    if (exposure <= 0f) return 0f
    val radius = min(radiusDp * density, exposure)
    return radius * proximityFuse(a, b, reachDp * density) * envelope
}

internal const val SharedGlassSlots: Int = 4

internal val FuseRadius = 20.dp
internal val FuseReach = 20.dp

internal val SplitFuseRadius = 30.5.dp
internal val SplitFuseReach = 18.5.dp

internal val CoalesceFuseRadius = 21.5.dp
internal val CoalesceFuseReach = 14.5.dp

internal val PairedFuseRadius = 20.dp
internal val PairedFuseReach = 3.5.dp

private const val GroupDarkTolerance = 0.35f
