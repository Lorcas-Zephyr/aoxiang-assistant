// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glow

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.unit.IntSize
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.isReduceMotion
import ui.feice.mochi.gesture.TapPulseMillis
import ui.feice.mochi.shape.MochiFocusModality
import ui.feice.mochi.theme.MochiControlDefaults

/**
 * 创建按压反馈，传给 `clickable`、`toggleable` 或 `selectable` 的 `indication`。按下、悬停和键盘聚焦时都会显示。
 * 底色要写在点击修饰符前面。希望亮光跟着手指移动时用 [mochiPressGlow]。
 *
 * @param shape 反馈的形状，应与元素的形状相同。
 * @param overlay 按下、悬停和聚焦时叠加的颜色。
 * @param glow 按下位置亮光的颜色。
 */
@Composable
public fun mochiPressIndication(
    shape: Shape = RectangleShape,
    overlay: Color = MochiControlDefaults.colors().pressedOverlay,
    glow: Color = MochiGlowDefaults.spec().color,
): IndicationNodeFactory = remember(shape, overlay, glow) { PressIndication(shape, overlay, glow) }

private data class PressIndication(val shape: Shape, val overlay: Color, val glow: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource, this)
}

private class PressNode(private val source: InteractionSource, private val indication: PressIndication) :
    Modifier.Node(),
    DrawModifierNode,
    PointerInputModifierNode,
    CompositionLocalConsumerModifierNode {
    private var intensity = Animatable(0f)
    private var position by mutableStateOf(Offset.Unspecified)
    private var focused by mutableStateOf(false)
    private var hovered by mutableStateOf(false)
    private var pointerSuppressedFocus = false
    private var clearPointerJob: Job? = null

    override fun sharePointerInputWithSiblings(): Boolean = true

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        val anyPressed = pointerEvent.type == PointerEventType.Press || pointerEvent.changes.any { it.pressed }
        if (pass == PointerEventPass.Initial && anyPressed) {
            if (pointerEvent.type == PointerEventType.Press) {
                MochiFocusModality.notifyWindowPointerPress()
            }
            clearPointerJob?.cancel()
            clearPointerJob = null
            pointerSuppressedFocus = true
            if (focused) focused = false
        } else if (pass == PointerEventPass.Final && !anyPressed && pointerSuppressedFocus) {
            clearPointerJob?.cancel()
            clearPointerJob = coroutineScope.launch {
                withFrameNanos { }
                pointerSuppressedFocus = false
            }
        }
    }

    override fun onCancelPointerInput() {
        pointerSuppressedFocus = false
    }

    override fun onAttach() {
        // clickable 已经处理了滚动容器的延迟。这里只补足快速轻点的显示时间。
        coroutineScope.launch(start = CoroutineStart.UNDISPATCHED) {
            val presses = mutableListOf<PressInteraction.Press>()
            var started = TimeSource.Monotonic.markNow()
            var animation: Job? = null
            source.interactions.collect { event ->
                when (event) {
                    is PressInteraction.Press -> {
                        pointerSuppressedFocus = true
                        if (focused) focused = false
                        presses.add(event)
                        position = event.pressPosition
                        started = TimeSource.Monotonic.markNow()
                        animation?.cancel()
                        animation = launch {
                            if (isReduceMotion()) intensity.snapTo(1f) else intensity.animateTo(1f, MochiMotionTokens.Fade)
                        }
                    }

                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        val released = if (event is PressInteraction.Release) event.press else (event as PressInteraction.Cancel).press
                        if (!presses.remove(released)) return@collect
                        if (presses.isNotEmpty()) {
                            position = presses.last().pressPosition
                            return@collect
                        }
                        clearPointerJob?.cancel()
                        clearPointerJob = launch {
                            withFrameNanos { }
                            pointerSuppressedFocus = false
                        }
                        val previous = animation
                        val hold = if (event is PressInteraction.Release) TapPulseMillis - started.elapsedNow().inWholeMilliseconds else 0L
                        animation = launch {
                            if (hold > 0L) delay(hold)
                            previous?.cancel()
                            if (isReduceMotion()) intensity.snapTo(0f) else intensity.animateTo(0f, MochiMotionTokens.FadeOut)
                        }
                    }

                    is FocusInteraction.Focus -> if (!pointerSuppressedFocus) focused = true

                    is FocusInteraction.Unfocus -> {
                        focused = false
                        pointerSuppressedFocus = false
                    }

                    is HoverInteraction.Enter -> hovered = true

                    is HoverInteraction.Exit -> hovered = false
                }
            }
        }
    }

    override fun onDetach() {
        clearPointerJob?.cancel()
        clearPointerJob = null
        pointerSuppressedFocus = false
        intensity = Animatable(0f)
        position = Offset.Unspecified
        focused = false
        hovered = false
    }

    override fun ContentDrawScope.draw() {
        val press = intensity.value
        val strength = maxOf(
            press,
            if (focused) {
                1f
            } else if (hovered) {
                0.5f
            } else {
                0f
            },
        )
        if (strength > 0f) {
            val outline = indication.shape.createOutline(size, layoutDirection, this)
            drawOutline(outline, indication.overlay, alpha = strength)
            if (press > 0f) {
                val center = if (position.isSpecified) position else size.center
                val radius = MochiGlowDefaults.radius(size, this) * (0.35f + 0.65f * press)
                drawGlowBody(outline, indication.glow, indication.glow.alpha * press, center, radius)
            }
        }
        drawContent()
    }
}
