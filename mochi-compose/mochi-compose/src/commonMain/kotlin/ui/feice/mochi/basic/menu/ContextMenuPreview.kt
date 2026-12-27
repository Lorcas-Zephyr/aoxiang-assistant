// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 仅包内向 MochiReactionBar 同步菜单物理弹簧时钟

package ui.feice.mochi.basic.menu

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.kyant.backdrop.Backdrop
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiStyle
import ui.feice.mochi.effect.content.nestedLayerAlphaStrategy
import ui.feice.mochi.effect.elastic.mochiTrackedPressDeform
import ui.feice.mochi.effect.glass.LocalGlassSources
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.hasLiveSource
import ui.feice.mochi.effect.glass.mochiBackdropBlur
import ui.feice.mochi.effect.glass.resolveSharedBackdrop
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.gesture.MochiCallbacks
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.gesture.isSecondaryClickDown
import ui.feice.mochi.gesture.keepOnSecondaryClick
import ui.feice.mochi.gesture.secondaryClickAsBlank
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.supportsBlur

/** 全屏背景实时毛玻璃最大高斯半径 */
internal val ContextMenuBackdropBlurSigma = 22.dp

/** 附件（如表情回应条）与预览卡片之间的间距 */
internal val ContextMenuAccessoryGap = 8.dp

/** 预览卡片与操作菜单面板之间的间距 */
internal val ContextMenuPanelGap = 10.dp

/** 原位抬起模式（preview == null）卡片静止微放大系数 */
internal const val ContextMenuLiftScale = 1.02f

/** 可点击提交预览卡片的按压形变缩放系数 */
internal const val ContextMenuCommitPressScale = 0.985f

/** 毛玻璃激活时的背景压暗衰减比例 */
private const val FrostedScrimFactor = 0.48f

/** 菜单与附件刚从卡片边上长出来时的大小 */
private const val StageSatelliteScale = 0.36f

private val StageCloseEaseIn = CubicBezierEasing(0.42f, 0f, 1f, 1f)
private val StageCloseEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/**
 * 与 [DropdownMorph] 完全同源的物理弹簧帧状态：
 * 让表情回应胶囊、长按预览卡片、全屏背景毛玻璃与下方动作菜单严格跑在同一根物理弹簧时钟上。
 */
@Immutable
internal data class ContextMenuMorphTick(
    val openSeconds: Float,
    val spatial: Float,
    val settled: Float,
    val reveal: Float,
    val closing: Boolean,
)

internal val LocalContextMenuMorphClock = compositionLocalOf<(() -> ContextMenuMorphTick)?> { null }

internal fun computeContextMenuMorphTick(progressValue: Float, closeFrom: Float?, reduceMotion: Boolean): ContextMenuMorphTick {
    val v = progressValue.coerceIn(0f, 1f)
    if (reduceMotion) {
        return ContextMenuMorphTick(
            openSeconds = v * MorphOpenSeconds,
            spatial = v,
            settled = v,
            reveal = v,
            closing = closeFrom != null,
        )
    }
    if (closeFrom == null) {
        val t = v * MorphOpenSeconds
        val sp = menuOpenSpring(t)
        val set = sp.coerceIn(0f, 1f)
        return ContextMenuMorphTick(
            openSeconds = t,
            spatial = sp,
            settled = set,
            reveal = set,
            closing = false,
        )
    }
    val from = closeFrom.coerceAtLeast(1e-3f)
    val t = (1f - v / from).coerceIn(0f, 1f) * MorphCloseSeconds
    val startOpenT = if (from >= 1f) MorphOpenSeconds else from * MorphOpenSeconds
    val startSpatial = if (from >= 1f) 1f else menuOpenSpring(startOpenT)
    val ringing = 1f - StageCloseEaseIn.transform(((t - 0.4f) / 0.1f).coerceIn(0f, 1f))
    val closing = 1f + (menuDampedSpring(165f, 0.8f, t) - 1f) * ringing
    val sp = (startSpatial * (1f - closing).coerceIn(0f, 1f)).coerceAtLeast(0f)
    val out = StageCloseEaseOut.transform((t / 0.11f).coerceIn(0f, 1f))
    val rev = startSpatial.coerceIn(0f, 1f) * (1f - out)
    return ContextMenuMorphTick(
        openSeconds = startOpenT,
        spatial = sp,
        settled = sp.coerceIn(0f, 1f),
        reveal = rev,
        closing = true,
    )
}

