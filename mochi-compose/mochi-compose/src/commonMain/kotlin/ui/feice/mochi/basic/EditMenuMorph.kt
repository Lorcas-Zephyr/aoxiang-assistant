// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.basic.menu.BlurEffectCache
import ui.feice.mochi.basic.menu.riseAndFall
import ui.feice.mochi.effect.elastic.rubberStretched
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.glow.drawGlow
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiRuntimeShader
import ui.feice.mochi.utils.legacyFrostedGlass
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsShaders
import ui.feice.mochi.utils.usesGlsl

// 编辑菜单从水滴展开为胶囊，主体按比例变化，宽度和锚点按像素变化。锚点跟随选区，响应快于宽度。
internal val EditOpenSpatialSpring: SpringSpec<Float> = spring(
    dampingRatio = 0.76f,
    stiffness = 400f,
    visibilityThreshold = 0.0005f,
)
internal val EditOpenEffectsSpring: AnimationSpec<Float> = MochiMotions.responseSpring(0.22f, 1.0f)
internal val EditCloseSpatialSpring: AnimationSpec<Float> = MochiMotions.responseSpring(0.26f, 0.92f)
internal val EditCloseEffectsSpec: FiniteAnimationSpec<Float> = tween(95, easing = FastOutLinearInEasing)

internal val EditWidthSpring: SpringSpec<Float> = spring(
    dampingRatio = 0.86f,
    stiffness = MochiMotions.stiffnessFor(0.30f),
    visibilityThreshold = 0.25f,
)
internal val EditAnchorTrackSpring: SpringSpec<Float> = spring(
    dampingRatio = 1.0f,
    stiffness = MochiMotions.stiffnessFor(0.12f),
    visibilityThreshold = 0.25f,
)
internal val EditCapsulePressSpring: AnimationSpec<Float> = MochiMotions.responseSpring(0.18f, 0.82f)
internal val EditLensPulseInSpec: FiniteAnimationSpec<Float> = tween(75, easing = FastOutSlowInEasing)
internal val EditLensPulseOutSpec: FiniteAnimationSpec<Float> = tween(145, easing = LinearOutSlowInEasing)

internal val EditRubberMaxPull: Dp = 26.dp

private const val SeedMaxDp = 30f
private const val SeedHeightRatio = 0.68f
private const val CloseSeedScale = 0.85f
private const val OpenMomentumDipDp = 4.5f
private const val OpenContentStartFocalScale = 1.16f
private const val CloseContentEndFocalScale = 0.93f
private const val OpenStartInnerBlurDp = 4.5f
private const val CloseEndInnerBlurDp = 5.0f
private const val CloseEndLensStrength = 0.85f
private const val LensMaxHeightDp = 36f
private const val CapsulePressScaleBoost = 0.022f
internal const val LensPulsePeak = 0.45f

/**
 * 编辑菜单单帧几何与内部透镜快照（纯值快照，供单元测试与外部读取；高频绘制路径复用 [EditMenuFrameBuffer] 零分配）。
 */
@Immutable
internal data class EditMenuMorphFrame(
    val platter: Rect,
    val unstretchedPlatter: Rect,
    val radius: Float,
    val settled: Float,
    val alpha: Float,
    val reveal: Float,
    val lensStrength: Float,
    val blurDp: Float,
    val focalScale: Float,
    val arrowX: Float,
)

/**
 * 逐帧复用的无装箱几何缓冲，消除 120Hz 开合、翻页与橡皮筋拉伸期间的每帧堆分配。
 */
internal class EditMenuFrameBuffer {
    var platterLeft: Float = 0f
    var platterTop: Float = 0f
    var platterRight: Float = 0f
    var platterBottom: Float = 0f
    var unstretchedLeft: Float = 0f
    var unstretchedTop: Float = 0f
    var unstretchedRight: Float = 0f
    var unstretchedBottom: Float = 0f
    var radius: Float = 0f
    var settled: Float = 0f
    var alpha: Float = 0f
    var reveal: Float = 0f
    var lensStrength: Float = 0f
    var blurDp: Float = 0f
    var focalScale: Float = 1f
    var arrowX: Float = 0f

    private var cachedPlatter: Rect = Rect.Zero

    val platterWidth: Float get() = max(0f, platterRight - platterLeft)
    val platterHeight: Float get() = max(0f, platterBottom - platterTop)
    val platterCenterX: Float get() = (platterLeft + platterRight) * 0.5f
    val platterCenterY: Float get() = (platterTop + platterBottom) * 0.5f

    fun platterRect(): Rect {
        val c = cachedPlatter
        if (c.left == platterLeft && c.top == platterTop && c.right == platterRight && c.bottom == platterBottom) {
            return c
        }
        return Rect(platterLeft, platterTop, platterRight, platterBottom).also { cachedPlatter = it }
    }

    fun toSnapshot(): EditMenuMorphFrame = EditMenuMorphFrame(
        platter = Rect(platterLeft, platterTop, platterRight, platterBottom),
        unstretchedPlatter = Rect(unstretchedLeft, unstretchedTop, unstretchedRight, unstretchedBottom),
        radius = radius,
        settled = settled,
        alpha = alpha,
        reveal = reveal,
        lensStrength = lensStrength,
        blurDp = blurDp,
        focalScale = focalScale,
        arrowX = arrowX,
    )
}

/** 计算锚点尖端起始圆形水滴直径（`min(30dp, rowHeight * 0.68f)`，窄容器下不超过目标胶囊宽度）。 */
internal fun editMenuSeedDiameter(rowHeightPx: Float, restWidthPx: Float, density: Float): Float {
    val ideal = min(SeedMaxDp * density.coerceAtLeast(1e-3f), rowHeightPx * SeedHeightRatio)
    return min(ideal, max(1f, restWidthPx)).coerceAtLeast(1f)
}

