// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.shape

import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusEventModifierNode
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.KeyInputModifierNode
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.TraversableNode
import androidx.compose.ui.node.TraversableNode.Companion.TraverseDescendantsAction
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.traverseDescendants
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.theme.LocalMochiColorScheme
import ui.feice.mochi.theme.MochiTheme

/** 键盘焦点指示环的默认线宽与颜色。 */
public object MochiFocusRingDefaults {
    /** 键盘焦点框的默认粗细。 */
    public val Width: Dp = 2.dp

    /** 键盘焦点框的默认颜色。 */
    @Composable
    @ReadOnlyComposable
    public fun color(): Color = MochiTheme.colorScheme.primary
}

/**
 * 用键盘选中控件时，在周围显示焦点框。鼠标点击和触摸时不显示。
 * 库里的控件已经带有，用于自己制作的可点击内容。
 *
 * @param shape 控件的形状。
 * @param width 焦点框的粗细。
 * @param inset 向内缩进多少。负数表示画在控件外面。
 * @param color 焦点框的颜色。不指定时跟随主题。
 */
public fun Modifier.mochiFocusRing(
    shape: Shape = MochiCapsule,
    width: Dp = MochiFocusRingDefaults.Width,
    inset: Dp = 0.dp,
    color: Color = Color.Unspecified,
): Modifier = this then FocusRingElement(shape = shape, width = width, inset = inset, color = color, outlineBuilder = null)

internal typealias FocusOutlineBuilder = ContentDrawScope.(strokePx: Float, insetPx: Float) -> Pair<Offset, Outline>?

internal fun Modifier.mochiFocusRing(
    width: Dp = MochiFocusRingDefaults.Width,
    inset: Dp = 0.dp,
    color: Color = Color.Unspecified,
    outlineBuilder: FocusOutlineBuilder,
): Modifier = this then FocusRingElement(shape = null, width = width, inset = inset, color = color, outlineBuilder = outlineBuilder)

/** 缩略预览容器内标记只读展示，避免预览子树抢占键盘 Tab 焦点。 */
internal val LocalMochiPreviewOnly = staticCompositionLocalOf { false }

private const val FocusRingTraverseKey = "ui.feice.mochi.shape.FocusRing"

