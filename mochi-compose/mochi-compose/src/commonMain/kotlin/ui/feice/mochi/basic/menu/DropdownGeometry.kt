// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiStyle
import ui.feice.mochi.effect.elastic.jellyStretch
import ui.feice.mochi.effect.elastic.rubberStretched
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.proximityFuse
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

// ───────────────────────── 几何 ─────────────────────────

/** 菜单分组分割线总槽高（上下各留 4dp 边距） */
internal val MenuDividerSpace = 8.dp

/** 预先换算好的像素值 */
internal class MochiPx(s: MochiStyle, d: Density) {
    val buttonRadius = with(d) { s.buttonCornerRadius.toPx() }
    val panelRadius = with(d) { s.panelCornerRadius.toPx() }
    val fuse = with(d) { s.fuseRadius.toPx() }
    val gap = with(d) { s.gap.toPx() }
    val menuWidth = with(d) { s.menuWidth.toPx() }
    val itemHeight = with(d) { s.itemHeight.toPx() }
    val dividerSpace = with(d) { MenuDividerSpace.toPx() }
    val panelPadding = with(d) { s.panelPadding.toPx() }
    val margin = with(d) { s.screenMargin.toPx() }
    val rubberMax = with(d) { s.rubberMax.toPx() }
    val blendWidth = with(d) { 10.dp.toPx() }
    val gel = s.gel
    val squash = s.squash
    val align = s.align
}

/** 第 [index] 项上方是否有分组分割线（首项忽略；返回头下一项同时传 divider = true 时只算一条） */
internal fun List<MochiItem>.hasDividerBefore(index: Int): Boolean = index in 1 until size && (this[index].divider || this[index - 1].back)

/** 第 [index] 项顶边上方累计的分割线数量（含第 [index] 项自身的上方分割线） */
internal fun List<MochiItem>.dividersBefore(index: Int): Int {
    if (size <= 1 || index <= 0) return 0
    val last = min(index, size - 1)
    var count = 0
    for (i in 1..last) {
        if (this[i].divider || this[i - 1].back) count++
    }
    return count
}

/** 菜单列表中的分割线总数 */
internal fun List<MochiItem>.totalDividers(): Int = dividersBefore(size)

/** 第 [index] 项在列表内容坐标系中的顶边纵坐标（px） */
internal fun List<MochiItem>.itemTopPx(index: Int, itemHeightPx: Float, dividerSpacePx: Float): Float =
    index * itemHeightPx + dividersBefore(index) * dividerSpacePx

/** 第 [index] 项所属槽位的顶边纵坐标（px，若上方有分割线则含该分割线槽高，供虚拟化 Column 偏移对齐） */
internal fun List<MochiItem>.itemSlotTopPx(index: Int, itemHeightPx: Float, dividerSpacePx: Float): Float =
    itemTopPx(index, itemHeightPx, dividerSpacePx) - if (hasDividerBefore(index)) dividerSpacePx else 0f

/** 槽从该项分割线之前开始，最后一项额外存列表底边。滚动时复用，避免每帧从头统计分割线。 */
internal fun List<MochiItem>.menuSlotOffsets(itemHeightPx: Float, dividerSpacePx: Float): FloatArray {
    val offsets = FloatArray(size + 1)
    var dividers = 0
    for (i in indices) {
        if (hasDividerBefore(i)) dividers++
        offsets[i + 1] = (i + 1) * itemHeightPx + dividers * dividerSpacePx
    }
    return offsets
}

/** 可见窗口从包含 [scroll] 的槽开始。上下越界时固定在首尾，空列表用 0 作空窗口起点。 */
internal fun FloatArray.firstMenuSlot(scroll: Float): Int {
    if (size <= 2 || scroll <= 0f) return 0
    val index = binarySearch(scroll)
    return (if (index >= 0) index else -index - 2).coerceIn(0, size - 2)
}

/** 菜单列表的内容总高度（px，不含面板内边距与标题） */
internal fun List<MochiItem>.itemsContentHeightPx(itemHeightPx: Float, dividerSpacePx: Float): Float =
    size * itemHeightPx + totalDividers() * dividerSpacePx

internal fun squashScale(p: Float, squash: Float): Float {
    val c = p.coerceIn(0f, 1f)
    return 1f + squash * 4f * c * (1f - c)
}

/** 菜单项错开出现 */
internal fun staggered(e: Float, index: Int, count: Int, stagger: Float): Float {
    val span = 1f + stagger * (count - 1).coerceAtLeast(0)
    return (e * span - index * stagger).coerceIn(0f, 1f)
}

/** 往按钮方向（展开的反方向）拉得少一点，免得面板压到按钮上 */
internal fun towardButtonResist(pull: Offset, upward: Boolean): Offset {
    val towardButton = if (upward) pull.y > 0f else pull.y < 0f
    return if (towardButton) Offset(pull.x, pull.y * 0.4f) else pull
}

