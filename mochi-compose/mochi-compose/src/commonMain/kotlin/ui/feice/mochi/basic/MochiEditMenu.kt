// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.menu.AnchorTracker
import ui.feice.mochi.basic.menu.menuLensLayer
import ui.feice.mochi.effect.elastic.rememberMochiRubberBandState
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.GlassSurface
import ui.feice.mochi.effect.glass.LocalMochiGlassDark
import ui.feice.mochi.effect.glass.MochiGlassContent
import ui.feice.mochi.effect.glass.engine.rememberGlassGlowState
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.gesture.PressDelayMillis
import ui.feice.mochi.gesture.clicksUsePrimaryButtonOnly
import ui.feice.mochi.gesture.dismissOnSecondaryClick
import ui.feice.mochi.gesture.isSecondaryClickDown
import ui.feice.mochi.gesture.openOnSecondaryClick
import ui.feice.mochi.overlay.InWindowOverlay
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.MochiHaptics
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.rememberMochiHaptics
import ui.feice.mochi.utils.smoothstep

/**
 * 横向排列的编辑操作，例如剪切、拷贝、翻译，显示在选中内容的旁边。操作较多时可以左右翻页。
 * 竖向的操作列表用 [MochiContextMenu]。
 *
 * 需要自己提供位置，并控制显示和隐藏。想让内容在长按或右键点击时弹出，用 [Modifier.mochiEditMenu] 或 [MochiEditMenuBox]。
 * 菜单优先显示在内容上方，空间不够时显示在下方。
 *
 * @param visible 是否显示。
 * @param onDismissRequest 需要关闭时调用，由调用方把 [visible] 改为 `false`。
 * @param anchorBoundsInWindow 选中内容在窗口里的位置，菜单会靠近它。
 * @param items 操作列表。
 * @param arrow 是否显示指向内容的小箭头。
 * @param dismissOnOutsideTap 点击菜单外是否关闭，鼠标左键和右键都算。为 `false` 时菜单外的操作照常交给页面。
 * @param dismissOnBack 按返回键是否关闭。
 */
@Suppress("ktlint:compose:modifier-not-used-at-root")
@Composable
public fun MochiEditMenu(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    anchorBoundsInWindow: Rect,
    items: ImmutableList<MochiEditMenuItem>,
    modifier: Modifier = Modifier,
    arrow: Boolean = false,
    dismissOnOutsideTap: Boolean = true,
    dismissOnBack: Boolean = true,
    colors: MochiEditMenuColors = MochiEditMenuDefaults.colors(),
) {
    val active = visible && items.isNotEmpty()
    val currentActive by rememberUpdatedState(active)
    val onDismiss by rememberUpdatedState(onDismissRequest)
    val reduceMotion = mochiReduceMotion()
    val anim = remember { EditMenuAnimController() }

    val retainedHolder = remember { RetainedItemsHolder(items) }
    if (items.isNotEmpty()) retainedHolder.items = items

    LaunchedEffect(active, reduceMotion) {
        if (active) {
            val fresh = !anim.composed || (anim.spatial.value <= 0.005f && anim.effects.value <= 0.005f)
            anim.prepareOpen(fresh)
            if (reduceMotion) {
                anim.spatial.snapTo(1f)
                anim.effects.snapTo(1f)
                return@LaunchedEffect
            }
            coroutineScope {
                launch { anim.spatial.animateTo(1f, EditOpenSpatialSpring) }
                launch { anim.effects.animateTo(1f, EditOpenEffectsSpring) }
            }
        } else if (anim.composed) {
            anim.prepareClose()
            if (reduceMotion) {
                anim.spatial.snapTo(0f)
                anim.effects.snapTo(0f)
            } else {
                coroutineScope {
                    launch { anim.spatial.animateTo(0f, EditCloseSpatialSpring) }
                    launch { anim.effects.animateTo(0f, EditCloseEffectsSpec) }
                }
            }
            anim.finishClose()
        }
    }

    val shouldCompose = active || anim.composed
    if (!shouldCompose) return
    val displayItems = if (items.isNotEmpty()) items else retainedHolder.items
    if (displayItems.isEmpty()) return

    InWindowOverlay(leaving = { !currentActive || anim.closing }, needsBackdrop = glassOn(GlassRole.Menu)) {
        BackHandler(enabled = active && dismissOnBack) { onDismiss() }
        EditMenuOverlay(
            anchorBoundsInWindow = anchorBoundsInWindow,
            items = displayItems,
            anim = anim,
            active = active,
            onDismiss = { onDismiss() },
            arrow = arrow,
            dismissOnOutsideTap = dismissOnOutsideTap && active,
            reduceMotion = reduceMotion,
            colors = colors,
            modifier = modifier,
        )
    }
}