private data class FocusRingElement(
    val shape: Shape?,
    val width: Dp,
    val inset: Dp,
    val color: Color,
    val outlineBuilder: FocusOutlineBuilder?,
) : ModifierNodeElement<FocusRingNode>() {
    override fun create(): FocusRingNode = FocusRingNode(shape, width, inset, color, outlineBuilder)

    override fun update(node: FocusRingNode) {
        val geomChanged = node.shape != shape || node.width != width || node.inset != inset || node.outlineBuilder !== outlineBuilder
        val colorChanged = node.color != color
        node.shape = shape
        node.width = width
        node.inset = inset
        node.color = color
        node.outlineBuilder = outlineBuilder
        if (geomChanged) {
            node.invalidateOutline()
            if (node.keyboardFocused) node.invalidateDraw()
        } else if (colorChanged && node.keyboardFocused) {
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiFocusRing"
        properties["shape"] = shape
        properties["width"] = width
        properties["inset"] = inset
        properties["color"] = color
    }
}

private class FocusRingNode(var shape: Shape?, var width: Dp, var inset: Dp, var color: Color, var outlineBuilder: FocusOutlineBuilder?) :
    Modifier.Node(),
    DrawModifierNode,
    FocusEventModifierNode,
    PointerInputModifierNode,
    KeyInputModifierNode,
    CompositionLocalConsumerModifierNode,
    TraversableNode {

    override val traverseKey: Any get() = FocusRingTraverseKey

    var isFocused: Boolean = false
        private set
    var keyboardFocused: Boolean = false
        private set

    private var suppressedByPointer: Boolean = false
    private var clearSuppressionJob: Job? = null

    private var cachedSize = Size.Unspecified
    private var cachedLayoutDirection: LayoutDirection? = null
    private var cachedDensity = -1f
    private var cachedFontScale = -1f
    private var cachedWidth = Dp.Unspecified
    private var cachedInset = Dp.Unspecified
    private var cachedShape: Shape? = null
    private var cachedOutline: Outline? = null
    private var cachedOffset: Offset = Offset.Zero
    private var cachedStroke: Stroke? = null
    private var cachedStrokePx = -1f

    private val windowPointerListener: () -> Unit = {
        if (isAttached && keyboardFocused) {
            keyboardFocused = false
            invalidateDraw()
        }
    }

    override fun onAttach() {
        MochiFocusModality.register(windowPointerListener)
    }

    override fun onDetach() {
        MochiFocusModality.unregister(windowPointerListener)
        clearSuppressionJob?.cancel()
        clearSuppressionJob = null
        isFocused = false
        keyboardFocused = false
        suppressedByPointer = false
    }

    fun invalidateOutline() {
        cachedOutline = null
    }

    override fun sharePointerInputWithSiblings(): Boolean = true

    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        val anyPressed = pointerEvent.type == PointerEventType.Press || pointerEvent.changes.any { it.pressed }
        if (pass == PointerEventPass.Initial && anyPressed) {
            if (pointerEvent.type == PointerEventType.Press) {
                MochiFocusModality.notifyWindowPointerPress()
            }
            clearSuppressionJob?.cancel()
            clearSuppressionJob = null
            suppressedByPointer = true
            if (keyboardFocused) {
                keyboardFocused = false
                invalidateDraw()
            }
        } else if (pass == PointerEventPass.Final && !anyPressed && suppressedByPointer && !isFocused) {
            clearSuppressionJob?.cancel()
            clearSuppressionJob = coroutineScope.launch {
                withFrameNanos { }
                if (!isFocused) {
                    suppressedByPointer = false
                }
            }
        }
    }

    override fun onCancelPointerInput() {
        if (!isFocused) {
            suppressedByPointer = false
        }
    }

    override fun onFocusEvent(focusState: FocusState) {
        val nowFocused = focusState.isFocused
        if (!nowFocused) {
            isFocused = false
            suppressedByPointer = false
            clearSuppressionJob?.cancel()
            clearSuppressionJob = null
            if (keyboardFocused) {
                keyboardFocused = false
                invalidateDraw()
            }
            return
        }
        if (!isFocused) {
            isFocused = true
            val inKeyboardMode = currentValueOf(LocalInputModeManager).inputMode == InputMode.Keyboard
            val shouldShow = inKeyboardMode && !suppressedByPointer
            if (keyboardFocused != shouldShow) {
                keyboardFocused = shouldShow
                invalidateDraw()
            }
        }
    }

    override fun onPreKeyEvent(event: KeyEvent): Boolean {
        if (event.type == KeyEventType.KeyDown && isNavigationKey(event.key)) {
            suppressedByPointer = false
            if (isFocused && !keyboardFocused) {
                keyboardFocused = true
                invalidateDraw()
            }
        }
        return false
    }

    override fun onKeyEvent(event: KeyEvent): Boolean = false

    override fun ContentDrawScope.draw() {
        drawContent()
        if (!keyboardFocused) return
        if (hasFocusedInnerRing()) return

        val resolvedColor = if (color != Color.Unspecified) color else currentValueOf(LocalMochiColorScheme).primary
        if (resolvedColor.alpha <= 0f) return
        val w = width.toPx().coerceAtLeast(0f)
        if (w <= 0f) return
        val insetPx = inset.toPx()

        val stroke = if (cachedStroke != null && cachedStrokePx == w) {
            cachedStroke!!
        } else {
            Stroke(w).also {
                cachedStrokePx = w
                cachedStroke = it
            }
        }

        val customBuilder = outlineBuilder
        if (customBuilder != null) {
            val pair = customBuilder(w, insetPx) ?: return
            translate(pair.first.x, pair.first.y) {
                drawOutline(pair.second, resolvedColor, style = stroke)
            }
            return
        }

        val targetShape = shape ?: MochiCapsule
        val outline: Outline
        val offset: Offset
        if (
            cachedOutline != null &&
            cachedSize == size &&
            cachedLayoutDirection == layoutDirection &&
            cachedDensity == density &&
            cachedFontScale == fontScale &&
            cachedWidth == width &&
            cachedInset == inset &&
            cachedShape == targetShape
        ) {
            outline = cachedOutline!!
            offset = cachedOffset
        } else {
            val delta = insetPx + w / 2f
            val innerW = (size.width - 2f * delta).coerceAtLeast(0f)
            val innerH = (size.height - 2f * delta).coerceAtLeast(0f)
            if (innerW <= 0f || innerH <= 0f) return
            val innerSize = Size(innerW, innerH)
            outline = createConcentricFocusOutline(targetShape, size, innerSize, delta, layoutDirection, this)
            offset = Offset(delta, delta)
            cachedSize = size
            cachedLayoutDirection = layoutDirection
            cachedDensity = density
            cachedFontScale = fontScale
            cachedWidth = width
            cachedInset = inset
            cachedShape = targetShape
            cachedOutline = outline
            cachedOffset = offset
        }
        translate(offset.x, offset.y) {
            drawOutline(outline, resolvedColor, style = stroke)
        }
    }

    private fun hasFocusedInnerRing(): Boolean {
        var found = false
        traverseDescendants(FocusRingTraverseKey) { descendant ->
            val ring = descendant as? FocusRingNode
            if (ring != null && ring.isFocused) {
                found = true
                TraverseDescendantsAction.CancelTraversal
            } else {
                TraverseDescendantsAction.ContinueTraversal
            }
        }
        return found
    }
}

