// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // 桌面窗口内部共享悬停提示热切换计时器

package ui.feice.mochi.window

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.kyant.backdrop.Backdrop
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiTooltipDefaults
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.MotionKeyedBackdrop
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.motionKey
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme

/**
 * 桌面悬浮提示气泡相对于锚点控件的弹出位置偏好。
 */
public enum class MochiWindowTooltipPlacement {
    /** 自动选择，优先显示在下方。 */
    Auto,

    /** 优先显示在下方，放不下时显示在上方。 */
    Below,

    /** 优先显示在上方，放不下时显示在下方。 */
    Above,
}

/**
 * [MochiWindowTooltip] 的默认计时参数与几何尺寸。
 */
public object MochiWindowTooltipDefaults {
    /** 首次悬停静止触发提示的延迟（毫秒）。 */
    public const val DelayMillis: Long = 420L

    /** 离开前一个提示后保持「热切换」的时间窗口（毫秒）。 */
    public const val WarmSwitchWindowMillis: Long = 600L

    /** 热切换窗口内移入相邻按钮时的快速响应延迟（毫秒）。 */
    public const val WarmDelayMillis: Long = 80L

    /** 提示气泡连续圆角半径。 */
    public val CornerRadius: Dp = 10.dp

    /** 提示气泡与锚点边缘的间距。 */
    public val Gap: Dp = MochiTooltipDefaults.Gap

    /** 提示气泡距离窗口四边的最小安全边距。 */
    public val WindowMargin: Dp = MochiTooltipDefaults.WindowMargin

    /** 提示气泡最大宽度。 */
    public val MaxWidth: Dp = MochiTooltipDefaults.MaxWidth
}

internal const val DesktopTooltipDelayMs: Long = MochiWindowTooltipDefaults.DelayMillis

@Stable
internal class DesktopTooltipCoordinator {
    var lastShownExitTimeMs by mutableLongStateOf(0L)
    var explicitHoverCount by mutableIntStateOf(0)

    fun nextDelayMs(baseDelayMillis: Long = MochiWindowTooltipDefaults.DelayMillis): Long {
        val now = System.currentTimeMillis()
        return if (now - lastShownExitTimeMs <= MochiWindowTooltipDefaults.WarmSwitchWindowMillis) {
            minOf(baseDelayMillis, MochiWindowTooltipDefaults.WarmDelayMillis)
        } else {
            baseDelayMillis
        }
    }
}

internal val LocalDesktopTooltipCoordinator = androidx.compose.runtime.staticCompositionLocalOf {
    DesktopTooltipCoordinator()
}

private class TooltipPopupFace(private val source: Backdrop) :
    Backdrop by source,
    MotionKeyedBackdrop {
    override fun motionKey(coordinates: LayoutCoordinates, out: MutableList<Any>): Boolean = source.motionKey(coordinates, out)
}

/**
 * 鼠标悬停时显示的说明，用于桌面端只有图标的按钮。按下按钮后会立即消失。
 * 同时支持手机长按时，用 [ui.feice.mochi.basic.MochiTooltip]。
 *
 * @param text 说明文字。
 * @param enabled 是否显示说明。
 * @param delayMillis 悬停多久后显示，单位为毫秒。在相邻按钮之间移动时会更快。
 * @param placement 显示在按钮的哪一侧。
 * @param content 被说明的控件。
 */
@Composable
public fun MochiWindowTooltip(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    delayMillis: Long = MochiWindowTooltipDefaults.DelayMillis,
    placement: MochiWindowTooltipPlacement = MochiWindowTooltipPlacement.Auto,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    var childPressedRevision by remember { mutableLongStateOf(0L) }
    MochiWindowTooltipImpl(
        text = text,
        interactionSource = interactionSource,
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                childPressedRevision++
            }
        },
        enabled = enabled,
        delayMillis = delayMillis,
        placement = placement,
        externalCancelKey = childPressedRevision,
    ) {
        content()
    }
}

/**
 * 与按钮共用悬停状态的版本，适合自己需要读取悬停或按下状态的按钮。
 *
 * @param text 说明文字。
 * @param interactionSource 与按钮共用的交互状态。
 * @param enabled 是否显示说明。
 * @param delayMillis 悬停多久后显示，单位为毫秒。
 * @param placement 显示在按钮的哪一侧。
 * @param content 被说明的控件，把参数传给它的 `interactionSource`。
 */