private class RetainedItemsHolder(var items: ImmutableList<MochiEditMenuItem>)

// MochiEditMenu 仅通过 DisposableEffect 注册窗口浮层槽位，不在原位发射布局节点

/**
 * 长按当前内容或用鼠标右键点击它时，弹出横向的编辑操作。操作列表较长或需要预览时用 [MochiContextMenu]。
 *
 * 鼠标右键按下就打开，不用等长按，也不会触发内容自己的点击。菜单互相嵌套时，右键只打开最里面的一个。
 * 桌面端的内容里有输入框或可选择的文字时，在它们上面点右键仍然打开文字自己的菜单。
 *
 * @param items 操作列表。为空时长按和右键都不打开菜单。
 * @param enabled 为 `false` 时长按和右键都不打开菜单，已经打开的会收起。
 * @param arrow 是否显示指向内容的小箭头。
 */
@Suppress("ktlint:compose:content-emitter-returning-values-check")
@Composable
public fun Modifier.mochiEditMenu(
    items: ImmutableList<MochiEditMenuItem>,
    enabled: Boolean = true,
    arrow: Boolean = false,
    colors: MochiEditMenuColors = MochiEditMenuDefaults.colors(),
): Modifier {
    val anchor = remember { AnchorTracker() }
    var expanded by remember { mutableStateOf(false) }
    val haptics = rememberMochiHaptics()
    val currentHaptics by rememberUpdatedState(haptics)
    val reduceMotion = mochiReduceMotion()
    val scope = rememberCoroutineScope()
    val holdScale = remember { Animatable(1f) }
    val holdDim = remember { Animatable(0f) }
    val currentItems by rememberUpdatedState(items)
    val currentEnabled by rememberUpdatedState(enabled)

    LaunchedEffect(enabled, items.isEmpty()) {
        if ((!enabled || items.isEmpty()) && expanded) expanded = false
    }
    LaunchedEffect(expanded, reduceMotion) {
        if (!expanded && holdDim.value > 0f && holdScale.value >= 0.999f) {
            if (reduceMotion) holdDim.snapTo(0f) else holdDim.animateTo(0f, MochiMotionTokens.FadeOut)
        }
    }

    SideEffect { anchor.tracking = expanded }

    MochiEditMenu(
        visible = expanded,
        onDismissRequest = { expanded = false },
        anchorBoundsInWindow = if (expanded) anchor.observed() else anchor.rect,
        items = items,
        arrow = arrow,
        colors = colors,
    )

    val highlightColor = MochiTheme.colorScheme.onSurface
    val hasTransform by remember { derivedStateOf { holdScale.value != 1f || holdDim.value > 0.002f } }

    return this
        .onGloballyPositioned { anchor.update(it.boundsInWindow()) }
        .then(
            if (hasTransform) {
                Modifier
                    .graphicsLayer {
                        scaleX = holdScale.value
                        scaleY = holdScale.value
                    }
                    .drawWithContent {
                        drawContent()
                        val dim = holdDim.value.coerceIn(0f, 1f) * 0.06f
                        if (dim > 0.001f) drawRect(highlightColor, alpha = dim)
                    }
            } else {
                Modifier
            },
        )
        .semantics {
            if (enabled && items.isNotEmpty()) {
                onLongClick(label = "编辑菜单") {
                    if (currentEnabled && currentItems.isNotEmpty()) {
                        currentHaptics.longPress()
                        expanded = true
                    }
                    true
                }
            }
        }
        .then(
            if (enabled && items.isNotEmpty()) {
                Modifier.openOnSecondaryClick(
                    isExpanded = { expanded },
                    yieldToContent = clicksUsePrimaryButtonOnly,
                ) {
                    if (currentEnabled && currentItems.isNotEmpty()) {
                        currentHaptics.longPress()
                        expanded = true
                        // 和长按打开后一样，菜单开着时内容保持加深；没有按住的过程，所以不缩小
                        scope.launch {
                            holdDim.animateTo(1f, MochiMotionTokens.Fade)
                            if (!expanded) holdDim.animateTo(0f, MochiMotionTokens.FadeOut)
                        }
                    }
                }.pointerInput(reduceMotion) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (expanded || !currentEnabled || currentItems.isEmpty()) return@awaitEachGesture
                        // Android 的 awaitFirstDown 不分左右键，右键已由 openOnSecondaryClick 处理
                        if (currentEvent.isSecondaryClickDown()) return@awaitEachGesture
                        val slop = viewConfiguration.touchSlop
                        val longPressMs = viewConfiguration.longPressTimeoutMillis
                        var pressJob: Job? = null
                        var triggered = false
                        try {
                            if (awaitHoldCancelled(down.id, down.position, slop, PressDelayMillis.coerceAtMost(longPressMs))) {
                                return@awaitEachGesture
                            }
                            pressJob = scope.launch {
                                if (!reduceMotion) {
                                    launch { holdScale.animateTo(MochiEditMenuDefaults.AnchorPressScale, MochiMotionTokens.PressDown) }
                                }
                                launch { holdDim.animateTo(1f, MochiMotionTokens.Fade) }
                            }
                            val remaining = (longPressMs - PressDelayMillis).coerceAtLeast(1L)
                            val cancelled = awaitHoldCancelled(down.id, down.position, slop, remaining)
                            pressJob.cancel()
                            pressJob = null
                            if (cancelled) {
                                scope.launch {
                                    if (!reduceMotion) launch { holdScale.animateTo(1f, MochiMotionTokens.PressRelease) }
                                    launch { holdDim.animateTo(0f, MochiMotionTokens.FadeOut) }
                                }
                                return@awaitEachGesture
                            }
                            triggered = true
                            currentHaptics.longPress()
                            expanded = true
                            scope.launch {
                                if (!reduceMotion) holdScale.animateTo(1f, MochiMotionTokens.PressRelease) else holdScale.snapTo(1f)
                            }
                            while (true) {
                                val e = awaitPointerEvent(PointerEventPass.Initial)
                                val c = e.changes.firstOrNull { it.id == down.id } ?: break
                                for (ch in e.changes) ch.consume()
                                if (!c.pressed) break
                            }
                        } finally {
                            pressJob?.cancel()
                            if (!triggered) {
                                scope.launch {
                                    if (!reduceMotion && holdScale.value != 1f) {
                                        launch { holdScale.animateTo(1f, MochiMotionTokens.PressRelease) }
                                    }
                                    if (holdDim.value > 0f) launch { holdDim.animateTo(0f, MochiMotionTokens.FadeOut) }
                                }
                            }
                        }
                    }
                }
            } else {
                Modifier
            },
        )
}