internal fun createConcentricFocusOutline(
    shape: Shape,
    outerSize: Size,
    innerSize: Size,
    deltaPx: Float,
    layoutDirection: LayoutDirection,
    density: androidx.compose.ui.unit.Density,
): Outline {
    if (shape === MochiCapsule) {
        return MochiContinuity.createCapsuleOutline(innerSize)
    }
    if (shape is CornerBasedShape) {
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val outerTs = shape.topStart.toPx(outerSize, density)
        val outerTe = shape.topEnd.toPx(outerSize, density)
        val outerBe = shape.bottomEnd.toPx(outerSize, density)
        val outerBs = shape.bottomStart.toPx(outerSize, density)
        val outerTl = if (isRtl) outerTe else outerTs
        val outerTr = if (isRtl) outerTs else outerTe
        val outerBr = if (isRtl) outerBs else outerBe
        val outerBl = if (isRtl) outerBe else outerBs
        val minFloor = with(density) { 2.dp.toPx() }
        val tl = concentricCornerPx(outerTl, deltaPx, minFloor)
        val tr = concentricCornerPx(outerTr, deltaPx, minFloor)
        val br = concentricCornerPx(outerBr, deltaPx, minFloor)
        val bl = concentricCornerPx(outerBl, deltaPx, minFloor)
        return MochiContinuity.createRoundedRectangleOutline(innerSize, tl, tr, br, bl)
    }
    return shape.createOutline(innerSize, layoutDirection, density)
}

private fun concentricCornerPx(outerPx: Float, deltaPx: Float, minPositiveFloorPx: Float): Float {
    if (outerPx <= 0f) {
        return if (deltaPx < 0f) -deltaPx else 0f
    }
    if (deltaPx <= 0f) {
        return outerPx - deltaPx
    }
    return (outerPx - deltaPx).coerceAtLeast(min(outerPx, minPositiveFloorPx))
}

private fun isNavigationKey(key: Key): Boolean = key == Key.Tab ||
    key == Key.DirectionUp ||
    key == Key.DirectionDown ||
    key == Key.DirectionLeft ||
    key == Key.DirectionRight ||
    key == Key.MoveHome ||
    key == Key.MoveEnd ||
    key == Key.PageUp ||
    key == Key.PageDown

/**
 * 为自定义手势控件补充键盘聚焦与回车/空格激活：在按下时通知 [onPressChange] 点亮按压态，松开时触发 [onActivate]，
 * 中途失焦则取消待触发动作并复位按压态。禁用时不注册焦点目标。
 */
internal fun Modifier.mochiKeyboardActivation(
    enabled: Boolean,
    onPressChange: ((Boolean) -> Unit)? = null,
    onActivate: () -> Unit,
): Modifier {
    if (!enabled) return this
    return this
        .then(KeyboardActivationElement(onPressChange, onActivate))
        .focusable(true)
}

private data class KeyboardActivationElement(val onPressChange: ((Boolean) -> Unit)?, val onActivate: () -> Unit) :
    ModifierNodeElement<KeyboardActivationNode>() {
    override fun create(): KeyboardActivationNode = KeyboardActivationNode(onPressChange, onActivate)

    override fun update(node: KeyboardActivationNode) {
        node.onPressChange = onPressChange
        node.onActivate = onActivate
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "mochiKeyboardActivation"
    }
}

private class KeyboardActivationNode(var onPressChange: ((Boolean) -> Unit)?, var onActivate: () -> Unit) :
    Modifier.Node(),
    KeyInputModifierNode,
    FocusEventModifierNode {

    private var activeKey: Key? = null

    override fun onFocusEvent(focusState: FocusState) {
        if (!focusState.isFocused && activeKey != null) {
            activeKey = null
            onPressChange?.invoke(false)
        }
    }

    override fun onDetach() {
        if (activeKey != null) {
            activeKey = null
            onPressChange?.invoke(false)
        }
    }

    override fun onPreKeyEvent(event: KeyEvent): Boolean = false

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val k = event.key
        val isActivation = k == Key.Enter || k == Key.NumPadEnter || k == Key.Spacebar || k == Key.DirectionCenter
        if (!isActivation || event.isCtrlPressed || event.isAltPressed || event.isMetaPressed) {
            return false
        }
        return when (event.type) {
            KeyEventType.KeyDown -> {
                if (activeKey == null) {
                    activeKey = k
                    onPressChange?.invoke(true)
                }
                true
            }

            KeyEventType.KeyUp -> {
                if (activeKey == k) {
                    activeKey = null
                    onPressChange?.invoke(false)
                    onActivate()
                    true
                } else {
                    false
                }
            }

            else -> false
        }
    }
}