/** 长按预览舞台（附件 + 抬起卡片/富预览托盘 + 操作菜单）的静止排版结果（浮层局部坐标，单位 px）。 */
@Immutable
internal data class ContextMenuStagePlacement(
    val cardTarget: Rect,
    val accessoryTarget: Rect,
    val accessoryBelow: Boolean,
    val menuTarget: Rect,
    val menuUpward: Boolean,
)

/** 长按预览舞台单帧插值几何（单位 px）。 */
@Immutable
internal data class ContextMenuStageFrame(
    val cardRect: Rect,
    val cardRadiusPx: Float,
    val liftScale: Float,
    val buttonAlpha: Float,
    val previewAlpha: Float,
    val previewScale: Float,
    val shadowVisibility: Float,
)

// 测量和最终排版必须为菜单预留同一段高度，否则贴底的照片说明会被托盘裁掉。
private fun reservedRichMenuHeight(wanted: Float, minimum: Float, available: Float): Float =
    min(wanted, minimum.coerceAtLeast(1f)).coerceAtMost(available * 0.38f)

/** 扣除安全区、附件和操作菜单后，富预览可用的测量尺寸。 */
internal fun computePreviewMaxSize(
    container: Size,
    safeTop: Float,
    safeBottom: Float,
    margin: Float,
    accessoryHeight: Float,
    accessoryGap: Float,
    menuGap: Float,
    wantedMenuHeight: Float,
    minMenuHeight: Float,
): Size {
    val maxW = (container.width - margin * 2f).coerceAtLeast(1f)
    val ceilY = safeTop + margin
    val floorY = max(ceilY + 1f, container.height - safeBottom - margin)
    val availH = (floorY - ceilY).coerceAtLeast(1f)
    val accBlock = if (accessoryHeight > 0f) accessoryHeight + accessoryGap else 0f
    val reservedMenuH = reservedRichMenuHeight(wantedMenuHeight, minMenuHeight, availH)
    val maxH = (availH - accBlock - menuGap - reservedMenuH).coerceAtLeast(1f)
    return Size(maxW, maxH)
}

