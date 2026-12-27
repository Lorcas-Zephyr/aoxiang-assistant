// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.spring
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

/** 底栏四周到选中块的距离 */
internal val BarInset = 4.dp

/** 底栏玻璃、给玻璃泡的那一份录制时四周多录多少：盖住底栏放大与牵引、玻璃泡横纵外扩、首尾橡皮筋越界和折射取样 */
internal val SampleMargin = 32.dp

/** 录制范围往四周外扩 [SampleMargin]，报给父布局的尺寸不变 */
internal fun Modifier.sampleOutset(): Modifier = layout { measurable, constraints ->
    val m = SampleMargin.roundToPx()
    val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth + m * 2, constraints.maxHeight + m * 2))
    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-m, -m) }
}

/** 按下时玻璃泡横向、纵向等量单侧外扩（13dp − 4dp = 9dp 四周等距探出底栏，R_bubble = R_bar + 9dp 严格同心胶囊） */
internal val LensGrowX = 13.dp
internal val LensGrowY = 13.dp
internal val LensGrow = LensGrowY

/** 玻璃泡完全按下时的凸透镜参数（1:1 对齐 Kyant LiquidBottomTabs）：折射高度、向内折射量、内阴影半径 */
internal val LensRefractionHeight = 10.dp
internal val LensRefractionAmount = 14.dp
internal val LensInnerShadow = 8.dp

/** 按下后启动连续跟手拖动的位移阈值，过滤点击与按住微颤，保持按下静止时玻璃泡严格同心居中 */
internal val TabDragSlop = 4.dp

/** 越过拖动阈值后，从初始吸附格中心平滑消解格内偏心量、追平手指精确位置的跨度 */
internal val TabDragHandoffSpan = 16.dp

/** 按下瞬间吸附到手指命中的离散标签索引（0..count-1），避免格内偏心点击导致首末项玻璃泡左右失衡 */
internal fun snapPressTabIndex(rawIndex: Float, count: Int): Int {
    if (count <= 0) return 0
    return rawIndex.roundToInt().coerceIn(0, count - 1)
}

/**
 * 标签栏按住滑选坐标追踪器：
 * - 按下时吸附到离散标签中心 `0..count-1`，保证静止按压时玻璃泡在首末项与底栏严格同心；
 * - 位移未超过 [dragSlopPx] 时忽略微颤，不触发偏心偏移；
 * - 越过阈值后按手指运动方向平滑消除初始格内偏心量，零跳变、无逆向倒退地衔接至连续跟手与首尾橡皮筋越界。
 */
internal class TabDragTracker(private val dragSlopPx: Float, private val handoffSpanPx: Float) {
    var dragging: Boolean = false
        private set

    var currentIndex: Float = 0f
        private set

    private var downX: Float = 0f
    private var lastX: Float = 0f

    fun onDown(x: Float, count: Int, indexAt: (Float) -> Float): Int {
        val initialTab = snapPressTabIndex(indexAt(x), count)
        downX = x
        lastX = x
        dragging = false
        currentIndex = initialTab.toFloat()
        return initialTab
    }

    fun onMove(x: Float, indexAt: (Float) -> Float): Boolean {
        if (!dragging) {
            val dx = x - downX
            if (abs(dx) <= dragSlopPx) return false
            dragging = true
            lastX = downX + if (dx >= 0f) dragSlopPx else -dragSlopPx
        }
        val stepPx = abs(x - lastX)
        if (stepPx <= 0f) return false
        val rawPrev = indexAt(lastX)
        val rawCur = indexAt(x)
        lastX = x
        val oldGap = currentIndex - rawPrev
        if (abs(oldGap) <= 1e-4f) {
            currentIndex = rawCur
            return true
        }
        val deltaRaw = rawCur - rawPrev
        currentIndex = if (oldGap * deltaRaw > 0f) {
            val candidate = currentIndex + deltaRaw * TowardCenterLeadFactor
            if ((candidate - rawCur) * oldGap <= 0f) rawCur else candidate
        } else {
            val span = handoffSpanPx.coerceAtLeast(1f)
            val catchup = (stepPx / span) * MaxInitialCellOffset
            val newGap = if (oldGap > 0f) {
                (oldGap - catchup).coerceAtLeast(0f)
            } else {
                (oldGap + catchup).coerceAtMost(0f)
            }
            rawCur + newGap
        }
        return true
    }

    fun effectiveDragDx(x: Float): Float {
        if (!dragging) return 0f
        val dx = x - downX
        return when {
            dx > dragSlopPx -> dx - dragSlopPx
            dx < -dragSlopPx -> dx + dragSlopPx
            else -> 0f
        }
    }
}

