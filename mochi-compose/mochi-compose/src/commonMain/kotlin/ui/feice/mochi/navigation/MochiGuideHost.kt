// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.roundToInt
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiTipCard
import ui.feice.mochi.basic.popoverPlacement
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.BackHandler

/**
 * 新手引导：突出显示页面里的一个控件，并在旁边显示说明。用 [mochiGuideAnchor] 标记要介绍的控件。
 * 只需要指向一个按钮的简单提示用 `MochiTipPopover`。
 *
 * 被介绍的控件仍然可以操作，操作完成后由调用方切换到下一步。控件滚出屏幕时，引导会暂时隐藏。
 * 是否开始引导、是否看过，都由调用方保存。
 *
 * @param step 当前步骤。传 `null` 时不显示引导。
 * @param onDismiss 用户点击遮罩、关闭提示或返回时调用，在这里把 [step] 设为 `null`。
 * @param tipWidth 说明的宽度，屏幕较窄时自动缩小。
 * @param scrim 目标以外区域的遮罩颜色。
 * @param content 页面内容。
 */
@Composable
public fun MochiGuideHost(
    step: MochiGuideStep?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    tipWidth: Dp = MochiGuideDefaults.TipWidth,
    scrim: Color = MochiGuideDefaults.scrim(),
    content: @Composable BoxScope.() -> Unit,
) {
    require(tipWidth.value.isFinite() && tipWidth > 0.dp) { "Guide tip width must be positive and finite" }
    val anchors = remember { GuideAnchors() }
    Box(modifier) {
        CompositionLocalProvider(LocalGuideAnchors provides anchors) { content() }
        BackHandler(enabled = step != null, onBack = onDismiss)
        GuideLayer(step, anchors, onDismiss, tipWidth, scrim, Modifier.matchParentSize())
    }
}

private data class PlacedGuide(val step: MochiGuideStep, val bounds: Rect)

@Composable
private fun GuideLayer(
    step: MochiGuideStep?,
    anchors: GuideAnchors,
    onDismiss: () -> Unit,
    tipWidth: Dp,
    scrim: Color,
    modifier: Modifier = Modifier,
) {
    var viewport by remember { mutableStateOf(Rect.Zero) }
    val target = step?.let { anchors.bounds(it.anchorKey) }
    val bounds = target?.intersect(viewport)?.takeUnless { it.isEmpty }?.translate(-viewport.topLeft)
    val active = if (step != null && bounds != null) PlacedGuide(step, bounds) else null
    var previous by remember { mutableStateOf<PlacedGuide?>(null) }
    val reduce = mochiReduceMotion()
    val opacity = animateFloatAsState(
        if (active != null) 1f else 0f,
        if (reduce) {
            snap()
        } else if (active != null) {
            MochiMotionTokens.Fade
        } else {
            MochiMotionTokens.FadeOut
        },
        label = "guideOpacity",
    )
    val currentDismiss by rememberUpdatedState(onDismiss)
    if (active != null) SideEffect { previous = active }
    // 等待下一步时不要继续显示旧提示，也不拦阻列表滚动。仅主动结束时保留淡出的画面。
    val shown = active ?: previous?.takeIf { step == null && opacity.value > 0f && !reduce }
    Box(
        modifier.windowInsetsPadding(WindowInsets.safeDrawing).onGloballyPositioned {
            viewport = Rect(it.positionInWindow(), it.size.toSize())
        },
    ) {
        if (shown == null) return@Box
        val frame = guideFrame(shown.bounds, reduce)
        val shape = MochiTheme.shapes.medium
        Layout(
            modifier = Modifier.matchParentSize().drawWithCache {
                val hole = frame.inflate(4.dp.toPx())
                val path = Path().apply {
                    addOutline(shape.createOutline(hole.size, layoutDirection, this@drawWithCache))
                    translate(hole.topLeft)
                }
                onDrawBehind {
                    clipPath(path, ClipOp.Difference) { drawRect(scrim, alpha = opacity.value) }
                }
            },
            content = {
                // 只在目标的四周拦截，目标本身仍处理点击、长按和拖动。
                if (active != null) {
                    repeat(4) {
                        Spacer(Modifier.pointerInput(Unit) { detectTapGestures { currentDismiss() } })
                    }
                }
                MochiBlurCrossfade(
                    shown.step,
                    modifier = Modifier.graphicsLayer { alpha = opacity.value }
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) { tip ->
                    val overscroll = rememberMochiOverscrollEffect()
                    MochiTipCard(
                        title = tip.title,
                        message = tip.message,
                        visible = true,
                        onDismiss = { if (active?.step == tip) currentDismiss() },
                        modifier = Modifier.mochiContainedScroll(overscroll)
                            .verticalScroll(rememberScrollState(), overscrollEffect = overscroll)
                            .pointerInput(Unit) { detectTapGestures {} },
                    )
                }
            },
        ) { children, constraints ->
            val width = constraints.maxWidth
            val height = constraints.maxHeight
            val container = Size(width.toFloat(), height.toFloat())
            val margin = MochiDefaults.PageHorizontalPadding.toPx()
            val gap = MochiGuideDefaults.Gap.toPx()
            val minHeight = 44.dp.toPx()
            fun placement(h: Float) = popoverPlacement(
                anchor = frame,
                container = container,
                width = tipWidth.toPx(),
                contentHeight = h,
                gap = gap,
                margin = margin,
                safeTop = 0f,
                safeBottom = 0f,
                cover = false,
                align = MochiAlign.Center,
                minHeight = minHeight,
            ).rect
            val room = placement(container.height)
            val w = room.width.roundToInt().coerceAtLeast(1)
            val tip = children.last().measure(
                Constraints(minWidth = w, maxWidth = w, maxHeight = room.height.roundToInt().coerceAtLeast(1)),
            )
            val panel = placement(tip.height.toFloat())
            val hit = shown.bounds
            val left = hit.left.roundToInt().coerceIn(0, width)
            val right = hit.right.roundToInt().coerceIn(left, width)
            val top = hit.top.roundToInt().coerceIn(0, height)
            val bottom = hit.bottom.roundToInt().coerceIn(top, height)
            val blockers = if (active == null) {
                null
            } else {
                listOf(
                    children[0].measure(Constraints.fixed(width, top)),
                    children[1].measure(Constraints.fixed(width, height - bottom)),
                    children[2].measure(Constraints.fixed(left, bottom - top)),
                    children[3].measure(Constraints.fixed(width - right, bottom - top)),
                )
            }
            layout(width, height) {
                if (blockers != null) {
                    blockers[0].place(0, 0)
                    blockers[1].place(0, bottom)
                    blockers[2].place(0, top)
                    blockers[3].place(right, top)
                }
                tip.place(panel.left.roundToInt(), panel.top.roundToInt())
            }
        }
    }
}

@Composable
private fun guideFrame(target: Rect, reduce: Boolean): Rect {
    val motion = if (reduce) snap<Float>() else MochiMotionTokens.Settle
    val left by animateFloatAsState(target.left, motion, label = "guideLeft")
    val top by animateFloatAsState(target.top, motion, label = "guideTop")
    val width by animateFloatAsState(target.width, motion, label = "guideWidth")
    val height by animateFloatAsState(target.height, motion, label = "guideHeight")
    return Rect(left, top, left + width.coerceAtLeast(1f), top + height.coerceAtLeast(1f))
}