/**
 * 计算贴合在朝向锚点尖端 `(pivotX, pivotY)` 处的正圆水滴种子矩形：
 * - `upward == true` 时底边贴在 `restCapsuleRect.bottom + arrowHeightPx`；
 * - `upward == false` 时顶边贴在 `restCapsuleRect.top - arrowHeightPx`。
 */
internal fun editMenuSeedRect(
    restCapsuleRect: Rect,
    upward: Boolean,
    pivotX: Float,
    arrowHeightPx: Float,
    density: Float,
    scale: Float = 1f,
): Rect {
    val diam = (editMenuSeedDiameter(restCapsuleRect.height, restCapsuleRect.width, density) * scale).coerceAtLeast(1f)
    val half = diam * 0.5f
    val loX = min(restCapsuleRect.left + half, restCapsuleRect.center.x)
    val hiX = max(restCapsuleRect.right - half, restCapsuleRect.center.x)
    val cx = pivotX.coerceIn(loX, hiX)
    val facingY = if (upward) restCapsuleRect.bottom + arrowHeightPx else restCapsuleRect.top - arrowHeightPx
    val cy = if (upward) facingY - half else facingY + half
    return Rect(cx - half, cy - half, cx + half, cy + half)
}

/** 橡皮筋越界拉拽朝向锚点一侧施加 `0.45f` 阻力，防止胶囊被向下硬拉压盖住选区把手或气泡。 */
internal fun editMenuResistPull(pull: Offset, upward: Boolean): Offset {
    val towardAnchor = if (upward) pull.y > 0f else pull.y < 0f
    return if (towardAnchor) Offset(pull.x, pull.y * 0.45f) else pull
}

internal fun evaluateEditMenuOpenInto(
    out: EditMenuFrameBuffer,
    spatialProgress: Float,
    effectsProgress: Float,
    restCapsuleRect: Rect,
    upward: Boolean,
    pivotX: Float,
    arrowHeightPx: Float,
    density: Float,
    pull: Offset = Offset.Zero,
    pressAmount: Float = 0f,
    lensPulse: Float = 0f,
    freshOpen: Boolean = true,
    openOriginS: Float = 0f,
    openOriginE: Float = 0f,
    startWidth: Float = Float.NaN,
    startHeight: Float = Float.NaN,
    startDx: Float = Float.NaN,
    startDy: Float = Float.NaN,
    startAlpha: Float = 0f,
    startReveal: Float = 0f,
    startLens: Float = 1f,
    startBlurDp: Float = OpenStartInnerBlurDp,
    startFocalScale: Float = OpenContentStartFocalScale,
    startSettled: Float = 0f,
) {
    val seed = editMenuSeedRect(restCapsuleRect, upward, pivotX, arrowHeightPx, density)
    val sW = if (startWidth.isNaN()) seed.width else startWidth
    val sH = if (startHeight.isNaN()) seed.height else startHeight
    val sDx = if (startDx.isNaN()) seed.center.x - restCapsuleRect.center.x else startDx
    val sDy = if (startDy.isNaN()) seed.center.y - restCapsuleRect.center.y else startDy

    val w = (spatialProgress - openOriginS) / (1f - openOriginS).coerceAtLeast(0.005f)
    val wc = w.coerceIn(0f, 1f)
    val we = ((effectsProgress - openOriginE) / (1f - openOriginE).coerceAtLeast(0.005f)).coerceIn(0f, 1f)

    // 高度快于宽度生长：圆润水滴先迅速鼓起至胶囊高度，再横向舒展为修长胶囊
    val fastH = smoothstep(0f, 0.56f, wc)
    val hp = lerp(w, fastH, 0.62f)
    val yProg = lerp(w, fastH, 0.42f)
    val awaySign = if (upward) -1f else 1f
    val impulse = if (freshOpen) {
        riseAndFall(wc, peak = 0.24f, sharpness = 2.6f) * (1f - smoothstep(0.68f, 1f, wc))
    } else {
        0f
    }
    val dipPx = awaySign * OpenMomentumDipDp * density * impulse

    val unstretchedW = lerp(sW, restCapsuleRect.width, w).coerceAtLeast(1f)
    val unstretchedH = lerp(sH, restCapsuleRect.height, hp).coerceAtLeast(1f)
    val unstretchedCx = restCapsuleRect.center.x + lerp(sDx, 0f, w)
    val unstretchedCy = restCapsuleRect.center.y + lerp(sDy, 0f, yProg) + dipPx

    out.unstretchedLeft = unstretchedCx - unstretchedW * 0.5f
    out.unstretchedTop = unstretchedCy - unstretchedH * 0.5f
    out.unstretchedRight = unstretchedCx + unstretchedW * 0.5f
    out.unstretchedBottom = unstretchedCy + unstretchedH * 0.5f

    val settled = lerp(startSettled, 1f, wc).coerceIn(0f, 1f)
    val pressFactor = 1f + CapsulePressScaleBoost * pressAmount.coerceIn(0f, 1f) * settled
    val pressedW = unstretchedW * pressFactor
    val pressedH = unstretchedH * pressFactor
    val baseRect = Rect(
        unstretchedCx - pressedW * 0.5f,
        unstretchedCy - pressedH * 0.5f,
        unstretchedCx + pressedW * 0.5f,
        unstretchedCy + pressedH * 0.5f,
    )
    val effectivePull = Offset(pull.x * settled, pull.y * settled)
    val finalRect = if (effectivePull == Offset.Zero) baseRect else baseRect.rubberStretched(effectivePull)

    out.platterLeft = finalRect.left
    out.platterTop = finalRect.top
    out.platterRight = finalRect.right
    out.platterBottom = finalRect.bottom
    out.radius = (min(finalRect.width, finalRect.height) * 0.5f).coerceAtLeast(0f)
    out.settled = settled
    // 外胶囊边缘从首帧迅速显形且始终锐利无外模糊；仅前景内容走内部透镜折射显影
    out.alpha = lerp(startAlpha, 1f, smoothstep(0f, 0.24f, max(wc, we))).coerceIn(0f, 1f)
    out.reveal = lerp(startReveal, 1f, smoothstep(0.08f, 0.72f, we)).coerceIn(0f, 1f)

    val baseLens = lerp(startLens, 0f, smoothstep(0.04f, 0.92f, max(wc, we) * 0.5f + min(wc, we) * 0.5f)).coerceIn(0f, 1f)
    val bumpBlur = if (freshOpen) 0.8f * riseAndFall(we, peak = 0.20f, sharpness = 2.1f) * (1f - smoothstep(0.65f, 1f, we)) else 0f
    val rawBlur = lerp(startBlurDp, 0f, smoothstep(0f, 0.95f, we)) + bumpBlur
    val baseFocal = lerp(startFocalScale, 1f, smoothstep(0f, 0.92f, wc))

    val pulse = lensPulse.coerceIn(0f, 1f)
    out.lensStrength = max(baseLens, pulse)
    val combinedBlur = max(rawBlur, pulse * 2.2f)
    out.blurDp = if (combinedBlur < 0.05f) 0f else combinedBlur
    out.focalScale = baseFocal * (1f + pulse * 0.045f)
    out.arrowX = pivotX.coerceIn(finalRect.left, finalRect.right)
}

