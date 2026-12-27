// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiPressStyle
import ui.feice.mochi.basic.MochiStyle
import ui.feice.mochi.effect.content.nestedLayerAlphaStrategy
import ui.feice.mochi.effect.elastic.rememberMochiRubberBandState
import ui.feice.mochi.effect.elastic.rubberStretched
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.mask.MochiFadeEdges
import ui.feice.mochi.effect.mask.ScrollFadeAmount
import ui.feice.mochi.effect.mask.mochiFadeMask
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.gesture.keepOnSecondaryClick
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lerp
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.stringResource

/** 子菜单打开时父级菜单缩小的比例（照 Cirro PopupMenu 的 0.06）。 */
internal const val SubmenuParentShrink = 0.06f

/** 子菜单打开时父级菜单压暗的不透明度（照 Cirro PopupMenu 的 0.05）。 */
internal const val SubmenuParentDim = 0.05f

/** 子菜单相对父项上沿的轻微上移重叠量（照 Cirro PopupMenu 的 12dp）。 */
internal val SubmenuOverlap = 12.dp

/** 绕指定锚点缩放矩形，用来实现父菜单退后缩放而不让玻璃背景跟着缩放。 */
internal fun Rect.scaledAround(pivot: Offset, scale: Float): Rect = if (scale == 1f) {
    this
} else {
    Rect(
        left = pivot.x + (left - pivot.x) * scale,
        top = pivot.y + (top - pivot.y) * scale,
        right = pivot.x + (right - pivot.x) * scale,
        bottom = pivot.y + (bottom - pivot.y) * scale,
    )
}

/** 计算父菜单中第 [index] 行在浮层坐标系里的矩形，作为二级菜单水滴融球展开的起点。 */
internal fun submenuSourceRowRect(
    parentTarget: Rect,
    index: Int,
    px: MochiPx,
    headerPx: Float,
    scroll: Float,
    items: List<MochiItem>? = null,
): Rect {
    val left = parentTarget.left + px.panelPadding
    val right = max(left + 1f, parentTarget.right - px.panelPadding)
    val minTop = parentTarget.top + px.panelPadding + headerPx
    val maxTop = max(minTop, parentTarget.bottom - px.panelPadding - px.itemHeight)
    val rowOffset = items?.itemTopPx(index, px.itemHeight, px.dividerSpace) ?: (index * px.itemHeight)
    val top = (minTop + rowOffset - scroll).coerceIn(minTop, maxTop)
    val bottom = min(parentTarget.bottom - px.panelPadding, top + px.itemHeight).coerceAtLeast(top + 1f)
    return Rect(left, top, right, bottom)
}

/**
 * 计算二级菜单展开后的目标矩形（照 Cirro popupSubmenuTarget）：
 * 宽度保持与父菜单一致，上沿从触发项略微上移 [overlapPx] 后夹进安全区，不因列表长短突然反向翻转。
 */
internal fun computeSubmenuTarget(
    parentTarget: Rect,
    sourceRow: Rect,
    container: Size,
    itemCount: Int,
    px: MochiPx,
    safeTop: Float,
    safeBottom: Float,
    overlapPx: Float,
    contentHeight: Float? = null,
    dividerCount: Int = 0,
): Rect {
    val maxW = (container.width - px.margin * 2f).coerceAtLeast(1f)
    val w = min(parentTarget.width, maxW)
    val ceil = safeTop + px.margin
    val floor = container.height - safeBottom - px.margin
    val minH = px.itemHeight + px.panelPadding * 2f
    val maxH = (floor - ceil).coerceAtLeast(1f)
    val wanted = contentHeight ?: (itemCount * px.itemHeight + dividerCount * px.dividerSpace + px.panelPadding * 2f)
    val h = min(max(wanted, minH), maxH)
    val left = parentTarget.left.coerceIn(px.margin, max(px.margin, container.width - px.margin - w))
    val top = (sourceRow.top - overlapPx).coerceIn(ceil, max(ceil, floor - h))
    return Rect(left, top, left + w, top + h)
}