@Composable
public fun MochiWindowTooltip(
    text: String,
    interactionSource: MutableInteractionSource,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    delayMillis: Long = MochiWindowTooltipDefaults.DelayMillis,
    placement: MochiWindowTooltipPlacement = MochiWindowTooltipPlacement.Auto,
    content: @Composable (MutableInteractionSource) -> Unit,
) {
    MochiWindowTooltipImpl(
        text = text,
        interactionSource = interactionSource,
        modifier = modifier,
        enabled = enabled,
        delayMillis = delayMillis,
        placement = placement,
        externalCancelKey = 0L,
        content = content,
    )
}

@Composable
internal fun MochiWindowControlTooltip(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable (MutableInteractionSource) -> Unit,
) {
    MochiWindowTooltip(
        text = text,
        interactionSource = interactionSource,
        modifier = modifier,
        enabled = enabled,
        content = content,
    )
}

@Composable
private fun MochiWindowTooltipImpl(
    text: String,
    interactionSource: MutableInteractionSource,
    enabled: Boolean,
    delayMillis: Long,
    placement: MochiWindowTooltipPlacement,
    externalCancelKey: Long,
    modifier: Modifier = Modifier,
    content: @Composable (MutableInteractionSource) -> Unit,
) {
    val coordinator = LocalDesktopTooltipCoordinator.current
    val hovered by interactionSource.collectIsHoveredAsState()
    val pressed by interactionSource.collectIsPressedAsState()
    var anchorRect by remember { mutableStateOf(IntRect.Zero) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(externalCancelKey) {
        if (externalCancelKey > 0L && visible) {
            coordinator.lastShownExitTimeMs = System.currentTimeMillis()
            visible = false
        }
    }

    LaunchedEffect(hovered, pressed, enabled, text, delayMillis, externalCancelKey) {
        if (hovered && !pressed && enabled && text.isNotBlank()) {
            val cancelAtStart = externalCancelKey
            coordinator.explicitHoverCount++
            try {
                delay(coordinator.nextDelayMs(delayMillis.coerceAtLeast(0L)))
                if (externalCancelKey == cancelAtStart) {
                    visible = true
                }
            } finally {
                coordinator.explicitHoverCount = (coordinator.explicitHoverCount - 1).coerceAtLeast(0)
                if (visible) {
                    coordinator.lastShownExitTimeMs = System.currentTimeMillis()
                }
            }
        } else {
            if (visible) {
                coordinator.lastShownExitTimeMs = System.currentTimeMillis()
            }
            visible = false
        }
    }

    Box(
        modifier
            .onGloballyPositioned { coords ->
                if (coords.isAttached) {
                    val pos = coords.positionInWindow()
                    val x = pos.x.roundToInt()
                    val y = pos.y.roundToInt()
                    anchorRect = IntRect(x, y, x + coords.size.width, y + coords.size.height)
                }
            }
            .hoverable(interactionSource),
    ) {
        content(interactionSource)
        if (visible && text.isNotBlank() && anchorRect.width > 0) {
            DesktopTooltipBubblePopup(
                text = text,
                targetBounds = anchorRect,
                placement = placement,
            )
        }
    }
}

private val MaxAutoIconButtonSize = 84.dp

/**
 * 桌面根级纯图标按钮悬停提示宿主：不拦截任何指针事件，指针静止满延时后自动查找当前悬停位置的纯图标按钮
 * （含无障碍 `contentDescription` 且不含可见 `Text` 的紧凑可点击节点），弹出与 [MochiWindowTooltip] 一致的材质提示气泡。
 */
@Composable
internal fun MochiDesktopIconTooltipHost(window: ComposeWindow?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val coordinator = remember { DesktopTooltipCoordinator() }
    val density = LocalDensity.current
    val maxBtnPx = with(density) { MaxAutoIconButtonSize.toPx() }
    val tracker = remember { AutoTooltipPointerTracker() }

    var activeTooltip by remember { mutableStateOf<Pair<String, IntRect>?>(null) }

    LaunchedEffect(window, tracker.moveRevision, tracker.pointerInside, tracker.suppressRevision, coordinator.explicitHoverCount) {
        if (window == null || !tracker.pointerInside || coordinator.explicitHoverCount > 0) {
            activeTooltip = null
            return@LaunchedEffect
        }
        val pos = tracker.lastPosition
        val current = activeTooltip
        if (current != null && current.second.contains(IntOffset(pos.x.roundToInt(), pos.y.roundToInt()))) {
            return@LaunchedEffect
        }
        activeTooltip = null
        val revAtStart = tracker.suppressRevision
        delay(coordinator.nextDelayMs())
        if (!tracker.pointerInside || tracker.suppressRevision != revAtStart || coordinator.explicitHoverCount > 0) {
            return@LaunchedEffect
        }
        val hit = findHoveredIconButtonTooltip(window, tracker.lastPosition, maxBtnPx)
        activeTooltip = hit
        if (hit != null) {
            coordinator.lastShownExitTimeMs = System.currentTimeMillis()
        }
    }

    androidx.compose.runtime.CompositionLocalProvider(LocalDesktopTooltipCoordinator provides coordinator) {
        Box(modifier.then(AutoTooltipPointerElement(tracker))) {
            content()
            val tip = activeTooltip
            if (tip != null && coordinator.explicitHoverCount == 0) {
                DesktopTooltipBubblePopup(
                    text = tip.first,
                    targetBounds = tip.second,
                    placement = MochiWindowTooltipPlacement.Auto,
                )
            }
        }
    }
}

@Composable
internal fun DesktopTooltipBubblePopup(
    text: String,
    targetBounds: IntRect,
    placement: MochiWindowTooltipPlacement = MochiWindowTooltipPlacement.Auto,
) {
    val density = LocalDensity.current
    val gapPx = with(density) { MochiWindowTooltipDefaults.Gap.roundToPx() }
    val marginPx = with(density) { MochiWindowTooltipDefaults.WindowMargin.roundToPx() }
    val provider = remember(targetBounds, gapPx, marginPx, placement) {
        FixedRectTooltipPositionProvider(targetBounds, gapPx, marginPx, placement)
    }

    val windowGlassSource = LocalDesktopWindowGlassSource.current
    val useGlass = glassOn(GlassRole.Menu) && windowGlassSource != null
    DisposableEffect(useGlass, windowGlassSource) {
        val demand = if (useGlass) windowGlassSource.demand else null
        demand?.acquire()
        onDispose {
            demand?.release()
        }
    }

    Popup(
        popupPositionProvider = provider,
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
            clippingEnabled = false,
            usePlatformInsets = false,
        ),
    ) {
        val popupGlassSource = remember(useGlass, windowGlassSource) {
            if (useGlass) {
                GlassSource(windowGlassSource.layer, TooltipPopupFace(windowGlassSource.face), windowGlassSource.demand)
            } else {
                null
            }
        }
        val glassFill = rememberGlassFill(GlassRole.Menu, popupGlassSource)
        MochiWindowTooltipBubbleSurface(text = text, glassFill = glassFill)
    }
}