internal fun evaluateEditMenuCloseInto(
    out: EditMenuFrameBuffer,
    spatialProgress: Float,
    effectsProgress: Float,
    restCapsuleRect: Rect,
    upward: Boolean,
    pivotX: Float,
    arrowHeightPx: Float,
    density: Float,
    pull: Offset = Offset.Zero,
    closeOriginS: Float = 1f,
    closeOriginE: Float = 1f,
    startWidth: Float = restCapsuleRect.width,
    startHeight: Float = restCapsuleRect.height,
    startDx: Float = 0f,
    startDy: Float = 0f,
    startAlpha: Float = 1f,
    startReveal: Float = 1f,
    startLens: Float = 0f,
    startBlurDp: Float = 0f,
    startFocalScale: Float = 1f,
    startSettled: Float = 1f,
) {
    val endSeed = editMenuSeedRect(restCapsuleRect, upward, pivotX, arrowHeightPx, density, scale = CloseSeedScale)
    val targetEndW = min(endSeed.width, startWidth).coerceAtLeast(1f)
    val targetEndH = min(endSeed.height, startHeight).coerceAtLeast(1f)
    val endDx = endSeed.center.x - restCapsuleRect.center.x
    val endDy = endSeed.center.y - restCapsuleRect.center.y

    // 不在 u = 1 处硬截断：正→反打断瞬间允许残余展开速度平滑减速一两帧后再折返，严格保持 C1 速度连续
    val u = (spatialProgress / closeOriginS.coerceAtLeast(0.005f)).coerceAtLeast(0f)
    val uc = u.coerceIn(0f, 1f)
    val ue = (effectsProgress / closeOriginE.coerceAtLeast(0.005f)).coerceIn(0f, 1f)

    val hCurve = lerp(u, smoothstep(0f, 0.85f, uc), 0.30f)
    val unstretchedW = lerp(targetEndW, startWidth, u).coerceAtLeast(1f)
    val unstretchedH = lerp(targetEndH, startHeight, hCurve).coerceAtLeast(1f)
    val unstretchedCx = restCapsuleRect.center.x + lerp(endDx, startDx, u)
    val unstretchedCy = restCapsuleRect.center.y + lerp(endDy, startDy, u)

    out.unstretchedLeft = unstretchedCx - unstretchedW * 0.5f
    out.unstretchedTop = unstretchedCy - unstretchedH * 0.5f
    out.unstretchedRight = unstretchedCx + unstretchedW * 0.5f
    out.unstretchedBottom = unstretchedCy + unstretchedH * 0.5f

    val settled = (startSettled * uc).coerceIn(0f, 1f)
    val baseRect = Rect(out.unstretchedLeft, out.unstretchedTop, out.unstretchedRight, out.unstretchedBottom)
    val effectivePull = Offset(pull.x * settled, pull.y * settled)
    val finalRect = if (effectivePull == Offset.Zero) baseRect else baseRect.rubberStretched(effectivePull)

    out.platterLeft = finalRect.left
    out.platterTop = finalRect.top
    out.platterRight = finalRect.right
    out.platterBottom = finalRect.bottom
    out.radius = (min(finalRect.width, finalRect.height) * 0.5f).coerceAtLeast(0f)
    out.settled = settled
    // 收起前 72% 路程胶囊本体保持清晰利落实体收缩，尾段 28% 平滑消隐入锚点，零竖向鼓包、零外模糊雾化
    out.alpha = (startAlpha * smoothstep(0f, 0.28f, uc)).coerceIn(0f, 1f)
    out.reveal = (startReveal * ue).coerceIn(0f, 1f)

    val shrink = 1f - uc
    val effOut = 1f - ue
    out.lensStrength = lerp(startLens, CloseEndLensStrength, max(shrink, effOut * 0.7f)).coerceIn(0f, 1f)
    val rawBlur = lerp(startBlurDp, CloseEndInnerBlurDp, effOut)
    out.blurDp = if (rawBlur < 0.05f) 0f else rawBlur
    out.focalScale = lerp(startFocalScale, CloseContentEndFocalScale, shrink)
    out.arrowX = pivotX.coerceIn(finalRect.left, finalRect.right)
}

/** 纯函数计算展开轨迹在任意进度下的几何帧。 */
internal fun morphEditMenuOpen(
    spatialProgress: Float,
    effectsProgress: Float = spatialProgress.coerceIn(0f, 1f),
    restCapsuleRect: Rect,
    upward: Boolean,
    pivotX: Float = restCapsuleRect.center.x,
    arrowHeightPx: Float = 0f,
    density: Float = 3f,
    pull: Offset = Offset.Zero,
): EditMenuMorphFrame {
    val buf = EditMenuFrameBuffer()
    evaluateEditMenuOpenInto(
        out = buf,
        spatialProgress = spatialProgress,
        effectsProgress = effectsProgress,
        restCapsuleRect = restCapsuleRect,
        upward = upward,
        pivotX = pivotX,
        arrowHeightPx = arrowHeightPx,
        density = density,
        pull = pull,
    )
    return buf.toSnapshot()
}

