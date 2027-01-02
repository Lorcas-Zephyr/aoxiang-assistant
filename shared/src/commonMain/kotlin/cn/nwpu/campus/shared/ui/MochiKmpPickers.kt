package cn.nwpu.campus.shared.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.nwpu.campus.shared.CampusDate
import cn.nwpu.campus.shared.CampusTime
import cn.nwpu.campus.shared.MochiGlassMaterial
import cn.nwpu.campus.shared.MochiGlassVariant
import cn.nwpu.campus.shared.MochiHapticKind
import cn.nwpu.campus.shared.drawPlatformGlassShape
import cn.nwpu.campus.shared.drawPlatformMetaball
import cn.nwpu.campus.shared.rememberMochiGlassSurfaceHandle
import cn.nwpu.campus.shared.rememberMochiHaptic
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ───────────────────────── Full-Screen Root Modal Overlay Host (Color / Date / Time Pickers) ─────────────────────────

@Stable
class MochiModalOverlayController {
    var content by mutableStateOf<(@Composable (dismiss: () -> Unit) -> Unit)?>(null)
        private set
    var dismissing by mutableStateOf(false)
        private set

    fun show(modal: @Composable (dismiss: () -> Unit) -> Unit) {
        dismissing = false
        content = modal
    }

    fun requestDismiss() {
        if (content != null) {
            dismissing = true
        }
    }

    fun dismiss() {
        dismissing = false
        content = null
    }
}

val LocalMochiModalHost = compositionLocalOf<MochiModalOverlayController?> { null }

@Composable
fun MochiModalOverlayHost(
    controller: MochiModalOverlayController,
    modifier: Modifier = Modifier,
) {
    val active = controller.content ?: return
    Box(modifier = modifier.fillMaxSize()) {
        active { controller.dismiss() }
    }
}

// ───────────────────────── Full-Screen Detach Liquid-Metaball Dropdown Overlay Host ─────────────────────────

data class MochiDropdownRequest(
    val id: Int,
    val anchorRect: Rect,
    val anchorRectProvider: (() -> Rect)? = null,
    val anchorColor: Color,
    val anchorColorProvider: (@Composable () -> Color)? = null,
    val options: List<String>,
    val selectedIndex: Int,
    val onSelect: (Int) -> Unit,
    val onDismiss: () -> Unit,
    val anchorContent: (@Composable (currentLabel: String) -> Unit)? = null,
)

@Stable
class MochiDropdownOverlayController {
    var activeRequest by mutableStateOf<MochiDropdownRequest?>(null)
        private set
    var isClosing by mutableStateOf(false)
        private set
    private var nextId = 1

    fun open(
        anchorRect: Rect,
        anchorColor: Color,
        options: List<String>,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
        onDismiss: () -> Unit,
        anchorRectProvider: (() -> Rect)? = null,
        anchorColorProvider: (@Composable () -> Color)? = null,
        anchorContent: (@Composable (currentLabel: String) -> Unit)? = null,
    ): Int {
        val id = nextId++
        isClosing = false
        activeRequest = MochiDropdownRequest(
            id = id,
            anchorRect = anchorRect,
            anchorRectProvider = anchorRectProvider,
            anchorColor = anchorColor,
            anchorColorProvider = anchorColorProvider,
            options = options,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            onDismiss = onDismiss,
            anchorContent = anchorContent,
        )
        return id
    }

    fun requestClose() {
        if (activeRequest != null && !isClosing) {
            isClosing = true
        }
    }

    internal fun finishClose(id: Int) {
        val cur = activeRequest
        if (cur != null && cur.id == id) {
            activeRequest = null
            isClosing = false
            cur.onDismiss()
        }
    }
}

val LocalMochiDropdownHost = compositionLocalOf<MochiDropdownOverlayController?> { null }

/**
 * Full-screen root overlay rendering Mochi's authentic Detach liquid-metaball dropdown:
 * - Original trigger capsule stays in place AND renders its current selected option text & icon cleanly above the scrim!
 * - Menu panel sprouts from the trigger capsule's edge (`Gap = 8.dp`) with a real liquid metaball fusion neck (`smin`),
 *   cleanly detaches into an elevated high-contrast M3 menu card, and re-fuses dynamically if dragged back toward the trigger!
 */
