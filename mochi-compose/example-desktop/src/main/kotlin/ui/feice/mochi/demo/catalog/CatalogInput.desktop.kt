// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiConcentric
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/**
 * 追踪焦点来源：仅在用户通过键盘（Tab / 方向键等）移动焦点时打开焦点框，
 * 任何鼠标按下或滚轮操作立即切回指针模式，避免点击卡片或从详情页返回后残留选中描边。
 */
internal object DesktopFocusOrigin {
    var keyboardNavigation by mutableStateOf(false)
        private set

    private var installed = false

    fun ensureInstalled() {
        if (installed) return
        installed = true
        installFocusOriginListener()
    }

    fun onNavigationKey() {
        keyboardNavigation = true
    }

    fun onKeyPreview(event: KeyEvent) {
        if (event.type == KeyEventType.KeyDown && isComposeNavigationKey(event)) {
            keyboardNavigation = true
        }
    }

    fun onPointerPress() {
        if (keyboardNavigation) keyboardNavigation = false
    }

    internal fun resetForTest(keyboard: Boolean = false) {
        keyboardNavigation = keyboard
    }

    private fun isComposeNavigationKey(event: KeyEvent): Boolean {
        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return false
        return when (event.key) {
            Key.Tab,
            Key.DirectionUp,
            Key.DirectionDown,
            Key.DirectionLeft,
            Key.DirectionRight,
            Key.PageUp,
            Key.PageDown,
            Key.MoveHome,
            Key.MoveEnd,
            -> true

            else -> false
        }
    }
}

/** 窗口尚未聚焦任何子节点时，根窗口按键回调通过此注册点转发快捷键。 */
internal object DesktopWindowShortcuts {
    private var enabled: Boolean = false
    private var searchAction: (() -> Unit)? = null
    private var backAction: (() -> Boolean)? = null
    private var windowBackDispatcher: (() -> Boolean)? = null

    fun update(isEnabled: Boolean, onSearch: () -> Unit, onBack: () -> Boolean) {
        enabled = isEnabled
        searchAction = onSearch
        backAction = onBack
    }

    fun bindWindowBack(dispatcher: (() -> Boolean)?) {
        windowBackDispatcher = dispatcher
    }

    fun invokeRegisteredBack(): Boolean = if (enabled) backAction?.invoke() == true else false

    fun clear() {
        enabled = false
        searchAction = null
        backAction = null
    }

    fun onPreviewKeyEvent(event: KeyEvent): Boolean {
        DesktopFocusOrigin.onKeyPreview(event)
        if (!enabled) return false
        val action = searchAction ?: return false
        if (isSearchShortcut(event)) {
            action()
            return true
        }
        return false
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        if (!enabled) return false
        if (!isBackShortcut(event)) return false
        return windowBackDispatcher?.invoke() == true || backAction?.invoke() == true
    }
}

private fun isSearchShortcut(event: KeyEvent): Boolean = event.type == KeyEventType.KeyDown &&
    event.key == Key.F &&
    (event.isCtrlPressed || event.isMetaPressed) &&
    !event.isAltPressed &&
    !event.isShiftPressed

private fun isBackShortcut(event: KeyEvent): Boolean = event.type == KeyEventType.KeyDown &&
    event.key == Key.DirectionLeft &&
    event.isAltPressed &&
    !event.isCtrlPressed &&
    !event.isMetaPressed &&
    !event.isShiftPressed

private val FocusRingWidth = 2.dp
private val FocusRingGap = 2.dp

/**
 * 为可点击卡片、栏按钮与列表行补充手形光标，并仅在键盘导航聚焦时绘制与目标形状同心的 G2 连续圆角焦点框。
 * 列表行自身位于裁切分组卡片内时向内同心内缩；独立卡片与栏按钮向外留出等距间隙做同心外环。
 */
@Composable
internal fun Modifier.catalogTarget(shape: Shape? = null, onActivate: (() -> Unit)? = null): Modifier {
    SideEffect { DesktopFocusOrigin.ensureInstalled() }
    var focused by remember { mutableStateOf(false) }
    val showRing = focused && DesktopFocusOrigin.keyboardNavigation
    val insetInside = shape == null && onActivate != null
    return pointerHoverIcon(PointerIcon.Hand)
        .then(PointerOriginResetElement)
        .onFocusChanged { focused = it.isFocused || it.hasFocus }
        .then(
            if (showRing) {
                ConcentricFocusRingElement(
                    color = MochiTheme.colorScheme.primary,
                    targetShape = shape ?: if (insetInside) MochiRoundedRectangle(MochiListDefaults.SectionCorner) else MochiCapsule,
                    strokeWidth = FocusRingWidth,
                    gap = FocusRingGap,
                    inset = insetInside,
                )
            } else {
                Modifier
            },
        )
}

private object PointerOriginResetElement : ModifierNodeElement<PointerOriginResetNode>() {
    override fun create(): PointerOriginResetNode = PointerOriginResetNode()

    override fun update(node: PointerOriginResetNode) = Unit

    override fun hashCode(): Int = 0x51A7F0C

    override fun equals(other: Any?): Boolean = other === this

    override fun InspectorInfo.inspectableProperties() {
        name = "pointerOriginReset"
    }
}