/** 纯函数计算收起轨迹在任意进度（`1 -> 0`）下的几何帧。 */
internal fun morphEditMenuClose(
    spatialProgress: Float,
    effectsProgress: Float = spatialProgress.coerceIn(0f, 1f),
    restCapsuleRect: Rect,
    upward: Boolean,
    pivotX: Float = restCapsuleRect.center.x,
    arrowHeightPx: Float = 0f,
    density: Float = 3f,
    pull: Offset = Offset.Zero,
): EditMenuMorphFrame {
    val buf = EditMenuFrameBuffer()
    evaluateEditMenuCloseInto(
        out = buf,
        spatialProgress = spatialProgress,
        effectsProgress = effectsProgress,
        restCapsuleRect = restCapsuleRect,
        upward = upward,
        pivotX = pivotX,
        arrowHeightPx = arrowHeightPx,
        density = density,
        pull = pull,
    )
    return buf.toSnapshot()
}

/**
 * 纯状态开合逆转捕捉器：供 [EditMenuAnimController] 与 JVM 单元测试共用同一套中途打断零跳变衔接逻辑。
 */
internal class EditMenuMorphDriver {
    var closing: Boolean = false
        private set
    private var freshOpen: Boolean = true
    private var openOriginS: Float = 0f
    private var openOriginE: Float = 0f
    private var openStartW: Float = Float.NaN
    private var openStartH: Float = Float.NaN
    private var openStartDx: Float = Float.NaN
    private var openStartDy: Float = Float.NaN
    private var openStartAlpha: Float = 0f
    private var openStartReveal: Float = 0f
    private var openStartLens: Float = 1f
    private var openStartBlurDp: Float = OpenStartInnerBlurDp
    private var openStartFocal: Float = OpenContentStartFocalScale
    private var openStartSettled: Float = 0f

    private var closeOriginS: Float = 1f
    private var closeOriginE: Float = 1f
    private var closeStartW: Float = Float.NaN
    private var closeStartH: Float = Float.NaN
    private var closeStartDx: Float = 0f
    private var closeStartDy: Float = 0f
    private var closeStartAlpha: Float = 1f
    private var closeStartReveal: Float = 1f
    private var closeStartLens: Float = 0f
    private var closeStartBlurDp: Float = 0f
    private var closeStartFocal: Float = 1f
    private var closeStartSettled: Float = 1f

    private var hasLastEvaluated: Boolean = false
    private var needsLazyOpenSeedCapture: Boolean = false
    private var lastRestCenterX: Float = 0f
    private var lastRestCenterY: Float = 0f
    private val lastBuf = EditMenuFrameBuffer()

    fun beginOpen(fresh: Boolean, currentSpatial: Float, currentEffects: Float) {
        needsLazyOpenSeedCapture = false
        if (fresh || !hasLastEvaluated) {
            freshOpen = true
            openOriginS = 0f
            openOriginE = 0f
            openStartW = Float.NaN
            openStartH = Float.NaN
            openStartDx = Float.NaN
            openStartDy = Float.NaN
            openStartAlpha = 0f
            openStartReveal = 0f
            openStartLens = 1f
            openStartBlurDp = OpenStartInnerBlurDp
            openStartFocal = OpenContentStartFocalScale
            openStartSettled = 0f
        } else {
            freshOpen = false
            openOriginS = currentSpatial.coerceIn(0f, 0.995f)
            openOriginE = currentEffects.coerceIn(0f, 0.995f)
            openStartW = max(1f, lastBuf.unstretchedRight - lastBuf.unstretchedLeft)
            openStartH = max(1f, lastBuf.unstretchedBottom - lastBuf.unstretchedTop)
            openStartDx = (lastBuf.unstretchedLeft + lastBuf.unstretchedRight) * 0.5f - lastRestCenterX
            openStartDy = (lastBuf.unstretchedTop + lastBuf.unstretchedBottom) * 0.5f - lastRestCenterY
            openStartAlpha = lastBuf.alpha
            openStartReveal = lastBuf.reveal
            openStartLens = lastBuf.lensStrength
            openStartBlurDp = lastBuf.blurDp
            openStartFocal = lastBuf.focalScale
            openStartSettled = lastBuf.settled
        }
        closing = false
    }

    fun beginClose(currentSpatial: Float, currentEffects: Float) {
        closeOriginS = currentSpatial.coerceAtLeast(0.005f)
        closeOriginE = currentEffects.coerceAtLeast(0.005f)
        if (hasLastEvaluated) {
            needsLazyOpenSeedCapture = false
            closeStartW = max(1f, lastBuf.unstretchedRight - lastBuf.unstretchedLeft)
            closeStartH = max(1f, lastBuf.unstretchedBottom - lastBuf.unstretchedTop)
            closeStartDx = (lastBuf.unstretchedLeft + lastBuf.unstretchedRight) * 0.5f - lastRestCenterX
            closeStartDy = (lastBuf.unstretchedTop + lastBuf.unstretchedBottom) * 0.5f - lastRestCenterY
            closeStartAlpha = lastBuf.alpha
            closeStartReveal = lastBuf.reveal
            closeStartLens = lastBuf.lensStrength
            closeStartBlurDp = lastBuf.blurDp
            closeStartFocal = lastBuf.focalScale
            closeStartSettled = lastBuf.settled
        } else {
            needsLazyOpenSeedCapture = currentSpatial < 0.99f
            closeStartW = Float.NaN
            closeStartH = Float.NaN
            closeStartDx = 0f
            closeStartDy = 0f
            closeStartAlpha = 1f
            closeStartReveal = 1f
            closeStartLens = 0f
            closeStartBlurDp = 0f
            closeStartFocal = 1f
            closeStartSettled = 1f
        }
        closing = true
    }