@Composable
internal fun MochiWindowTooltipBubbleSurface(
    text: String,
    modifier: Modifier = Modifier,
    glassFill: ui.feice.mochi.effect.glass.GlassFill? = null,
) {
    val cs = MochiTheme.colorScheme
    val corner = MochiWindowTooltipDefaults.CornerRadius
    if (glassFill != null) {
        GlassSurface(
            fill = glassFill,
            cornerRadius = corner,
            glow = null,
            modifier = modifier.widthIn(max = MochiWindowTooltipDefaults.MaxWidth),
        ) {
            Box(Modifier.padding(horizontal = 10.dp, vertical = 5.dp)) {
                Text(
                    text = text,
                    color = LocalContentColor.current,
                    style = MochiTheme.textStyles.footnote,
                    maxLines = 2,
                )
            }
        }
    } else {
        val shape = remember(corner) { MochiRoundedRectangle(corner) }
        val dark = cs.isDark
        val shadows = MochiTheme.shadows
        val density = LocalDensity.current
        val resolvedShadow = remember(shadows.low, density, dark) { shadows.low.resolve(density, dark) }
        val shadowColor = cs.shadow
        val containerColor = if (dark) {
            cs.surfaceContainerHighest
        } else {
            cs.surfaceContainerLowest
        }
        Box(
            modifier
                .drawBehind {
                    val r = minOf(corner.toPx(), size.minDimension * 0.5f)
                    drawMochiShadow(
                        rect = size.toRect(),
                        cornerRadius = r,
                        shadow = resolvedShadow,
                        color = shadowColor,
                        opaqueInterior = true,
                    )
                }
                .background(containerColor, shape)
                .widthIn(max = MochiWindowTooltipDefaults.MaxWidth)
                .padding(horizontal = 10.dp, vertical = 5.dp),
        ) {
            Text(
                text = text,
                color = cs.onSurface,
                style = MochiTheme.textStyles.footnote,
                maxLines = 2,
            )
        }
    }
}