private class PointerOriginResetNode :
    Modifier.Node(),
    PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass == PointerEventPass.Initial &&
            (pointerEvent.type == PointerEventType.Press || pointerEvent.type == PointerEventType.Scroll)
        ) {
            DesktopFocusOrigin.onPointerPress()
        }
    }

    override fun onCancelPointerInput() = Unit
}

internal fun concentricFocusRingRadius(baseRadius: Dp, ringCenterOffset: Dp, inset: Boolean): Dp = if (inset) {
    MochiConcentric.inner(baseRadius, ringCenterOffset)
} else {
    baseRadius + ringCenterOffset
}

private data class ConcentricFocusRingElement(
    val color: Color,
    val targetShape: Shape,
    val strokeWidth: Dp,
    val gap: Dp,
    val inset: Boolean,
) : ModifierNodeElement<ConcentricFocusRingNode>() {
    override fun create(): ConcentricFocusRingNode = ConcentricFocusRingNode(color, targetShape, strokeWidth, gap, inset)

    override fun update(node: ConcentricFocusRingNode) {
        val geomChanged = node.targetShape != targetShape ||
            node.strokeWidth != strokeWidth ||
            node.gap != gap ||
            node.inset != inset
        val colorChanged = node.color != color
        node.color = color
        node.targetShape = targetShape
        node.strokeWidth = strokeWidth
        node.gap = gap
        node.inset = inset
        if (geomChanged) {
            node.invalidateOutline()
            node.invalidateDraw()
        } else if (colorChanged) {
            node.invalidateDraw()
        }
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "concentricFocusRing"
        properties["color"] = color
        properties["targetShape"] = targetShape
        properties["inset"] = inset
    }
}

private class ConcentricFocusRingNode(var color: Color, var targetShape: Shape, var strokeWidth: Dp, var gap: Dp, var inset: Boolean) :
    Modifier.Node(),
    DrawModifierNode {
    private var cachedSize = Size.Unspecified
    private var cachedDirection: LayoutDirection? = null
    private var cachedDensity = -1f
    private var cachedOutline: Outline? = null
    private var cachedStroke: Stroke? = null
    private var cachedStrokePx = -1f
    private var cachedTranslatePx = 0f

    fun invalidateOutline() {
        cachedOutline = null
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        if (color.alpha <= 0f || size.width <= 0f || size.height <= 0f) return
        val strokePx = strokeWidth.toPx().coerceAtLeast(0f)
        if (strokePx <= 0f) return
        val centerOffsetDp = gap + strokeWidth * 0.5f
        val centerOffsetPx = centerOffsetDp.toPx()

        val outline = if (
            cachedOutline != null &&
            cachedSize == size &&
            cachedDirection == layoutDirection &&
            cachedDensity == density
        ) {
            cachedOutline!!
        } else {
            val delta = if (inset) -centerOffsetPx else centerOffsetPx
            val ringW = (size.width + delta * 2f).coerceAtLeast(1f)
            val ringH = (size.height + delta * 2f).coerceAtLeast(1f)
            val ringSize = Size(ringW, ringH)
            val ringShape: Shape = when (val s = targetShape) {
                is CornerBasedShape -> {
                    val baseCornerPx = maxOf(
                        s.topStart.toPx(size, this),
                        s.topEnd.toPx(size, this),
                        s.bottomEnd.toPx(size, this),
                        s.bottomStart.toPx(size, this),
                    )
                    val halfMin = minOf(size.width, size.height) * 0.5f
                    if (halfMin > 0f && baseCornerPx >= halfMin - 0.5f) {
                        MochiCapsule
                    } else {
                        val ringRadiusDp = concentricFocusRingRadius(baseCornerPx.toDp(), centerOffsetDp, inset)
                        MochiRoundedRectangle(ringRadiusDp)
                    }
                }

                else -> s
            }
            ringShape.createOutline(ringSize, layoutDirection, this).also {
                cachedSize = size
                cachedDirection = layoutDirection
                cachedDensity = density
                cachedTranslatePx = -delta
                cachedOutline = it
            }
        }
        val stroke = if (cachedStroke != null && cachedStrokePx == strokePx) {
            cachedStroke!!
        } else {
            Stroke(width = strokePx).also {
                cachedStrokePx = strokePx
                cachedStroke = it
            }
        }
        translate(cachedTranslatePx, cachedTranslatePx) {
            drawOutline(outline, color = color, style = stroke)
        }
    }
}

@Composable
internal fun Modifier.catalogSearchFocus(): Modifier {
    val requester = remember { FocusRequester() }
    LaunchedEffect(requester) { requester.requestFocus() }
    return focusRequester(requester)
}

@Composable
internal fun Modifier.catalogShortcuts(enabled: Boolean, onSearch: () -> Unit, onBack: () -> Boolean): Modifier {
    SideEffect {
        DesktopFocusOrigin.ensureInstalled()
        DesktopWindowShortcuts.update(enabled, onSearch, onBack)
    }
    DisposableEffect(Unit) {
        onDispose { DesktopWindowShortcuts.clear() }
    }
    if (!enabled) return this
    return onPreviewKeyEvent { event ->
        DesktopFocusOrigin.onKeyPreview(event)
        if (isSearchShortcut(event)) {
            onSearch()
            true
        } else {
            false
        }
    }.onKeyEvent { event ->
        if (isBackShortcut(event)) onBack() else false
    }
}