    fun reset() {
        closing = false
        freshOpen = true
        hasLastEvaluated = false
        needsLazyOpenSeedCapture = false
    }

    fun evaluateInto(
        out: EditMenuFrameBuffer,
        spatialProgress: Float,
        effectsProgress: Float,
        restCapsuleRect: Rect,
        upward: Boolean,
        pivotX: Float,
        arrowHeightPx: Float,
        density: Float,
        pull: Offset = Offset.Zero,
        pressAmount: Float = 0f,
        lensPulse: Float = 0f,
    ) {
        if (closing && needsLazyOpenSeedCapture) {
            needsLazyOpenSeedCapture = false
            evaluateEditMenuOpenInto(
                out = lastBuf,
                spatialProgress = closeOriginS,
                effectsProgress = closeOriginE,
                restCapsuleRect = restCapsuleRect,
                upward = upward,
                pivotX = pivotX,
                arrowHeightPx = arrowHeightPx,
                density = density,
            )
            closeStartW = max(1f, lastBuf.unstretchedRight - lastBuf.unstretchedLeft)
            closeStartH = max(1f, lastBuf.unstretchedBottom - lastBuf.unstretchedTop)
            closeStartDx = (lastBuf.unstretchedLeft + lastBuf.unstretchedRight) * 0.5f - restCapsuleRect.center.x
            closeStartDy = (lastBuf.unstretchedTop + lastBuf.unstretchedBottom) * 0.5f - restCapsuleRect.center.y
            closeStartAlpha = lastBuf.alpha
            closeStartReveal = lastBuf.reveal
            closeStartLens = lastBuf.lensStrength
            closeStartBlurDp = lastBuf.blurDp
            closeStartFocal = lastBuf.focalScale
            closeStartSettled = lastBuf.settled
        }
        if (!closing) {
            evaluateEditMenuOpenInto(
                out = out,
                spatialProgress = spatialProgress,
                effectsProgress = effectsProgress,
                restCapsuleRect = restCapsuleRect,
                upward = upward,
                pivotX = pivotX,
                arrowHeightPx = arrowHeightPx,
                density = density,
                pull = pull,
                pressAmount = pressAmount,
                lensPulse = lensPulse,
                freshOpen = freshOpen,
                openOriginS = openOriginS,
                openOriginE = openOriginE,
                startWidth = openStartW,
                startHeight = openStartH,
                startDx = openStartDx,
                startDy = openStartDy,
                startAlpha = openStartAlpha,
                startReveal = openStartReveal,
                startLens = openStartLens,
                startBlurDp = openStartBlurDp,
                startFocalScale = openStartFocal,
                startSettled = openStartSettled,
            )
        } else {
            evaluateEditMenuCloseInto(
                out = out,
                spatialProgress = spatialProgress,
                effectsProgress = effectsProgress,
                restCapsuleRect = restCapsuleRect,
                upward = upward,
                pivotX = pivotX,
                arrowHeightPx = arrowHeightPx,
                density = density,
                pull = pull,
                closeOriginS = closeOriginS,
                closeOriginE = closeOriginE,
                startWidth = if (closeStartW.isNaN()) restCapsuleRect.width else closeStartW,
                startHeight = if (closeStartH.isNaN()) restCapsuleRect.height else closeStartH,
                startDx = closeStartDx,
                startDy = closeStartDy,
                startAlpha = closeStartAlpha,
                startReveal = closeStartReveal,
                startLens = closeStartLens,
                startBlurDp = closeStartBlurDp,
                startFocalScale = closeStartFocal,
                startSettled = closeStartSettled,
            )
        }
        lastRestCenterX = restCapsuleRect.center.x
        lastRestCenterY = restCapsuleRect.center.y
        lastBuf.unstretchedLeft = out.unstretchedLeft
        lastBuf.unstretchedTop = out.unstretchedTop
        lastBuf.unstretchedRight = out.unstretchedRight
        lastBuf.unstretchedBottom = out.unstretchedBottom
        lastBuf.alpha = out.alpha
        lastBuf.reveal = out.reveal
        lastBuf.lensStrength = out.lensStrength
        lastBuf.blurDp = out.blurDp
        lastBuf.focalScale = out.focalScale
        lastBuf.settled = out.settled
        hasLastEvaluated = true
    }
}

/**
 * 编辑菜单动画、翻页透镜脉冲与越界橡皮筋控制器。
 */
@Stable
internal class EditMenuAnimController {
    val spatial: Animatable<Float, *> = Animatable(0f)
    val effects: Animatable<Float, *> = Animatable(0f)
    val width: Animatable<Float, *> = Animatable(0f)
    val anchorX: Animatable<Float, *> = Animatable(0f)
    val anchorTop: Animatable<Float, *> = Animatable(0f)
    val pageProgress: Animatable<Float, *> = Animatable(1f)
    val lensPulse: Animatable<Float, *> = Animatable(0f)
    val pressProgress: Animatable<Float, *> = Animatable(0f)

    var composed: Boolean by mutableStateOf(false)
    var closing: Boolean by mutableStateOf(false)
    var widthInitialized: Boolean by mutableStateOf(false)
    var anchorInitialized: Boolean by mutableStateOf(false)

    var pageIndex: Int by mutableIntStateOf(0)
    var prevPageIndex: Int by mutableIntStateOf(-1)
    var pageDir: Int by mutableIntStateOf(0)
    var pageTurnToken: Int by mutableIntStateOf(0)
    var syncedTurnToken: Int by mutableIntStateOf(0)

    /** 换页点击当帧在 LaunchedEffect 运行 snapTo(0f) 前立即按 0f 读取，杜绝首帧按旧值 1f 闪出新页再跳回 0f */
    fun effectivePageProgress(): Float = if (pageTurnToken != syncedTurnToken) 0f else pageProgress.value