@Composable
fun MochiDropdownOverlayHost(
    controller: MochiDropdownOverlayController,
    modifier: Modifier = Modifier,
) {
    val req = controller.activeRequest ?: return
    val c = MochiKmpTheme.colors
    val density = LocalDensity.current
    val haptic = rememberMochiHaptic()
    val scope = rememberCoroutineScope()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenW = with(density) { maxWidth.toPx() }
        val screenH = with(density) { maxHeight.toPx() }
        val marginPx = with(density) { 12.dp.toPx() }
        val gapPx = with(density) { 8.dp.toPx() }
        val panelPadPx = with(density) { 6.dp.toPx() }
        val rowHeightDp = 44.dp
        val rowHeightPx = with(density) { rowHeightDp.toPx() }
        val cardRadiusPx = with(density) { 22.dp.toPx() }
        val maxFusePx = with(density) { 26.dp.toPx() }
        val rubberMaxPx = with(density) { 72.dp.toPx() }

        val safeSelected = req.selectedIndex.coerceIn(0, (req.options.size - 1).coerceAtLeast(0))
        val panelWidthPx = with(density) { 216.dp.toPx() }.coerceAtMost(screenW - marginPx * 2f)
        val contentHeightPx = rowHeightPx * req.options.size + panelPadPx * 2f
        val panelHeightPx = contentHeightPx.coerceAtMost(with(density) { 336.dp.toPx() }).coerceAtMost(screenH * 0.60f)

        fun currentAnchor(): Rect = req.anchorRectProvider?.invoke()?.takeIf { it != Rect.Zero } ?: req.anchorRect
        val anchor = currentAnchor()
        // Detached placement: opens 8.dp below the trigger button (or 8.dp above if near screen bottom) so trigger is NEVER covered!
        val openDown = (anchor.bottom + gapPx + panelHeightPx + marginPx) <= screenH ||
            (screenH - anchor.bottom) >= anchor.top
        val cardLeft = (anchor.right - panelWidthPx).coerceIn(marginPx, (screenW - panelWidthPx - marginPx).coerceAtLeast(marginPx))
        val cardTop = if (openDown) {
            (anchor.bottom + gapPx).coerceIn(marginPx, (screenH - panelHeightPx - marginPx).coerceAtLeast(marginPx))
        } else {
            (anchor.top - gapPx - panelHeightPx).coerceIn(marginPx, (screenH - panelHeightPx - marginPx).coerceAtLeast(marginPx))
        }
        val targetCard = Rect(cardLeft, cardTop, cardLeft + panelWidthPx, cardTop + panelHeightPx)

        var morphFrame by remember(req.id) {
            mutableStateOf(
                computeMorphOpenFrame(0f, anchor, targetCard, cardRadiusPx, density.density),
            )
        }

        LaunchedEffect(req.id, controller.isClosing) {
            if (!controller.isClosing) {
                var startNs = 0L
                while (true) {
                    val elapsed = withFrameNanos { now ->
                        if (startNs == 0L) startNs = now
                        (now - startNs) / 1e9f
                    }
                    val t = elapsed.coerceAtMost(MORPH_OPEN_SECONDS)
                    morphFrame = computeMorphOpenFrame(t, currentAnchor(), targetCard, cardRadiusPx, density.density)
                    if (t >= MORPH_OPEN_SECONDS) break
                }
            } else {
                // Capture current platter at close start, and track live shrinking/growing anchor on every frame!
                val closeStartCard = morphFrame.platter
                var startNs = 0L
                while (true) {
                    val elapsed = withFrameNanos { now ->
                        if (startNs == 0L) startNs = now
                        (now - startNs) / 1e9f
                    }
                    val t = elapsed.coerceAtMost(MORPH_CLOSE_SECONDS)
                    morphFrame = computeMorphCloseFrame(t, currentAnchor(), closeStartCard, cardRadiusPx, density.density)
                    if (t >= MORPH_CLOSE_SECONDS) {
                        controller.finishClose(req.id)
                        break
                    }
                }
            }
        }

        var dragging by remember(req.id) { mutableStateOf(false) }
        var activeIndex by remember(req.id) { mutableIntStateOf(safeSelected) }
        var committed by remember(req.id) { mutableStateOf(false) }
        var rubberTarget by remember(req.id) { mutableStateOf(Offset.Zero) }
        var rubberPull by remember(req.id) { mutableStateOf(Offset.Zero) }
        val scrollState = rememberScrollState()

        // If the dropdown is scrollable, ensure the currently selected item starts scrolled into view
        LaunchedEffect(req.id) {
            if (contentHeightPx > panelHeightPx) {
                val targetScroll = (safeSelected * rowHeightPx - panelHeightPx * 0.35f)
                    .roundToInt()
                    .coerceAtLeast(0)
                scrollState.scrollTo(targetScroll)
            }
        }

        LaunchedEffect(req.id) {
            val spring = MochiFollowSpring(response = 0.24f, dampingRatio = 0.66f)
            spring.snapTo(Offset.Zero)
            while (true) {
                val target = rubberTarget
                if (!dragging && spring.isSettled(target, 0.25f, 0.5f)) {
                    if (rubberPull != Offset.Zero) rubberPull = Offset.Zero
                    spring.snapTo(Offset.Zero)
                    snapshotFlow { dragging to rubberTarget }.first { (d, t) -> d || t != Offset.Zero }
                    continue
                }
                spring.response = if (dragging) 0.14f else 0.28f
                spring.dampingRatio = if (dragging) 0.86f else 0.62f
                val dt = spring.awaitFrameDelta()
                rubberPull = spring.step(target, dt)
            }
        }

        // Subtle M3 backdrop scrim behind BOTH trigger button & menu so the expanded menu pops cleanly off cards behind it
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Color.Black.copy(
                        alpha = (if (c.isDark) 0.28f else 0.08f) * morphFrame.reveal.coerceIn(0f, 1f),
                    ),
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    if (!committed) controller.requestClose()
                },
        )

        val stretchedPlatter = if (rubberPull == Offset.Zero) {
            morphFrame.platter
        } else {
            morphFrame.platter.mochiRubberStretched(rubberPull)
        }
        // Expanded dropdown panel dynamically follows the live trigger button color (updates instantly on dark/light switch!)
        val glassMaterial = LocalMochiGlassMaterial.current
        val rootBackdrop = LocalMochiRootBackdrop.current
        val dropdownGlassHandle = rememberMochiGlassSurfaceHandle()
        var canvasWindowTopLeft by remember { mutableStateOf(Offset.Zero) }
        val isGlassDropdown = glassMaterial != MochiGlassMaterial.Default && rootBackdrop != null
        val isLiquidDropdown = glassMaterial == MochiGlassMaterial.Liquid
        val liveAnchorColor = req.anchorColorProvider?.invoke() ?: req.anchorColor
        val panelColor = liveAnchorColor
        val selectedRowBg = if (isGlassDropdown) {
            c.primary.copy(alpha = if (c.isDark) 0.30f else 0.22f)
        } else if (c.isDark) {
            c.primary.copy(alpha = 0.28f).compositeOver(panelColor)
        } else {
            c.primary.copy(alpha = 0.24f).compositeOver(panelColor)
        }
        val selectedRowFg = c.onSecondaryContainer
        val shadowColor = if (c.isDark) Color.Black.copy(alpha = 0.94f) else Color(0xFF0F172A).copy(alpha = 0.68f)
        val borderColor = if (c.isDark) {
            Color.White.copy(alpha = 0.11f * morphFrame.reveal.coerceIn(0f, 1f))
        } else {
            c.outlineVariant.copy(alpha = 0.72f * morphFrame.reveal.coerceIn(0f, 1f))
        }
        val dropletRect = if (controller.isClosing) {
            anchor
        } else {
            anchor.mochiScaleAround(morphFrame.dropletScale, morphFrame.dropletScale)
        }
        val dropletRadius = min(dropletRect.width, dropletRect.height) * 0.5f
        val proximity = mochiProximityFuse(dropletRect, stretchedPlatter, gapPx * 1.15f) *
            mochiSmoothstep(0.85f, 1f, morphFrame.settled)
        val effectiveFuse = max(morphFrame.blend, maxFusePx * 0.85f * proximity)
        // Fade hairline border out smoothly whenever liquid metaball neck is active so it NEVER slices across the liquid bridge!
        val rimDetachedFade = 1f - mochiSmoothstep(0.5f, with(density) { 8.dp.toPx() }, effectiveFuse)
        val effectiveBorderColor = borderColor.copy(alpha = borderColor.alpha * rimDetachedFade)

        // Liquid metaball droplet + expanding menu card: hardware blurred/refracted liquid glass when enabled, else M3 metaball!
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    canvasWindowTopLeft = coords.positionInWindow()
                },
        ) {
            val glassDrawn = if (isGlassDropdown) {
                val ddTint = if (isLiquidDropdown) {
                    panelColor.copy(alpha = 0.14f)
                } else {
                    panelColor.copy(alpha = 0.22f)
                }
                drawPlatformGlassShape(
                    backdrop = rootBackdrop,
                    handle = dropdownGlassHandle,
                    material = glassMaterial,
                    variant = MochiGlassVariant.Thick,
                    surfaceWindowTopLeft = canvasWindowTopLeft,
                    rectA = dropletRect,
                    radiusA = dropletRadius,
                    rectB = stretchedPlatter,
                    radiusB = morphFrame.radius,
                    fusePx = effectiveFuse,
                    tintColor = ddTint,
                    fallbackBackdropColor = c.background,
                    blurRadiusDp = if (isLiquidDropdown) 11f else 19f,
                    refractStrengthDp = 18f,
                    bevelWidthDp = 20f,
                    dispersion = 0.18f,
                    saturation = if (isLiquidDropdown) 1.24f else 1.16f,
                    rimAlpha = 1.0f,
                    pressGlow = if (dragging && isLiquidDropdown) 0.22f else 0f,
                    isDark = c.isDark,
                    shadowColor = shadowColor,
                    shadowAlpha = morphFrame.settled,
                )
            } else {
                false
            }
            if (!glassDrawn) {
                drawPlatformMetaball(
                    rectA = dropletRect,
                    radiusA = dropletRadius,
                    rectB = stretchedPlatter,
                    radiusB = morphFrame.radius,
                    fusePx = effectiveFuse,
                    colorA = liveAnchorColor,
                    colorB = panelColor,
                    shadowColor = shadowColor,
                    shadowAlpha = morphFrame.settled,
                    merge = morphFrame.merge,
                )
                if (effectiveBorderColor.alpha > 0.005f) {
                    val r = morphFrame.radius.coerceAtMost(min(stretchedPlatter.width, stretchedPlatter.height) * 0.5f)
                    drawRoundRect(
                        color = effectiveBorderColor,
                        topLeft = stretchedPlatter.topLeft,
                        size = stretchedPlatter.size,
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
                        style = Stroke(width = 0.85.dp.toPx()),
                    )
                }
            }
        }

        val platterW = stretchedPlatter.width.coerceAtLeast(1f)
        val platterH = stretchedPlatter.height.coerceAtLeast(1f)
        val scaleX = (platterW / panelWidthPx.coerceAtLeast(1f)).coerceIn(0.25f, 1.25f)
        val scaleY = (platterH / panelHeightPx.coerceAtLeast(1f)).coerceIn(0.18f, 1.25f)
        val blurPx = with(density) { morphFrame.blurDp.dp.toPx() }
        val displaySelected = if (committed) activeIndex else safeSelected

        val pillTop by animateDpAsState(
            targetValue = rowHeightDp * activeIndex.coerceIn(0, (req.options.size - 1).coerceAtLeast(0)),
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f),
            label = "ddPillTop",
        )
        val listHeightPx = rowHeightPx * req.options.size

        fun commitSelection(idx: Int, fromDrag: Boolean) {
            if (committed || controller.isClosing) return
            val clamped = idx.coerceIn(0, (req.options.size - 1).coerceAtLeast(0))
            committed = true
            activeIndex = clamped
            if (!fromDrag && clamped != safeSelected) {
                haptic(MochiHapticKind.Click)
            }
            req.onSelect(clamped)
            scope.launch {
                delay(110L)
                controller.requestClose()
            }
        }

        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (stretchedPlatter.center.x - panelWidthPx / 2f).roundToInt(),
                        (stretchedPlatter.center.y - panelHeightPx / 2f).roundToInt(),
                    )
                }
                .size(
                    width = with(density) { panelWidthPx.toDp() },
                    height = with(density) { panelHeightPx.toDp() },
                )
                .graphicsLayer {
                    this.scaleX = scaleX
                    this.scaleY = scaleY
                    this.alpha = morphFrame.reveal.coerceIn(0f, 1f)
                    if (blurPx > 0.6f) {
                        renderEffect = BlurEffect(blurPx, blurPx, TileMode.Decal)
                    }
                }
                .clip(RoundedCornerShape(with(density) { cardRadiusPx.toDp() }))
                .pointerInput(req.id, req.options.size, rowHeightPx, panelPadPx, contentHeightPx, panelHeightPx) {
                    val slop = viewConfiguration.touchSlop
                    val scrollable = contentHeightPx > panelHeightPx + 1f
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        if (committed || controller.isClosing) return@awaitEachGesture
                        val startPos = down.position
                        fun indexForPanelY(py: Float): Int {
                            val listY = py - panelPadPx + scrollState.value
                            return (listY / rowHeightPx).toInt().coerceIn(0, (req.options.size - 1).coerceAtLeast(0))
                        }
                        val downIdx = indexForPanelY(startPos.y)
                        var moved = false
                        var released = false
                        var lastPos = startPos
                        var prevY = startPos.y
                        var edgeAccumY = 0f
                        try {
                            while (true) {
                                val e = awaitPointerEvent()
                                val ch = e.changes.firstOrNull { it.id == down.id } ?: break
                                if (!ch.pressed) {
                                    released = true
                                    ch.consume()
                                    break
                                }
                                lastPos = ch.position
                                if (!moved && (lastPos - startPos).getDistance() > slop) {
                                    moved = true
                                    dragging = true
                                    if (!scrollable && downIdx != activeIndex) {
                                        activeIndex = downIdx
                                        haptic(MochiHapticKind.Tick)
                                    }
                                }
                                if (moved) {
                                    ch.consume()
                                    if (scrollable) {
                                        val dy = lastPos.y - prevY
                                        val before = scrollState.value
                                        val want = (before - dy).roundToInt()
                                        val maxScroll = scrollState.maxValue
                                        val clamped = want.coerceIn(0, maxScroll)
                                        if (clamped != before) {
                                            edgeAccumY = 0f
                                            scope.launch { scrollState.scrollTo(clamped) }
                                        } else {
                                            edgeAccumY += dy
                                        }
                                        val overX = when {
                                            lastPos.x < 0f -> lastPos.x
                                            lastPos.x > panelWidthPx -> lastPos.x - panelWidthPx
                                            else -> 0f
                                        }
                                        rubberTarget = Offset(
                                            mochiRubberBand(overX, panelWidthPx, rubberMaxPx * 0.65f),
                                            mochiRubberBand(edgeAccumY, panelHeightPx, rubberMaxPx),
                                        )
                                    } else {
                                        val idx = indexForPanelY(lastPos.y)
                                        if (idx != activeIndex) {
                                            activeIndex = idx
                                            haptic(MochiHapticKind.Tick)
                                        }
                                        val overX = when {
                                            lastPos.x < 0f -> lastPos.x
                                            lastPos.x > panelWidthPx -> lastPos.x - panelWidthPx
                                            else -> 0f
                                        }
                                        val listY = lastPos.y - panelPadPx + scrollState.value
                                        val overY = when {
                                            listY < 0f -> listY
                                            listY > listHeightPx -> listY - listHeightPx
                                            else -> 0f
                                        }
                                        rubberTarget = Offset(
                                            mochiRubberBand(overX, panelWidthPx, rubberMaxPx * 0.65f),
                                            mochiRubberBand(overY, panelHeightPx, rubberMaxPx),
                                        )
                                    }
                                }
                                prevY = lastPos.y
                            }
                        } finally {
                            dragging = false
                            rubberTarget = Offset.Zero
                            if (released && !committed && !controller.isClosing) {
                                if (!moved) {
                                    commitSelection(indexForPanelY(lastPos.y), fromDrag = false)
                                } else if (!scrollable) {
                                    commitSelection(activeIndex, fromDrag = true)
                                }
                            }
                        }
                    }
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(with(density) { panelPadPx.toDp() }),
            ) {
                Box(
                    modifier = Modifier
                        .offset(y = pillTop)
                        .fillMaxWidth()
                        .height(rowHeightDp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(selectedRowBg),
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    req.options.forEachIndexed { idx, label ->
                        val isCurrent = idx == activeIndex
                        val rowTextColor by animateColorAsState(
                            if (isCurrent) selectedRowFg else c.onSurface,
                            tween(140),
                            label = "ddRowColor",
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rowHeightDp)
                                .clip(RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = label,
                                fontSize = 14.sp,
                                fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                color = rowTextColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (idx == displaySelected) {
                                Spacer(Modifier.width(8.dp))
                                MochiKmpIcon(
                                    "check",
                                    size = 15.dp,
                                    tint = if (isCurrent) selectedRowFg else c.primary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Render the original trigger capsule's content cleanly at `dropletRect`.
        // When the menu is rubber-band pulled right into the trigger button (liquid merge), smoothly fade out the anchor label
        // so it never clashes or gets sliced in half by the menu rows, while preserving the full 72dp Q弹 pull distance!
        if (req.anchorContent != null) {
            val overlapY = min(dropletRect.bottom, stretchedPlatter.bottom) - max(dropletRect.top, stretchedPlatter.top)
            val overlapX = min(dropletRect.right, stretchedPlatter.right) - max(dropletRect.left, stretchedPlatter.left)
            val overlapFade = if (overlapX > 0f && overlapY > 0f) {
                1f - mochiSmoothstep(0f, dropletRect.height * 0.45f, overlapY)
            } else {
                1f
            }
            val shownAnchorLabel = req.options.getOrNull(if (committed) activeIndex else safeSelected).orEmpty()
            if (overlapFade > 0.01f) {
                val contentScale = if (controller.isClosing) 1f else morphFrame.dropletScale
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(anchor.left.roundToInt(), anchor.top.roundToInt())
                        }
                        .size(
                            width = with(density) { anchor.width.toDp() },
                            height = with(density) { anchor.height.toDp() },
                        )
                        .graphicsLayer {
                            this.alpha = overlapFade
                            this.scaleX = contentScale
                            this.scaleY = contentScale
                        }
                        .clip(RoundedCornerShape(50))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            if (!committed) controller.requestClose()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    req.anchorContent.invoke(shownAnchorLabel)
                }
            }
        }
    }
}

/**
 * Anchored inline list picker row whose 34dp capsule morphs seamlessly into the expanded menu!
 */
@Composable
fun MochiKmpListPickerRow(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    leading: (@Composable () -> Unit)? = null,
    showDivider: Boolean = false,
) {
    val c = MochiKmpTheme.colors
    val host = LocalMochiDropdownHost.current
    var anchorRect by remember { mutableStateOf(Rect.Zero) }
    var activeId by remember { mutableIntStateOf(-1) }
    val isOwningOverlay = host?.activeRequest?.id == activeId && activeId != -1
    val safeIdx = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val currentText = options.getOrNull(safeIdx).orEmpty()
    val latestOptions by rememberUpdatedState(options)
    val latestSafeIdx by rememberUpdatedState(safeIdx)
    val latestOnSelect by rememberUpdatedState(onSelect)

    val chipBg = c.solidControlFillOnCard
    val latestChipBg by rememberUpdatedState(chipBg)

    val onTriggerClick: () -> Unit = {
        val opts = latestOptions
        if (opts.isNotEmpty() && host != null) {
            if (isOwningOverlay) {
                host.requestClose()
            } else if (anchorRect != Rect.Zero) {
                activeId = host.open(
                    anchorRect = anchorRect,
                    anchorColor = latestChipBg,
                    options = opts,
                    selectedIndex = latestSafeIdx,
                    onSelect = { idx -> latestOnSelect(idx) },
                    onDismiss = { activeId = -1 },
                    anchorRectProvider = { anchorRect },
                    anchorColorProvider = { MochiKmpTheme.colors.solidControlFillOnCard },
                    anchorContent = { shownLabel ->
                        val tc = MochiKmpTheme.colors
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Text(
                                text = shownLabel,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = tc.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            MochiKmpIcon(
                                name = "chevrons-up-down",
                                size = 13.dp,
                                tint = tc.onSurfaceVariant,
                            )
                        }
                    },
                )
            }
        }
    }

    MochiKmpRow(
        title = title,
        leading = leading,
        trailing = {
            Row(
                modifier = Modifier
                    .onGloballyPositioned { anchorRect = it.boundsInRoot() }
                    .graphicsLayer { alpha = if (isOwningOverlay) 0f else 1f }
                    .height(34.dp)
                    .clip(RoundedCornerShape(50))
                    .background(chipBg)
                    .animateContentSize(animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onTriggerClick,
                    )
                    .padding(start = 12.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier.animateContentSize(
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                    ),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    // Hidden target sizer commits new width on frame 0 so long<->short switches
                    // glide smoothly in sync with dropdown closing instead of waiting for crossfade exit!
                    Text(
                        text = currentText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        modifier = Modifier.graphicsLayer { alpha = 0f },
                    )
                    MochiKmpBlurCrossfade(
                        targetState = currentText,
                        blurRadius = 4.dp,
                        hiddenScale = 0.88f,
                        contentAlignment = Alignment.CenterEnd,
                        modifier = Modifier.wrapContentWidth(align = Alignment.End, unbounded = true),
                    ) { label ->
                        Text(
                            text = label,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MochiKmpTheme.colors.onSurface,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                MochiKmpIcon(
                    name = "chevrons-up-down",
                    size = 13.dp,
                    tint = c.onSurfaceVariant,
                )
            }
        },
        showDivider = showDivider,
        onClick = onTriggerClick,
    )
}

/**
 * Anchored top-bar icon button whose circle morphs seamlessly into the expanded menu!
 */
@Composable
fun MochiKmpBarIconDropdown(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    icon: @Composable () -> Unit,
) {
    val c = MochiKmpTheme.colors
    val host = LocalMochiDropdownHost.current
    var anchorRect by remember { mutableStateOf(Rect.Zero) }
    var activeId by remember { mutableIntStateOf(-1) }
    val isOwningOverlay = host?.activeRequest?.id == activeId && activeId != -1
    val latestOptions by rememberUpdatedState(options)
    val latestSelected by rememberUpdatedState(selectedIndex)
    val latestOnSelect by rememberUpdatedState(onSelect)

    MochiKmpBarIconButton(
        onClick = {
            val opts = latestOptions
            if (opts.isEmpty() || host == null) return@MochiKmpBarIconButton
            if (isOwningOverlay) {
                host.requestClose()
            } else if (anchorRect != Rect.Zero) {
                activeId = host.open(
                    anchorRect = anchorRect,
                    anchorColor = c.dropdownPanel,
                    options = opts,
                    selectedIndex = latestSelected,
                    onSelect = { idx -> latestOnSelect(idx) },
                    onDismiss = { activeId = -1 },
                    anchorColorProvider = { MochiKmpTheme.colors.dropdownPanel },
                    anchorContent = { icon() },
                )
            }
        },
        modifier = Modifier
            .onGloballyPositioned { anchorRect = it.boundsInRoot() }
            .graphicsLayer { alpha = if (isOwningOverlay) 0f else 1f },
    ) {
        icon()
    }
}

/**
 * Anchored tonal pill dropdown button that morphs seamlessly into the expanded menu!
 */
@Composable
fun MochiKmpDropdownButton(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    fallbackLabel: String = "全部",
) {
    val c = MochiKmpTheme.colors
    val host = LocalMochiDropdownHost.current
    var anchorRect by remember { mutableStateOf(Rect.Zero) }
    var activeId by remember { mutableIntStateOf(-1) }
    val isOwningOverlay = host?.activeRequest?.id == activeId && activeId != -1
    val safeIdx = selectedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    val label = options.getOrNull(safeIdx) ?: fallbackLabel
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val latestOptions by rememberUpdatedState(options)
    val latestSafeIdx by rememberUpdatedState(safeIdx)
    val latestOnSelect by rememberUpdatedState(onSelect)
    val chipBg = c.solidControlFillOnCard
    val latestChipBg by rememberUpdatedState(chipBg)

    Row(
        modifier = Modifier
            .onGloballyPositioned { anchorRect = it.boundsInRoot() }
            .graphicsLayer { alpha = if (isOwningOverlay) 0f else 1f }
            .mochiPressScale(pressed, 0.94f)
            .clip(RoundedCornerShape(50))
            .background(chipBg)
            .animateContentSize(animationSpec = spring(dampingRatio = 0.76f, stiffness = 380f))
            .clickable(interactionSource = interaction, indication = null) {
                val opts = latestOptions
                if (opts.isEmpty() || host == null) return@clickable
                if (isOwningOverlay) {
                    host.requestClose()
                } else if (anchorRect != Rect.Zero) {
                    activeId = host.open(
                        anchorRect = anchorRect,
                        anchorColor = latestChipBg,
                        options = opts,
                        selectedIndex = latestSafeIdx,
                        onSelect = { idx -> latestOnSelect(idx) },
                        onDismiss = { activeId = -1 },
                        anchorRectProvider = { anchorRect },
                        anchorColorProvider = { MochiKmpTheme.colors.solidControlFillOnCard },
                        anchorContent = { shownLabel ->
                            val tc = MochiKmpTheme.colors
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Text(
                                    text = shownLabel.ifEmpty { fallbackLabel },
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = tc.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                MochiKmpIcon(
                                    name = "chevrons-up-down",
                                    size = 13.dp,
                                    tint = tc.onSurfaceVariant,
                                )
                            }
                        },
                    )
                }
            }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier.animateContentSize(
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
            ),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.graphicsLayer { alpha = 0f },
            )
            MochiKmpBlurCrossfade(
                targetState = label,
                blurRadius = 4.dp,
                hiddenScale = 0.88f,
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.wrapContentWidth(align = Alignment.End, unbounded = true),
            ) { shown ->
                Text(
                    text = shown,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = MochiKmpTheme.colors.onSurface,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }
        MochiKmpIcon(
            name = "chevrons-up-down",
            size = 13.dp,
            tint = c.onSurfaceVariant,
        )
    }
}

/**
 * Pure Compose Multiplatform swipe-left-to-delete row (matches MochiSwipeRow).
 */
@Composable
fun MochiKmpSwipeRow(
    onDelete: () -> Unit,
    deleteLabel: String = "删除",
    content: @Composable () -> Unit,
) {
    val c = MochiKmpTheme.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = rememberMochiHaptic()
    val revealWidthDp = 76.dp
    val revealPx = with(density) { revealWidthDp.toPx() }
    val offsetX = remember { Animatable(0f) }
    var crossedFullDelete by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        val revealProgress = (-offsetX.value / revealPx).coerceIn(0f, 1.35f)
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(c.error.copy(alpha = (0.12f * revealProgress).coerceIn(0f, 0.2f))),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                modifier = Modifier
                    .width(revealWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val s = (0.76f + 0.24f * revealProgress.coerceAtMost(1.1f))
                        scaleX = s
                        scaleY = s
                        alpha = revealProgress.coerceIn(0f, 1f)
                    }
                    .background(c.error)
                    .clickable {
                        haptic(MochiHapticKind.Confirm)
                        scope.launch {
                            offsetX.snapTo(0f)
                            onDelete()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = deleteLabel,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .background(c.surfaceCard)
                .pointerInput(revealPx) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            val next = (offsetX.value + dragAmount).coerceIn(-revealPx * 1.48f, 0f)
                            if (next != offsetX.value) {
                                change.consume()
                                val nowFull = next < -revealPx * 1.25f
                                if (nowFull != crossedFullDelete) {
                                    crossedFullDelete = nowFull
                                    haptic(if (nowFull) MochiHapticKind.Confirm else MochiHapticKind.Tick)
                                }
                                scope.launch { offsetX.snapTo(next) }
                            }
                        },
                        onDragEnd = {
                            crossedFullDelete = false
                            scope.launch {
                                when {
                                    offsetX.value < -revealPx * 1.25f -> {
                                        haptic(MochiHapticKind.Confirm)
                                        offsetX.snapTo(0f)
                                        onDelete()
                                    }
                                    offsetX.value < -revealPx * 0.45f -> {
                                        offsetX.animateTo(-revealPx, spring(dampingRatio = 0.68f, stiffness = 440f))
                                    }
                                    else -> {
                                        offsetX.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 440f))
                                    }
                                }
                            }
                        },
                        onDragCancel = {
                            crossedFullDelete = false
                            scope.launch {
                                offsetX.animateTo(0f, spring(dampingRatio = 0.68f, stiffness = 440f))
                            }
                        },
                    )
                },
        ) {
            content()
        }
    }
}

/**
 * Interactive Calendar Date Picker Pill Field rendered via full-screen root modal overlay.
 */
@Composable
fun MochiKmpDateField(
    date: CampusDate,
    onDateChange: (CampusDate) -> Unit,
) {
    val c = MochiKmpTheme.colors
    val modalHost = LocalMochiModalHost.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .mochiPressScale(pressed, 0.94f)
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceContainerLow)
            .clickable(interactionSource = interaction, indication = null) {
                modalHost?.show { dismiss ->
                    var viewYear by remember { mutableIntStateOf(date.year) }
                    var viewMonth by remember { mutableIntStateOf(date.month) }
                    var picked by remember { mutableStateOf(date) }
                    val firstOfMonth = CampusDate(viewYear, viewMonth, 1)
                    val leadingEmpty = firstOfMonth.dayOfWeek() - 1
                    val totalDays = CampusDate.daysInMonth(viewYear, viewMonth)
                    val weekdays = listOf("一", "二", "三", "四", "五", "六", "日")
                    val mc = MochiKmpTheme.colors

                    MochiKmpDialog(
                        visible = true,
                        onDismissRequest = dismiss,
                        title = "选择日期",
                        buttons = listOf(
                            MochiKmpDialogButton("取消", onClick = dismiss),
                            MochiKmpDialogButton("确定", primary = true, onClick = {
                                onDateChange(picked)
                                dismiss()
                            }),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MochiKmpBarIconButton(onClick = {
                                if (viewMonth == 1) { viewYear--; viewMonth = 12 } else viewMonth--
                            }) { MochiKmpIcon("chevron-left", size = 16.dp, tint = mc.onSurface) }
                            Text("${viewYear}年 ${viewMonth}月", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = mc.onSurface)
                            MochiKmpBarIconButton(onClick = {
                                if (viewMonth == 12) { viewYear++; viewMonth = 1 } else viewMonth++
                            }) { MochiKmpIcon("chevron-right", size = 16.dp, tint = mc.onSurface) }
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            weekdays.forEach { w ->
                                Text(w, fontSize = 12.sp, color = mc.onSurfaceVariant, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                            }
                        }
                        val rows = (leadingEmpty + totalDays + 6) / 7
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (r in 0 until rows) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    for (col in 0 until 7) {
                                        val dayNum = r * 7 + col - leadingEmpty + 1
                                        if (dayNum in 1..totalDays) {
                                            val cellDate = CampusDate(viewYear, viewMonth, dayNum)
                                            val selected = cellDate == picked
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(34.dp)
                                                    .clip(CircleShape)
                                                    .background(if (selected) mc.primary else Color.Transparent)
                                                    .clickable { picked = cellDate },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    fontSize = 13.sp,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selected) mc.onPrimary else mc.onSurface,
                                                )
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f).height(34.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = "${date.year}年${date.month}月${date.day}日",
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = c.primary,
        )
    }
}

/**
 * Interactive Time Picker Pill Field rendered via full-screen root modal overlay.
 */
@Composable
fun MochiKmpTimeField(
    time: CampusTime,
    onTimeChange: (CampusTime) -> Unit,
) {
    val c = MochiKmpTheme.colors
    val modalHost = LocalMochiModalHost.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .mochiPressScale(pressed, 0.94f)
            .clip(RoundedCornerShape(10.dp))
            .background(c.surfaceContainerLow)
            .clickable(interactionSource = interaction, indication = null) {
                modalHost?.show { dismiss ->
                    var h by remember { mutableIntStateOf(time.hour) }
                    var m by remember { mutableIntStateOf(time.minute) }
                    val haptic = rememberMochiHaptic()
                    val mc = MochiKmpTheme.colors

                    MochiKmpDialog(
                        visible = true,
                        onDismissRequest = dismiss,
                        title = "选择时间",
                        buttons = listOf(
                            MochiKmpDialogButton("取消", onClick = dismiss),
                            MochiKmpDialogButton("确定", primary = true, onClick = {
                                onTimeChange(CampusTime(h, m))
                                dismiss()
                            }),
                        ),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TimeStepperColumn("时", h, 0..23) { h = it; haptic(MochiHapticKind.Tick) }
                            Text(":", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = mc.onSurface)
                            TimeStepperColumn("分", m, 0..59, step = 5) { m = it; haptic(MochiHapticKind.Tick) }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("08:00" to CampusTime(8, 0), "14:00" to CampusTime(14, 0), "19:00" to CampusTime(19, 0), "23:59" to CampusTime(23, 59))
                                .forEach { (lbl, preset) ->
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(mc.surfaceContainerLow)
                                            .clickable {
                                                h = preset.hour
                                                m = preset.minute
                                                haptic(MochiHapticKind.Tick)
                                            }
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(lbl, fontSize = 12.sp, color = mc.onSurfaceVariant)
                                    }
                                }
                        }
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(
            text = time.toHHmm(),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = c.primary,
        )
    }
}

@Composable
private fun TimeStepperColumn(
    label: String,
    value: Int,
    range: IntRange,
    step: Int = 1,
    onChange: (Int) -> Unit,
) {
    val c = MochiKmpTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, fontSize = 12.sp, color = c.onSurfaceVariant)
        MochiKmpBarIconButton(onClick = {
            val next = if (value + step > range.last) range.first else value + step
            onChange(next)
        }) {
            MochiKmpIcon("plus", size = 16.dp, tint = c.onSurface)
        }
        Text(
            text = value.toString().padStart(2, '0'),
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = c.primary,
        )
        MochiKmpBarIconButton(onClick = {
            val next = if (value - step < range.first) range.last else value - step
            onChange(next)
        }) {
            Text("−", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = c.onSurface)
        }
    }
}