internal class FixedRectTooltipPositionProvider(
    private val target: IntRect,
    private val gap: Int,
    private val margin: Int,
    private val placement: MochiWindowTooltipPlacement = MochiWindowTooltipPlacement.Auto,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val rawX = target.center.x - popupContentSize.width / 2
        val below = target.bottom + gap
        val above = target.top - gap - popupContentSize.height
        val fitsBelow = below + popupContentSize.height + margin <= windowSize.height
        val fitsAbove = above >= margin

        val y = when (placement) {
            MochiWindowTooltipPlacement.Above -> if (fitsAbove || !fitsBelow) above else below
            MochiWindowTooltipPlacement.Below, MochiWindowTooltipPlacement.Auto -> if (fitsBelow || !fitsAbove) below else above
        }
        val maxX = (windowSize.width - popupContentSize.width - margin).coerceAtLeast(margin)
        val maxY = (windowSize.height - popupContentSize.height - margin).coerceAtLeast(margin)
        return IntOffset(
            x = rawX.coerceIn(margin.coerceAtMost(maxX), maxX),
            y = y.coerceIn(margin.coerceAtMost(maxY), maxY),
        )
    }
}

@Stable
private class AutoTooltipPointerTracker {
    var lastPosition by mutableStateOf(Offset.Zero)
    var pointerInside by mutableStateOf(false)
    var moveRevision by mutableLongStateOf(0L)
    var suppressRevision by mutableLongStateOf(0L)
}

private data class AutoTooltipPointerElement(val tracker: AutoTooltipPointerTracker) : ModifierNodeElement<AutoTooltipPointerNode>() {
    override fun create(): AutoTooltipPointerNode = AutoTooltipPointerNode(tracker)

    override fun update(node: AutoTooltipPointerNode) {
        node.tracker = tracker
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "autoTooltipPointer"
    }
}

private class AutoTooltipPointerNode(var tracker: AutoTooltipPointerTracker) :
    Modifier.Node(),
    PointerInputModifierNode {
    override fun onPointerEvent(pointerEvent: PointerEvent, pass: PointerEventPass, bounds: IntSize) {
        if (pass != PointerEventPass.Final) return
        val change = pointerEvent.changes.firstOrNull() ?: return
        when (pointerEvent.type) {
            PointerEventType.Move, PointerEventType.Enter -> {
                val pos = change.position
                val moved = (pos - tracker.lastPosition).getDistanceSquared() > 4f
                tracker.lastPosition = pos
                tracker.pointerInside = true
                if (moved) tracker.moveRevision++
            }

            PointerEventType.Exit -> {
                tracker.pointerInside = false
                tracker.suppressRevision++
            }

            PointerEventType.Press, PointerEventType.Scroll -> {
                tracker.suppressRevision++
            }
        }
    }

    override fun onCancelPointerInput() {
        tracker.pointerInside = false
        tracker.suppressRevision++
    }
}

private fun findHoveredIconButtonTooltip(window: ComposeWindow, pos: Offset, maxButtonExtentPx: Float): Pair<String, IntRect>? {
    val owners = windowSemanticsOwners(window)
    var bestMatch: Pair<String, Rect>? = null
    var bestArea = Float.POSITIVE_INFINITY

    fun hasAnyTextInSubtree(node: SemanticsNode): Boolean {
        if (node.config.getOrNull(SemanticsProperties.Text)?.any { it.text.isNotBlank() } == true) return true
        if (node.config.getOrNull(SemanticsProperties.EditableText)?.text?.isNotBlank() == true) return true
        return node.children.any(::hasAnyTextInSubtree)
    }

    fun firstDescendantDescription(node: SemanticsNode): String? {
        node.config.getOrNull(SemanticsProperties.ContentDescription)
            ?.firstOrNull { it.isNotBlank() }
            ?.let { return it }
        for (child in node.children) {
            firstDescendantDescription(child)?.let { return it }
        }
        return null
    }

    fun inspect(node: SemanticsNode) {
        val bounds = node.boundsInWindow
        if (bounds.width > 4f && bounds.height > 4f && bounds.contains(pos)) {
            val isActionable = node.config.contains(SemanticsActions.OnClick) ||
                node.config.getOrNull(SemanticsProperties.Role) == Role.Button ||
                node.config.getOrNull(SemanticsProperties.Role) == Role.DropdownList
            if (
                isActionable &&
                bounds.width <= maxButtonExtentPx &&
                bounds.height <= maxButtonExtentPx &&
                !hasAnyTextInSubtree(node)
            ) {
                val desc = firstDescendantDescription(node)
                val area = bounds.width * bounds.height
                if (!desc.isNullOrBlank() && area < bestArea) {
                    bestArea = area
                    bestMatch = desc to bounds
                }
            }
        }
        for (child in node.children) {
            inspect(child)
        }
    }

    for (owner in owners.asReversed()) {
        inspect(owner.unmergedRootSemanticsNode)
        if (bestMatch != null) break
    }
    return bestMatch?.let { (label, r) ->
        label to IntRect(r.left.roundToInt(), r.top.roundToInt(), r.right.roundToInt(), r.bottom.roundToInt())
    }
}