/** 模式 A（`preview == null`）：原位抬起 + 安全区智能避让。 */
internal fun computeLiftedCardPlacement(
    anchor: Rect,
    container: Size,
    menuWidth: Float,
    wantedMenuHeight: Float,
    minMenuHeight: Float,
    accessorySize: Size = Size.Zero,
    safeTop: Float = 0f,
    safeBottom: Float = 0f,
    margin: Float = 24f,
    accessoryGap: Float = 16f,
    menuGap: Float = 20f,
    align: MochiAlign = MochiAlign.Start,
    popScale: Float = ContextMenuLiftScale,
): ContextMenuStagePlacement {
    val maxW = (container.width - margin * 2f).coerceAtLeast(1f)
    val resolvedMenuW = min(menuWidth, maxW).coerceAtLeast(1f)
    val ceilY = safeTop + margin
    val floorY = max(ceilY + 1f, container.height - safeBottom - margin)
    val availH = (floorY - ceilY).coerceAtLeast(1f)

    val hasAcc = accessorySize.width > 0f && accessorySize.height > 0f
    val accW = if (hasAcc) min(accessorySize.width, maxW) else 0f
    val accH = if (hasAcc) accessorySize.height else 0f
    val aboveCard = if (hasAcc) accH + accessoryGap else 0f
    val safeMinMenuH = min(wantedMenuHeight, minMenuHeight.coerceAtLeast(1f)).coerceAtMost(availH * 0.45f)
    // 长按大图时把抬起后的预览等比缩进剩余空间，给操作菜单和附件留位。
    val maxH = (availH - aboveCard - menuGap - safeMinMenuH).coerceAtLeast(1f)
    val scale = max(1f, popScale)
    val fit = minOf(1f, maxW / (anchor.width.coerceAtLeast(1f) * scale), maxH / (anchor.height.coerceAtLeast(1f) * scale))
    val cardW = (anchor.width * fit).coerceAtLeast(1f)
    val cardH = (anchor.height * fit).coerceAtLeast(1f)
    val popPadY = cardH * max(0f, popScale - 1f) * 0.5f
    val popPadX = cardW * max(0f, popScale - 1f) * 0.5f
    val cardLeft = anchor.left.coerceIn(
        margin + popPadX,
        max(margin + popPadX, container.width - margin - popPadX - cardW),
    )

    val accBlock = aboveCard + popPadY
    val effMenuGap = menuGap + popPadY

    val anchorFitsHoriz = abs(cardLeft - anchor.left) < 0.5f
    val fitsInPlaceBelow = (anchor.top - accBlock >= ceilY - 0.5f) &&
        (anchor.top + cardH + effMenuGap + wantedMenuHeight <= floorY + 0.5f)
    if (fitsInPlaceBelow && anchorFitsHoriz) {
        val cardRect = Rect(anchor.left, anchor.top, anchor.left + cardW, anchor.top + cardH)
        val accRect = if (hasAcc) {
            placeHorizontalAligned(cardRect, accW, accH, cardRect.top - popPadY - accessoryGap - accH, container.width, margin, align)
        } else {
            Rect.Zero
        }
        val menuRect = placeHorizontalAligned(
            cardRect,
            resolvedMenuW,
            wantedMenuHeight,
            cardRect.bottom + effMenuGap,
            container.width,
            margin,
            align,
        )
        return ContextMenuStagePlacement(cardRect, accRect, accessoryBelow = false, menuRect, menuUpward = false)
    }

    val fitsInPlaceAbove = !hasAcc &&
        anchor.top >= ceilY - 0.5f &&
        anchor.bottom + popPadY <= floorY + 0.5f &&
        (anchor.top - effMenuGap - wantedMenuHeight >= ceilY - 0.5f)
    if (fitsInPlaceAbove && anchorFitsHoriz) {
        val cardRect = Rect(anchor.left, anchor.top, anchor.left + cardW, anchor.top + cardH)
        val menuRect = placeHorizontalAligned(
            cardRect,
            resolvedMenuW,
            wantedMenuHeight,
            cardRect.top - effMenuGap - wantedMenuHeight,
            container.width,
            margin,
            align,
        )
        return ContextMenuStagePlacement(cardRect, Rect.Zero, accessoryBelow = false, menuRect, menuUpward = true)
    }

    val remainingForMenu = availH - accBlock - cardH - effMenuGap
    val menuH = min(wantedMenuHeight, max(safeMinMenuH, remainingForMenu)).coerceAtLeast(1f)

    val minCardTop = ceilY + accBlock
    val maxCardTop = max(minCardTop, floorY - effMenuGap - menuH - cardH)
    val shiftedTop = anchor.top.coerceIn(minCardTop, maxCardTop)
    val cardRect = Rect(cardLeft, shiftedTop, cardLeft + cardW, shiftedTop + cardH)
    val accRect = if (hasAcc) {
        val accTop = cardRect.top - popPadY - accessoryGap - accH
        placeHorizontalAligned(cardRect, accW, accH, accTop, container.width, margin, align)
    } else {
        Rect.Zero
    }
    val menuTop = (cardRect.bottom + effMenuGap).coerceIn(ceilY, max(ceilY, floorY - menuH))
    val menuRect = placeHorizontalAligned(cardRect, resolvedMenuW, menuH, menuTop, container.width, margin, align)
    return ContextMenuStagePlacement(cardRect, accRect, accessoryBelow = false, menuRect, menuUpward = false)
}