/**
 * Circular color dot trigger opening the full-screen Mochi 2D Spectrum Color Picker Sheet.
 */
@Composable
fun MochiKmpColorWell(
    color: Color,
    presets: List<Color>,
    onColorChange: (Color) -> Unit,
    title: String = "选择颜色",
) {
    val c = MochiKmpTheme.colors
    val modalHost = LocalMochiModalHost.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    Box(
        modifier = Modifier
            .mochiPressScale(pressed, 0.90f)
            .size(28.dp)
            .clip(CircleShape)
            .background(color)
            .border(2.dp, c.outlineVariant, CircleShape)
            .clickable(interactionSource = interaction, indication = null) {
                modalHost?.show { dismiss ->
                    MochiKmpSpectrumColorSheet(
                        title = title,
                        initialColor = color,
                        presets = presets,
                        onConfirm = { picked -> onColorChange(picked) },
                        onDismiss = dismiss,
                    )
                }
            },
    )
}

/**
 * Opens the full-screen Mochi 2D Spectrum Color Picker Sheet from anywhere (e.g. MochiKmpColorPalette `+` button).
 */
fun MochiModalOverlayController.showColorPickerSheet(
    title: String,
    initialColor: Color,
    presets: List<Color>,
    onConfirm: (Color) -> Unit,
) {
    show { dismiss ->
        MochiKmpSpectrumColorSheet(
            title = title,
            initialColor = initialColor,
            presets = presets,
            onConfirm = { picked -> onConfirm(picked) },
            onDismiss = dismiss,
        )
    }
}