    /** 按住滑选期间手指在 `EditMenuCalloutHost` 局部坐标系下的实时触点，松手为 `null` */
    var pointerInHost: Offset? by mutableStateOf(null)
    var capsuleHeld: Boolean by mutableStateOf(false)

    private val driver = EditMenuMorphDriver()
    private val lastSpatial by derivedStateOf { spatial.value }
    private val lastEffects by derivedStateOf { effects.value }

    val isTransitioning: Boolean by derivedStateOf {
        spatial.isRunning ||
            effects.isRunning ||
            width.isRunning ||
            pageProgress.isRunning ||
            pageTurnToken != syncedTurnToken ||
            lensPulse.isRunning ||
            pressProgress.isRunning ||
            capsuleHeld ||
            pointerInHost != null ||
            abs(lastSpatial - 1f) > 0.004f ||
            abs(lastEffects - 1f) > 0.004f ||
            lensPulse.value > 0.004f
    }

    suspend fun prepareOpen(fresh: Boolean) {
        if (fresh) {
            pageIndex = 0
            prevPageIndex = -1
            pageDir = 0
            syncedTurnToken = pageTurnToken
            widthInitialized = false
            anchorInitialized = false
            pointerInHost = null
            capsuleHeld = false
            driver.reset()
            driver.beginOpen(fresh = true, currentSpatial = 0f, currentEffects = 0f)
            closing = false
            spatial.snapTo(0f)
            effects.snapTo(0f)
            pageProgress.snapTo(1f)
            lensPulse.snapTo(0f)
            pressProgress.snapTo(0f)
        } else {
            driver.beginOpen(fresh = false, currentSpatial = spatial.value, currentEffects = effects.value)
            closing = false
        }
        composed = true
    }

    fun prepareClose() {
        pointerInHost = null
        capsuleHeld = false
        driver.beginClose(currentSpatial = spatial.value, currentEffects = effects.value)
        closing = true
    }

    fun finishClose() {
        composed = false
        closing = false
        widthInitialized = false
        anchorInitialized = false
        prevPageIndex = -1
        syncedTurnToken = pageTurnToken
        pointerInHost = null
        capsuleHeld = false
        driver.reset()
    }

    fun turnPage(next: Int, dir: Int) {
        if (next == pageIndex) return
        if (dir == 0) {
            prevPageIndex = -1
            pageDir = 0
            pageIndex = next
            return
        }
        prevPageIndex = pageIndex
        pageDir = dir
        pageIndex = next
        pageTurnToken++
    }

    fun evaluateFrameInto(
        out: EditMenuFrameBuffer,
        restCapsuleRect: Rect,
        upward: Boolean,
        pivotX: Float,
        arrowHeightPx: Float,
        density: Float,
        pull: Offset,
        reduceMotion: Boolean,
        active: Boolean,
    ) {
        if (reduceMotion) {
            val vis = if (active && !closing) 1f else 0f
            out.unstretchedLeft = restCapsuleRect.left
            out.unstretchedTop = restCapsuleRect.top
            out.unstretchedRight = restCapsuleRect.right
            out.unstretchedBottom = restCapsuleRect.bottom
            out.platterLeft = restCapsuleRect.left
            out.platterTop = restCapsuleRect.top
            out.platterRight = restCapsuleRect.right
            out.platterBottom = restCapsuleRect.bottom
            out.radius = (min(restCapsuleRect.width, restCapsuleRect.height) * 0.5f).coerceAtLeast(0f)
            out.settled = vis
            out.alpha = vis
            out.reveal = vis
            out.lensStrength = 0f
            out.blurDp = 0f
            out.focalScale = 1f
            out.arrowX = pivotX.coerceIn(restCapsuleRect.left, restCapsuleRect.right)
            return
        }
        driver.evaluateInto(
            out = out,
            spatialProgress = spatial.value,
            effectsProgress = effects.value,
            restCapsuleRect = restCapsuleRect,
            upward = upward,
            pivotX = pivotX,
            arrowHeightPx = arrowHeightPx,
            density = density,
            pull = pull,
            pressAmount = pressProgress.value,
            lensPulse = lensPulse.value,
        )
    }
}

/**
 * 胶囊内部光学透镜：仅对胶囊裁切区内的前景内容施加边缘内向折射与融合 5-tap 光学模糊，
 * 使外层胶囊轮廓、玻璃镜面边与浮动投影从第 1 帧起全程保持锐利无雾化；停稳后自动返回 `null` 还原零离屏开销。
 */
internal class EditMenuOpticalLens {
    private var shader: MochiRuntimeShader? = null
    private val blurCache = BlurEffectCache()
    private var lastL: Float = Float.NaN
    private var lastT: Float = Float.NaN
    private var lastR: Float = Float.NaN
    private var lastB: Float = Float.NaN
    private var lastRadius: Float = -1f
    private var lastHeight: Float = -1f
    private var lastBlur: Float = -1f
    private var cachedDisp: RenderEffect? = null
    private var cachedGlsl = false

    fun effect(
        density: Density,
        localCapsule: Rect,
        localRadius: Float,
        scale: Float,
        lensStrength: Float,
        blurDp: Float,
        visibleAlpha: Float,
    ): RenderEffect? {
        if (visibleAlpha <= 0.002f || localCapsule.width <= 1f || localCapsule.height <= 1f) return null
        val safeScale = scale.coerceAtLeast(1e-3f)
        val sigmaPx = if (blurDp <= 0.05f) 0f else with(density) { blurDp.dp.toPx() }
        val l = lensStrength.coerceIn(0f, 1f)

        if (l <= 0.025f || legacyFrostedGlass || !supportsShaders || !MochiGraphics.shaders) {
            return blurCache.get(sigmaPx / safeScale, visibleAlpha = visibleAlpha, minSigma = 0.55f)
        }
        val maxLensPx = with(density) { LensMaxHeightDp.dp.toPx() } * l / safeScale
        val halfShort = min(localCapsule.width, localCapsule.height) * 0.5f
        val effHeight = min(maxLensPx, halfShort * 0.92f)
        if (effHeight < 0.5f) {
            return blurCache.get(sigmaPx / safeScale, visibleAlpha = visibleAlpha, minSigma = 0.55f)
        }
        val clampedRadius = localRadius.coerceIn(0f, halfShort)
        val fusedBlur = if (sigmaPx <= 0.6f) 0f else (sigmaPx / safeScale * 0.88f).coerceIn(0.5f, 6.5f)
        return displacement(localCapsule, clampedRadius, effHeight, fusedBlur)
    }