/** 模式 B（`preview != null`）：展开式富预览托盘与操作菜单的联合排版。 */
internal fun computeRichPreviewPlacement(
    anchor: Rect,
    previewSize: Size,
    container: Size,
    menuWidth: Float,
    wantedMenuHeight: Float,
    minMenuHeight: Float,
    accessorySize: Size = Size.Zero,
    safeTop: Float = 0f,
    safeBottom: Float = 0f,
    margin: Float = 24f,
    accessoryGap: Float = 16f,
    menuGap: Float = 20f,
    align: MochiAlign = MochiAlign.Start,
): ContextMenuStagePlacement {
    val maxW = (container.width - margin * 2f).coerceAtLeast(1f)
    val resolvedMenuW = min(menuWidth, maxW).coerceAtLeast(1f)
    val ceilY = safeTop + margin
    val floorY = max(ceilY + 1f, container.height - safeBottom - margin)
    val availH = (floorY - ceilY).coerceAtLeast(1f)

    val hasAcc = accessorySize.width > 0f && accessorySize.height > 0f
    val accW = if (hasAcc) min(accessorySize.width, maxW) else 0f
    val accH = if (hasAcc) accessorySize.height else 0f
    val accBlock = if (hasAcc) accH + accessoryGap else 0f

    val safeMinMenuH = reservedRichMenuHeight(wantedMenuHeight, minMenuHeight, availH)
    val rawPreviewW = (if (previewSize.width > 0f) previewSize.width else anchor.width).coerceIn(1f, maxW)
    val maxPreviewH = (availH - accBlock - menuGap - safeMinMenuH).coerceAtLeast(1f)
    val effPreviewH = (if (previewSize.height > 0f) previewSize.height else anchor.height).coerceIn(1f, maxPreviewH)

    val menuH = min(wantedMenuHeight, (availH - accBlock - effPreviewH - menuGap).coerceAtLeast(safeMinMenuH)).coerceAtLeast(1f)

    val rawLeft = when {
        rawPreviewW >= maxW * 0.78f -> (container.width - rawPreviewW) * 0.5f
        align == MochiAlign.End -> anchor.right - rawPreviewW
        align == MochiAlign.Center -> anchor.center.x - rawPreviewW * 0.5f
        else -> anchor.left
    }
    val previewLeft = rawLeft.coerceIn(margin, max(margin, container.width - margin - rawPreviewW))

    val minCardTop = ceilY + accBlock
    val maxCardTop = max(minCardTop, floorY - menuGap - menuH - effPreviewH)
    val previewTop = (anchor.center.y - effPreviewH * 0.5f).coerceIn(minCardTop, maxCardTop)
    val cardRect = Rect(previewLeft, previewTop, previewLeft + rawPreviewW, previewTop + effPreviewH)

    val accRect = if (hasAcc) {
        placeHorizontalAligned(cardRect, accW, accH, cardRect.top - accessoryGap - accH, container.width, margin, align)
    } else {
        Rect.Zero
    }
    val menuTop = (cardRect.bottom + menuGap).coerceIn(ceilY, max(ceilY, floorY - menuH))
    val menuRect = placeHorizontalAligned(cardRect, resolvedMenuW, menuH, menuTop, container.width, margin, align)
    return ContextMenuStagePlacement(cardRect, accRect, accessoryBelow = false, menuRect, menuUpward = false)
}

/** 计算长按预览单帧插值几何。 */
internal fun interpolateContextMenuStage(
    anchor: Rect,
    anchorRadiusPx: Float,
    placement: ContextMenuStagePlacement,
    previewRadiusPx: Float,
    progress: Float,
    hasRichPreview: Boolean,
    pressScale: Float = 1f,
    spatialProgress: Float = smoothstep(0f, 1f, progress.coerceIn(0f, 1f)),
    popScale: Float = ContextMenuLiftScale,
): ContextMenuStageFrame {
    val pc = progress.coerceIn(0f, 1f)
    val effPress = 1f + (pressScale - 1f) * (1f - pc)
    val shadowVis = smoothstep(0f, 0.32f, pc)
    if (!hasRichPreview) {
        val cardRect = lerpRectSafe(anchor, placement.cardTarget, spatialProgress)
        val radius = anchorRadiusPx.coerceIn(0f, min(cardRect.width, cardRect.height) * 0.5f)
        val lift = lerp(1f, popScale, pc) * effPress
        return ContextMenuStageFrame(
            cardRect = cardRect,
            cardRadiusPx = radius,
            liftScale = lift,
            buttonAlpha = 1f,
            previewAlpha = 0f,
            previewScale = 1f,
            shadowVisibility = shadowVis,
        )
    }
    val startRect = anchor.scaledAroundCenter(effPress)
    val cardRect = lerpRectSafe(startRect, placement.cardTarget, spatialProgress)
    val maxR = min(cardRect.width, cardRect.height) * 0.5f
    val clampedAnchorR = anchorRadiusPx.coerceIn(0f, min(startRect.width, startRect.height) * 0.5f)
    val clampedTargetR = previewRadiusPx.coerceIn(0f, min(placement.cardTarget.width, placement.cardTarget.height) * 0.5f)
    val radius = lerp(clampedAnchorR, clampedTargetR, pc).coerceIn(0f, maxR)
    // 预览垫在下面先到位，入口画面再从上面淡出：两层不同时半透明，中途不发暗
    val btnAlpha = 1f - smoothstep(0.08f, 0.36f, pc)
    val prevAlpha = smoothstep(0f, 0.08f, pc)
    val scaleW = cardRect.width / placement.cardTarget.width.coerceAtLeast(1f)
    // 始终按宽度等比缩放：预览自己的左右边距全程可见，高出的部分由托盘底色补上
    val prevScale = scaleW.coerceAtLeast(1e-3f)
    return ContextMenuStageFrame(
        cardRect = cardRect,
        cardRadiusPx = radius,
        liftScale = 1f,
        buttonAlpha = btnAlpha,
        previewAlpha = prevAlpha,
        previewScale = prevScale,
        shadowVisibility = shadowVis,
    )
}