private suspend fun AwaitPointerEventScope.awaitHoldCancelled(
    pointerId: PointerId,
    origin: Offset,
    slop: Float,
    timeoutMs: Long,
): Boolean = withTimeoutOrNull(timeoutMs) {
    while (true) {
        val e = awaitPointerEvent(PointerEventPass.Initial)
        val c = e.changes.firstOrNull { it.id == pointerId }
        if (c == null || !c.pressed || c.isConsumed || (c.position - origin).getDistance() > slop) {
            return@withTimeoutOrNull true
        }
    }
} == true

/**
 * 包住一块内容，长按或用鼠标右键点击时弹出横向的编辑操作。效果与 [Modifier.mochiEditMenu] 相同，适合需要额外容器的情况。
 *
 * @param items 操作列表。
 * @param arrow 是否显示指向内容的小箭头。
 * @param content 可以长按或右键点击的内容。
 */
@Composable
public fun MochiEditMenuBox(
    items: ImmutableList<MochiEditMenuItem>,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    arrow: Boolean = false,
    colors: MochiEditMenuColors = MochiEditMenuDefaults.colors(),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.mochiEditMenu(items = items, enabled = enabled, arrow = arrow, colors = colors),
        content = content,
    )
}

@Suppress("ktlint:compose:modifier-not-used-at-root")
@Composable
private fun EditMenuOverlay(
    anchorBoundsInWindow: Rect,
    items: ImmutableList<MochiEditMenuItem>,
    anim: EditMenuAnimController,
    active: Boolean,
    onDismiss: () -> Unit,
    arrow: Boolean,
    dismissOnOutsideTap: Boolean,
    reduceMotion: Boolean,
    colors: MochiEditMenuColors,
    modifier: Modifier = Modifier,
) {
    val hostView = LocalView.current
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val insets = WindowInsets.safeDrawing
    val haptics = rememberMochiHaptics()
    val glass = rememberGlassFill(GlassRole.Menu)

    // 首帧同步从宿主根视图读取窗口尺寸兜底，避免等待 onGloballyPositioned 造成 1–3 帧空窗延迟
    var overlayOrigin by remember { mutableStateOf(Offset.Zero) }
    var measuredContainerSize by remember { mutableStateOf(Size.Zero) }
    val rootView = hostView.rootView
    val containerSize = if (measuredContainerSize.width > 0f && measuredContainerSize.height > 0f) {
        measuredContainerSize
    } else {
        Size(rootView.width.toFloat(), rootView.height.toFloat())
    }

    val subhead = MochiTheme.textStyles.subhead
    val itemTextStyle = remember(subhead) { subhead.copy(fontWeight = FontWeight.Medium) }

    val safeLeft = insets.getLeft(density, LayoutDirection.Ltr).toFloat()
    val safeTop = insets.getTop(density).toFloat()
    val safeRight = insets.getRight(density, LayoutDirection.Ltr).toFloat()
    val safeBottom = insets.getBottom(density).toFloat()
    val marginPx = with(density) { MochiEditMenuDefaults.ScreenMargin.toPx() }
    val gapPx = with(density) { MochiEditMenuDefaults.AnchorGap.toPx() }
    val minHeightPx = with(density) { MochiEditMenuDefaults.MinHeight.roundToPx() }
    val chevronWidthPx = with(density) { MochiEditMenuDefaults.ChevronWidth.roundToPx() }
    val edgePadPx = with(density) { MochiEditMenuDefaults.HighlightInset.roundToPx() }
    val overflowPadPx = with(density) { 40.dp.roundToPx() }
    val arrowHeightPx = if (arrow) with(density) { MochiEditMenuDefaults.ArrowHeight.toPx() } else 0f
    val arrowHalfWidthPx = if (arrow) with(density) { MochiEditMenuDefaults.ArrowHalfWidth.toPx() } else 0f
    val arrowFilletPx = if (arrow) with(density) { MochiEditMenuDefaults.ArrowShoulderFillet.toPx() } else 0f
    val arrowHalfSpanPx = arrowHalfWidthPx + arrowFilletPx

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                overlayOrigin = it.positionInWindow()
                measuredContainerSize = it.size.toSize()
            }
            .then(
                if (dismissOnOutsideTap) {
                    Modifier.pointerInput(Unit) { detectTapGestures { onDismiss() } }.dismissOnSecondaryClick(onDismiss)
                } else {
                    Modifier
                },
            ),
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        if (containerSize.width <= 0f || containerSize.height <= 0f) return@Box

        val maxCapsuleWidthPx = max(1, (containerSize.width - safeLeft - safeRight - marginPx * 2f).roundToInt())
        val metrics = rememberEditMenuMetrics(
            items = items,
            textStyle = itemTextStyle,
            maxCapsuleWidthPx = maxCapsuleWidthPx,
            minHeightPx = minHeightPx,
            chevronWidthPx = chevronWidthPx,
            edgePadPx = edgePadPx,
        )
        val pages = metrics.pages
        if (pages.isEmpty()) return@Box

        val safePage = anim.pageIndex.coerceIn(0, pages.lastIndex)
        SideEffect {
            if (safePage != anim.pageIndex) anim.turnPage(safePage, 0)
        }
        val slice = pages[safePage]
        val rowHeightPx = metrics.rowHeightPx
        val maxPageWidthPx = metrics.maxPageWidthPx
        val arrowHeightInt = arrowHeightPx.roundToInt()
        val totalHeightPx = rowHeightPx + arrowHeightInt
        val hostWidthPx = maxPageWidthPx + overflowPadPx * 2
        val hostHeightPx = totalHeightPx + overflowPadPx * 2

        val rawAnchor = anchorBoundsInWindow.translate(-overlayOrigin)
        val targetPlacement = computeEditMenuPlacement(
            anchor = rawAnchor,
            container = containerSize,
            menuWidth = slice.naturalWidthPx.toFloat(),
            menuHeight = rowHeightPx.toFloat(),
            gap = gapPx,
            arrowHeight = arrowHeightPx,
            arrowHalfSpan = arrowHalfSpanPx,
            margin = marginPx,
            safeLeft = safeLeft,
            safeTop = safeTop,
            safeRight = safeRight,
            safeBottom = safeBottom,
        )
        val targetAnchorX = rawAnchor.center.x
        val targetHostTop = if (targetPlacement.upward) {
            targetPlacement.rect.top
        } else {
            targetPlacement.rect.top - arrowHeightPx
        }

        // 胶囊跨页宽度弹簧：首次打开同步落位，翻页或动态增减项时按 0.30s 弹簧平滑伸缩
        LaunchedEffect(slice.naturalWidthPx, reduceMotion) {
            val targetW = slice.naturalWidthPx.toFloat()
            if (targetW <= 0f) return@LaunchedEffect
            if (!anim.widthInitialized || reduceMotion) {
                anim.width.snapTo(targetW)
                anim.widthInitialized = true
            } else if (abs(anim.width.targetValue - targetW) > 0.5f) {
                anim.width.animateTo(targetW, EditWidthSpring)
            }
        }

        // 锚点移动追随：首次打开瞬间对准，展开期间选区把手拖动或页面微滚时以 0.12s 临界阻尼弹簧平滑追随
        LaunchedEffect(targetAnchorX, targetHostTop, reduceMotion) {
            if (!anim.anchorInitialized || reduceMotion) {
                anim.anchorX.snapTo(targetAnchorX)
                anim.anchorTop.snapTo(targetHostTop)
                anim.anchorInitialized = true
            } else {
                if (abs(anim.anchorX.targetValue - targetAnchorX) > 0.5f) {
                    launch { anim.anchorX.animateTo(targetAnchorX, EditAnchorTrackSpring) }
                }
                if (abs(anim.anchorTop.targetValue - targetHostTop) > 0.5f) {
                    launch { anim.anchorTop.animateTo(targetHostTop, EditAnchorTrackSpring) }
                }
            }
        }

        val minX = safeLeft + marginPx
        val maxX = max(minX, containerSize.width - safeRight - marginPx)
        val pageState = EditMenuPageState(
            pages = pages,
            activePage = safePage,
            prevPage = anim.prevPageIndex,
            pageDir = anim.pageDir,
            items = items,
            itemWidthsPx = metrics.itemWidthsPx,
            rowHeightPx = rowHeightPx,
            chevronWidthPx = chevronWidthPx,
            edgePadPx = edgePadPx,
            rtl = rtl,
            textStyle = itemTextStyle,
        )

        Layout(
            content = {
                EditMenuCalloutHost(
                    pageState = pageState,
                    naturalWidthPx = slice.naturalWidthPx,
                    maxPageWidthPx = maxPageWidthPx,
                    maxCapsuleWidthPx = maxCapsuleWidthPx,
                    rowHeightPx = rowHeightPx,
                    overflowPadPx = overflowPadPx,
                    hostWidthPx = hostWidthPx,
                    hostHeightPx = hostHeightPx,
                    upward = targetPlacement.upward,
                    targetAnchorX = targetAnchorX,
                    minX = minX,
                    maxX = maxX,
                    arrowHeightPx = arrowHeightPx,
                    arrowHalfWidthPx = arrowHalfWidthPx,
                    arrowFilletPx = arrowFilletPx,
                    arrowHalfSpanPx = arrowHalfSpanPx,
                    active = active,
                    reduceMotion = reduceMotion,
                    anim = anim,
                    glass = glass,
                    colors = colors,
                    haptics = haptics,
                    onDismiss = onDismiss,
                    modifier = modifier,
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val hostPlaceable = measurables[0].measure(Constraints.fixed(hostWidthPx, hostHeightPx))
            layout(constraints.maxWidth, constraints.maxHeight) {
                val ax = if (!anim.anchorInitialized || reduceMotion) targetAnchorX else anim.anchorX.value
                val ay = if (!anim.anchorInitialized || reduceMotion) targetHostTop else anim.anchorTop.value
                val baseHostLeft = computeCapsuleLeft(ax, maxPageWidthPx.toFloat(), minX, maxX)
                hostPlaceable.place(baseHostLeft.roundToInt() - overflowPadPx, ay.roundToInt() - overflowPadPx)
            }
        }
    }
}