/**
 * Authentic Mochi-style 2D SV Spectrum + Rainbow Hue Capsule Sheet rendered full-screen via LocalMochiModalHost,
 * with smooth spring slide-up open and slide-down close animations!
 */
@Composable
fun MochiKmpSpectrumColorSheet(
    title: String,
    initialColor: Color,
    presets: List<Color>,
    onConfirm: (Color) -> Unit,
    onDismiss: () -> Unit,
) {
    val c = MochiKmpTheme.colors
    val haptic = rememberMochiHaptic()
    val scope = rememberCoroutineScope()
    val modalHost = LocalMochiModalHost.current
    val initHsv = remember(initialColor) { rgbToHsv(initialColor) }
    var hue by remember { mutableFloatStateOf(initHsv[0]) }
    var sat by remember { mutableFloatStateOf(initHsv[1]) }
    var value by remember { mutableFloatStateOf(initHsv[2]) }
    var sheetVisible by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    val currentColor = hsvToColor(hue, sat, value)
    val pureHueColor = hsvToColor(hue, 1f, 1f)

    fun closeAnimated(afterClose: (() -> Unit)? = null) {
        if (closing) return
        closing = true
        sheetVisible = false
        scope.launch {
            delay(220L)
            afterClose?.invoke()
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        sheetVisible = true
    }

    LaunchedEffect(modalHost?.dismissing) {
        if (modalHost?.dismissing == true) {
            closeAnimated()
        }
    }

    MochiKmpBottomSheet(
        visible = sheetVisible,
        onDismissRequest = { closeAnimated() },
        title = title,
        actions = {
            MochiKmpBarIconButton(
                filled = true,
                onClick = {
                    haptic(MochiHapticKind.Confirm)
                    onConfirm(currentColor)
                    closeAnimated()
                },
            ) {
                MochiKmpIcon("check", tint = c.onPrimary, size = 18.dp, contentDescription = "应用")
            }
        },
    ) {
        // 2D Saturation / Brightness Spectrum Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(20.dp))
                .border(0.8.dp, c.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(20.dp))
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        sat = (pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        value = (1f - pos.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        haptic(MochiHapticKind.Tick)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        sat = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        value = (1f - change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pureHueColor)))
                drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                val cx = sat * size.width
                val cy = (1f - value) * size.height
                drawCircle(color = Color.Black.copy(alpha = 0.30f), radius = 14.dp.toPx(), center = Offset(cx, cy + 1.5.dp.toPx()))
                drawCircle(color = Color.White, radius = 13.dp.toPx(), center = Offset(cx, cy))
                drawCircle(color = currentColor, radius = 10.dp.toPx(), center = Offset(cx, cy))
            }
        }

        // Smooth Rainbow Hue Capsule Slider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(50))
                .border(0.8.dp, c.outlineVariant.copy(alpha = 0.7f), RoundedCornerShape(50))
                .pointerInput(Unit) {
                    detectTapGestures { pos ->
                        hue = ((pos.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)) * 360f
                        haptic(MochiHapticKind.Tick)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        hue = ((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)) * 360f
                    }
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(
                            Color(0xFFFF0000),
                            Color(0xFFFFFF00),
                            Color(0xFF00FF00),
                            Color(0xFF00FFFF),
                            Color(0xFF0000FF),
                            Color(0xFFFF00FF),
                            Color(0xFFFF0000),
                        ),
                    ),
                )
                val pad = 17.dp.toPx()
                val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                val tx = pad + (hue / 360f).coerceIn(0f, 1f) * usable
                val ty = size.height * 0.5f
                drawCircle(color = Color.Black.copy(alpha = 0.25f), radius = 13.dp.toPx(), center = Offset(tx, ty + 1.dp.toPx()))
                drawCircle(color = Color.White, radius = 12.dp.toPx(), center = Offset(tx, ty))
                drawCircle(color = pureHueColor, radius = 9.dp.toPx(), center = Offset(tx, ty))
                drawCircle(color = Color.Black.copy(alpha = 0.12f), radius = 12.dp.toPx(), center = Offset(tx, ty), style = Stroke(1.dp.toPx()))
            }
        }

        // Live preview card + Hex badge
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(c.surfaceContainerLow)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(currentColor)
                        .border(1.5.dp, c.outlineVariant, CircleShape),
                )
                Column {
                    Text("当前颜色", fontSize = 12.sp, color = c.onSurfaceVariant)
                    Text(
                        text = colorToHexKmp(currentColor),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = c.onSurface,
                    )
                }
            }
            MochiKmpButton(
                text = "应用配色",
                primary = true,
                onClick = {
                    haptic(MochiHapticKind.Confirm)
                    onConfirm(currentColor)
                },
            )
        }

        // Quick preset swatches
        if (presets.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                presets.forEach { swatch ->
                    val selected = colorToHexKmp(swatch) == colorToHexKmp(currentColor)
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .then(if (selected) Modifier.border(2.5.dp, c.onSurface, CircleShape) else Modifier)
                            .clickable {
                                val hsv = rgbToHsv(swatch)
                                hue = hsv[0]
                                sat = hsv[1]
                                value = hsv[2]
                                haptic(MochiHapticKind.Click)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) MochiKmpIcon("check", size = 14.dp, tint = Color.White)
                    }
                }
            }
        }
    }
}

private fun rgbToHsv(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val mx = max(r, max(g, b))
    val mn = min(r, min(g, b))
    val d = mx - mn
    val v = mx
    val s = if (mx == 0f) 0f else d / mx
    val h = if (d == 0f) {
        220f
    } else {
        when (mx) {
            r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
            g -> ((b - r) / d + 2f) * 60f
            else -> ((r - g) / d + 4f) * 60f
        }
    }
    return floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
}

private fun hsvToColor(h: Float, s: Float, v: Float): Color {
    val c = v * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}