    private fun displacement(capsule: Rect, radius: Float, height: Float, blurRadius: Float): RenderEffect {
        val qL = (capsule.left * 2f).roundToInt() * 0.5f
        val qT = (capsule.top * 2f).roundToInt() * 0.5f
        val qR = (capsule.right * 2f).roundToInt() * 0.5f
        val qB = (capsule.bottom * 2f).roundToInt() * 0.5f
        val qRadius = (radius * 2f).roundToInt() * 0.5f
        val qHeight = (height * 2f).roundToInt() * 0.5f
        val qBlur = (blurRadius * 2f).roundToInt() * 0.5f
        val existing = cachedDisp
        if (existing != null &&
            cachedGlsl == usesGlsl &&
            qL == lastL &&
            qT == lastT &&
            qR == lastR &&
            qB == lastB &&
            qRadius == lastRadius &&
            qHeight == lastHeight &&
            qBlur == lastBlur
        ) {
            return existing
        }
        val s = shader ?: MochiRuntimeShader(EDIT_MENU_LENS_AGSL).also { shader = it }
        s.setFloatUniform("rect", qL, qT, qR, qB)
        s.setFloatUniform("radius", qRadius)
        s.setFloatUniform("height", qHeight)
        s.setFloatUniform("blurRadius", qBlur)
        cachedGlsl = usesGlsl
        lastL = qL
        lastT = qT
        lastR = qR
        lastB = qB
        lastRadius = qRadius
        lastHeight = qHeight
        lastBlur = qBlur
        return s.renderEffect("content")
            .also { cachedDisp = it }
    }
}

internal const val EDIT_MENU_LENS_AGSL = """
uniform shader content;
uniform float4 rect;
uniform float radius;
uniform float height;
uniform float blurRadius;

half4 evalSample(float2 uv) {
    if (blurRadius <= 0.5) return content.eval(uv);
    float2 d1 = float2(blurRadius, blurRadius);
    float2 d2 = float2(blurRadius, -blurRadius);
    return content.eval(uv) * 0.36
        + (content.eval(uv + d1) + content.eval(uv - d1)
        + content.eval(uv + d2) + content.eval(uv - d2)) * 0.16;
}

half4 main(float2 p) {
    float2 c = (rect.xy + rect.zw) * 0.5;
    float2 h = (rect.zw - rect.xy) * 0.5;
    float effH = min(height, min(h.x, h.y) * 0.94);
    if (effH <= 0.25) return evalSample(p);
    float2 d = p - c;
    float2 q = abs(d) - h + radius;
    float2 m = max(q, 0.0);
    float outside = length(m);
    float dist = outside + min(max(q.x, q.y), 0.0) - radius;
    float depth = -dist;
    if (depth <= 0.0 || depth >= effH) return evalSample(p);
    float2 sgn = float2(d.x < 0.0 ? -1.0 : 1.0, d.y < 0.0 ? -1.0 : 1.0);
    float2 g;
    if (outside > 1e-4) {
        g = sgn * (m / outside);
    } else if (q.x > q.y) {
        g = float2(sgn.x, 0.0);
    } else {
        g = float2(0.0, sgn.y);
    }
    float t = depth / effH;
    float off = effH * (1.0 - sqrt(t * (2.0 - t)));
    return evalSample(p - g * off);
}
"""

private class EditMenuSolidDrawCache {
    val bodyPath: Path = Path()
    val rimPath: Path = Path()
    private val capsuleScratch: Path = Path()
    private val pointerScratch: Path = Path()

    private var lastL: Float = Float.NaN
    private var lastT: Float = Float.NaN
    private var lastR: Float = Float.NaN
    private var lastB: Float = Float.NaN
    private var lastUpward: Boolean = true
    private var lastArrowX: Float = Float.NaN
    private var lastArrowW: Float = -1f
    private var lastArrowH: Float = -1f
    private var lastFillet: Float = -1f
    private var lastStrokePx: Float = -1f
    private var cachedOutline: Outline.Generic = Outline.Generic(bodyPath)
    private var cachedStroke: Stroke? = null

    private var lastBrushTop: Float = Float.NaN
    private var lastBrushBottom: Float = Float.NaN
    private var lastBorderColor: Color = Color.Unspecified
    private var cachedRimBrush: Brush? = null

