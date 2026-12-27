// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.basic.parts.MochiGlyphs
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.glass.GlassMotionWhile
import ui.feice.mochi.gesture.keepOnSecondaryClick
import ui.feice.mochi.shape.G2RectClipShape
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.shape.drawG2RoundRect
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

private val EditPageTurnSpring: AnimationSpec<Float> = MochiMotions.responseSpring(0.28f, 0.92f)

// 同一高亮的前沿先到，后沿随后追上。两个边缘都按 0.2px 收束，翻页与按下各自计时。
private val HighlightLeadSpring: SpringSpec<Float> = spring(
    dampingRatio = 1.0f,
    stiffness = MochiMotions.stiffnessFor(0.15f),
    visibilityThreshold = 0.2f,
)
private val HighlightTrailSpring: SpringSpec<Float> = spring(
    dampingRatio = 0.92f,
    stiffness = MochiMotions.stiffnessFor(0.25f),
    visibilityThreshold = 0.2f,
)
private val ItemPressScaleSpring: AnimationSpec<Float> = MochiMotions.responseSpring(0.15f, 1.0f)
private val PressHighlightInSpec: FiniteAnimationSpec<Float> = tween(durationMillis = 70)

private const val PressedCellScale = 0.95f

/** 编辑菜单单页切片：[startIndex]..<[endExclusive] 为当前页展示的动作下标，并记录是否带左右翻页箭头及本页自然总宽 */
@Immutable
internal data class EditMenuPageSlice(
    val startIndex: Int,
    val endExclusive: Int,
    val hasPrev: Boolean,
    val hasNext: Boolean,
    val naturalWidthPx: Int,
) {
    val itemCount: Int get() = endExclusive - startIndex
    val cellCount: Int get() = itemCount + (if (hasPrev) 1 else 0) + (if (hasNext) 1 else 0)
}

/** 预测量缓存：一次性算出各项像素宽度、分页切片、行高与跨页最大胶囊宽度，彻底消除逐帧 SubcomposeLayout */
@Immutable
internal class EditMenuMetrics(
    val itemWidthsPx: IntArray,
    val pages: List<EditMenuPageSlice>,
    val rowHeightPx: Int,
    val maxPageWidthPx: Int,
)

/** 编辑菜单在浮层坐标系内的最终摆放结果（[rect] 为胶囊本体矩形，不含指向尖角高度） */
@Immutable
internal data class EditMenuPlacement(val rect: Rect, val upward: Boolean, val pivotX: Float, val pivotY: Float, val arrowX: Float)

/** 分页内容区的排版上下文 */
@Immutable
internal class EditMenuPageState(
    val pages: List<EditMenuPageSlice>,
    val activePage: Int,
    val prevPage: Int,
    val pageDir: Int,
    val items: ImmutableList<MochiEditMenuItem>,
    val itemWidthsPx: IntArray,
    val rowHeightPx: Int,
    val chevronWidthPx: Int,
    val edgePadPx: Int,
    val rtl: Boolean,
    val textStyle: TextStyle,
)

/**
 * 同步测量全部菜单项并执行分页切片，结果按输入键缓存，避免使用逐帧重建的 `SubcomposeLayout`。
 */
@Composable
internal fun rememberEditMenuMetrics(
    items: ImmutableList<MochiEditMenuItem>,
    textStyle: TextStyle,
    maxCapsuleWidthPx: Int,
    minHeightPx: Int,
    chevronWidthPx: Int,
    edgePadPx: Int,
): EditMenuMetrics {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    return remember(items, textStyle, maxCapsuleWidthPx, minHeightPx, chevronWidthPx, edgePadPx, density) {
        val n = items.size
        if (n == 0) {
            return@remember EditMenuMetrics(IntArray(0), emptyList(), minHeightPx, minHeightPx)
        }
        val itemHPadPx = with(density) { MochiEditMenuDefaults.ItemHorizontalPadding.roundToPx() }
        val itemVPadPx = with(density) { MochiEditMenuDefaults.ItemVerticalPadding.roundToPx() }
        val iconSizePx = with(density) { MochiEditMenuDefaults.IconSize.roundToPx() }
        val iconGapPx = with(density) { MochiEditMenuDefaults.IconSpacing.roundToPx() }
        val singleMax = max(1, maxCapsuleWidthPx - chevronWidthPx * 2 - edgePadPx * 2)
        val widths = IntArray(n)
        var rowHeightPx = minHeightPx
        for (i in 0 until n) {
            val item = items[i]
            val itemMax = max(1, (if (n == 1) maxCapsuleWidthPx else singleMax) - edgePadPx * 2)
            val iconExtra = if (item.icon != null) iconSizePx + iconGapPx else 0
            val extraW = itemHPadPx * 2 + iconExtra
            val labelMax = max(1, itemMax - extraW)
            val res = textMeasurer.measure(
                text = item.label,
                style = textStyle,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
                constraints = Constraints(maxWidth = labelMax),
            )
            // 预留 2px 亚像素字形抗锯齿余量，确保正式排版不会意外触发省略号
            widths[i] = (res.size.width + 2 + extraW).coerceIn(1, itemMax)
            val contentH = max(res.size.height, if (item.icon != null) iconSizePx else 0) + itemVPadPx * 2
            if (contentH > rowHeightPx) rowHeightPx = contentH
        }
        val pages = paginateEditMenu(widths, maxCapsuleWidthPx, chevronWidthPx, edgePadPx)
        var maxPageW = 1
        for (i in pages.indices) {
            if (pages[i].naturalWidthPx > maxPageW) maxPageW = pages[i].naturalWidthPx
        }
        EditMenuMetrics(
            itemWidthsPx = widths,
            pages = pages,
            rowHeightPx = rowHeightPx,
            maxPageWidthPx = maxPageW,
        )
    }
}