/** 一帧的几何：给融球渲染器的 [metaball]，以及克隆按钮的缩放 [scale] */
internal class DropdownFrame(
    val button: Rect,
    val buttonRadius: Float,
    val panel: Rect,
    val panelRadius: Float,
    val fuse: Float,
    val blend: Float,
    val scale: Float,
    /** 包裹模式下 0→1，按钮颜色被面板色吞掉 */
    val cover: Float,
) {
    val metaball: MochiMetaballFrame =
        MochiMetaballFrame(MochiBlob(button, buttonRadius), MochiBlob(panel, panelRadius), fuse, blend, cover)

    /** 面板竖着平移 [dy]（iOS 菜单的 kick）；包裹模式按钮就是面板，一起走 */
    fun panelShifted(dx: Float, dy: Float, cover: Boolean): DropdownFrame {
        val p = panel.translate(dx, dy)
        return DropdownFrame(if (cover) p else button, buttonRadius, p, panelRadius, fuse, blend, scale, this.cover)
    }
}

/** 面板最终位置；空间不够自动反向开。包裹模式下面板从按钮所在位置铺开 */
internal fun computeTarget(
    button: Rect,
    container: Size,
    itemCount: Int,
    mode: MochiOpenMode,
    px: MochiPx,
    matchAnchorWidth: Boolean = true,
    safeTop: Float = 0f,
    safeBottom: Float = 0f,
    headerPx: Float = 0f,
    dividerCount: Int = 0,
): Pair<Rect, Boolean> {
    // 锚点是按钮时面板至少和按钮一样宽；锚点是大卡片（长按预览）时按菜单自己的宽度；窄屏或分屏下不超过容器可用宽度
    val w = min(
        if (matchAnchorWidth) max(px.menuWidth, button.width) else px.menuWidth,
        max(1f, container.width - px.margin * 2f),
    )
    val wanted = itemCount * px.itemHeight + dividerCount * px.dividerSpace + px.panelPadding * 2f + headerPx
    val cover = mode == MochiOpenMode.Cover
    // 长列表最多伸到状态栏下面一点、导航栏上面一点（safeTop / safeBottom 是系统栏占的高度）
    val floor = container.height - safeBottom - px.margin
    val ceil = safeTop + px.margin
    val below = if (cover) floor - button.top else floor - button.bottom - px.gap
    val above = if (cover) button.bottom - ceil else button.top - px.gap - ceil
    val upward = below < wanted && above > below
    var h = min(wanted, max(if (upward) above else below, px.itemHeight + px.panelPadding * 2f + headerPx))
    var left = when (px.align) {
        MochiAlign.Start -> button.left
        MochiAlign.Center -> button.center.x - w / 2f
        MochiAlign.End -> button.right - w
    }
    left = left.coerceIn(px.margin, max(px.margin, container.width - px.margin - w))
    var top = when {
        cover && upward -> button.bottom - h
        cover -> button.top
        upward -> button.top - px.gap - h
        else -> button.bottom + px.gap
    }
    // 键盘弹起、锚点被挡住时连一行都放不下：面板收进安全区（必要时盖住锚点），不伸到键盘或状态栏底下
    if (top + h > floor || top < safeTop) {
        h = min(h, max(1f, floor - ceil))
        top = top.coerceIn(ceil, max(ceil, floor - h))
    }
    return Rect(left, top, left + w, top + h) to upward
}

/**
 * 核心编排。p：展开进度（弹簧），velocity：它的速度（1/s）。
 * - 面板四条边一起从按钮插值到目标
 * - 果冻：按速度沿展开方向拉长、横向收窄（体积近似守恒），锚定在靠按钮那条边；回弹时速度反向就自然变成压扁
 * - 融球半径：开头从 0 淡入（否则 smin 会让重合的形状凭空胖一圈），后半段收回 0 → 颈部被「掐断」
 * - pull：手指拖出面板时被橡皮筋拉住（effect.elastic 的 rubberStretched）
 * - 融球颈：展开途中长出再掐断；展开后被拉回按钮附近时按距离重新连上（effect.metaball 的 proximityFuse）
 * - elastic = 0（系统关动画）时，上面这些弹性效果全关
 * - liquid（开了玻璃的菜单，照 iOS 的液态形变）：位置、宽高按同一个进度直接插值
 *   （iOS 这几条通道是同一组弹簧），没有果冻；包裹模式不先横后纵；圆角从胶囊过渡到面板圆角
 */