/** 操作菜单相对最终大小的缩放：从卡片边上的小面板等比长开。 */
internal fun contextStageMenuScale(spatial: Float): Float = lerp(StageSatelliteScale, 1f, spatial).coerceAtLeast(0.01f)

/** 菜单与附件共用的显隐：开合同一条曲线，中途反向时不跳。 */
internal fun contextStageSatelliteAlpha(settled: Float): Float = smoothstep(0.08f, 0.5f, settled)

/** 操作菜单单帧位置：贴着 [card] 此刻的边缘等比长开，和卡片一起走，两块之间不连颈。 */
internal fun contextStageMenuRect(card: Rect, placement: ContextMenuStagePlacement, spatial: Float): Rect {
    val target = placement.menuTarget
    val cardTarget = placement.cardTarget
    val s = contextStageMenuScale(spatial)
    val pivotX = (max(target.left, cardTarget.left) + min(target.right, cardTarget.right)) * 0.5f
    val onMenu = (pivotX - target.left) / target.width.coerceAtLeast(1f)
    val onCard = (pivotX - cardTarget.left) / cardTarget.width.coerceAtLeast(1f)
    val w = target.width * s
    val h = target.height * s
    val left = card.left + card.width * onCard - w * onMenu
    val top = if (placement.menuUpward) {
        card.top - (cardTarget.top - target.bottom) * s - h
    } else {
        card.bottom + (target.top - cardTarget.bottom) * s
    }
    return Rect(left, top, left + w, top + h)
}

private fun placeHorizontalAligned(
    reference: Rect,
    width: Float,
    height: Float,
    top: Float,
    containerWidth: Float,
    margin: Float,
    align: MochiAlign,
): Rect {
    val rawLeft = when (align) {
        MochiAlign.End -> reference.right - width
        MochiAlign.Center -> reference.center.x - width * 0.5f
        MochiAlign.Start -> reference.left
    }
    val left = rawLeft.coerceIn(margin, max(margin, containerWidth - margin - width))
    return Rect(left, top, left + width, top + height)
}

private fun Rect.scaledAroundCenter(scale: Float): Rect {
    if (scale == 1f) return this
    val hw = width * scale * 0.5f
    val hh = height * scale * 0.5f
    return Rect(center.x - hw, center.y - hh, center.x + hw, center.y + hh)
}

private fun lerpRectSafe(a: Rect, b: Rect, t: Float): Rect {
    val l = lerp(a.left, b.left, t)
    val top = lerp(a.top, b.top, t)
    val r = max(l + 1f, lerp(a.right, b.right, t))
    val bot = max(top + 1f, lerp(a.bottom, b.bottom, t))
    return Rect(l, top, r, bot)
}

/** 全屏实时背景毛玻璃遮罩层（固定半径降采样烘焙 + 跟随菜单弹簧时钟 alpha）。 */
@Composable
internal fun ContextMenuBackdropVeil(enabled: Boolean, scrim: Color, tick: () -> ContextMenuMorphTick) {
    val backdrop = if (enabled) {
        LocalGlassSources.current.overlay?.layer ?: LocalMochiBackdrop.current?.layer
    } else {
        null
    }
    val canBlur = enabled &&
        backdrop != null &&
        supportsBlur &&
        MochiGraphics.blur &&
        MochiGraphics.level >= MochiGraphicsLevel.High

    val isDark = MochiTheme.colorScheme.isDark
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val shared = if (canBlur) backdrop.resolveSharedBackdrop() else null
    var redrawEpoch by remember { mutableIntStateOf(0) }

    DisposableEffect(shared) {
        if (shared == null) return@DisposableEffect onDispose {}
        val listener: () -> Unit = { redrawEpoch++ }
        shared.registerRedrawListener(listener)
        onDispose { shared.unregisterRedrawListener(listener) }
    }

    Box(Modifier.fillMaxSize()) {
        if (canBlur) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .onGloballyPositioned { coords = it }
                    .graphicsLayer {
                        redrawEpoch
                        val settled = tick().settled
                        val dst = coords?.takeIf { it.isAttached }
                        val live = backdrop.hasLiveSource(dst)
                        val veilAlpha = if (live) settled.coerceIn(0f, 1f) else 0f
                        alpha = veilAlpha
                        compositingStrategy = if (veilAlpha in 0.001f..0.999f) {
                            CompositingStrategy.Offscreen
                        } else {
                            CompositingStrategy.Auto
                        }
                    }
                    .mochiBackdropBlur(
                        backdrop = backdrop,
                        sigma = ContextMenuBackdropBlurSigma,
                        saturation = 1.28f,
                    ),
            )
        }

        Spacer(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val a = tick().settled.coerceIn(0f, 1f)
                    if (a <= 0.001f) return@drawBehind
                    val dst = coords?.takeIf { it.isAttached }
                    val frosted = canBlur && backdrop.hasLiveSource(dst)
                    if (frosted && !isDark) {
                        // 浅色毛玻璃遮罩使用通透亮白柔雾，避免叠纯黑压灰页面亮度
                        drawRect(Color.White.copy(alpha = 0.24f), alpha = a)
                    } else if (scrim.alpha > 0f) {
                        drawRect(scrim, alpha = a * (if (frosted) FrostedScrimFactor else 1f))
                    }
                },
        )
    }
}