/**
 * 按 iOS `UIEditMenuInteraction` 规则将水平操作项拆分为一页或多页：
 * - 首尾预留 [edgePadPx] 使同心内缩选中胶囊与外层胶囊完美贴合；
 * - 全部操作项总宽不超过 [maxWidthPx] 时单页直出，不显示翻页箭头；
 * - 超出时自动分页：首页右侧带 `›`，末页左侧带 `‹`，中间页两侧同时带 `‹` 与 `›`；
 * - 每页至少容纳 1 个操作项，杜绝超长文案引发死循环。
 */
internal fun paginateEditMenu(itemWidthsPx: IntArray, maxWidthPx: Int, chevronWidthPx: Int, edgePadPx: Int): List<EditMenuPageSlice> {
    val n = itemWidthsPx.size
    if (n == 0) return emptyList()
    val clampedMax = maxWidthPx.coerceAtLeast(1)
    val padBoth = edgePadPx * 2
    val innerMax = max(1, clampedMax - padBoth)
    var singleTotal = padBoth
    for (i in 0 until n) singleTotal += itemWidthsPx[i].coerceAtMost(innerMax)
    if (singleTotal <= clampedMax || n == 1) {
        return listOf(
            EditMenuPageSlice(
                startIndex = 0,
                endExclusive = n,
                hasPrev = false,
                hasNext = false,
                naturalWidthPx = singleTotal.coerceIn(1, clampedMax),
            ),
        )
    }

    val safeMax = max(clampedMax, padBoth + chevronWidthPx * 2 + 1)
    val pages = ArrayList<EditMenuPageSlice>(4)
    var start = 0
    while (start < n) {
        val hasPrev = start > 0
        if (hasPrev) {
            val remAvail = max(1, safeMax - padBoth - chevronWidthPx)
            var remSum = 0
            for (i in start until n) remSum += itemWidthsPx[i].coerceAtMost(remAvail)
            if (padBoth + chevronWidthPx + remSum <= safeMax) {
                val lastWidth = (padBoth + chevronWidthPx + remSum).coerceIn(1, clampedMax)
                pages.add(EditMenuPageSlice(start, n, hasPrev = true, hasNext = false, naturalWidthPx = lastWidth))
                break
            }
        }
        val navBoth = (if (hasPrev) chevronWidthPx else 0) + chevronWidthPx
        val availForItems = max(1, safeMax - padBoth - navBoth)
        var used = 0
        var end = start
        while (end < n) {
            val w = itemWidthsPx[end].coerceAtMost(availForItems)
            if (end > start && used + w > availForItems) break
            used += w
            end++
        }
        val hasNext = end < n
        val actualNav = (if (hasPrev) chevronWidthPx else 0) + (if (hasNext) chevronWidthPx else 0)
        val pageWidth = (padBoth + actualNav + used).coerceIn(1, clampedMax)
        pages.add(EditMenuPageSlice(start, end, hasPrev = hasPrev, hasNext = hasNext, naturalWidthPx = pageWidth))
        start = end
    }
    return pages
}

internal fun computeCapsuleLeft(anchorCenterX: Float, menuWidth: Float, minX: Float, maxX: Float): Float {
    val w = menuWidth.coerceIn(1f, max(1f, maxX - minX))
    return (anchorCenterX - w * 0.5f).coerceIn(minX, max(minX, maxX - w))
}

internal fun computeArrowX(anchorCenterX: Float, capLeft: Float, capWidth: Float, capHeight: Float, arrowHalfSpan: Float): Float {
    val cornerRadius = min(capWidth, capHeight) * 0.5f
    val lo = capLeft + cornerRadius + arrowHalfSpan
    val hi = capLeft + capWidth - cornerRadius - arrowHalfSpan
    return if (lo > hi) capLeft + capWidth * 0.5f else anchorCenterX.coerceIn(lo, hi)
}

internal fun computeEditMenuPlacement(
    anchor: Rect,
    container: Size,
    menuWidth: Float,
    menuHeight: Float,
    gap: Float,
    arrowHeight: Float,
    arrowHalfSpan: Float = 0f,
    margin: Float,
    safeLeft: Float,
    safeTop: Float,
    safeRight: Float,
    safeBottom: Float,
): EditMenuPlacement {
    val minX = safeLeft + margin
    val maxX = max(minX, container.width - safeRight - margin)
    val w = menuWidth.coerceIn(1f, max(1f, maxX - minX))
    val h = max(1f, menuHeight)
    val left = computeCapsuleLeft(anchor.center.x, w, minX, maxX)

    val minY = safeTop + margin
    val maxY = max(minY, container.height - safeBottom - margin)
    val totalGap = gap + arrowHeight
    val aboveRoom = anchor.top - totalGap - minY
    val belowRoom = maxY - anchor.bottom - totalGap

    val upward: Boolean
    val top: Float
    when {
        aboveRoom >= h -> {
            upward = true
            top = anchor.top - totalGap - h
        }

        belowRoom >= h -> {
            upward = false
            top = anchor.bottom + totalGap
        }

        aboveRoom >= belowRoom && aboveRoom >= h * 0.6f -> {
            upward = true
            top = minY
        }

        belowRoom > aboveRoom && belowRoom >= h * 0.6f -> {
            upward = false
            top = max(minY, maxY - h)
        }

        else -> {
            upward = true
            top = (max(anchor.top, minY) + gap).coerceIn(minY, max(minY, maxY - h))
        }
    }

    val rect = Rect(left, top, left + w, top + h)
    val arrowX = computeArrowX(anchor.center.x, left, w, h, arrowHalfSpan)
    val pivotX = ((arrowX - left) / w).coerceIn(0.08f, 0.92f)
    val pivotY = if (upward) 1f else 0f
    return EditMenuPlacement(rect, upward, pivotX, pivotY, arrowX)
}