internal fun computeFrame(
    p: Float,
    velocity: Float,
    button: Rect,
    target: Rect,
    upward: Boolean,
    px: MochiPx,
    pressScale: Float,
    pull: Offset,
    cover: Boolean,
    elastic: Float,
    liquid: Boolean = false,
): DropdownFrame {
    val pg = p.coerceAtLeast(0f)
    val clamped = pg.coerceAtMost(1f)

    // 按压放大只属于「还是按钮」的阶段：展开越多越弱，按住滑选时原按钮处不会鼓出一块
    val pressEff = 1f + (pressScale - 1f) * (1f - clamped)
    val sc = (if (cover) 1f else 1f + (squashScale(pg, px.squash) - 1f) * elastic) * pressEff
    val bw = button.width * sc
    val bh = button.height * sc
    var btn = Rect(button.center.x - bw / 2f, button.center.y - bh / 2f, button.center.x + bw / 2f, button.center.y + bh / 2f)

    // 包裹：横向先走、纵向后走。按钮先横着撑成胶囊，再顺势往下「流」成面板，
    // 角点走的是一条弧线而不是直线；过冲反过来主要落在纵向（横向收、纵向多弹一点）
    val hp = if (cover && !liquid) pg + CoverLead * pg * (1f - pg) else pg
    val vp = if (cover && !liquid) pg - CoverLag * pg * (1f - pg) * (1f - 0.5f * pg) else pg
    var l = min(lerp(button.left, target.left, hp), lerp(button.right, target.right, hp))
    var r = max(lerp(button.left, target.left, hp), lerp(button.right, target.right, hp))
    var t = min(lerp(button.top, target.top, vp), lerp(button.bottom, target.bottom, vp))
    var b = max(lerp(button.top, target.top, vp), lerp(button.bottom, target.bottom, vp))
    if (cover && pressEff != 1f) {
        // 包裹模式没有单独的按钮形状，按压直接作用在这块（还很小的）面板上
        val cx = button.center.x
        val cy = button.center.y
        l = cx + (l - cx) * pressEff
        r = cx + (r - cx) * pressEff
        t = cy + (t - cy) * pressEff
        b = cy + (b - cy) * pressEff
    }

    // 果冻形变（包裹模式弱一些，不然圆按钮会先被拉成竖条）
    // 只在展开方向拉长：收起的弹簧第一帧速度就从 0 跳到最大，负向拉伸会让面板瞬间横向变宽一截（看起来先闪大再收）
    val s = if (liquid) 0f else jellyStretch(velocity).coerceAtLeast(0f) * px.gel * elastic * (if (cover) CoverGel else 1f)
    val h = (b - t) * (1f + s)
    val w = (r - l) / (1f + s * 0.6f)
    if (upward) t = b - h else b = t + h
    when (px.align) {
        MochiAlign.End -> l = r - w

        MochiAlign.Center -> {
            val c = (l + r) / 2f
            l = c - w / 2f
            r = c + w / 2f
        }

        MochiAlign.Start -> r = l + w
    }

    // 橡皮筋
    val panel = Rect(l, t, r, b).rubberStretched(Offset(pull.x * clamped * elastic, pull.y * clamped * elastic))

    val btnR = min(px.buttonRadius, button.height / 2f)
    // liquid：圆角从「当前大小的胶囊」（短边一半）按进度变成面板圆角，长大途中一直是圆滚滚的胶囊 / 椭圆。
    val panR = if (liquid) {
        lerp(min(panel.width, panel.height) / 2f, px.panelRadius, clamped)
    } else {
        lerp(btnR, px.panelRadius, if (cover) smoothstep(0f, 0.85f, clamped) else clamped)
    }
    // 融球：展开过程中开头淡入、后半段掐断；展开后面板被拉回按钮附近（两块的间距小于静止间距）时，
    // 颈部再按距离长出来，像两滴水靠近时连上，拉开又断开
    val opening = smoothstep(0f, 0.15f, pg) * (1f - smoothstep(0.5f, 0.95f, pg))
    val near = proximityFuse(btn, panel, px.gap) * smoothstep(0.85f, 1f, pg)
    val fuse = if (cover) 0f else px.fuse * max(opening, near) * elastic
    val blend = smoothstep(0f, 0.35f, pg)
    val coverAmt = if (cover) smoothstep(0.05f, 0.4f, pg) else 0f
    // 包裹模式里按钮和面板是同一块东西：按钮形状直接等于面板，并集就只剩面板
    if (cover) btn = panel
    return DropdownFrame(btn, if (cover) panR else btnR * sc, panel, panR, fuse, blend, sc, coverAmt)
}

// ───────────────────────── 杂项 ─────────────────────────

internal fun Offset.round() = IntOffset(x.roundToInt(), y.roundToInt())

// 包裹模式（按钮直接变成菜单）的编排强度：横向比进度超前多少、纵向滞后多少（角点走的弧线越弯），
// 果冻拉伸是普通模式的几成。比最初的 0.6 / 0.45 / 0.55 加强了一截，先横后纵和落地回弹更看得出
private const val CoverLead = 0.9f
private const val CoverLag = 0.6f
private const val CoverGel = 0.8f