/**
 * 长按预览附件层（如气泡上方的 [ui.feice.mochi.basic.MochiReactionBar]）：
 * 与下方菜单共用同一 [ContextMenuMorphTick] 弹簧曲线，从卡片顶边生长弹出并在收起时同步缩回。
 */
@Composable
internal fun ContextMenuAccessoryStage(
    accessory: @Composable () -> Unit,
    placement: () -> ContextMenuStagePlacement,
    container: Size,
    margin: Float,
    accessoryGapPx: Float,
    align: MochiAlign,
    tick: () -> ContextMenuMorphTick,
    stageFrame: () -> ContextMenuStageFrame,
    stageAlpha: () -> Float,
    onMeasure: (Size) -> Unit,
) {
    val currentOnMeasure by rememberUpdatedState(onMeasure)
    val currentTick by rememberUpdatedState(tick)
    val providedClock = remember { { currentTick() } }
    CompositionLocalProvider(LocalContextMenuMorphClock provides providedClock) {
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val maxW = (container.width - margin * 2f).roundToInt().coerceAtLeast(0)
                    val p = measurable.measure(Constraints(maxWidth = maxW, maxHeight = constraints.maxHeight))
                    currentOnMeasure(Size(p.width.toFloat(), p.height.toFloat()))
                    val target = placement().accessoryTarget
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        p.place(target.left.roundToInt(), target.top.roundToInt())
                    }
                }
                .graphicsLayer {
                    val t = tick()
                    val sp = t.spatial
                    val s = contextStageMenuScale(sp)
                    val stage = placement()
                    val below = stage.accessoryBelow
                    val travel = accessoryGapPx + stage.accessoryTarget.height * 0.42f
                    val card = stageFrame().cardRect
                    val cardTarget = stage.cardTarget
                    // 跟着卡片此刻的位置走，不在终点自己长
                    val dy = (1f - sp) * (if (below) -travel else travel) +
                        (if (below) card.bottom - cardTarget.bottom else card.top - cardTarget.top)
                    val dx = when (align) {
                        MochiAlign.End -> card.right - cardTarget.right
                        MochiAlign.Center -> card.center.x - cardTarget.center.x
                        MochiAlign.Start -> card.left - cardTarget.left
                    }
                    val a = contextStageSatelliteAlpha(t.settled) * stageAlpha()
                    compositingStrategy = if (a < 0.999f) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                    scaleX = s
                    scaleY = s
                    translationX = dx
                    translationY = dy
                    alpha = a
                    val pivotX = when (align) {
                        MochiAlign.End -> 0.86f
                        MochiAlign.Center -> 0.5f
                        MochiAlign.Start -> 0.14f
                    }
                    transformOrigin = TransformOrigin(pivotX, if (below) 0f else 1f)
                }
                .keepOnSecondaryClick(),
        ) {
            accessory()
        }
    }
}

/**
 * 预览卡片柔和外圈阴影：固定 `opaqueInterior = true` 镂空内部，且收敛模糊半径避免侵入相邻菜单或表情胶囊间隙。
 */