private const val TowardCenterLeadFactor = 0.25f
private const val MaxInitialCellOffset = 0.6f

/** 按住首尾两项往外带时的橡皮筋最大越界格宽比例与初始斜率 */
internal const val MaxEdgeOverdrag = 0.22f
private const val EdgeOverdragSlope = 1.8f

internal fun dampEdgeIndex(index: Float, last: Float): Float {
    val upper = last.coerceAtLeast(0f)
    return when {
        index < 0f -> tanh(index * EdgeOverdragSlope) * MaxEdgeOverdrag
        index > upper -> upper + tanh((index - upper) * EdgeOverdragSlope) * MaxEdgeOverdrag
        else -> index
    }
}

/** 按下时整条底栏放大多少；拖动时底栏受阻尼牵引的最大平移量与特征跨度、每 dp 横向 / 纵向缩放变多少 */
internal const val BarPressScale = 0.0355f
internal val BarMaxDragShift = 5.dp
internal val BarDragSpan = 140.dp
internal const val BarDragStretchX = 0.0000206f
internal const val BarDragStretchY = 0.0000404f

internal fun barDragShiftPx(panPx: Float, spanPx: Float, maxShiftPx: Float): Float {
    if (spanPx <= 0f || maxShiftPx <= 0f || panPx == 0f) return 0f
    return tanh(panPx / spanPx) * maxShiftPx
}

/** 玻璃泡拉伸：每千 dp/s 横向拉长、纵向压扁多少；最大形变上限（对齐 Kyant ±0.20）与驱动它的弹簧 */
internal const val LensStretchX = 0.128f
internal const val LensStretchY = 0.194f
internal const val MaxLensStretchDeform = 0.20f
internal const val StretchDamping = 0.21f

internal fun lensStretchScaleX(u: Float): Float = 1f + (LensStretchX * u).coerceIn(-MaxLensStretchDeform, MaxLensStretchDeform)

internal fun lensStretchScaleY(u: Float): Float = 1f - (LensStretchY * u).coerceIn(-MaxLensStretchDeform, MaxLensStretchDeform)

/**
 * 背后取色的间隔、平滑系数（新采样占的比例）、死区：颜色（RGB 最大通道差）和亮度变化小于它不重新起动画。
 * 每次取色（PixelCopy）要让渲染线程等 GPU 画完上一帧再复制，一次约 6ms，
 * 间隔太短会明显占用渲染线程。改间隔时要同步换算平滑系数，否则颜色跟随的快慢会变
 */
internal const val SampleMillis = 100
internal const val SampleSmoothing = 0.75f
internal const val ColorDeadBand = 3f / 255f
internal const val FlipDark = 0.1f
internal const val FlipDarkBack = 0.3f
internal const val FlipLight = 0.9f
internal const val FlipLightBack = 0.7f

/** 背后颜色、亮度变化的弹簧（response 0.3s、临界阻尼，换目标时保留速度）；深浅翻转的过渡时长和要连续同意的采样次数 */
internal val ColorSpring = spring<Color>(dampingRatio = 1f, stiffness = (2f * PI.toFloat() / 0.3f).let { it * it })
internal const val ToneMillis = 450

/** 深浅翻转要连续同意的采样次数：2 × [SampleMillis] = 200ms */
internal const val FlipSamples = 2

/**
 * 玻璃标签栏是否已彻底停稳进入单树快路径（`SettledGlassCells`）：
 * 必须同时满足未按住、按压透镜已完全收拢、未处于左右滑页跟随，且位置、速度、果冻拉伸、底栏放大与牵引位移均已收敛，
 * 防止欠阻尼弹簧过冲越过目标点瞬间（`abs(value - target) < 0.001f` 但 `velocity != 0`）单帧反复拆装子树。
 */
internal fun isGlassTabSettled(
    state: GlassTabState,
    targetIndex: Int,
    lensActive: Boolean = state.pressProgress > 0f || state.growProgress > 0f,
    swiping: Boolean = false,
): Boolean = !state.held &&
    !lensActive &&
    !swiping &&
    abs(state.value - targetIndex) < 0.001f &&
    abs(state.velocity) < 0.01f &&
    abs(state.stretch) < 0.001f &&
    abs(state.barProgress) < 0.001f &&
    abs(state.panValue) < 0.1f

internal fun Color.distanceTo(o: Color): Float = maxOf(abs(red - o.red), abs(green - o.green), abs(blue - o.blue))