/**
 * 构造将 G2 胶囊与平滑圆角肩部指向尖角无缝焊接为单一连续轮廓的 [Path]，
 * 使浮动投影与 `1.dp` 镜面描边沿完整气泡边缘连续环绕，不在尖角根部产生割裂横线。
 */
internal fun buildEditMenuCalloutPath(
    out: Path,
    capsuleScratch: Path,
    pointerScratch: Path,
    capsuleRect: Rect,
    upward: Boolean,
    localArrowX: Float,
    arrowHalfW: Float,
    arrowH: Float,
    shoulderFillet: Float,
) {
    out.rewind()
    if (capsuleRect.width <= 0f || capsuleRect.height <= 0f) return
    val capR = min(capsuleRect.width, capsuleRect.height) * 0.5f
    capsuleScratch.rewind()
    capsuleScratch.addG2RoundRect(capsuleRect, capR, 1f)
    if (arrowH <= 0.5f || arrowHalfW <= 0.5f || capsuleRect.width < arrowHalfW * 2.2f) {
        out.addPath(capsuleScratch)
        return
    }

    val maxSpan = (capsuleRect.width * 0.44f - 1f).coerceAtLeast(2f)
    val scaleDown = min(1f, maxSpan / (arrowHalfW + shoulderFillet).coerceAtLeast(1f))
    val hw = arrowHalfW * scaleDown
    val filletReq = shoulderFillet * scaleDown
    val span = hw + filletReq
    val lo = capsuleRect.left + min(capR + span * 0.35f, capsuleRect.width * 0.5f)
    val hi = capsuleRect.right - min(capR + span * 0.35f, capsuleRect.width * 0.5f)
    val cx = if (lo > hi) capsuleRect.center.x else localArrowX.coerceIn(lo, hi)

    val sign = if (upward) 1f else -1f
    val baseY = if (upward) capsuleRect.bottom else capsuleRect.top
    val tipArm = min(hw * 0.30f, arrowH * 0.32f)
    var apexDist = arrowH + tipArm * 0.38f
    var sideLen = hypot(hw, apexDist).coerceAtLeast(0.001f)
    apexDist = arrowH + 0.5f * tipArm * (apexDist / sideLen)
    sideLen = hypot(hw, apexDist).coerceAtLeast(0.001f)
    val ux = hw / sideLen
    val uy = apexDist / sideLen
    val fillet = min(filletReq, (sideLen - tipArm - 0.5f).coerceAtLeast(0f))
    val inY = baseY - sign * min(capsuleRect.height * 0.35f, max(4f, arrowH))

    pointerScratch.rewind()
    pointerScratch.moveTo(cx - hw - fillet, inY)
    pointerScratch.lineTo(cx - hw - fillet, baseY)
    if (fillet > 0.05f) {
        pointerScratch.quadraticTo(
            cx - hw,
            baseY,
            cx - hw + fillet * ux,
            baseY + sign * fillet * uy,
        )
    }
    pointerScratch.lineTo(cx - tipArm * ux, baseY + sign * (apexDist - tipArm * uy))
    pointerScratch.quadraticTo(
        cx,
        baseY + sign * apexDist,
        cx + tipArm * ux,
        baseY + sign * (apexDist - tipArm * uy),
    )
    pointerScratch.lineTo(cx + hw - fillet * ux, baseY + sign * fillet * uy)
    if (fillet > 0.05f) {
        pointerScratch.quadraticTo(
            cx + hw,
            baseY,
            cx + hw + fillet,
            baseY,
        )
    } else {
        pointerScratch.lineTo(cx + hw, baseY)
    }
    pointerScratch.lineTo(cx + hw + fillet, inY)
    pointerScratch.close()

    out.op(capsuleScratch, pointerScratch, PathOperation.Union)
}

/**
 * 前景内容裁剪形状缓存：动画与静止全程使用平滑 G2 胶囊连续曲率裁剪，双槽复用 Path 实现动画期零分配。
 */
internal class EditMenuCapsuleClipCache {
    private val slotA = ReusableG2CapsuleClipShape()
    private val slotB = ReusableG2CapsuleClipShape()
    private var activeSlot: ReusableG2CapsuleClipShape? = null
    private var version = 0
    private var lastRect = Rect.Zero
    private var lastRadius = -1f

    fun get(rect: Rect, fast: Boolean): Shape {
        val qRect = if (fast) {
            Rect(
                (rect.left * 4f).roundToInt() * 0.25f,
                (rect.top * 4f).roundToInt() * 0.25f,
                (rect.right * 4f).roundToInt() * 0.25f,
                (rect.bottom * 4f).roundToInt() * 0.25f,
            )
        } else {
            rect
        }
        val r = (min(qRect.width, qRect.height) * 0.5f).coerceAtLeast(0f)
        val prev = activeSlot
        if (prev != null && qRect == lastRect && r == lastRadius) return prev
        lastRect = qRect
        lastRadius = r
        val next = if (prev === slotA) slotB else slotA
        next.update(++version, qRect, r)
        activeSlot = next
        return next
    }
}