/** 按路径从最新的一级菜单项树里取到对应的父项（选中打勾变化时可实时刷新）。 */
internal fun resolveSubmenuItem(rootItems: List<MochiItem>, path: List<Int>): MochiItem? {
    var list = rootItems
    var current: MochiItem? = null
    for (index in path) {
        current = list.getOrNull(index) ?: return null
        list = current.submenu ?: emptyList()
    }
    return current
}

@Stable
internal class SubmenuPage(
    val path: List<Int>,
    val fallbackParent: MochiItem,
    val parentTarget: Rect,
    val sourceBounds: Rect,
    val allowPanel: Boolean,
) {
    val progress = Animatable(0f)
    var closeFrom by mutableStateOf<Float?>(null)
    var exiting by mutableStateOf(false)
    val controller = MochiController()
    var settledProvider: () -> Float = { progress.value.coerceIn(0f, 1f) }
    var revealProvider: () -> Float = { progress.value.coerceIn(0f, 1f) }
    var contentAlphaProvider: () -> Float = { progress.value.coerceIn(0f, 1f) }
    var surfaceAlphaProvider: () -> Float = { progress.value.coerceIn(0f, 1f) }
    var panelBoundsProvider: () -> Rect = { sourceBounds }

    fun currentSettled(): Float = settledProvider()

    fun currentReveal(): Float = revealProvider()

    fun currentContentAlpha(): Float = contentAlphaProvider()

    fun currentSurfaceAlpha(): Float = surfaceAlphaProvider()

    fun currentPanelBounds(): Rect = panelBoundsProvider()

    fun beginClose() {
        if (exiting) return
        closeFrom = progress.value.coerceAtLeast(1e-3f)
        exiting = true
        controller.hover = -1
        controller.pointer = null
    }

    fun reopen() {
        if (!exiting) return
        exiting = false
    }
}

@Stable
internal class SubmenuStack {
    var pages by mutableStateOf<List<SubmenuPage>>(emptyList())
        private set

    val hasActive: Boolean get() = pages.any { !it.exiting }

    val anyRunning: Boolean get() = pages.any { it.progress.isRunning }

    fun open(depth: Int, itemIndex: Int, parentItem: MochiItem, parentTarget: Rect, sourceBounds: Rect, allowPanel: Boolean) {
        val parentPath = if (depth == 0) emptyList() else pages.getOrNull(depth - 1)?.path ?: return
        val nextPath = parentPath + itemIndex
        val existing = pages.getOrNull(depth)
        if (existing != null && existing.path == nextPath && existing.exiting) {
            existing.reopen()
            return
        }
        pages = pages.take(depth) + SubmenuPage(nextPath, parentItem, parentTarget, sourceBounds, allowPanel)
    }

    /** 收起最顶层的活动子菜单；没有活动子菜单时返回 false。 */
    fun popTop(): Boolean {
        val active = pages.lastOrNull { !it.exiting } ?: return false
        active.beginClose()
        return true
    }

    fun closeFrom(page: SubmenuPage) {
        val idx = pages.indexOf(page)
        if (idx < 0) return
        for (i in idx until pages.size) pages[i].beginClose()
    }

    fun remove(page: SubmenuPage) {
        val idx = pages.indexOf(page)
        if (idx < 0) return
        pages = pages.take(idx)
    }

    fun clear() {
        pages = emptyList()
    }
}

/**
 * 独立叠在父菜单之上的二级菜单浮层：
 * - 样式与交互层级模仿 Cirro PopupMenu：保留父项作为首行（带 0°→90° 旋转箭头）+ 分割线 + 子项；
 *   更深一级子菜单打开时自身也按同样规则缩小 6% 并压暗 5%。
 * - 展开与收起动画直接复用一级菜单的水滴融球（[morphOpen] / [morphClose]），以触发它的父项行为起点。
 */