@Composable
internal fun ContextMenuPreviewShadow(
    stageFrame: () -> ContextMenuStageFrame,
    style: MochiStyle,
    hasRichPreview: Boolean,
    stageAlpha: () -> Float,
) {
    val dark = style.panelColor.luminance() < 0.5f
    val raisedShadow = MochiTheme.shadows.raised
    Spacer(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val sf = stageFrame()
                val vis = sf.shadowVisibility * stageAlpha()
                if (vis <= 0.001f) return@drawBehind
                val rect = if (!hasRichPreview) sf.cardRect.scaledAroundCenter(sf.liftScale) else sf.cardRect
                if (rect.width <= 2f || rect.height <= 2f) return@drawBehind
                drawMochiShadow(
                    rect = rect,
                    cornerRadius = sf.cardRadiusPx,
                    shadow = raisedShadow.resolve(this, dark, vis),
                    color = style.shadowColor,
                    opaqueInterior = true,
                )
            },
    )
}

/**
 * 长按预览卡片 / 富预览容器形变舞台：
 * - 富预览主体始终在独立的 `maxPreviewSize` 宽松约束下测量自然尺寸，绝不受初始小尺寸 `anchor` 或过渡帧约束压扁；
 * - 外层热区精确对齐 `cardTarget`，支持按住滑入菜单与松手后轻点提交（`onPreviewClick`）。
 */