@Composable
private fun EditMenuCalloutHost(
    pageState: EditMenuPageState,
    naturalWidthPx: Int,
    maxPageWidthPx: Int,
    maxCapsuleWidthPx: Int,
    rowHeightPx: Int,
    overflowPadPx: Int,
    hostWidthPx: Int,
    hostHeightPx: Int,
    upward: Boolean,
    targetAnchorX: Float,
    minX: Float,
    maxX: Float,
    arrowHeightPx: Float,
    arrowHalfWidthPx: Float,
    arrowFilletPx: Float,
    arrowHalfSpanPx: Float,
    active: Boolean,
    reduceMotion: Boolean,
    anim: EditMenuAnimController,
    glass: GlassFill?,
    colors: MochiEditMenuColors,
    haptics: MochiHaptics,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val dens = density.density
    val frameBuf = remember { EditMenuFrameBuffer() }
    val clipCache = remember { EditMenuCapsuleClipCache() }
    val opticalLens = remember { EditMenuOpticalLens() }

    val computeRestCapsuleRect: () -> Rect = {
        val curW = if (!anim.widthInitialized || reduceMotion) {
            naturalWidthPx.toFloat()
        } else {
            anim.width.value.coerceIn(1f, maxCapsuleWidthPx.toFloat())
        }
        val ax = if (!anim.anchorInitialized || reduceMotion) targetAnchorX else anim.anchorX.value
        val maxPageW = maxPageWidthPx.toFloat()
        val pad = overflowPadPx.toFloat()
        val baseHostLeft = computeCapsuleLeft(ax, maxPageW, minX, maxX)
        val capGlobalLeft = computeCapsuleLeft(ax, curW, minX, maxX)
        val restLeft = pad + (capGlobalLeft - baseHostLeft).coerceIn(0f, max(0f, maxPageW - curW))
        val restTop = pad + (if (upward) 0f else arrowHeightPx)
        Rect(restLeft, restTop, restLeft + curW, restTop + rowHeightPx.toFloat())
    }

    val rubberBand = rememberMochiRubberBandState(
        pointer = { anim.pointerInHost },
        bounds = computeRestCapsuleRect,
        maxPull = EditRubberMaxPull,
        adjust = { editMenuResistPull(it, upward) },
    )
    val rubberMoving by remember(rubberBand) {
        derivedStateOf { abs(rubberBand.pull.x) > 0.25f || abs(rubberBand.pull.y) > 0.25f }
    }
    if (glass != null) {
        EditMenuGlassMotion(anim.isTransitioning || rubberMoving)
    }

    LaunchedEffect(anim.capsuleHeld, reduceMotion) {
        if (reduceMotion) {
            anim.pressProgress.snapTo(0f)
        } else {
            anim.pressProgress.animateTo(if (anim.capsuleHeld) 1f else 0f, EditCapsulePressSpring)
        }
    }

    val evaluateFrame: () -> EditMenuFrameBuffer = {
        val curW = if (!anim.widthInitialized || reduceMotion) {
            naturalWidthPx.toFloat()
        } else {
            anim.width.value.coerceIn(1f, maxCapsuleWidthPx.toFloat())
        }
        val ax = if (!anim.anchorInitialized || reduceMotion) targetAnchorX else anim.anchorX.value
        val maxPageW = maxPageWidthPx.toFloat()
        val pad = overflowPadPx.toFloat()
        val baseHostLeft = computeCapsuleLeft(ax, maxPageW, minX, maxX)
        val capGlobalLeft = computeCapsuleLeft(ax, curW, minX, maxX)
        val restLeft = pad + (capGlobalLeft - baseHostLeft).coerceIn(0f, max(0f, maxPageW - curW))
        val restTop = pad + (if (upward) 0f else arrowHeightPx)
        val restRect = Rect(restLeft, restTop, restLeft + curW, restTop + rowHeightPx.toFloat())
        val globalArrowX = computeArrowX(ax, capGlobalLeft, curW, rowHeightPx.toFloat(), arrowHalfSpanPx)
        val localPivotX = (pad + (globalArrowX - baseHostLeft)).coerceIn(restLeft, restLeft + curW)

        anim.evaluateFrameInto(
            out = frameBuf,
            restCapsuleRect = restRect,
            upward = upward,
            pivotX = localPivotX,
            arrowHeightPx = arrowHeightPx,
            density = dens,
            pull = rubberBand.pull,
            reduceMotion = reduceMotion,
            active = active,
        )
        frameBuf
    }

    val isMovingFn: () -> Boolean = {
        anim.isTransitioning || abs(rubberBand.pull.x) > 0.25f || abs(rubberBand.pull.y) > 0.25f
    }

    val localRowToHost: (Offset, Size) -> Offset = { localPos, rowSize ->
        val f = evaluateFrame()
        val scale = if (reduceMotion) 1f else f.focalScale.coerceAtLeast(1e-3f)
        Offset(
            x = f.platterCenterX + (localPos.x - rowSize.width * 0.5f) * scale,
            y = f.platterCenterY + (localPos.y - rowSize.height * 0.5f) * scale,
        )
    }

    if (glass != null) {
        val glow = rememberGlassGlowState()
        val maxSweepRect = remember(hostWidthPx, hostHeightPx) {
            Rect(0f, 0f, hostWidthPx.toFloat(), hostHeightPx.toFloat())
        }
        val capsuleHeightPx = rowHeightPx.toFloat()

        Box(modifier.fillMaxSize()) {
            GlassSurface(
                fill = glass,
                cornerRadius = null,
                glow = glow,
                modifier = Modifier.fillMaxSize(),
                alpha = { evaluateFrame().alpha },
                hold = { maxSweepRect },
                recipeSide = {
                    val f = evaluateFrame()
                    val seedDiam = editMenuSeedDiameter(capsuleHeightPx, max(1f, naturalWidthPx.toFloat()), dens)
                    lerp(seedDiam, capsuleHeightPx, f.settled)
                },
                holdRecipeSide = { capsuleHeightPx },
                recipeThick = { evaluateFrame().settled },
                shadowScale = { evaluateFrame().settled },
                freezeBackdrop = isMovingFn,
                fillMerge = { buf ->
                    val f = evaluateFrame()
                    val dl = f.platterLeft
                    val dt = f.platterTop
                    val dr = f.platterRight
                    val db = f.platterBottom
                    val capW = max(1f, dr - dl)
                    val capH = max(1f, db - dt)
                    val capR = f.radius
                    buf.setMain(dl, dt, dr, db, capR)
                    if (arrowHeightPx > 0.5f) {
                        val arrowScale = smoothstep(0.35f, 0.90f, f.settled)
                        if (arrowScale > 0.01f) {
                            val aH = arrowHeightPx * arrowScale
                            val maxSpan = (capW * 0.42f).coerceAtLeast(1f)
                            val aW = min(arrowHalfWidthPx * arrowScale, maxSpan)
                            val overlapIn = min(capH * 0.35f, max(2f, aH))
                            val w1 = aW * 0.56f
                            val w2 = aW * 0.25f
                            val cx = f.arrowX.coerceIn(dl + min(capR, capW * 0.5f), dr - min(capR, capW * 0.5f))
                            if (upward) {
                                buf.addPartner(cx - w1, db - overlapIn, cx + w1, db + aH * 0.52f, min(w1, aH * 0.42f), aW * 0.52f)
                                buf.addPartner(cx - w2, db - overlapIn * 0.5f, cx + w2, db + aH, w2, aW * 0.44f)
                            } else {
                                buf.addPartner(cx - w1, dt - aH * 0.52f, cx + w1, dt + overlapIn, min(w1, aH * 0.42f), aW * 0.52f)
                                buf.addPartner(cx - w2, dt - aH, cx + w2, dt + overlapIn * 0.5f, w2, aW * 0.44f)
                            }
                        }
                    }
                    true
                },
            ) {
                val glassDark = LocalMochiGlassDark.current
                val pillBase = Color.White.copy(alpha = if (glassDark) 0.20f else 0.38f)
                EditMenuUndistortedContentLayer(
                    frameFn = evaluateFrame,
                    clipCache = clipCache,
                    lens = opticalLens,
                    isMovingFn = isMovingFn,
                    modulateSurfaceAlpha = false,
                    reduceMotion = reduceMotion,
                ) {
                    EditMenuPagedBody(
                        state = pageState,
                        anim = anim,
                        normalTint = MochiGlassContent.label(glassDark),
                        destructiveTint = MochiGlassContent.accent(colors.destructive, glassDark),
                        dividerTint = MochiGlassContent.separator(glassDark),
                        highlightTint = pillBase,
                        isGlass = true,
                        glassDark = glassDark,
                        reduceMotion = reduceMotion,
                        haptics = haptics,
                        localRowToHost = localRowToHost,
                        onCapsulePressStart = { glow.press(it) },
                        onCapsulePressMove = { glow.drag(it) },
                        onCapsulePressEnd = { glow.release() },
                        onPageChange = anim::turnPage,
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    } else {
        val dark = colors.container.luminance() < 0.5f
        val scope = rememberCoroutineScope()
        val glow = rememberMochiGlowState(MochiGlowDefaults.spec(Color.White.copy(alpha = if (dark) 0.16f else 0.24f)))

        Box(modifier.fillMaxSize()) {
            EditMenuSolidSurface(
                frameFn = evaluateFrame,
                isMovingFn = isMovingFn,
                upward = upward,
                arrowHeightPx = arrowHeightPx,
                arrowHalfWidthPx = arrowHalfWidthPx,
                arrowFilletPx = arrowFilletPx,
                colors = colors,
                glow = glow,
            )

            EditMenuUndistortedContentLayer(
                frameFn = evaluateFrame,
                clipCache = clipCache,
                lens = opticalLens,
                isMovingFn = isMovingFn,
                modulateSurfaceAlpha = true,
                reduceMotion = reduceMotion,
            ) {
                CompositionLocalProvider(LocalContentColor provides colors.content) {
                    EditMenuPagedBody(
                        state = pageState,
                        anim = anim,
                        normalTint = colors.content,
                        destructiveTint = colors.destructive,
                        dividerTint = colors.divider,
                        highlightTint = colors.highlight,
                        isGlass = false,
                        glassDark = dark,
                        reduceMotion = reduceMotion,
                        haptics = haptics,
                        localRowToHost = localRowToHost,
                        onCapsulePressStart = { hostPt ->
                            val f = evaluateFrame()
                            val r = MochiGlowDefaults.radius(Size(f.platterWidth, f.platterHeight), density)
                            scope.launch { glow.press(hostPt, r) }
                        },
                        onCapsulePressMove = { glow.moveTo(it) },
                        onCapsulePressEnd = { scope.launch { glow.release() } },
                        onPageChange = anim::turnPage,
                        onDismiss = onDismiss,
                    )
                }
            }
        }
    }
}

/**
 * 裁剪于实时胶囊轮廓内并挂载内部光学透镜（[EditMenuOpticalLens]）的前景内容层：
 * - 外层仅按实时 `platter` 做锐利圆角/G2 裁剪，绝不对胶囊外轮廓施加模糊；
 * - 内层始终保持 `1:1` 等比焦距缩放（`1.16 -> 1.0` 展开、`1.0 -> 0.93` 收起），配合着色器的边缘内向折射与融合模糊，
 *   停稳后自动清空 `renderEffect` 并切回 `CompositingStrategy.Auto`。
 */
@Composable
private fun EditMenuUndistortedContentLayer(
    frameFn: () -> EditMenuFrameBuffer,
    clipCache: EditMenuCapsuleClipCache,
    lens: EditMenuOpticalLens,
    isMovingFn: () -> Boolean,
    modulateSurfaceAlpha: Boolean,
    reduceMotion: Boolean,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    fun EditMenuFrameBuffer.surfaceAlpha(): Float = (if (modulateSurfaceAlpha) alpha * reveal else reveal).coerceIn(0f, 1f)

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                val f = frameFn()
                clip = true
                shape = clipCache.get(f.platterRect(), fast = isMovingFn())
            },
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        Box(
            Modifier.menuLensLayer(
                effect = { size ->
                    if (reduceMotion || size.width <= 0f || size.height <= 0f) {
                        null
                    } else {
                        val f = frameFn()
                        val fs = f.focalScale.coerceAtLeast(1e-3f)
                        val cx = size.width * 0.5f
                        val cy = size.height * 0.5f
                        val hw = (f.platterWidth * 0.5f) / fs
                        val hh = (f.platterHeight * 0.5f) / fs
                        lens.effect(
                            density = density,
                            localCapsule = Rect(cx - hw, cy - hh, cx + hw, cy + hh),
                            localRadius = f.radius / fs,
                            scale = fs,
                            lensStrength = f.lensStrength,
                            blurDp = f.blurDp,
                            visibleAlpha = f.surfaceAlpha(),
                        )
                    }
                },
            ) {
                val f = frameFn()
                val fs = if (reduceMotion) 1f else f.focalScale.coerceAtLeast(1e-3f)
                alpha = f.surfaceAlpha()
                transformOrigin = TransformOrigin.Center
                scaleX = fs
                scaleY = fs
                translationX = f.platterCenterX - size.width * 0.5f
                translationY = f.platterCenterY - size.height * 0.5f
            },
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}