@Composable
internal fun SubmenuSurface(
    page: SubmenuPage,
    depth: Int,
    child: SubmenuPage?,
    rootItems: List<MochiItem>,
    rootExpanded: Boolean,
    rootTarget: Rect,
    rootFrame: () -> DropdownFrame,
    rootSettled: () -> Float,
    rootReveal: () -> Float,
    overlayOrigin: Offset,
    containerSize: Size,
    safeTop: Float,
    safeBottom: Float,
    style: MochiStyle,
    px: MochiPx,
    motion: MochiMotion,
    elastic: Float,
    reduceMotion: Boolean,
    glass: GlassFill?,
    liquidGlass: Boolean,
    interactive: Boolean,
    isTopActive: Boolean,
    contentPadding: PaddingValues,
    onTickHaptic: () -> Unit,
    onOpenChild: (depth: Int, itemIndex: Int, item: MochiItem, parentTarget: Rect, sourceRow: Rect) -> Unit,
    onLeafSelect: (MochiItem) -> Unit,
    onRequestClosePage: () -> Unit,
    onCloseMenu: () -> Unit,
    onRemove: () -> Unit,
) {
    val density = LocalDensity.current
    val dens = density.density
    val scope = rememberCoroutineScope()
    val submenuTitle = stringResource(MochiString.Submenu)
    val liveParent = resolveSubmenuItem(rootItems, page.path) ?: page.fallbackParent
    val customPanel = if (page.allowPanel) liveParent.panel else null
    val childItems = liveParent.submenu ?: emptyList()
    val headerItem = remember(liveParent) { MochiItem.submenuHeader(liveParent) }
    val shownItems = remember(headerItem, childItems, customPanel) {
        if (customPanel != null) emptyList() else listOf(headerItem) + childItems
    }
    var panelContentHeight by remember(page) { mutableFloatStateOf(0f) }
    val overlapPx = with(density) { SubmenuOverlap.toPx() }
    val target = computeSubmenuTarget(
        parentTarget = page.parentTarget,
        sourceRow = page.sourceBounds,
        container = containerSize,
        itemCount = shownItems.size,
        px = px,
        safeTop = safeTop,
        safeBottom = safeBottom,
        overlapPx = overlapPx,
        contentHeight = customPanel?.let {
            if (panelContentHeight > 0f) panelContentHeight else px.itemHeight * 3f + px.panelPadding * 2f
        },
        dividerCount = shownItems.totalDividers(),
    )
    val viewport = target.height - px.panelPadding * 2f
    val controller = page.controller
    val scroller = remember(controller, density) { DropdownScroller(controller, scope, density) }
    DisposableEffect(scroller) { onDispose { scroller.stop(hold = false) } }

    val currentShown by rememberUpdatedState(shownItems)
    val shownContentHeight = shownItems.itemsContentHeightPx(px.itemHeight, px.dividerSpace)
    controller.itemCount = shownItems.size
    controller.itemHeightPx = px.itemHeight
    controller.dividerSpacePx = px.dividerSpace
    controller.items = shownItems
    controller.paddingPx = px.panelPadding
    controller.headerPx = 0f
    controller.contentReady = { page.currentSettled() > 0.3f || reduceMotion }
    controller.isItemEnabled = { i -> currentShown.getOrNull(i)?.let { it.back || it.itemEnabled } != false }
    SideEffect {
        controller.panelOnScreen = target.translate(overlayOrigin)
        controller.upward = target.center.y < page.sourceBounds.center.y
        controller.maxScroll = max(0f, shownContentHeight - viewport)
        scroller.viewport = viewport
    }

    val currentOnTick by rememberUpdatedState(onTickHaptic)
    LaunchedEffect(controller) {
        snapshotFlow { controller.hover }.collect {
            if (it >= 0 && controller.dragging) {
                controller.tickedInGesture = true
                currentOnTick()
            }
        }
    }

    val barAlpha = rememberMenuScrollbarAlpha(controller)

    val glowSpec = remember(style.glowColor) { MochiGlowSpec(style.glowColor) }
    val glow = rememberMochiGlowState(glowSpec, pointer = { controller.touchOnScreen })
    val renderer = rememberMochiMetaballRenderer()
    val shadows = MochiTheme.shadows
    val rubber = rememberMochiRubberBandState(
        pointer = { controller.pointer },
        bounds = { controller.panelOnScreen },
        maxPull = style.rubberMax,
        adjust = { towardButtonResist(it, controller.upward) },
    )

    val currentOnRemove by rememberUpdatedState(onRemove)
    val needsMeasure = customPanel != null
    LaunchedEffect(page.exiting, rootExpanded, reduceMotion) {
        if (!rootExpanded) return@LaunchedEffect
        if (!page.exiting) {
            if (needsMeasure && panelContentHeight <= 0f) {
                snapshotFlow { panelContentHeight > 0f }.first { it }
            }
            if (reduceMotion) {
                page.closeFrom = null
                page.progress.snapTo(1f)
                return@LaunchedEffect
            }
            val closing = page.closeFrom
            if (closing != null && page.progress.value > 0f) {
                page.progress.snapTo(morphReopenProgress(closing, page.progress.value))
            }
            page.closeFrom = null
            val ms = (MorphOpenSeconds * 1000f * (1f - page.progress.value)).toInt().coerceAtLeast(1)
            page.progress.animateTo(1f, tween(ms, easing = LinearEasing))
        } else {
            if (reduceMotion) {
                page.progress.snapTo(0f)
                currentOnRemove()
                return@LaunchedEffect
            }
            if (page.closeFrom == null) page.closeFrom = page.progress.value.coerceAtLeast(1e-3f)
            val ms = (MorphCloseSeconds * 1000f).toInt()
            page.progress.animateTo(0f, tween(ms, easing = LinearEasing))
            if (page.exiting) currentOnRemove()
        }
    }

    val morphState = remember(page, target, px, dens, reduceMotion) {
        derivedStateOf {
            val v = page.progress.value
            if (reduceMotion) {
                val c = v.coerceIn(0f, 1f)
                return@derivedStateOf MorphFrame(
                    platter = target,
                    radius = px.panelRadius,
                    droplet = page.sourceBounds,
                    blend = 0f,
                    settled = c,
                    reveal = c,
                    blur = 0f,
                    contentScale = 1f,
                    glyphAlpha = 0f,
                    glyphBlur = 0f,
                    absorbed = 1f - c,
                )
            }
            val from = page.closeFrom
            if (from == null) {
                morphOpen(v.coerceIn(0f, 1f) * MorphOpenSeconds, page.sourceBounds, target, px.panelRadius, dens)
            } else {
                val t = (1f - v / from).coerceIn(0f, 1f) * MorphCloseSeconds
                morphClose(t, if (from >= 1f) null else from * MorphOpenSeconds, page.sourceBounds, target, px.panelRadius, dens)
            }
        }
    }
    val currentRootExpanded by rememberUpdatedState(rootExpanded)
    val currentRootFrame by rememberUpdatedState(rootFrame)
    val currentRootSettled by rememberUpdatedState(rootSettled)
    val currentRootReveal by rememberUpdatedState(rootReveal)

    fun computeRootSurfaceFade(): Float = if (currentRootExpanded) {
        1f
    } else {
        smoothstep(0.15f, 0.55f, currentRootSettled().coerceIn(0f, 1f))
    }

    fun computeSurfaceAlpha(m: MorphFrame): Float = smoothstep(0f, 0.18f, m.settled) * (1f - m.absorbed) * computeRootSurfaceFade()

    val innerRadiusPx = with(density) { (style.panelCornerRadius - style.panelPadding).coerceAtLeast(4.dp).toPx() }
    val frameState = remember(page, target, child, px, elastic, reduceMotion, innerRadiusPx) {
        derivedStateOf {
            val m = morphState.value
            val childSettled = (child?.currentSettled() ?: 0f).coerceIn(0f, 1f)
            val shrink = if (reduceMotion) 1f else 1f - SubmenuParentShrink * childSettled
            val k = m.settled * elastic
            val stretched = m.platter.rubberStretched(Offset(rubber.pull.x * k, rubber.pull.y * k))
            val basePanel = stretched.scaledAround(target.topLeft, shrink)
            val baseRadius = m.radius * shrink
            val pill = min(m.droplet.width, m.droplet.height) / 2f
            val ratio = m.droplet.width / page.sourceBounds.width.coerceAtLeast(1f)
            val baseDropletCorner = min(pill, innerRadiusPx * ratio)
            if (currentRootExpanded) {
                DropdownFrame(m.droplet, baseDropletCorner, basePanel, baseRadius, m.blend, 1f, 1f, 0f)
            } else {
                val closeT = 1f - currentRootSettled().coerceIn(0f, 1f)
                val rf = currentRootFrame()
                val panel = lerp(basePanel, rf.panel, closeT)
                val panelRadius = lerp(baseRadius, rf.panelRadius, closeT)
                val droplet = lerp(m.droplet, rf.panel, closeT)
                val dropletPill = min(droplet.width, droplet.height) / 2f
                val dropletCorner = min(dropletPill, lerp(baseDropletCorner, rf.panelRadius, closeT))
                val blend = m.blend * (1f - closeT)
                DropdownFrame(droplet, dropletCorner, panel, panelRadius, blend, 1f, 1f, 0f)
            }
        }
    }
    val frame = { frameState.value }
    SideEffect {
        page.settledProvider = { morphState.value.settled }
        page.revealProvider = { morphState.value.reveal }
        page.contentAlphaProvider = {
            val m = morphState.value
            if (currentRootExpanded) m.reveal else m.reveal * currentRootReveal().coerceIn(0f, 1f)
        }
        page.surfaceAlphaProvider = { computeSurfaceAlpha(morphState.value) }
        page.panelBoundsProvider = { frameState.value.panel }
    }
    val targetFrame = remember(target, px) { DropdownFrame(target, px.panelRadius, target, px.panelRadius, 0f, 1f, 1f, 0f) }
    val clipShapeCache = remember(page) { PanelClipShapeCache() }

    val currentTarget by rememberUpdatedState(target)
    val currentOnOpenChild by rememberUpdatedState(onOpenChild)
    val currentOnLeafSelect by rememberUpdatedState(onLeafSelect)
    val currentOnRequestClose by rememberUpdatedState(onRequestClosePage)
    val handleRowSelect: (Int) -> Unit = remember(page, depth, controller, px) {
        { i ->
            val item = currentShown.getOrNull(i)
            when {
                item == null || (!item.back && !item.itemEnabled) -> Unit

                item.back -> {
                    currentOnTick()
                    controller.hover = -1
                    currentOnRequestClose()
                }

                item.submenu != null || (page.allowPanel && item.panel != null) -> {
                    currentOnTick()
                    controller.hover = -1
                    val childIdx = i - 1
                    val rowRect = submenuSourceRowRect(currentTarget, i, px, 0f, controller.scroll, items = currentShown)
                    currentOnOpenChild(depth, childIdx, item, currentTarget, rowRect)
                }

                else -> currentOnLeafSelect(item)
            }
        }
    }

    val acceptsInput = interactive && isTopActive && !page.exiting && rootExpanded

    Box(Modifier.fillMaxSize(), contentAlignment = AbsoluteAlignment.TopLeft) {
        val sweep = remember(page.sourceBounds, target, rootTarget, px) {
            val margin = px.rubberMax + 0.1f * max(target.width, target.height)
            page.sourceBounds.unionWith(target).unionWith(rootTarget).inflate(margin)
        }
        // 1) 融球 shader 层（非液态玻璃模式）
        if (!liquidGlass) {
            val metaballColors = remember(style) { MochiMetaballColors(style.panelColor, style.panelColor, style.shadowColor) }
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer()
                    .drawBehind {
                        val m = morphState.value
                        val surfaceAlpha = computeSurfaceAlpha(m)
                        if (surfaceAlpha <= 0.001f) return@drawBehind
                        val f = frame()
                        val colors = if (surfaceAlpha < 0.999f) {
                            val fill = style.panelColor.copy(alpha = style.panelColor.alpha * surfaceAlpha)
                            MochiMetaballColors(fill, fill, style.shadowColor)
                        } else {
                            metaballColors
                        }
                        val shadowVis = (m.settled * surfaceAlpha).coerceIn(0f, 1f)
                        val dark = style.panelColor.luminance() < 0.5f
                        val shadow = lerp(shadows.rest, shadows.floating, m.settled).resolve(this, dark, shadowVis)
                        drawMochiMetaball(
                            renderer,
                            f.metaball,
                            colors,
                            shadow,
                            style.g2Smoothing,
                            glow,
                            glowOrigin = overlayOrigin,
                        )
                    },
            )
        } else if (glass != null) {
            // 1b) 液态玻璃模式：复用与一级菜单相同的 LiquidPanelGlass + 水滴光滑并集
            LiquidPanelGlass(
                glass = glass,
                frame = frame,
                corner = style.panelCornerRadius,
                group = { frame().button },
                smooth = { frame().fuse },
                sweep = { sweep },
                recipeSide = { min(target.width, target.height) },
                shadowScale = { morphState.value.settled },
                freezeBackdrop = AlwaysFreezeBackdrop,
            ) {
                computeSurfaceAlpha(morphState.value)
            }
        }

        // 2) 非液态玻璃的面板玻璃移出裁剪盒之外，避免切掉外投影与 G2 超圆肩部高光
        if (glass != null && !liquidGlass) {
            with(density) {
                Box(Modifier.absoluteOffset { target.topLeft.round() }.size(target.width.toDp(), target.height.toDp())) {
                    PanelGlass(
                        glass,
                        target,
                        frame,
                        style.panelCornerRadius,
                        sweep = { sweep },
                        freezeBackdrop = AlwaysFreezeBackdrop,
                    ) {
                        val m = morphState.value
                        m.settled * (1f - m.absorbed) * computeRootSurfaceFade()
                    }
                }
            }
        }

        // 3) 子菜单内容：裁切到当前水滴融球托盘轮廓，并保留按住滑选、滚动与回弹
        // 动画期间仅量化尺寸以复用裁剪路径，始终保持 G2 连续圆角。
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val f = frame()
                    val moving = page.progress.isRunning ||
                        page.progress.value < 0.995f ||
                        abs(rubber.pull.x) > 0.5f ||
                        abs(rubber.pull.y) > 0.5f ||
                        child?.progress?.isRunning == true ||
                        !currentRootExpanded
                    clip = true
                    shape = clipShapeCache.get(
                        f.panel,
                        f.panelRadius,
                        style.g2Smoothing,
                        fast = moving,
                    )
                },
            contentAlignment = AbsoluteAlignment.TopLeft,
        ) {
            val hasCustomPanel = customPanel != null
            with(density) {
                Box(
                    Modifier
                        .absoluteOffset { target.topLeft.round() }
                        .size(target.width.toDp(), target.height.toDp())
                        .graphicsLayer {
                            val m = morphState.value
                            val f = frame()
                            val childSettled = (child?.currentSettled() ?: 0f).coerceIn(0f, 1f)
                            val shrink = if (reduceMotion) 1f else 1f - SubmenuParentShrink * childSettled
                            val rootScale = if (currentRootExpanded) {
                                1f
                            } else {
                                min(
                                    f.panel.width / target.width.coerceAtLeast(1f),
                                    f.panel.height / target.height.coerceAtLeast(1f),
                                ).coerceIn(0f, 1.2f)
                            }
                            val s = m.contentScale * shrink * rootScale
                            val moving = page.progress.isRunning ||
                                page.progress.value < 0.999f ||
                                child?.progress?.isRunning == true ||
                                !currentRootExpanded
                            alpha = if (currentRootExpanded) {
                                m.reveal
                            } else {
                                m.reveal * currentRootReveal().coerceIn(0f, 1f)
                            }
                            // 整个开合与父子联动动画期间全程锁定 Offscreen，避免跨越 scale = 1.0 时光栅化跳变
                            compositingStrategy = if (moving || abs(s - 1f) > 0.002f) {
                                CompositingStrategy.Offscreen
                            } else {
                                nestedLayerAlphaStrategy
                            }
                            scaleX = s
                            scaleY = s
                            translationX = f.panel.center.x - target.center.x
                            translationY = f.panel.center.y - target.center.y
                        }
                        .then(
                            if (acceptsInput) {
                                Modifier.semantics {
                                    paneTitle = submenuTitle
                                    isTraversalGroup = true
                                }
                            } else {
                                Modifier.clearAndSetSemantics { hideFromAccessibility() }
                            },
                        )
                        .menuWheelScroll(acceptsInput && !hasCustomPanel, controller, scroller)
                        .then(
                            if (acceptsInput) {
                                Modifier.keepOnSecondaryClick().pointerInput(controller, scroller, hasCustomPanel, overlayOrigin) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        val origin2 = currentTarget.topLeft + overlayOrigin
                                        val canScroll = controller.maxScroll > 0f
                                        val caught = scroller.stop()
                                        var glowHeld = false
                                        var scrolling = false
                                        var dragged = false
                                        var contentOwns = false
                                        var completed = false
                                        val tracker = VelocityTracker()
                                        controller.dragging = false
                                        controller.tickedInGesture = false
                                        try {
                                            if (!caught) {
                                                if (style.pressStyle == MochiPressStyle.Grow) {
                                                    glowHeld = true
                                                    scope.launch {
                                                        glow.press(
                                                            radius = MochiGlowDefaults.radius(controller.panelOnScreen.size, density),
                                                            intensity = MochiGlowDefaults.SurfaceIntensity,
                                                        )
                                                    }
                                                }
                                                controller.track(origin2 + down.position)
                                            }
                                            down.consume()
                                            tracker.addPointerInputChange(down)
                                            // 接住惯性或回弹时直接跟手，和普通列表一样不再等起滑距离
                                            val slop = if (caught && !hasCustomPanel) 0f else viewConfiguration.touchSlop
                                            var pointerId = down.id
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val c = event.changes.firstOrNull { it.id == pointerId } ?: break
                                                if (!scrolling && !contentOwns && c.isConsumed) {
                                                    contentOwns = true
                                                    if (glowHeld) {
                                                        glowHeld = false
                                                        glow.markReleased()
                                                        scope.launch { glow.release() }
                                                    }
                                                    controller.pointer = null
                                                    controller.hover = -1
                                                }
                                                if (contentOwns) {
                                                    if (!c.pressed) break
                                                    continue
                                                }
                                                tracker.addPointerInputChange(c)
                                                if (canScroll && !scrolling && abs(c.position.y - down.position.y) > slop) {
                                                    scrolling = true
                                                    if (glowHeld) {
                                                        glowHeld = false
                                                        glow.markReleased()
                                                        scope.launch { glow.release() }
                                                    }
                                                    controller.pointer = null
                                                    controller.hover = -1
                                                }
                                                if (scrolling) {
                                                    scroller.dragBy(c.position.y - c.previousPosition.y)
                                                } else if (!caught) {
                                                    if (!dragged && (c.position - down.position).getDistance() > slop) {
                                                        dragged = true
                                                        controller.dragging = true
                                                    }
                                                    controller.track(origin2 + c.position)
                                                }
                                                if (!hasCustomPanel || scrolling) c.consume()
                                                if (!c.pressed) {
                                                    // 两指交替滑：前一根抬起时另一根还按着，就接着跟那一根
                                                    val next = (if (scrolling) event.changes.firstOrNull { it.pressed } else null) ?: break
                                                    pointerId = next.id
                                                    tracker.resetTracking()
                                                    tracker.addPointerInputChange(next)
                                                }
                                            }
                                            completed = true
                                        } finally {
                                            if (glowHeld) {
                                                glowHeld = false
                                                glow.markReleased()
                                                scope.launch { glow.release() }
                                            }
                                            controller.dragging = false
                                            controller.pointer = null
                                            if (!completed) {
                                                controller.hover = -1
                                                scroller.settle()
                                            }
                                        }
                                        if (contentOwns) {
                                            scroller.settle()
                                            return@awaitEachGesture
                                        }
                                        if (scrolling) {
                                            scroller.fling(-tracker.calculateVelocity().y)
                                            return@awaitEachGesture
                                        }
                                        if (caught || scroller.isOverscrolled) {
                                            scroller.settle()
                                            if (caught) return@awaitEachGesture
                                        }
                                        val h = controller.hover
                                        if (h >= 0) handleRowSelect(h) else controller.hover = -1
                                    }
                                }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    if (customPanel != null) {
                        val dividerColor = style.onPanelColor.copy(alpha = if (style.liquid) 0.16f else 0.12f)
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .onSizeChanged { panelContentHeight = it.height.toFloat() }
                                .padding(style.panelPadding),
                        ) {
                            SubmenuHeaderRow(
                                item = headerItem,
                                style = style,
                                arrowProgress = { morphState.value.settled },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(style.itemHeight)
                                    .then(
                                        if (acceptsInput) {
                                            Modifier
                                                .mochiFocusRing(MochiTheme.shapes.small, inset = 2.dp)
                                                .clickable(interactionSource = null, indication = null) {
                                                    currentOnTick()
                                                    currentOnRequestClose()
                                                }
                                        } else {
                                            Modifier
                                        },
                                    ),
                            )
                            MenuGroupDivider(dividerColor)
                            Column(Modifier.fillMaxWidth().padding(contentPadding)) {
                                customPanel(onCloseMenu)
                            }
                        }
                    } else {
                        val itemH = px.itemHeight
                        val levelMaxScroll = max(0f, shownContentHeight - viewport)
                        val currentMaxScroll by rememberUpdatedState(levelMaxScroll)
                        val scrollFadeAmount = remember(controller) {
                            ScrollFadeAmount(
                                state = controller,
                                extentDp = MenuFadeExtent.value,
                                vertical = true,
                                before = { if (currentMaxScroll <= 1f) 0f else controller.scroll },
                                after = {
                                    val maxS = currentMaxScroll
                                    if (maxS <= 1f) 0f else maxS - controller.scroll
                                },
                            )
                        }
                        MochiList(
                            items = shownItems,
                            selectedIndex = -1,
                            style = style,
                            px = px,
                            motion = motion,
                            upward = target.center.y < page.sourceBounds.center.y,
                            hover = { if (acceptsInput) controller.hover else -1 },
                            pointer = { if (acceptsInput) controller.pointer else null },
                            contentOrigin = {
                                val f = targetFrame
                                overlayOrigin + target.topLeft + Offset(px.panelPadding, px.panelPadding) + (f.panel.center - target.center)
                            },
                            effects = { 1f },
                            onSelect = { if (acceptsInput) handleRowSelect(it) },
                            scroll = { controller.scroll },
                            window = ((target.height + px.rubberMax) / itemH).toInt() + 2,
                            headerArrowProgress = { morphState.value.settled },
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(style.panelPadding)
                                .mochiFadeMask(MochiFadeEdges.vertical(MenuFadeExtent), scrollFadeAmount),
                        )
                        if (levelMaxScroll > 1f) {
                            MenuScrollbar(
                                controller = controller,
                                alpha = { barAlpha.value },
                                contentHeight = shownContentHeight,
                                panelPadding = px.panelPadding,
                                color = style.onPanelColor,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(style.panelPadding),
                            )
                        }
                    }
                }
            }
            // 更深一级子菜单展开时的 5% 压暗只盖在面板本体内，不污染外部阴影
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val childSettled = (child?.currentSettled() ?: 0f).coerceIn(0f, 1f)
                        val dim = if (reduceMotion) 0f else SubmenuParentDim * childSettled * computeRootSurfaceFade()
                        if (dim > 0.001f) drawRect(Color.Black, alpha = dim)
                    },
            )
        }
    }
}