    fun updateGeometry(
        rect: Rect,
        upward: Boolean,
        arrowX: Float,
        arrowHalfW: Float,
        arrowH: Float,
        fillet: Float,
        strokePx: Float,
    ): Outline.Generic {
        val qL = (rect.left * 4f).roundToInt() * 0.25f
        val qT = (rect.top * 4f).roundToInt() * 0.25f
        val qR = (rect.right * 4f).roundToInt() * 0.25f
        val qB = (rect.bottom * 4f).roundToInt() * 0.25f
        val qAx = (arrowX * 4f).roundToInt() * 0.25f
        val qAw = (arrowHalfW * 4f).roundToInt() * 0.25f
        val qAh = (arrowH * 4f).roundToInt() * 0.25f
        val qFil = (fillet * 4f).roundToInt() * 0.25f
        if (qL == lastL &&
            qT == lastT &&
            qR == lastR &&
            qB == lastB &&
            upward == lastUpward &&
            qAx == lastArrowX &&
            qAw == lastArrowW &&
            qAh == lastArrowH &&
            qFil == lastFillet &&
            strokePx == lastStrokePx
        ) {
            return cachedOutline
        }
        val qRect = Rect(qL, qT, qR, qB)
        if (qAh <= 0.25f || qAw <= 0.25f) {
            bodyPath.rewind()
            bodyPath.addG2RoundRect(qRect, min(qRect.width, qRect.height) * 0.5f, 1f)
        } else {
            buildEditMenuCalloutPath(
                out = bodyPath,
                capsuleScratch = capsuleScratch,
                pointerScratch = pointerScratch,
                capsuleRect = qRect,
                upward = upward,
                localArrowX = qAx,
                arrowHalfW = qAw,
                arrowH = qAh,
                shoulderFillet = qFil,
            )
        }
        val halfStroke = strokePx * 0.5f
        val innerRect = qRect.deflate(halfStroke)
        rimPath.rewind()
        if (innerRect.width > 0.5f && innerRect.height > 0.5f) {
            if (qAh <= 0.25f || qAw <= 0.25f) {
                rimPath.addG2RoundRect(innerRect, min(innerRect.width, innerRect.height) * 0.5f, 1f)
            } else {
                buildEditMenuCalloutPath(
                    out = rimPath,
                    capsuleScratch = capsuleScratch,
                    pointerScratch = pointerScratch,
                    capsuleRect = innerRect,
                    upward = upward,
                    localArrowX = qAx,
                    arrowHalfW = max(0f, qAw - halfStroke * 0.5f),
                    arrowH = max(0f, qAh - halfStroke * 0.5f),
                    shoulderFillet = qFil,
                )
            }
        }
        lastL = qL
        lastT = qT
        lastR = qR
        lastB = qB
        lastUpward = upward
        lastArrowX = qAx
        lastArrowW = qAw
        lastArrowH = qAh
        lastFillet = qFil
        lastStrokePx = strokePx
        cachedOutline = Outline.Generic(bodyPath)
        return cachedOutline
    }

    fun stroke(strokePx: Float): Stroke {
        val prev = cachedStroke
        if (prev != null && prev.width == strokePx) return prev
        return Stroke(strokePx).also { cachedStroke = it }
    }

    fun rimBrush(top: Float, bottom: Float, border: Color): Brush {
        val qTop = top.roundToInt().toFloat()
        val qBottom = max(qTop + 1f, bottom.roundToInt().toFloat())
        val prev = cachedRimBrush
        if (prev != null && qTop == lastBrushTop && qBottom == lastBrushBottom && border == lastBorderColor) {
            return prev
        }
        val topAlpha = (border.alpha * 1.25f).coerceIn(0f, 1f)
        val sideAlpha = (border.alpha * 0.78f).coerceIn(0f, 1f)
        val bottomAlpha = (border.alpha * 1.45f).coerceIn(0f, 1f)
        lastBrushTop = qTop
        lastBrushBottom = qBottom
        lastBorderColor = border
        return Brush.verticalGradient(
            0.0f to border.copy(alpha = topAlpha),
            0.48f to border.copy(alpha = sideAlpha),
            1.0f to border.copy(alpha = bottomAlpha),
            startY = qTop,
            endY = qBottom,
        ).also { cachedRimBrush = it }
    }
}

/**
 * 纯色模式下的真实几何胶囊绘制器：直接按实时 `platter` 像素宽高与 `min(w, h) * 0.5f` 正圆端头半径绘制，
 * 全程零非均匀矩阵缩放，确保每一帧端头均为正圆且 `1.dp` 镜面描边等宽锐利。
 */
@Composable
internal fun EditMenuSolidSurface(
    frameFn: () -> EditMenuFrameBuffer,
    isMovingFn: () -> Boolean,
    upward: Boolean,
    arrowHeightPx: Float,
    arrowHalfWidthPx: Float,
    arrowFilletPx: Float,
    colors: MochiEditMenuColors,
    glow: MochiGlowState,
) {
    val dark = colors.container.luminance() < 0.5f
    val shadows = MochiTheme.shadows
    val cache = remember { EditMenuSolidDrawCache() }

    Spacer(
        Modifier
            .fillMaxSize()
            .graphicsLayer()
            .drawBehind {
                val f = frameFn()
                val a = f.alpha
                if (a <= 0.004f || f.platterWidth <= 0.5f || f.platterHeight <= 0.5f) return@drawBehind
                val rect = f.platterRect()
                val strokePx = 1.dp.toPx()
                val arrowScale = if (arrowHeightPx > 0.5f) smoothstep(0.35f, 0.90f, f.settled) else 0f
                val outline = cache.updateGeometry(
                    rect = rect,
                    upward = upward,
                    arrowX = f.arrowX,
                    arrowHalfW = arrowHalfWidthPx * arrowScale,
                    arrowH = arrowHeightPx * arrowScale,
                    fillet = arrowFilletPx * arrowScale,
                    strokePx = strokePx,
                )

                val shadowVis = (a * smoothstep(0.05f, 0.85f, f.settled)).coerceIn(0f, 1f)
                if (shadowVis > 0.004f) {
                    val resolvedShadow = shadows.floating.resolve(this, dark, visibility = shadowVis)
                    if (arrowScale <= 0.02f || isMovingFn()) {
                        val opaque = colors.container.alpha >= 0.99f && a >= 0.995f
                        drawMochiShadow(rect, f.radius, resolvedShadow, colors.shadow, opaque)
                    } else {
                        drawMochiShadow(cache.bodyPath, resolvedShadow, colors.shadow)
                    }
                }

                drawPath(cache.bodyPath, color = colors.container, alpha = a)

                if (glow.intensity > 0.01f) {
                    drawGlow(glow, outline, glow.center, intensityScale = a, base = colors.container)
                }

                if (colors.border.alpha > 0.004f) {
                    val brush = cache.rimBrush(rect.top, rect.bottom, colors.border)
                    drawPath(cache.rimPath, brush = brush, alpha = a, style = cache.stroke(strokePx))
                }
            },
    )
}