@Composable
internal fun ContextMenuPreviewStage(
    anchor: Rect,
    placement: ContextMenuStagePlacement,
    stageFrame: () -> ContextMenuStageFrame,
    maxPreviewSize: Size,
    style: MochiStyle,
    buttonPadding: PaddingValues,
    overlayOrigin: Offset,
    isMoving: () -> Boolean,
    controller: MochiController,
    callbacks: MochiCallbacks,
    confirmHaptic: () -> Unit,
    rootActive: Boolean,
    preview: (@Composable () -> Unit)?,
    onPreviewClick: (() -> Unit)?,
    stageAlpha: () -> Float,
    onCommit: () -> Unit,
    onMeasurePreview: (Size) -> Unit,
    buttonContent: @Composable RowScope.() -> Unit,
) {
    val density = LocalDensity.current
    val containerColor = MochiDefaults.solidGroupedContainer()
    val clipShapeCache = remember { PanelClipShapeCache() }
    val fillPathCache = remember { G2PathCache() }
    val currentOnPreviewClick by rememberUpdatedState(onPreviewClick)
    val currentConfirmHaptic by rememberUpdatedState(confirmHaptic)
    val currentOnCommit by rememberUpdatedState(onCommit)
    val currentOnMeasurePreview by rememberUpdatedState(onMeasurePreview)
    val currentTarget by rememberUpdatedState(placement.cardTarget)

    val targetRect = placement.cardTarget
    val hasRichPreview = preview != null
    val pressable = rootActive && onPreviewClick != null

    with(density) {
        val maxPW = maxPreviewSize.width.roundToInt().coerceAtLeast(1)
        val maxPH = maxPreviewSize.height.roundToInt().coerceAtLeast(1)
        val anchorW = anchor.width.roundToInt().coerceAtLeast(1)
        val anchorH = anchor.height.roundToInt().coerceAtLeast(1)

        Box(
            Modifier
                .absoluteOffset { targetRect.topLeft.round() }
                .size(targetRect.width.coerceAtLeast(1f).toDp(), targetRect.height.coerceAtLeast(1f).toDp())
                .secondaryClickAsBlank()
                .then(
                    if (pressable) {
                        Modifier.mochiTrackedPressDeform(
                            scale = ContextMenuCommitPressScale,
                            follow = 2.dp,
                            onMotionChanged = {},
                        )
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (rootActive) {
                        Modifier
                            .pointerInput(controller, onPreviewClick != null) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                    // Android 的 awaitFirstDown 不分左右键，右键只收起菜单，不打开预览
                                    if (currentEvent.isSecondaryClickDown()) return@awaitEachGesture
                                    val slop = viewConfiguration.touchSlop
                                    var moved = false
                                    try {
                                        down.consume()
                                        while (true) {
                                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                                            val c = ev.changes.firstOrNull { it.id == down.id } ?: break
                                            c.consume()
                                            val screenPt = currentTarget.topLeft + overlayOrigin + c.position
                                            controller.touchOnScreen = screenPt
                                            if (!moved && (c.position - down.position).getDistance() > slop) {
                                                moved = true
                                                controller.autoScroll = true
                                            }
                                            if (moved) controller.track(screenPt)
                                            if (!c.pressed) break
                                        }
                                    } finally {
                                        controller.autoScroll = false
                                        controller.pointer = null
                                    }
                                    val h = controller.hover
                                    if (moved && h >= 0) {
                                        callbacks.select(h)
                                    } else if (!moved) {
                                        controller.hover = -1
                                        val commit = currentOnPreviewClick
                                        if (commit != null) {
                                            currentConfirmHaptic()
                                            currentOnCommit()
                                            callbacks.close()
                                            commit()
                                        } else {
                                            callbacks.close()
                                        }
                                    } else {
                                        controller.hover = -1
                                    }
                                }
                            }
                            .then(
                                if (onPreviewClick != null) {
                                    Modifier.semantics {
                                        role = Role.Button
                                        onClick(label = "打开预览") {
                                            val commit = currentOnPreviewClick
                                            if (commit != null) {
                                                currentConfirmHaptic()
                                                currentOnCommit()
                                                callbacks.close()
                                                commit()
                                            }
                                            true
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            )
                    } else {
                        Modifier
                    },
                ),
        ) {
            Layout(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (hasRichPreview) {
                            Modifier
                                .graphicsLayer {
                                    val sf = stageFrame()
                                    val localRect = sf.cardRect.translate(-targetRect.topLeft)
                                    alpha = stageAlpha()
                                    clip = true
                                    shape = clipShapeCache.get(localRect, sf.cardRadiusPx, style.g2Smoothing, fast = isMoving())
                                }
                                .drawBehind {
                                    val sf = stageFrame()
                                    val localRect = sf.cardRect.translate(-targetRect.topLeft)
                                    val path = fillPathCache.get(localRect, sf.cardRadiusPx, style.g2Smoothing)
                                    drawPath(path, containerColor)
                                }
                        } else {
                            Modifier.graphicsLayer { alpha = stageAlpha() }
                        },
                    ),
                content = {
                    if (preview != null) {
                        Box(
                            Modifier.graphicsLayer {
                                val sf = stageFrame()
                                val localRect = sf.cardRect.translate(-targetRect.topLeft)
                                val s = sf.previewScale
                                alpha = sf.previewAlpha
                                compositingStrategy = if (abs(s - 1f) > 0.002f || sf.previewAlpha < 0.999f) {
                                    CompositingStrategy.Offscreen
                                } else {
                                    CompositingStrategy.Auto
                                }
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                scaleX = s
                                scaleY = s
                                translationX = localRect.center.x - size.width * 0.5f
                                translationY = localRect.top
                            },
                        ) {
                            preview()
                        }
                    }

                    Row(
                        Modifier
                            .graphicsLayer {
                                val sf = stageFrame()
                                if (!hasRichPreview) {
                                    val localCenter = sf.cardRect.center - targetRect.topLeft
                                    compositingStrategy = nestedLayerAlphaStrategy
                                    val scale = sf.liftScale * sf.cardRect.width / anchor.width.coerceAtLeast(1f)
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = localCenter.x - anchor.width * 0.5f
                                    translationY = localCenter.y - anchor.height * 0.5f
                                } else {
                                    if (sf.buttonAlpha <= 0.001f) {
                                        alpha = 0f
                                        return@graphicsLayer
                                    }
                                    val localRect = sf.cardRect.translate(-targetRect.topLeft)
                                    val s = (localRect.width / anchor.width.coerceAtLeast(1f)).coerceAtLeast(1e-3f)
                                    alpha = sf.buttonAlpha
                                    compositingStrategy = CompositingStrategy.Offscreen
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    scaleX = s
                                    scaleY = s
                                    translationX = localRect.left
                                    translationY = localRect.top
                                }
                            }
                            .padding(buttonPadding),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompositionLocalProvider(LocalContentColor provides style.onButtonColor) {
                            buttonContent()
                        }
                    }
                },
            ) { measurables, constraints ->
                val previewPlaceable = if (hasRichPreview) {
                    measurables[0].measure(Constraints(minWidth = 0, maxWidth = maxPW, minHeight = 0, maxHeight = maxPH)).also { p ->
                        currentOnMeasurePreview(Size(p.width.toFloat(), p.height.toFloat()))
                    }
                } else {
                    null
                }
                val anchorIdx = if (hasRichPreview) 1 else 0
                val anchorPlaceable = measurables[anchorIdx].measure(Constraints.fixed(anchorW, anchorH))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    previewPlaceable?.place(0, 0)
                    anchorPlaceable.place(0, 0)
                }
            }
        }
    }
}