private class ReusableG2CapsuleClipShape : Shape {
    private val path = Path()
    private var outline: Outline = Outline.Generic(path)
    var version: Int = 0
        private set

    fun update(nextVersion: Int, rect: Rect, radius: Float) {
        version = nextVersion
        path.rewind()
        path.addG2RoundRect(rect, radius, 1f)
        outline = Outline.Generic(path)
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = outline

    override fun equals(other: Any?): Boolean = other is ReusableG2CapsuleClipShape && other.version == version

    override fun hashCode(): Int = version
}

@Composable
internal fun EditMenuGlassMotion(active: Boolean) {
    GlassMotionWhile(active)
}

/**
 * 方向性水平模糊滑移分页容器：
 * - 点击 `›` / `‹` 翻页时，退场页沿滑动方向滑出 `18dp`、光学模糊增至 `6dp` 并快速淡出，同时触发胶囊内部透镜脉冲；
 * - 进场页自反方向 `12dp` 处由 `6dp` 散焦凝实滑入，并以每项约 `14ms` 的顺向微错峰依次落位。
 */
@Composable
internal fun EditMenuPagedBody(
    state: EditMenuPageState,
    anim: EditMenuAnimController,
    normalTint: Color,
    destructiveTint: Color,
    dividerTint: Color,
    highlightTint: Color,
    isGlass: Boolean,
    glassDark: Boolean,
    reduceMotion: Boolean,
    haptics: MochiHaptics,
    localRowToHost: (localPos: Offset, rowSize: Size) -> Offset,
    onCapsulePressStart: (hostPos: Offset) -> Unit,
    onCapsulePressMove: (hostPos: Offset) -> Unit,
    onCapsulePressEnd: () -> Unit,
    onPageChange: (Int, Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val pages = state.pages
    if (pages.isEmpty()) return

    LaunchedEffect(anim.pageTurnToken, reduceMotion) {
        if (anim.pageTurnToken == 0) {
            anim.syncedTurnToken = 0
            return@LaunchedEffect
        }
        if (reduceMotion || anim.prevPageIndex < 0) {
            anim.prevPageIndex = -1
            anim.pageProgress.snapTo(1f)
            anim.syncedTurnToken = anim.pageTurnToken
            anim.lensPulse.snapTo(0f)
            return@LaunchedEffect
        }
        anim.pageProgress.snapTo(0f)
        anim.syncedTurnToken = anim.pageTurnToken
        coroutineScope {
            launch {
                anim.pageProgress.animateTo(1f, EditPageTurnSpring)
                anim.prevPageIndex = -1
            }
            launch {
                anim.lensPulse.animateTo(LensPulsePeak, EditLensPulseInSpec)
                anim.lensPulse.animateTo(0f, EditLensPulseOutSpec)
            }
        }
    }

    val activeIdx = state.activePage.coerceIn(0, pages.lastIndex)
    val prevIdx = state.prevPage.takeIf { it in pages.indices && it != activeIdx } ?: -1
    val visualDir = (if (state.rtl) -state.pageDir else state.pageDir).coerceIn(-1, 1).toFloat()
    val slideTotalPx = with(density) { 18.dp.toPx() }
    val pageBaseSlidePx = with(density) { 12.dp.toPx() }
    val itemCascadeSlidePx = with(density) { 6.dp.toPx() }

    Box(contentAlignment = Alignment.Center) {
        if (prevIdx >= 0) {
            val prevSlice = pages[prevIdx]
            key(prevIdx) {
                Box(
                    Modifier
                        .graphicsLayer {
                            val rawP = anim.effectivePageProgress()
                            val clP = rawP.coerceIn(0f, 1f)
                            alpha = (1f - smoothstep(0f, 0.55f, clP)).coerceIn(0f, 1f)
                            translationX = -visualDir * slideTotalPx * rawP
                        }
                        .mochiBlur {
                            val clP = anim.effectivePageProgress().coerceIn(0f, 1f)
                            if (clP < 0.02f) 0.dp else 6.dp * clP
                        },
                ) {
                    EditMenuPageRow(
                        slice = prevSlice,
                        pageIdx = prevIdx,
                        state = state,
                        anim = anim,
                        isActivePage = false,
                        incomingProgress = null,
                        visualDir = 0f,
                        itemCascadeSlidePx = 0f,
                        normalTint = normalTint,
                        destructiveTint = destructiveTint,
                        dividerTint = dividerTint,
                        highlightTint = highlightTint,
                        isGlass = isGlass,
                        glassDark = glassDark,
                        reduceMotion = reduceMotion,
                        haptics = haptics,
                        localRowToHost = localRowToHost,
                        onCapsulePressStart = onCapsulePressStart,
                        onCapsulePressMove = onCapsulePressMove,
                        onCapsulePressEnd = onCapsulePressEnd,
                        onPrevPage = {},
                        onNextPage = {},
                        onDismiss = onDismiss,
                    )
                }
            }
        }

        val activeSlice = pages[activeIdx]
        val isPagingIn = prevIdx >= 0
        key(activeIdx) {
            Box(
                Modifier
                    .then(
                        if (isPagingIn) {
                            Modifier
                                .graphicsLayer {
                                    val rawP = anim.effectivePageProgress()
                                    val clP = rawP.coerceIn(0f, 1f)
                                    alpha = smoothstep(0.20f, 0.95f, clP)
                                    translationX = visualDir * pageBaseSlidePx * (1f - rawP)
                                }
                                .mochiBlur {
                                    val clP = anim.effectivePageProgress().coerceIn(0f, 1f)
                                    val hidden = 1f - clP
                                    if (hidden < 0.02f) 0.dp else 6.dp * hidden
                                }
                        } else {
                            Modifier
                        },
                    ),
            ) {
                EditMenuPageRow(
                    slice = activeSlice,
                    pageIdx = activeIdx,
                    state = state,
                    anim = anim,
                    isActivePage = true,
                    incomingProgress = if (isPagingIn) ({ anim.effectivePageProgress() }) else null,
                    visualDir = visualDir,
                    itemCascadeSlidePx = itemCascadeSlidePx,
                    normalTint = normalTint,
                    destructiveTint = destructiveTint,
                    dividerTint = dividerTint,
                    highlightTint = highlightTint,
                    isGlass = isGlass,
                    glassDark = glassDark,
                    reduceMotion = reduceMotion,
                    haptics = haptics,
                    localRowToHost = localRowToHost,
                    onCapsulePressStart = onCapsulePressStart,
                    onCapsulePressMove = onCapsulePressMove,
                    onCapsulePressEnd = onCapsulePressEnd,
                    onPrevPage = { if (activeIdx > 0) onPageChange(activeIdx - 1, -1) },
                    onNextPage = { if (activeIdx + 1 < pages.size) onPageChange(activeIdx + 1, 1) },
                    onDismiss = onDismiss,
                )
            }
        }
    }
}

private sealed interface EditMenuCell {
    val enabled: Boolean
    val widthPx: Int

    data class Prev(override val widthPx: Int) : EditMenuCell {
        override val enabled: Boolean = true
    }

    data class Next(override val widthPx: Int) : EditMenuCell {
        override val enabled: Boolean = true
    }

    data class Action(val item: MochiEditMenuItem, override val widthPx: Int) : EditMenuCell {
        override val enabled: Boolean get() = item.enabled
    }
}

private class EditMenuPillSheenCache {
    private var lastTop: Float = Float.NaN
    private var lastBottom: Float = Float.NaN
    private var lastBase: Color = Color.Unspecified
    private var lastGlassDark: Boolean = false
    private var cachedFillBrush: Brush? = null
    private var cachedRimBrush: Brush? = null
    private var lastStrokePx: Float = -1f
    private var cachedStroke: Stroke? = null

    fun fillBrush(top: Float, bottom: Float, base: Color, glassDark: Boolean): Brush {
        updateIfNeeded(top, bottom, base, glassDark)
        return cachedFillBrush!!
    }

    fun rimBrush(top: Float, bottom: Float, base: Color, glassDark: Boolean): Brush {
        updateIfNeeded(top, bottom, base, glassDark)
        return cachedRimBrush!!
    }

    fun stroke(strokePx: Float): Stroke {
        val prev = cachedStroke
        if (prev != null && prev.width == strokePx) return prev
        return Stroke(strokePx).also { cachedStroke = it }
    }

    private fun updateIfNeeded(top: Float, bottom: Float, base: Color, glassDark: Boolean) {
        val qTop = (top * 2f).roundToInt() * 0.5f
        val qBottom = max(qTop + 1f, (bottom * 2f).roundToInt() * 0.5f)
        if (cachedFillBrush != null &&
            qTop == lastTop &&
            qBottom == lastBottom &&
            base == lastBase &&
            glassDark == lastGlassDark
        ) {
            return
        }
        val topFillAlpha = (base.alpha * 1.14f).coerceIn(0f, 1f)
        val bottomFillAlpha = (base.alpha * 0.84f).coerceIn(0f, 1f)
        cachedFillBrush = Brush.verticalGradient(
            0.0f to base.copy(alpha = topFillAlpha),
            1.0f to base.copy(alpha = bottomFillAlpha),
            startY = qTop,
            endY = qBottom,
        )
        cachedRimBrush = Brush.verticalGradient(
            0.0f to Color.White.copy(alpha = if (glassDark) 0.34f else 0.60f),
            0.52f to Color.White.copy(alpha = if (glassDark) 0.10f else 0.20f),
            1.0f to Color.White.copy(alpha = if (glassDark) 0.18f else 0.34f),
            startY = qTop,
            endY = qBottom,
        )
        lastTop = qTop
        lastBottom = qBottom
        lastBase = base
        lastGlassDark = glassDark
    }
}

@Composable
private fun EditMenuPageRow(
    slice: EditMenuPageSlice,
    pageIdx: Int,
    state: EditMenuPageState,
    anim: EditMenuAnimController,
    isActivePage: Boolean,
    incomingProgress: (() -> Float)?,
    visualDir: Float,
    itemCascadeSlidePx: Float,
    normalTint: Color,
    destructiveTint: Color,
    dividerTint: Color,
    highlightTint: Color,
    isGlass: Boolean,
    glassDark: Boolean,
    reduceMotion: Boolean,
    haptics: MochiHaptics,
    localRowToHost: (localPos: Offset, rowSize: Size) -> Offset,
    onCapsulePressStart: (hostPos: Offset) -> Unit,
    onCapsulePressMove: (hostPos: Offset) -> Unit,
    onCapsulePressEnd: () -> Unit,
    onPrevPage: () -> Unit,
    onNextPage: () -> Unit,
    onDismiss: () -> Unit,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val chevronWidthDp = with(density) { state.chevronWidthPx.toDp() }

    val cells = remember(slice, state.items, state.itemWidthsPx, state.chevronWidthPx, state.edgePadPx) {
        val singleOnly = slice.cellCount == 1
        val singleFillWidth = max(1, slice.naturalWidthPx - state.edgePadPx * 2)
        buildList(slice.cellCount) {
            if (slice.hasPrev) add(EditMenuCell.Prev(state.chevronWidthPx))
            for (i in slice.startIndex until slice.endExclusive) {
                val item = state.items.getOrNull(i) ?: continue
                val w = if (singleOnly) singleFillWidth else state.itemWidthsPx.getOrElse(i) { singleFillWidth }
                add(EditMenuCell.Action(item, w))
            }
            if (slice.hasNext) add(EditMenuCell.Next(state.chevronWidthPx))
        }
    }

    val cellBounds = remember(cells, slice.naturalWidthPx, state.edgePadPx, state.rtl) {
        val bounds = FloatArray(cells.size * 2)
        if (!state.rtl) {
            var cursor = state.edgePadPx.toFloat()
            for (i in cells.indices) {
                val w = cells[i].widthPx.toFloat()
                bounds[i * 2] = cursor
                bounds[i * 2 + 1] = cursor + w
                cursor += w
            }
        } else {
            var cursor = (slice.naturalWidthPx - state.edgePadPx).toFloat()
            for (i in cells.indices) {
                val w = cells[i].widthPx.toFloat()
                bounds[i * 2] = cursor - w
                bounds[i * 2 + 1] = cursor
                cursor -= w
            }
        }
        bounds
    }

    var pressedIndex by remember(pageIdx) { mutableIntStateOf(-1) }
    var lastValidIndex by remember(pageIdx) { mutableIntStateOf(-1) }
    val hlLeft = remember(pageIdx) { Animatable(0f) }
    val hlRight = remember(pageIdx) { Animatable(0f) }
    val pillScratch = remember { Path() }
    val pillRimScratch = remember { Path() }
    val pillSheenCache = remember { EditMenuPillSheenCache() }

    val hlAlpha by animateFloatAsState(
        targetValue = if (pressedIndex >= 0) 1f else 0f,
        animationSpec = if (pressedIndex >= 0) PressHighlightInSpec else MochiMotionTokens.FadeOut,
        label = "editPillAlpha",
    )

    LaunchedEffect(pressedIndex, reduceMotion) {
        if (pressedIndex in cells.indices) {
            val targetL = cellBounds[pressedIndex * 2]
            val targetR = cellBounds[pressedIndex * 2 + 1]
            if (targetR > targetL) {
                val freshGrab = lastValidIndex < 0 || hlAlpha <= 0.05f || reduceMotion
                lastValidIndex = pressedIndex
                if (freshGrab) {
                    hlLeft.snapTo(targetL)
                    hlRight.snapTo(targetR)
                } else {
                    // 非对称液态滑选：运动前缘快（0.15s, ζ=1.0）、后缘慢（0.25s, ζ=0.92），跨项拖动时自然拉长再收拢
                    val movingRight = targetL >= hlLeft.value
                    launch { hlLeft.animateTo(targetL, if (movingRight) HighlightTrailSpring else HighlightLeadSpring) }
                    launch { hlRight.animateTo(targetR, if (movingRight) HighlightLeadSpring else HighlightTrailSpring) }
                }
            }
        } else if (hlAlpha <= 0.01f) {
            lastValidIndex = -1
        }
    }

    val currentCells by rememberUpdatedState(cells)
    val currentBounds by rememberUpdatedState(cellBounds)
    val currentLocalRowToHost by rememberUpdatedState(localRowToHost)
    val currentOnPressStart by rememberUpdatedState(onCapsulePressStart)
    val currentOnPressMove by rememberUpdatedState(onCapsulePressMove)
    val currentOnPressEnd by rememberUpdatedState(onCapsulePressEnd)
    val currentPrev by rememberUpdatedState(onPrevPage)
    val currentNext by rememberUpdatedState(onNextPage)
    val currentDismiss by rememberUpdatedState(onDismiss)

    Layout(
        content = {
            val cellCount = cells.size
            // 14ms / 280ms ≈ 0.05 归一化延迟步长，总错峰封顶在 0.22 防止多列尾项拖尾
            val staggerStep = if (cellCount > 1) min(0.05f, 0.22f / (cellCount - 1)) else 0f
            for (i in 0 until cellCount) {
                key(i) {
                    val cell = cells[i]
                    val cellScale by animateFloatAsState(
                        targetValue = if (pressedIndex == i && !reduceMotion) PressedCellScale else 1f,
                        animationSpec = ItemPressScaleSpring,
                        label = "editCellScale",
                    )
                    val orderIdx = if (state.pageDir >= 0) i else (cellCount - 1 - i)
                    val delay = orderIdx * staggerStep
                    val needsLayer = cellScale < 0.999f || incomingProgress != null
                    Box(
                        Modifier
                            .then(
                                if (needsLayer) {
                                    Modifier.graphicsLayer {
                                        scaleX = cellScale
                                        scaleY = cellScale
                                        val progFn = incomingProgress
                                        if (progFn != null) {
                                            val rawP = progFn()
                                            val itemRawP = if (rawP <= delay) 0f else (rawP - delay) / (1f - delay)
                                            val itemClamped = itemRawP.coerceIn(0f, 1f)
                                            alpha = smoothstep(0.08f, 0.88f, itemClamped)
                                            translationX = visualDir * itemCascadeSlidePx * (1f - itemRawP)
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            )
                            .cellSemantics(
                                cell = cell,
                                pageIdx = pageIdx,
                                totalPages = state.pages.size,
                                active = isActivePage,
                                onPrev = currentPrev,
                                onNext = currentNext,
                                onDismiss = currentDismiss,
                                haptics = haptics,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (cell) {
                            is EditMenuCell.Prev -> Box(
                                Modifier.width(chevronWidthDp).fillMaxHeight(),
                                contentAlignment = Alignment.Center,
                            ) {
                                val rot = if (state.rtl) 0f else 180f
                                MochiGlyphs.Chevron(tint = normalTint, size = 13.dp, rotation = { rot })
                            }

                            is EditMenuCell.Next -> Box(
                                Modifier.width(chevronWidthDp).fillMaxHeight(),
                                contentAlignment = Alignment.Center,
                            ) {
                                val rot = if (state.rtl) 180f else 0f
                                MochiGlyphs.Chevron(tint = normalTint, size = 13.dp, rotation = { rot })
                            }

                            is EditMenuCell.Action -> {
                                val baseTint = if (cell.item.destructive) destructiveTint else normalTint
                                val alphaMul = if (cell.item.enabled) 1f else MochiDefaults.DisabledAlpha
                                EditMenuItemContent(
                                    item = cell.item,
                                    tint = baseTint.copy(alpha = baseTint.alpha * alphaMul),
                                    textStyle = state.textStyle,
                                )
                            }
                        }
                    }
                }
            }
        },
        modifier = Modifier
            .drawBehind {
                val bounds = currentBounds
                val count = currentCells.size
                val a = hlAlpha
                val curL = hlLeft.value
                val curR = hlRight.value

                // 竖向内缩细分隔线：随液态高亮胶囊滑近而平滑融隐、滑离后恢复
                if (count > 1) {
                    val strokeW = 0.67.dp.toPx().coerceAtLeast(1f)
                    val vInset = MochiEditMenuDefaults.DividerVerticalInset.toPx().coerceAtMost(size.height * 0.35f)
                    val fadeReach = 8.dp.toPx()
                    for (i in 0 until count - 1) {
                        val lineX = if (state.rtl) bounds[i * 2] else bounds[i * 2 + 1]
                        val proximityHide = if (a > 0.004f && curR > curL) {
                            val dist = max(0f, max(curL - lineX, lineX - curR))
                            a * (1f - smoothstep(0f, fadeReach, dist))
                        } else {
                            0f
                        }
                        val divAlpha = (1f - proximityHide).coerceIn(0f, 1f)
                        if (divAlpha > 0.004f) {
                            drawLine(
                                color = dividerTint,
                                start = Offset(lineX, vInset),
                                end = Offset(lineX, size.height - vInset),
                                strokeWidth = strokeW,
                                alpha = divAlpha,
                            )
                        }
                    }
                }

                // 液态拉伸高亮胶囊：玻璃模式下叠加顶光镜面柔白与锐利内高光细边
                if (a > 0.004f) {
                    val targetIdx = lastValidIndex.coerceIn(0, (count - 1).coerceAtLeast(0))
                    val restW = if (count > 0) (bounds[targetIdx * 2 + 1] - bounds[targetIdx * 2]).coerceAtLeast(1f) else 1f
                    val left = curL.coerceIn(0f, size.width)
                    val right = curR.coerceIn(left, size.width)
                    val curW = right - left
                    if (curW > 1f) {
                        val stretch = ((curW - restW) / restW).coerceIn(0f, 1f)
                        val insetY = (MochiEditMenuDefaults.HighlightInset.toPx() + stretch * 1.5.dp.toPx())
                            .coerceAtMost(size.height * 0.42f)
                        val top = insetY
                        val bottom = (size.height - top).coerceAtLeast(top + 1f)
                        val pillH = bottom - top
                        val endRadius = pillH * 0.5f
                        val innerRadius = min(10.5.dp.toPx(), endRadius)
                        val pad = state.edgePadPx.toFloat() + 2f
                        val blendSpan = 16.dp.toPx()
                        val leftEndMix = 1f - ((left - pad) / blendSpan).coerceIn(0f, 1f)
                        val rightEndMix = 1f - ((size.width - pad - right) / blendSpan).coerceIn(0f, 1f)
                        val rLeft = lerp(innerRadius, endRadius, leftEndMix)
                        val rRight = lerp(innerRadius, endRadius, rightEndMix)
                        val pillRect = Rect(left, top, right, bottom)
                        if (isGlass) {
                            pillScratch.rewind()
                            pillScratch.addG2RoundRect(pillRect, rLeft, rRight, rRight, rLeft)
                            drawPath(
                                path = pillScratch,
                                brush = pillSheenCache.fillBrush(top, bottom, highlightTint, glassDark),
                                alpha = a,
                            )
                            val hairlinePx = 0.75.dp.toPx().coerceAtLeast(1f)
                            val innerPill = pillRect.deflate(hairlinePx * 0.5f)
                            if (innerPill.width > 1f && innerPill.height > 1f) {
                                val irL = (rLeft - hairlinePx * 0.5f).coerceAtLeast(0f)
                                val irR = (rRight - hairlinePx * 0.5f).coerceAtLeast(0f)
                                pillRimScratch.rewind()
                                pillRimScratch.addG2RoundRect(innerPill, irL, irR, irR, irL)
                                drawPath(
                                    path = pillRimScratch,
                                    brush = pillSheenCache.rimBrush(top, bottom, highlightTint, glassDark),
                                    alpha = a,
                                    style = pillSheenCache.stroke(hairlinePx),
                                )
                            }
                        } else {
                            drawG2RoundRect(
                                scratch = pillScratch,
                                rect = pillRect,
                                topLeft = rLeft,
                                topRight = rRight,
                                bottomRight = rRight,
                                bottomLeft = rLeft,
                                color = highlightTint,
                                alpha = a,
                            )
                        }
                    }
                }
            }
            .then(
                if (isActivePage) {
                    Modifier.keepOnSecondaryClick().pointerInput(pageIdx, cells.size, state.rtl) {
                        val verticalSlop = 28.dp.toPx()
                        val horizontalSlop = 24.dp.toPx()
                        fun hitCell(pos: Offset): Int {
                            if (pos.y < -verticalSlop ||
                                pos.y > size.height + verticalSlop ||
                                pos.x < -horizontalSlop ||
                                pos.x > size.width + horizontalSlop
                            ) {
                                return -1
                            }
                            val list = currentCells
                            val bounds = currentBounds
                            for (i in list.indices) {
                                val l = bounds[i * 2]
                                val r = bounds[i * 2 + 1]
                                val isLeftmost = if (!state.rtl) i == 0 else i == list.lastIndex
                                val isRightmost = if (!state.rtl) i == list.lastIndex else i == 0
                                val extL = if (isLeftmost) -horizontalSlop else l
                                val extR = if (isRightmost) size.width + horizontalSlop else r
                                if (pos.x >= extL && pos.x <= extR) {
                                    return if (list[i].enabled) i else -1
                                }
                            }
                            return -1
                        }
                        awaitEachGesture {
                            val down = awaitFirstDown()
                            down.consume()
                            val rowSize = Size(size.width.toFloat(), size.height.toFloat())
                            val hostDown = currentLocalRowToHost(down.position, rowSize)
                            anim.capsuleHeld = true
                            anim.pointerInHost = hostDown
                            currentOnPressStart(hostDown)

                            val first = hitCell(down.position)
                            if (first >= 0) {
                                val l = currentBounds[first * 2]
                                val r = currentBounds[first * 2 + 1]
                                if (r > l) {
                                    scope.launch {
                                        hlLeft.snapTo(l)
                                        hlRight.snapTo(r)
                                    }
                                    lastValidIndex = first
                                }
                            }
                            pressedIndex = first
                            var completed = false
                            try {
                                while (true) {
                                    val e = awaitPointerEvent()
                                    val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                    c.consume()
                                    if (!c.pressed) {
                                        completed = true
                                        break
                                    }
                                    val curRowSize = Size(size.width.toFloat(), size.height.toFloat())
                                    val hostPos = currentLocalRowToHost(c.position, curRowSize)
                                    anim.pointerInHost = hostPos
                                    currentOnPressMove(hostPos)
                                    val next = hitCell(c.position)
                                    if (next != pressedIndex) {
                                        if (next >= 0) haptics.tick()
                                        pressedIndex = next
                                    }
                                }
                            } finally {
                                anim.pointerInHost = null
                                anim.capsuleHeld = false
                                currentOnPressEnd()
                                if (!completed) pressedIndex = -1
                            }
                            val chosen = pressedIndex
                            pressedIndex = -1
                            if (completed && chosen in currentCells.indices) {
                                when (val cell = currentCells[chosen]) {
                                    is EditMenuCell.Prev -> {
                                        haptics.tick()
                                        currentPrev()
                                    }

                                    is EditMenuCell.Next -> {
                                        haptics.tick()
                                        currentNext()
                                    }

                                    is EditMenuCell.Action -> if (cell.item.enabled) {
                                        haptics.confirm()
                                        cell.item.onClick()
                                        currentDismiss()
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Modifier
                },
            ),
    ) { measurables, _ ->
        val placeables = Array(measurables.size) { i ->
            val cellW = cells[i].widthPx
            measurables[i].measure(Constraints.fixed(cellW, state.rowHeightPx))
        }
        layout(slice.naturalWidthPx, state.rowHeightPx) {
            for (i in placeables.indices) {
                placeables[i].place(cellBounds[i * 2].roundToInt(), 0)
            }
        }
    }
}

@Composable
internal fun EditMenuItemContent(item: MochiEditMenuItem, tint: Color, textStyle: TextStyle) {
    Row(
        Modifier
            .defaultMinSize(minHeight = MochiEditMenuDefaults.MinHeight)
            .padding(
                horizontal = MochiEditMenuDefaults.ItemHorizontalPadding,
                vertical = MochiEditMenuDefaults.ItemVerticalPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MochiEditMenuDefaults.IconSpacing),
    ) {
        val iconSlot = item.icon
        if (iconSlot != null) {
            Box(Modifier.size(MochiEditMenuDefaults.IconSize), contentAlignment = Alignment.Center) {
                CompositionLocalProvider(LocalContentColor provides tint) { iconSlot(tint) }
            }
        }
        Text(
            text = item.label,
            color = tint,
            style = textStyle,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            minFontScale = 0.85f,
        )
    }
}

private fun Modifier.cellSemantics(
    cell: EditMenuCell,
    pageIdx: Int,
    totalPages: Int,
    active: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onDismiss: () -> Unit,
    haptics: MochiHaptics,
): Modifier {
    if (!active) return this
    return semantics(mergeDescendants = true) {
        role = Role.Button
        when (cell) {
            is EditMenuCell.Prev -> {
                contentDescription = "上一页（${pageIdx + 1}/$totalPages）"
                onClick {
                    haptics.tick()
                    onPrev()
                    true
                }
            }

            is EditMenuCell.Next -> {
                contentDescription = "下一页（${pageIdx + 1}/$totalPages）"
                onClick {
                    haptics.tick()
                    onNext()
                    true
                }
            }

            is EditMenuCell.Action -> if (!cell.item.enabled) {
                disabled()
            } else {
                onClick(label = cell.item.label) {
                    haptics.confirm()
                    cell.item.onClick()
                    onDismiss()
                    true
                }
            }
        }
    }
}
