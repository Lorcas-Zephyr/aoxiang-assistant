// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerInputEventHandler
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.dropWhile
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.BarGroupHandle
import ui.feice.mochi.basic.LocalBarControlGlass
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiStyle
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.popoverPlacement
import ui.feice.mochi.effect.content.nestedLayerAlphaStrategy
import ui.feice.mochi.effect.elastic.rememberMochiRubberBandState
import ui.feice.mochi.effect.elastic.rubberStretched
import ui.feice.mochi.effect.glass.GlassMotionWhile
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.mask.MochiFadeEdge
import ui.feice.mochi.effect.mask.MochiFadeEdges
import ui.feice.mochi.effect.mask.mochiFadeMask
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.proximityFuse
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.gesture.MochiCallbacks
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.gesture.dismissOnSecondaryClick
import ui.feice.mochi.gesture.keepOnSecondaryClick
import ui.feice.mochi.gesture.mochiButtonGesture
import ui.feice.mochi.gesture.secondaryClickAsBlank
import ui.feice.mochi.shape.G2RectClipShape
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lerp
import ui.feice.mochi.utils.LocalView
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep
import ui.feice.mochi.utils.stringResource
import ui.feice.mochi.utils.windowOriginOnScreen

private fun Modifier.menuPointerInput(interactive: Boolean, vararg keys: Any?, block: PointerInputEventHandler): Modifier =
    if (interactive) pointerInput(*keys, block = block) else this

// ───────────────────────── 浮层 ─────────────────────────

/**
 * 浮层的全部入参。收成一个对象传，是因为参数过多的组合函数经 R8 处理后寄存器会串位，
 * ART 校验不通过，一打开菜单就崩溃。加新参数时加在这里，不要加回 [MochiOverlay] 的签名。
 */
@Immutable
internal data class MochiOverlayArgs(
    val anchorOnScreen: () -> Rect,
    val progress: MochiSpringState,
    val response: MenuMorphResponse,
    val effects: () -> Float,
    val press: () -> Float,
    val glow: MochiGlowState,
    val controller: MochiController,
    val callbacks: MochiCallbacks,
    val submenus: SubmenuStack,
    val tickHaptic: () -> Unit,
    val selectSubmenuLeaf: (MochiItem) -> Unit,
    val onAttachRootSubmenu: (((Int, MochiItem) -> Unit)?) -> Unit,
    val trigger: MochiTrigger,
    val items: List<MochiItem>,
    val selectedIndex: Int,
    val style: MochiStyle,
    val motion: MochiMotion,
    val elastic: Float,
    val buttonShape: Shape,
    val buttonPadding: PaddingValues,
    val scrim: Color,
    val matchAnchorWidth: Boolean,
    val onReady: () -> Unit,
    val confirmHaptic: () -> Unit,
    val onDisposeOverlay: () -> Unit,
    /** 引擎此刻是否还在画浮层：按钮组藏不藏直接看它，浮层一停画组同一帧就回来（不等浮层组合销毁） */
    val overlayVisible: () -> Boolean,
    /** 水滴托盘式开合（见 DropdownMorph）：给出开始收起时的进度，null = 在打开；整个参数为 null 时不用这套编排 */
    val morph: (() -> Float?)?,
    /** 非包裹且入口留在原位：面板复用包裹模式的同一套水滴托盘弹簧从入口长出与收回，不隐藏原入口、不另画收缩水滴 */
    val keepAnchorInPlace: Boolean,
    /**
     * 按最终几何判定留原位：面板落定后不盖住入口（在入口旁边 / 下方 / 翻到上方展开）时，入口全程留在原位，
     * 面板走 [keepAnchorInPlace] 同一套留原位水滴回弹；盖住入口（包裹）时照旧胶囊变形
     */
    val keepAnchorWhenApart: Boolean,
    /** 每次浮层挂上后报告按几何判定的留原位结果，调用方据此决定原位入口藏不藏 */
    val onAnchorKeep: (keep: Boolean, overlayDrawsAnchor: Boolean) -> Unit,
    val header: String?,
    val content: (@Composable ColumnScope.() -> Unit)?,
    val contentPadding: PaddingValues,
    val group: BarGroupHandle?,
    val allowSubmenuPanel: Boolean,
    /** 分离式长按预览舞台（MochiContextMenu） */
    val detach: Boolean,
    val blurBackdrop: Boolean,
    val previewCornerRadius: Dp,
    val onPreviewClick: (() -> Unit)?,
    val preview: (@Composable () -> Unit)?,
    val accessory: (@Composable () -> Unit)?,
    /** 轻点预览提交时锁住的画面：舞台停在原处淡出，不再缩回入口；null = 正常收起 */
    val commitTick: () -> ContextMenuMorphTick?,
    val onCommitPreview: (ContextMenuMorphTick) -> Unit,
    val interactive: Boolean,
    val buttonContent: @Composable RowScope.() -> Unit,
)

@Composable
internal fun MochiOverlay(args: MochiOverlayArgs) {
    val anchorOnScreen = args.anchorOnScreen
    val progress = args.progress
    val response = args.response
    val effects = args.effects
    val press = args.press
    val glow = args.glow
    val controller = args.controller
    val callbacks = args.callbacks
    val submenus = args.submenus
    val tickHaptic = args.tickHaptic
    val selectSubmenuLeaf = args.selectSubmenuLeaf
    val onAttachRootSubmenu = args.onAttachRootSubmenu
    val trigger = args.trigger
    val items = args.items
    val selectedIndex = args.selectedIndex
    val style = args.style
    val motion = args.motion
    val elastic = args.elastic
    val buttonShape = args.buttonShape
    val buttonPadding = args.buttonPadding
    val scrim = args.scrim
    val matchAnchorWidth = args.matchAnchorWidth
    val onReady = args.onReady
    val confirmHaptic = args.confirmHaptic
    val onDisposeOverlay = args.onDisposeOverlay
    val overlayVisible = args.overlayVisible
    val morph = args.morph
    val keepAnchorInPlace = args.keepAnchorInPlace
    val keepAnchorWhenApart = args.keepAnchorWhenApart
    val onAnchorKeep = args.onAnchorKeep
    val header = args.header
    val content = args.content
    val contentPadding = args.contentPadding
    val group = args.group
    val allowSubmenuPanel = args.allowSubmenuPanel
    val detach = args.detach
    val blurBackdrop = args.blurBackdrop
    val previewCornerRadius = args.previewCornerRadius
    val onPreviewClick = args.onPreviewClick
    val preview = args.preview
    val accessory = args.accessory
    val commitTick = args.commitTick
    val onCommitPreview = args.onCommitPreview
    val interactive = args.interactive
    val buttonContent = args.buttonContent
    val view = LocalView.current
    val headerMeasurer = rememberTextMeasurer()
    val headerStyle = MochiTheme.textStyles.footnote.copy(textAlign = TextAlign.Center)
    var contentHeight by remember { mutableFloatStateOf(0f) }
    var lastPanelHeight by remember { mutableFloatStateOf(0f) }
    val reduceMotion = mochiReduceMotion()
    val density = LocalDensity.current
    val px = remember(style, density) { MochiPx(style, density) }
    val renderer = rememberMochiMetaballRenderer()
    var origin by remember { mutableStateOf<Offset?>(null) }
    var containerSize by remember { mutableStateOf(Size.Zero) }
    val metaballColors = remember(style) { MochiMetaballColors(style.buttonColor, style.panelColor, style.shadowColor) }
    val scope = rememberCoroutineScope()
    val scroller = remember(controller, density) { DropdownScroller(controller, scope, density) }
    DisposableEffect(scroller) {
        onDispose { scroller.stop(hold = false) }
    }
    // 滚动条：手指拖动、甩动或滚轮滚动时出现，停下一会儿淡出；打开时把选中项滚到视口中间不算，开合动画里不出现
    val barAlpha = remember { Animatable(0f) }
    LaunchedEffect(controller, scroller) {
        snapshotFlow { controller.scroll }.collectLatest {
            if (controller.maxScroll <= 0f || !scroller.userScrolled) return@collectLatest
            barAlpha.snapTo(1f)
            delay(700)
            barAlpha.animateTo(0f, MochiMotionTokens.FadeOut)
        }
    }

    // 从按钮按住滑选时，手指贴近面板上下沿就自动滚（越深越快）；手指要先进过面板，刚从按钮滑出来不算
    LaunchedEffect(controller, px, scroller) {
        snapshotFlow { controller.autoScroll && controller.pointer != null && controller.maxScroll > 0f }.collectLatest { on ->
            if (!on) return@collectLatest
            var entered = false
            var last = 0L
            while (true) {
                val now = withFrameNanos { it }
                val dt = if (last == 0L) 0f else (now - last) / 1e9f
                last = now
                val p = controller.pointer ?: continue
                if (controller.hover >= 0) entered = true
                if (!entered || controller.maxScroll <= 0f) continue
                val r = controller.panelOnScreen
                val zone = px.itemHeight
                val top = r.top + px.panelPadding + zone
                val bottom = r.bottom - px.panelPadding - zone
                val depth = when {
                    p.y < top -> -((top - p.y) / zone).coerceAtMost(2.5f)
                    p.y > bottom -> ((p.y - bottom) / zone).coerceAtMost(2.5f)
                    else -> 0f
                }
                if (depth == 0f || p.x < r.left - zone || p.x > r.right + zone) continue
                scroller.scrollByClamped(depth * abs(depth) * zone * AutoScrollSpeed * dt)
                controller.track(p)
            }
        }
    }

    // 橡皮筋：手指在面板外时，面板被拉过去（往按钮方向拉得少一点）
    val rubber = rememberMochiRubberBandState(
        pointer = { controller.pointer },
        bounds = { controller.panelOnScreen },
        maxPull = style.rubberMax,
        adjust = { towardButtonResist(it, controller.upward) },
    )

    val closeTopLevel: () -> Unit = {
        if (!submenus.popTop()) callbacks.close()
    }
    val rootActive = interactive && !submenus.hasActive
    val backToParentLabel = stringResource(MochiString.BackToParentMenu)
    val closeMenuLabel = stringResource(MochiString.CloseMenu)
    val menuPaneTitle = stringResource(MochiString.Menu)

    val contextMorphTickState = remember(morph, reduceMotion) {
        derivedStateOf {
            if (morph != null) {
                computeContextMenuMorphTick(
                    progressValue = progress.value,
                    closeFrom = morph.invoke(),
                    reduceMotion = reduceMotion,
                )
            } else {
                val sp = progress.value
                val set = sp.coerceIn(0f, 1f)
                val rev = effects().coerceIn(0f, 1f)
                ContextMenuMorphTick(
                    openSeconds = set * MorphOpenSeconds,
                    spatial = sp,
                    settled = set,
                    reveal = rev,
                    closing = progress.targetValue <= 0f,
                )
            }
        }
    }
    val contextMorphTick = { contextMorphTickState.value }
    val stageTick = { commitTick() ?: contextMorphTickState.value }
    val stageAlpha = { if (commitTick() == null) 1f else smoothstep(0.2f, 0.85f, contextMorphTickState.value.settled) }
    if (detach) {
        ContextMenuBackdropVeil(enabled = blurBackdrop, scrim = scrim, tick = contextMorphTick)
    } else if (blurBackdrop) {
        // 长按菜单（无预览）：开合仍是 0.3.0 水滴，只把背景压暗换成毛玻璃，透明度与原压暗同一段曲线
        val veilTickState = remember(progress) {
            derivedStateOf {
                val a = smoothstep(0f, 0.4f, progress.value)
                ContextMenuMorphTick(openSeconds = 0f, spatial = a, settled = a, reveal = a, closing = false)
            }
        }
        ContextMenuBackdropVeil(enabled = true, scrim = scrim, tick = { veilTickState.value })
    }
    Box(
        Modifier
            .fillMaxSize()
            .menuPointerInput(interactive, submenus) { detectTapGestures { closeTopLevel() } }
            .then(if (interactive) Modifier.dismissOnSecondaryClick(closeTopLevel) else Modifier)
            .then(
                if (interactive) {
                    Modifier.semantics {
                        contentDescription = if (submenus.hasActive) backToParentLabel else closeMenuLabel
                        onClick {
                            closeTopLevel()
                            true
                        }
                    }
                } else {
                    Modifier.semantics { hideFromAccessibility() }
                },
            )
            .onGloballyPositioned {
                origin = it.positionInWindow() + view.windowOriginOnScreen()
                containerSize = it.size.toSize()
            }
            // 背景跟着展开进度压暗：透明度只取展开进度的前一段，压暗很快到位、收起时最后才退
            .then(
                if (!detach && !blurBackdrop && scrim.alpha > 0f) {
                    Modifier.drawBehind { drawRect(scrim, alpha = smoothstep(0f, 0.4f, progress.value)) }
                } else {
                    Modifier
                },
            ),
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        val o = origin ?: return@Box
        if (containerSize == Size.Zero) return@Box
        val button = anchorOnScreen().translate(-o)
        val safeTop = WindowInsets.statusBars.getTop(density).toFloat()
        val safeBottom = WindowInsets.navigationBars.getBottom(density).toFloat()
        val glass = rememberGlassFill(GlassRole.Menu)
        val liquidGlass = glass != null && style.liquid
        val mergeGroup = if (!keepAnchorInPlace && (liquidGlass || group?.color != null)) group else null
        val forcedKeep = !detach && (keepAnchorInPlace || (group != null && mergeGroup == null))
        val effectiveOpenMode = if (forcedKeep) MochiOpenMode.Detach else style.openMode
        val cover = effectiveOpenMode == MochiOpenMode.Cover
        val glassButton = liquidGlass && (if (group != null) group.color == null else LocalBarControlGlass.current != null)
        val anchor = mergeGroup?.rect?.translate(-o) ?: button
        val maxPanelWidth = (containerSize.width - px.margin * 2f).coerceAtLeast(1f)
        val panelWidth = min(if (matchAnchorWidth) max(px.menuWidth, anchor.width) else px.menuWidth, maxPanelWidth)
        val measuredHeader = remember(header, content != null, headerStyle, panelWidth, px.panelPadding, density) {
            if (header == null || content != null) {
                0f
            } else {
                val hp = with(density) { HeaderPadding.toPx() }
                val layout = headerMeasurer.measure(
                    header,
                    headerStyle,
                    constraints = Constraints(maxWidth = (panelWidth - px.panelPadding * 2f - hp * 2f).roundToInt().coerceAtLeast(1)),
                )
                layout.size.height + with(density) { (HeaderTop + HeaderBottom).toPx() }
            }
        }
        val maxPanelHeight = containerSize.height - safeTop - safeBottom - 2f * px.margin
        val headerPx = min(measuredHeader, (maxPanelHeight - px.itemHeight - 2f * px.panelPadding).coerceAtLeast(0f))
        val headerScrolls = headerPx < measuredHeader
        val itemsContentHeight = items.itemsContentHeightPx(px.itemHeight, px.dividerSpace)
        var accessorySize by remember { mutableStateOf(Size.Zero) }
        var accessoryMeasured by remember { mutableStateOf(false) }
        var previewSize by remember { mutableStateOf(Size.Zero) }
        var previewMeasured by remember { mutableStateOf(false) }
        val accGapPx = with(density) { ContextMenuAccessoryGap.toPx() }
        val menuGapPx = with(density) { ContextMenuPanelGap.toPx() }
        val previewRadiusPx = with(density) { previewCornerRadius.toPx() }
        val wantedMenuHeight = itemsContentHeight + px.panelPadding * 2f + headerPx
        val minMenuHeight = min(
            wantedMenuHeight,
            3.5f * px.itemHeight + px.panelPadding * 2f + headerPx,
        ).coerceAtLeast(px.itemHeight + px.panelPadding * 2f + headerPx)
        val maxPreviewSize = if (detach && preview != null) {
            computePreviewMaxSize(
                container = containerSize,
                safeTop = safeTop,
                safeBottom = safeBottom,
                margin = px.margin,
                accessoryHeight = if (accessory != null) accessorySize.height else 0f,
                accessoryGap = accGapPx,
                menuGap = menuGapPx,
                wantedMenuHeight = wantedMenuHeight,
                minMenuHeight = minMenuHeight,
            )
        } else {
            Size.Zero
        }
        val contextStagePlacement = if (detach) {
            val effAcc = if (accessory != null) accessorySize else Size.Zero
            if (preview != null) {
                computeRichPreviewPlacement(
                    anchor = anchor,
                    previewSize = previewSize,
                    container = containerSize,
                    menuWidth = panelWidth,
                    wantedMenuHeight = wantedMenuHeight,
                    minMenuHeight = minMenuHeight,
                    accessorySize = effAcc,
                    safeTop = safeTop,
                    safeBottom = safeBottom,
                    margin = px.margin,
                    accessoryGap = accGapPx,
                    menuGap = menuGapPx,
                    align = style.align,
                )
            } else {
                computeLiftedCardPlacement(
                    anchor = anchor,
                    container = containerSize,
                    menuWidth = panelWidth,
                    wantedMenuHeight = wantedMenuHeight,
                    minMenuHeight = minMenuHeight,
                    accessorySize = effAcc,
                    safeTop = safeTop,
                    safeBottom = safeBottom,
                    margin = px.margin,
                    accessoryGap = accGapPx,
                    menuGap = menuGapPx,
                    align = style.align,
                )
            }
        } else {
            null
        }
        val start = contextStagePlacement?.cardTarget ?: anchor
        val (target, upward) = if (contextStagePlacement != null) {
            contextStagePlacement.menuTarget to contextStagePlacement.menuUpward
        } else if (content != null) {
            popoverPlacement(
                button,
                containerSize,
                panelWidth,
                if (contentHeight > 0f) contentHeight else lastPanelHeight,
                gap = if (cover) 0f else px.gap,
                margin = px.margin,
                safeTop = safeTop,
                safeBottom = safeBottom,
                cover = cover,
                align = style.align,
                minHeight = px.itemHeight,
            ).let { it.rect to it.upward }
        } else {
            computeTarget(
                button = anchor,
                container = containerSize,
                itemCount = items.size,
                mode = effectiveOpenMode,
                px = px,
                matchAnchorWidth = matchAnchorWidth,
                safeTop = safeTop,
                safeBottom = safeBottom,
                headerPx = headerPx,
                dividerCount = items.totalDividers(),
            )
        }
        // 按最终几何判定入口留不留原位：面板落定后和入口没有交叠（旁边 / 下方 / 翻到上方）就留原位，
        // 交叠（包裹、键盘挤压到盖住入口）照旧胶囊变形。打开时判定一次锁定到这次浮层结束，
        // 免得途中锚点或窗口变化让两套编排中途互换
        val keptLatch = remember { arrayOfNulls<Boolean>(1) }
        val apartKeep = keptLatch[0] ?: (
            keepAnchorWhenApart && !forcedKeep && !detach && mergeGroup == null && !cover && !rectsOverlap(target, button)
            ).also { keptLatch[0] = it }
        val keepInPlace = forcedKeep || apartKeep
        val currentOnAnchorKeep by rememberUpdatedState(onAnchorKeep)
        // 按钮、选择列表这类入口：纯色时和面板同一层画（融球颈要两块一起算），玻璃时入口仍由页面自己画
        val separated = keepInPlace && scrim.alpha <= 0f
        val ownsAnchor = separated && glass == null && group == null
        SideEffect { currentOnAnchorKeep(keepInPlace, ownsAnchor) }
        val pivot = TransformOrigin(
            pivotFractionX = when (style.align) {
                MochiAlign.End -> 1f
                MochiAlign.Center -> 0.5f
                MochiAlign.Start -> 0f
            },
            pivotFractionY = if (upward) 1f else 0f,
        )
        val viewport = target.height - px.panelPadding * 2f - headerPx
        // Ignore subpixel differences when deciding whether the menu is scrollable.
        val scrollable = itemsContentHeight - viewport > 1f
        val morphOn = morph != null
        val grow = false
        val anchorRadius = if (mergeGroup != null) {
            min(anchor.width, anchor.height) / 2f
        } else {
            min(px.buttonRadius, min(anchor.width, anchor.height) / 2f)
        }
        val stageOn = contextStagePlacement != null
        val distortContent = liquidGlass && !morphOn && !stageOn
        val currentAttachRootSubmenu by rememberUpdatedState(onAttachRootSubmenu)
        val currentOnDisposeOverlay by rememberUpdatedState(onDisposeOverlay)
        SideEffect {
            lastPanelHeight = target.height
            controller.panelOnScreen = target.translate(o)
            controller.itemCount = items.size
            controller.itemHeightPx = px.itemHeight
            controller.dividerSpacePx = px.dividerSpace
            controller.items = items
            controller.paddingPx = px.panelPadding
            controller.headerPx = headerPx
            controller.upward = upward
            controller.maxScroll = max(0f, itemsContentHeight - viewport)
            scroller.viewport = viewport
            currentAttachRootSubmenu { index, item ->
                val rowRect = submenuSourceRowRect(target, index, px, headerPx, controller.scroll, items = items)
                submenus.open(0, index, item, target, rowRect, allowSubmenuPanel)
            }
        }
        DisposableEffect(Unit) {
            onDispose {
                currentAttachRootSubmenu(null)
                currentOnDisposeOverlay()
            }
        }
        // 打开时把选中项滚到视口中间
        LaunchedEffect(scroller, items) {
            scroller.stop(hold = false)
            val initialScroll = if (selectedIndex >= 0) {
                items.itemTopPx(selectedIndex, px.itemHeight, px.dividerSpace) - (viewport - px.itemHeight) / 2f
            } else {
                0f
            }
            scroller.snapTo(initialScroll)
        }
        val currentOnReady by rememberUpdatedState(onReady)
        // 预览舞台要等富预览与附件量好尺寸才接手原位卡片，其余情况首帧就接手
        val stageReady = !detach || ((preview == null || previewMeasured) && (accessory == null || accessoryMeasured))
        LaunchedEffect(stageReady) {
            if (stageReady) currentOnReady()
        }

        val lens = remember { MenuLens() }
        val clipShapeCache = remember { PanelClipShapeCache() }
        val dens = density.density
        val morphState = remember(
            anchor,
            target,
            upward,
            matchAnchorWidth,
            px,
            morph,
            dens,
            grow,
            anchorRadius,
            mergeGroup,
            keepInPlace,
            separated,
            safeTop,
            reduceMotion,
        ) {
            derivedStateOf {
                val clock = morph ?: return@derivedStateOf null
                val v = progress.value
                if (reduceMotion) {
                    val c = v.coerceIn(0f, 1f)
                    return@derivedStateOf MorphFrame(
                        platter = target,
                        radius = px.panelRadius,
                        droplet = if (!keepInPlace && c >= 0.5f) target else anchor,
                        blend = 0f,
                        settled = c,
                        reveal = c,
                        blur = 0f,
                        contentScale = 1f,
                        glyphAlpha = if (keepInPlace) 1f else 1f - c,
                        glyphBlur = 0f,
                        absorbed = 1f - c,
                    )
                }
                val from = clock()
                val liveAnchor = if (mergeGroup == null) anchor.scaledAround(press()) else mergeGroup.visual(anchor)
                if (keepInPlace) {
                    // 长按的卡片由浮层画克隆，种子骑在卡片边上；其他入口的种子藏在入口边缘里面
                    val seed = if (separated) anchorEdgeSeed(liveAnchor, target, dens) else detachSeed(liveAnchor, target, dens)
                    val minTop = safeTop + px.margin
                    return@derivedStateOf detachedMorphFrame(v, response, effects(), seed, target, px.panelRadius, dens, minTop)
                }
                if (grow) {
                    return@derivedStateOf if (from == null) {
                        growOpen(v.coerceIn(0f, 1f) * MorphOpenSeconds, liveAnchor, anchorRadius, target, px.panelRadius)
                    } else {
                        val t = (1f - v / from).coerceIn(0f, 1f) * MorphCloseSeconds
                        growClose(t, if (from >= 1f) null else from * MorphOpenSeconds, liveAnchor, anchorRadius, target, px.panelRadius)
                    }
                }
                if (from == null) {
                    morphOpen(v.coerceIn(0f, 1f) * MorphOpenSeconds, liveAnchor, target, px.panelRadius, dens)
                } else {
                    val t = (1f - v / from).coerceIn(0f, 1f) * MorphCloseSeconds
                    morphClose(
                        t,
                        if (from >= 1f) null else from * MorphOpenSeconds,
                        liveAnchor,
                        target,
                        px.panelRadius,
                        dens,
                    )
                }
            }
        }
        val morphFrame = { morphState.value }
        val contextStageFrameState = if (contextStagePlacement != null) {
            remember(anchor, anchorRadius, contextStagePlacement, previewRadiusPx, preview != null, contextMorphTickState) {
                derivedStateOf {
                    val tick = stageTick()
                    interpolateContextMenuStage(
                        anchor = anchor,
                        anchorRadiusPx = anchorRadius,
                        placement = contextStagePlacement,
                        previewRadiusPx = previewRadiusPx,
                        progress = tick.settled,
                        hasRichPreview = preview != null,
                        pressScale = press(),
                        spatialProgress = tick.spatial,
                    )
                }
            }
        } else {
            null
        }
        val targetFrame = remember(target, px) { DropdownFrame(target, px.panelRadius, target, px.panelRadius, 0f, 1f, 1f, 0f) }
        val firstChildRetreat = { (submenus.pages.firstOrNull()?.currentSettled() ?: 0f).coerceIn(0f, 1f) }
        val frameState = remember(
            start,
            anchor,
            target,
            upward,
            pivot,
            px,
            cover,
            elastic,
            morph,
            submenus,
            keepInPlace,
            reduceMotion,
            contextStagePlacement,
            contextStageFrameState,
        ) {
            derivedStateOf {
                val childSettled = firstChildRetreat()
                val retreatScale = if (reduceMotion) 1f else 1f - SubmenuParentShrink * childSettled
                fun applyRetreat(panel: Rect, radius: Float): Pair<Rect, Float> {
                    if (retreatScale == 1f) return panel to radius
                    val pivotPoint = Offset(
                        panel.left + panel.width * pivot.pivotFractionX,
                        panel.top + panel.height * pivot.pivotFractionY,
                    )
                    return panel.scaledAround(pivotPoint, retreatScale) to (radius * retreatScale)
                }
                if (contextStagePlacement != null && contextStageFrameState != null) {
                    // 预览舞台：卡片自己画，菜单是单独一块面板；不把卡片当融球按钮，免得两块之间拉出颈部和斜影
                    val tick = stageTick()
                    val rect = contextStageMenuRect(contextStageFrameState.value.cardRect, contextStagePlacement, tick.spatial)
                    val k = tick.settled * elastic
                    val (panel, radius) = applyRetreat(
                        rect.rubberStretched(Offset(rubber.pull.x * k, rubber.pull.y * k)),
                        px.panelRadius * contextStageMenuScale(tick.spatial),
                    )
                    return@derivedStateOf DropdownFrame(panel, radius, panel, radius, 0f, 1f, 1f, 0f)
                }
                morphState.value?.let { m ->
                    val k = m.settled * elastic
                    val stretched = m.platter.rubberStretched(Offset(rubber.pull.x * k, rubber.pull.y * k))
                    val (panel, radius) = applyRetreat(stretched, m.radius)
                    if (separated) {
                        val currentPress = press()
                        val liveAnchor = anchor.scaledAround(if (group != null) 1f else currentPress)
                        val neck = if (glass == null) {
                            // 玻璃主题退回纯色时样式里没有融球半径，用托盘融合的那一份
                            val fuse = if (style.liquid) MorphBlendDp * dens else px.fuse
                            val openingNeck = smoothstep(0.02f, 0.18f, m.settled) *
                                (1f - smoothstep(0.52f, 0.88f, m.settled)) *
                                (1f - m.absorbed)
                            val nearNeck = proximityFuse(liveAnchor, panel, px.gap) *
                                smoothstep(0.82f, 1f, m.settled) *
                                (1f - m.absorbed)
                            containedBlend(fuse * max(openingNeck, nearNeck) * elastic, panel, radius, liveAnchor)
                        } else {
                            0f
                        }
                        return@derivedStateOf DropdownFrame(
                            liveAnchor,
                            anchorRadius * currentPress,
                            panel,
                            radius,
                            neck,
                            m.settled,
                            currentPress,
                            0f,
                        )
                    }
                    val pill = min(m.droplet.width, m.droplet.height) / 2f
                    val shrink = m.droplet.width / anchor.width.coerceAtLeast(1f)
                    val corner = if (grow) {
                        anchorRadius
                    } else if (mergeGroup != null || keepInPlace) {
                        pill
                    } else {
                        min(pill, px.buttonRadius * shrink)
                    }
                    return@derivedStateOf DropdownFrame(m.droplet, corner, panel, radius, m.blend, 1f, 1f, 0f)
                }
                val f = computeFrame(
                    p = progress.value,
                    velocity = progress.velocity,
                    button = start,
                    target = target,
                    upward = upward,
                    px = px,
                    pressScale = if (mergeGroup != null) 1f else press(),
                    pull = rubber.pull,
                    cover = cover,
                    elastic = elastic,
                    liquid = style.liquid,
                )
                val dy = lens.kickOffset(density, anchor, target)
                val shifted = if (dy == 0f) f else f.panelShifted(0f, dy, cover)
                if (retreatScale == 1f) {
                    shifted
                } else {
                    val (panel, radius) = applyRetreat(shifted.panel, shifted.panelRadius)
                    DropdownFrame(
                        if (cover) panel else shifted.button,
                        if (cover) radius else shifted.buttonRadius,
                        panel,
                        radius,
                        shifted.fuse,
                        shifted.blend,
                        shifted.scale,
                        shifted.cover,
                    )
                }
            }
        }
        val frame = { frameState.value }
        val shadows = MochiTheme.shadows

        if (glass != null) MenuGlassMotion(progress, submenus)
        if (liquidGlass && !morphOn && !stageOn) {
            LaunchedEffect(progress, lens, distortContent) {
                snapshotFlow { progress.targetValue >= 1f }.dropWhile { !it }.collectLatest { open ->
                    lens.run(open, distortContent = distortContent)
                }
            }
        }
        if (mergeGroup != null) {
            SideEffect { mergeGroup.overlayVisible = overlayVisible }
            DisposableEffect(mergeGroup, overlayVisible) {
                mergeGroup.overlayVisible = overlayVisible
                onDispose { if (mergeGroup.overlayVisible === overlayVisible) mergeGroup.overlayVisible = null }
            }
        }

        if (contextStagePlacement != null && contextStageFrameState != null) {
            ContextMenuPreviewShadow(
                stageFrame = { contextStageFrameState.value },
                style = style,
                hasRichPreview = preview != null,
                stageAlpha = stageAlpha,
            )
        }

        val stageMenuAlpha = { contextStageSatelliteAlpha(stageTick().settled) * stageAlpha() }
        val panelGlassAlpha = {
            val m = morphFrame()
            if (stageOn) {
                if (glass != null) stageMenuAlpha() else 0f
            } else {
                overlayPanelGlassAlpha(
                    hasGlass = glass != null,
                    liquidGlass = liquidGlass,
                    glassButton = glassButton,
                    grow = grow,
                    morph = m,
                    progress = progress.value,
                    separated = separated,
                )
            }
        }

        // 1) shader 层：按钮 + 面板 + 融球 + 阴影 + 发光
        Spacer(
            Modifier
                .fillMaxSize()
                .graphicsLayer()
                .drawBehind {
                    if (grow) return@drawBehind
                    val f = frame()
                    val m = morphFrame()
                    val cl = progress.value.coerceIn(0f, 1f)
                    val dark = style.panelColor.luminance() < 0.5f
                    val base = mergeGroup?.color?.let { metaballColors.copy(a = it) } ?: metaballColors
                    if (stageOn) {
                        val surfAlpha = stageMenuAlpha()
                        if (liquidGlass) {
                            if (group != null || glow.intensity <= 0.001f || surfAlpha <= 0.5f) return@drawBehind
                            val transparent = base.copy(a = Color.Transparent, b = Color.Transparent)
                            drawMochiMetaball(
                                renderer,
                                f.metaball,
                                transparent,
                                MochiMetaballShadow.None,
                                style.g2Smoothing,
                                glow,
                                glowOrigin = o,
                            )
                            return@drawBehind
                        }
                        if (surfAlpha <= 0.001f) return@drawBehind
                        val shadow = lerp(shadows.rest, shadows.floating, cl).resolve(this, dark, surfAlpha)
                        val solid = if (glass != null) 0f else surfAlpha
                        val c = base.b.copy(alpha = base.b.alpha * solid)
                        drawMochiMetaball(
                            renderer,
                            f.metaball,
                            base.copy(a = c, b = c),
                            shadow,
                            style.g2Smoothing,
                            if (group == null && surfAlpha > 0.5f) glow else null,
                            glowOrigin = o,
                        )
                        return@drawBehind
                    }
                    val gAlpha = panelGlassAlpha()
                    if (
                        shouldSkipSolidMetaballUnderGlass(
                            hasGlass = glass != null,
                            liquidGlass = liquidGlass,
                            glassButton = glassButton,
                            grow = grow,
                            cover = cover,
                            frameCover = f.cover,
                            hasGroup = group != null,
                            glowIntensity = glow.intensity,
                            buttonColorAlpha = base.a.alpha,
                            morph = m,
                            glassAlpha = gAlpha,
                            separated = separated,
                        )
                    ) {
                        return@drawBehind
                    }
                    val baseVis =
                        m?.let { if (keepInPlace) it.settled * (1f - it.absorbed) else it.settled } ?: smoothstep(0f, 0.35f, progress.value)
                    val shadowVis = solidShadowVisibilityUnderGlass(
                        hasGlass = glass != null,
                        liquidGlass = liquidGlass,
                        glassButton = glassButton,
                        baseVisibility = baseVis,
                        glassAlpha = gAlpha,
                    )
                    val shadow = lerp(shadows.rest, shadows.floating, cl).resolve(this, dark, shadowVis)
                    val colors = if (m != null) {
                        if (separated && glass != null) {
                            // 入口在页面层，这里只垫一层玻璃淡入前的底
                            val fade = ((1f - gAlpha) * smoothstep(0f, 0.25f, m.settled) * (1f - m.absorbed)).coerceIn(0f, 1f)
                            val faded = base.b.copy(alpha = base.b.alpha * fade)
                            base.copy(a = faded, b = faded)
                        } else if (keepInPlace && glass == null && base.a.alpha <= 0.001f) {
                            // 入口自己没有底色（玻璃栏按钮组、长按的卡片）：面板用自己的颜色显出来，不从透明黑渐变，免得中途发灰
                            val shown = smoothstep(0f, 0.25f, m.settled) * (1f - m.absorbed)
                            val faded = base.b.copy(alpha = base.b.alpha * shown)
                            base.copy(a = if (separated) faded.copy(alpha = 0f) else faded, b = faded)
                        } else if (separated) {
                            // 入口始终是自己的颜色，面板从入口色融到面板色，收起末尾在入口里淡掉
                            val c = androidx.compose.ui.graphics.lerp(base.a, base.b, m.settled)
                            base.copy(b = c.copy(alpha = c.alpha * (1f - m.absorbed)))
                        } else if (liquidGlass) {
                            val c = if (glassButton ||
                                grow
                            ) {
                                base.a.copy(alpha = 0f)
                            } else {
                                base.a.copy(alpha = base.a.alpha * (1f - m.settled))
                            }
                            base.copy(a = c, b = c)
                        } else if (glass != null) {
                            val c = androidx.compose.ui.graphics.lerp(base.a, base.b, m.settled)
                            val faded = c.copy(alpha = c.alpha * (1f - gAlpha))
                            base.copy(a = faded, b = faded)
                        } else {
                            val c = androidx.compose.ui.graphics.lerp(base.a, base.b, m.settled)
                            base.copy(a = c, b = c)
                        }
                    } else if (glass != null) {
                        val b = base.b
                        base.copy(b = b.copy(alpha = b.alpha * (1f - gAlpha)))
                    } else {
                        base
                    }
                    val blobs = if (m != null && separated && glass != null) {
                        MochiMetaballFrame(f.metaball.b, f.metaball.b, fuse = 0f, blend = 1f)
                    } else {
                        f.metaball
                    }
                    drawMochiMetaball(
                        renderer,
                        blobs,
                        colors,
                        shadow,
                        style.g2Smoothing,
                        if (group != null) null else glow,
                        glowOrigin = o,
                    )
                },
        )

        val sweepStart = contextStagePlacement?.cardTarget ?: start
        val sweep = remember(sweepStart, target, px) {
            val m = px.rubberMax + 0.1f * max(target.width, target.height)
            sweepStart.unionWith(target).inflate(m)
        }
        if (liquidGlass) {
            LiquidPanelGlass(
                glass,
                frame,
                style.panelCornerRadius,
                if (morphOn && glassButton && !keepInPlace) ({ frame().button }) else null,
                { frame().fuse },
                { sweep },
                recipeSide = when {
                    stageOn -> ({ min(target.width, target.height) })

                    !morphOn -> null

                    keepInPlace -> ({ min(target.width, target.height) })

                    glassButton -> (
                        {
                            val s = morphFrame()?.settled ?: 1f
                            lerp(min(anchor.width, anchor.height), min(target.width, target.height), s)
                        }
                        )

                    else -> ({ min(target.width, target.height) })
                },
                holdRecipeSide = if (morphOn || stageOn) ({ min(target.width, target.height) }) else null,
                recipeThick = if (morphOn && glassButton && !keepInPlace) ({ morphFrame()?.settled ?: 1f }) else null,
                shadowScale = {
                    val m = morphFrame()
                    when {
                        stageOn -> stageMenuAlpha()
                        else -> m?.settled ?: 1f
                    }
                },
                alpha = panelGlassAlpha,
            )
        }
        if (grow) {
            val solid = mergeGroup?.color ?: style.buttonColor
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val m = morphFrame() ?: return@drawBehind
                        val a = 1f - smoothstep(0f, GrowSolidOut, m.settled)
                        if (a <= 0.001f) return@drawBehind
                        val f = frame()
                        val outline = G2RectClipShape(f.panel, f.panelRadius, style.g2Smoothing).createOutline(size, layoutDirection, this)
                        drawOutline(outline, solid, alpha = a)
                    },
            )
        }
        if (mergeGroup != null) {
            Spacer(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val m = morphFrame()
                        if (m != null) {
                            alpha = m.glyphAlpha
                            renderEffect = morphBlur(m.glyphBlur * dens)
                        } else {
                            alpha = 1f - smoothstep(0f, 0.25f, progress.value)
                        }
                    }
                    .drawBehind {
                        val m = morphFrame()
                        if (m != null) {
                            val d = m.droplet
                            val sx = d.width / anchor.width.coerceAtLeast(1f)
                            val sy = d.height / anchor.height.coerceAtLeast(1f)
                            translate(d.left, d.top) {
                                scale(sx, sy, pivot = Offset.Zero) { drawLayer(mergeGroup.content) }
                            }
                        } else {
                            val p = frame().panel
                            translate(p.left, p.top) { drawLayer(mergeGroup.content) }
                        }
                    },
            )
        }

        if (contextStagePlacement != null && contextStageFrameState != null) {
            ContextMenuPreviewStage(
                anchor = button,
                placement = contextStagePlacement,
                stageFrame = { contextStageFrameState.value },
                maxPreviewSize = maxPreviewSize,
                style = style,
                buttonPadding = buttonPadding,
                overlayOrigin = o,
                isMoving = { progress.isRunning || contextMorphTickState.value.settled < 0.995f },
                controller = controller,
                callbacks = callbacks,
                confirmHaptic = confirmHaptic,
                rootActive = rootActive,
                preview = preview,
                onPreviewClick = onPreviewClick,
                stageAlpha = stageAlpha,
                onCommit = { onCommitPreview(contextMorphTickState.value) },
                onMeasurePreview = {
                    if (previewSize != it) previewSize = it
                    if (!previewMeasured) previewMeasured = true
                },
                buttonContent = buttonContent,
            )
            if (accessory != null) {
                ContextMenuAccessoryStage(
                    accessory = accessory,
                    placement = { contextStagePlacement },
                    container = containerSize,
                    margin = px.margin,
                    accessoryGapPx = accGapPx,
                    align = style.align,
                    tick = stageTick,
                    stageFrame = { contextStageFrameState.value },
                    stageAlpha = stageAlpha,
                    onMeasure = {
                        if (accessorySize != it) accessorySize = it
                        if (!accessoryMeasured) accessoryMeasured = true
                    },
                )
            }
        } else {
            if (accessory != null) {
                AccessoryLayer(
                    accessory = accessory,
                    card = button,
                    panel = target,
                    upward = upward,
                    container = containerSize,
                    safeTop = safeTop,
                    safeBottom = safeBottom,
                    margin = px.margin,
                    gap = px.gap,
                    align = style.align,
                    progress = progress,
                )
            }

            // 2) 按钮克隆：和真按钮同位置同手势，包裹模式下内容淡出
            with(density) {
                Row(
                    Modifier
                        .offset { button.topLeft.round() }
                        .size(button.width.toDp(), button.height.toDp())
                        .secondaryClickAsBlank()
                        .then(
                            if (rootActive) {
                                Modifier.mochiButtonGesture(trigger, controller, { button.topLeft + o }, callbacks)
                            } else {
                                Modifier
                            },
                        )
                        .graphicsLayer {
                            if (keepInPlace) {
                                if (scrim.alpha > 0f || ownsAnchor) {
                                    scaleX = press()
                                    scaleY = press()
                                    alpha = 1f
                                    renderEffect = null
                                } else {
                                    alpha = 0f
                                }
                                return@graphicsLayer
                            }
                            val f = frame()
                            val m = morphFrame()
                            if (m != null) {
                                translationX = m.droplet.center.x - button.center.x
                                translationY = m.droplet.center.y - button.center.y
                                scaleX = m.droplet.width / button.width.coerceAtLeast(1f)
                                scaleY = m.droplet.height / button.height.coerceAtLeast(1f)
                                alpha = if (mergeGroup != null) 0f else m.glyphAlpha
                                renderEffect = morphBlur(m.glyphBlur * dens)
                                return@graphicsLayer
                            }
                            scaleX = f.scale
                            scaleY = f.scale
                            alpha = if (mergeGroup != null) {
                                0f
                            } else if (cover) {
                                1f - smoothstep(0f, 0.25f, progress.value)
                            } else {
                                1f
                            }
                        }
                        .padding(buttonPadding),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CompositionLocalProvider(LocalContentColor provides style.onButtonColor) { buttonContent() }
                }
            }
        }

        // 3) 菜单内容，裁剪到当前面板形状；整块面板接手指（按住滑动选择）
        val itemH = px.itemHeight
        val hasContent = content != null || headerScrolls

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
                        alpha = panelGlassAlpha,
                    )
                }
            }
        }

        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val f = frame()
                    clip = true
                    shape = clipShapeCache.get(
                        f.panel,
                        f.panelRadius,
                        style.g2Smoothing,
                        fast = false,
                    )
                },
            contentAlignment = AbsoluteAlignment.TopLeft,
        ) {
            val activeLens = if (distortContent) lens else null
            val innerFrame: () -> DropdownFrame = if (morphOn || stageOn || activeLens != null) ({ targetFrame }) else frame
            val innerEffects: () -> Float = if (morphOn || stageOn) ({ 1f }) else effects
            val currentTarget by rememberUpdatedState(target)
            with(density) {
                Box(
                    Modifier
                        .absoluteOffset { target.topLeft.round() }
                        .size(target.width.toDp(), target.height.toDp())
                        .then(
                            if (!submenus.hasActive) {
                                Modifier.semantics {
                                    paneTitle = menuPaneTitle
                                    isTraversalGroup = true
                                }
                            } else {
                                Modifier.clearAndSetSemantics { hideFromAccessibility() }
                            },
                        )
                        .menuWheelScroll(rootActive && !hasContent, controller, scroller)
                        .then(if (rootActive) Modifier.keepOnSecondaryClick() else Modifier)
                        .menuPointerInput(rootActive, controller, scroller, hasContent, o) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val origin2 = currentTarget.topLeft + o
                                val canScroll = controller.maxScroll > 0f
                                val caught = scroller.stop()
                                var panelHeld = false
                                var scrolling = false
                                var dragged = false
                                var contentOwns = false
                                var completed = false
                                val tracker = VelocityTracker()
                                controller.dragging = false
                                controller.tickedInGesture = false
                                try {
                                    if (!caught) {
                                        panelHeld = true
                                        callbacks.panelPressed(true)
                                        controller.track(origin2 + down.position)
                                    }
                                    down.consume()
                                    tracker.addPointerInputChange(down)
                                    // 接住惯性或回弹时直接跟手，和普通列表一样不再等起滑距离
                                    val slop = if (caught && !hasContent) 0f else viewConfiguration.touchSlop
                                    var pointerId = down.id
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val c = event.changes.firstOrNull { it.id == pointerId } ?: break
                                        if (!scrolling && !contentOwns && c.isConsumed) {
                                            contentOwns = true
                                            if (panelHeld) {
                                                panelHeld = false
                                                callbacks.panelPressed(false)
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
                                            if (panelHeld) {
                                                panelHeld = false
                                                callbacks.panelPressed(false)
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
                                        if (!hasContent || scrolling) c.consume()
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
                                    if (panelHeld) {
                                        panelHeld = false
                                        callbacks.panelPressed(false)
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
                                if (h >= 0) callbacks.select(h) else controller.hover = -1
                            }
                        }
                        // 开合、子菜单退后的变换放在手势之后：手指坐标按面板未变换的位置换算（和 0.3.0 一致）
                        .then(
                            if (morphOn) {
                                Modifier.graphicsLayer {
                                    val m = morphFrame() ?: return@graphicsLayer
                                    val p = frame().panel
                                    val retreatScale = if (reduceMotion) 1f else 1f - SubmenuParentShrink * firstChildRetreat()
                                    val s = m.contentScale * retreatScale
                                    alpha = m.reveal
                                    scaleX = s
                                    scaleY = s
                                    translationX = p.center.x - target.center.x
                                    translationY = p.center.y - target.center.y
                                    if (keepInPlace) {
                                        // 弹簧越过 1 时也一直离屏合成，免得文字来回切纹理发抖
                                        val moving = progress.isRunning || progress.value < 0.999f || submenus.anyRunning
                                        compositingStrategy = if (moving || abs(s - 1f) > 0.002f) {
                                            CompositingStrategy.Offscreen
                                        } else {
                                            CompositingStrategy.Auto
                                        }
                                    } else {
                                        renderEffect = morphBlur(m.blur * dens)
                                    }
                                }
                            } else if (stageOn) {
                                Modifier.graphicsLayer {
                                    val p = frame().panel
                                    val retreatScale = if (reduceMotion) 1f else 1f - SubmenuParentShrink * firstChildRetreat()
                                    val s = contextStageMenuScale(stageTick().spatial) * retreatScale
                                    alpha = stageMenuAlpha()
                                    compositingStrategy = if (abs(s - 1f) > 0.002f || alpha < 0.999f) {
                                        CompositingStrategy.Offscreen
                                    } else {
                                        CompositingStrategy.Auto
                                    }
                                    scaleX = s
                                    scaleY = s
                                    translationX = p.center.x - target.center.x
                                    translationY = p.center.y - target.center.y
                                }
                            } else if (activeLens != null) {
                                Modifier.menuLens(
                                    activeLens,
                                    frame,
                                    target,
                                    density,
                                    retreatScale = { if (reduceMotion) 1f else 1f - SubmenuParentShrink * firstChildRetreat() },
                                )
                            } else {
                                Modifier.graphicsLayer {
                                    val retreatScale = if (reduceMotion) 1f else 1f - SubmenuParentShrink * firstChildRetreat()
                                    if (abs(retreatScale - 1f) > 0.002f) {
                                        val p = frame().panel
                                        compositingStrategy = CompositingStrategy.Offscreen
                                        scaleX = retreatScale
                                        scaleY = retreatScale
                                        translationX = p.center.x - target.center.x
                                        translationY = p.center.y - target.center.y
                                    } else {
                                        compositingStrategy = CompositingStrategy.Auto
                                        scaleX = 1f
                                        scaleY = 1f
                                        translationX = 0f
                                        translationY = 0f
                                    }
                                }
                            },
                        ),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        if (content != null) {
                            PanelContent(
                                content,
                                contentPadding,
                                { contentHeight = it },
                                innerFrame,
                                target,
                                innerEffects,
                                pivot,
                            )
                        } else {
                            if (header != null) {
                                Text(
                                    header,
                                    style = headerStyle,
                                    color = style.onPanelColor.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(
                                            if (headerScrolls) {
                                                Modifier.heightIn(max = (px.panelPadding + headerPx).toDp())
                                                    .verticalScroll(rememberScrollState())
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .padding(
                                            start = px.panelPadding.toDp() + HeaderPadding,
                                            end = px.panelPadding.toDp() + HeaderPadding,
                                        )
                                        .padding(top = px.panelPadding.toDp() + HeaderTop)
                                        .then(
                                            if (morphOn) {
                                                Modifier
                                            } else {
                                                Modifier.graphicsLayer {
                                                    val f = innerFrame()
                                                    val ev = innerEffects().coerceIn(0f, 1f)
                                                    alpha = ev
                                                    compositingStrategy = nestedLayerAlphaStrategy
                                                    translationX = f.panel.center.x - target.center.x
                                                    translationY = f.panel.center.y - target.center.y
                                                }
                                            },
                                        ),
                                )
                            }
                            MochiList(
                                items = items,
                                selectedIndex = selectedIndex,
                                style = style,
                                px = px,
                                motion = motion,
                                upward = upward,
                                hover = { if (rootActive) controller.hover else -1 },
                                pointer = { if (rootActive) controller.pointer else null },
                                contentOrigin = {
                                    val f = innerFrame()
                                    o + target.topLeft + Offset(px.panelPadding, px.panelPadding + headerPx) +
                                        (f.panel.center - target.center)
                                },
                                effects = innerEffects,
                                onSelect = { if (rootActive) callbacks.select(it) },
                                scroll = { controller.scroll },
                                window = ((target.height + px.rubberMax) / itemH).toInt() + 2,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(style.panelPadding)
                                    .padding(top = headerPx.toDp())
                                    // 显影、跟随面板的平移放在遮罩外层：遮罩开离屏图层时按自己的矩形裁切，
                                    // 平移放在里面的话，内容一跟着果冻 / 橡皮筋移出矩形就被切出一条直边
                                    .graphicsLayer {
                                        val f = innerFrame()
                                        val ev = innerEffects().coerceIn(0f, 1f)
                                        alpha = ev
                                        // iOS 玻璃菜单不另外缩放（放大交给透镜）
                                        val s = if (liquidGlass) 1f else 0.94f + 0.06f * ev
                                        scaleX = s
                                        scaleY = s
                                        transformOrigin = pivot
                                        translationX = f.panel.center.x - target.center.x
                                        translationY = f.panel.center.y - target.center.y
                                    }
                                    // 能滚的菜单：还能往哪边滚，那一边渐隐（通用渐变遮罩，深浅跟着离边的距离连续变）
                                    .mochiFadeMask(MochiFadeEdges.vertical(MenuFadeExtent)) { edge ->
                                        val max = controller.maxScroll
                                        val e = with(density) { MenuFadeExtent.toPx() }
                                        when {
                                            max <= 0f -> 0f
                                            edge == MochiFadeEdge.Top -> (controller.scroll / e).coerceIn(0f, 1f)
                                            edge == MochiFadeEdge.Bottom -> ((max - controller.scroll) / e).coerceIn(0f, 1f)
                                            else -> 0f
                                        }
                                    },
                            )
                            // 滚动条：贴在右侧内边距里的 G2 细胶囊，滚动时出现、停下淡出，越界时被压短（和 iOS 一样）。
                            // 画在渐隐遮罩外面：遮罩的离屏图层按列表矩形裁切，会把内边距里的滚动条整个切掉
                            if (scrollable) {
                                MenuScrollbar(
                                    controller = controller,
                                    alpha = { barAlpha.value },
                                    contentHeight = itemsContentHeight,
                                    panelPadding = px.panelPadding,
                                    color = style.onPanelColor,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(style.panelPadding)
                                        .padding(top = headerPx.toDp())
                                        .graphicsLayer {
                                            val f = innerFrame()
                                            val ev = innerEffects().coerceIn(0f, 1f)
                                            alpha = ev
                                            val s = if (liquidGlass) 1f else 0.94f + 0.06f * ev
                                            scaleX = s
                                            scaleY = s
                                            transformOrigin = pivot
                                            translationX = f.panel.center.x - target.center.x
                                            translationY = f.panel.center.y - target.center.y
                                        },
                                )
                            }
                        }
                    }
                }
            }
            // 二级菜单打开时给一级菜单本体盖一层 5% 压暗，不压暗外部阴影
            Spacer(
                Modifier
                    .fillMaxSize()
                    .drawBehind {
                        val dim = if (reduceMotion) 0f else SubmenuParentDim * firstChildRetreat()
                        if (dim > 0.001f) drawRect(Color.Black, alpha = dim)
                    },
            )
        }

        // 4) 叠在父菜单之上的二级（及更深级）子菜单浮层
        val topActiveIndex = submenus.pages.indexOfLast { !it.exiting }
        submenus.pages.forEachIndexed { idx, page ->
            key(page) {
                SubmenuSurface(
                    page = page,
                    depth = idx + 1,
                    child = submenus.pages.getOrNull(idx + 1),
                    rootItems = items,
                    rootExpanded = callbacks.isExpanded(),
                    rootTarget = target,
                    rootFrame = frame,
                    rootSettled = { morphFrame()?.settled ?: progress.value.coerceIn(0f, 1f) },
                    rootReveal = { morphFrame()?.reveal ?: effects().coerceIn(0f, 1f) },
                    overlayOrigin = o,
                    containerSize = containerSize,
                    safeTop = safeTop,
                    safeBottom = safeBottom,
                    style = style,
                    px = px,
                    motion = motion,
                    elastic = elastic,
                    reduceMotion = reduceMotion,
                    glass = glass,
                    liquidGlass = liquidGlass,
                    interactive = interactive,
                    isTopActive = idx == topActiveIndex,
                    contentPadding = contentPadding,
                    onTickHaptic = tickHaptic,
                    onOpenChild = { d, childIdx, item, pTarget, rowRect ->
                        submenus.open(d, childIdx, item, pTarget, rowRect, allowSubmenuPanel)
                    },
                    onLeafSelect = selectSubmenuLeaf,
                    onRequestClosePage = { submenus.closeFrom(page) },
                    onCloseMenu = { callbacks.close() },
                    onRemove = { submenus.remove(page) },
                )
            }
        }
    }
}

@Composable
private fun MenuGlassMotion(progress: MochiSpringState, submenus: SubmenuStack) {
    val active by remember(progress, submenus) {
        derivedStateOf { progress.value < 0.995f || progress.isRunning || submenus.anyRunning }
    }
    GlassMotionWhile(active)
}

internal fun overlayPanelGlassAlpha(
    hasGlass: Boolean,
    liquidGlass: Boolean,
    glassButton: Boolean,
    grow: Boolean,
    morph: MorphFrame?,
    progress: Float,
    separated: Boolean = false,
): Float {
    if (!hasGlass) return 0f
    return if (liquidGlass) {
        when {
            separated && morph != null -> (smoothstep(0.04f, 0.42f, morph.settled) * (1f - morph.absorbed)).coerceIn(0f, 1f)
            glassButton || grow -> 1f
            morph == null -> glassAlpha(progress)
            else -> (smoothstep(0.12f, 0.55f, morph.settled) * (1f - morph.absorbed)).coerceIn(0f, 1f)
        }
    } else {
        if (morph != null) {
            val base = if (separated) smoothstep(0.04f, 0.42f, morph.settled) else morph.settled
            (base * (1f - morph.absorbed)).coerceIn(0f, 1f)
        } else {
            smoothstep(0f, 0.6f, progress)
        }
    }
}

internal fun shouldSkipSolidMetaballUnderGlass(
    hasGlass: Boolean,
    liquidGlass: Boolean,
    glassButton: Boolean,
    grow: Boolean,
    cover: Boolean,
    frameCover: Float,
    hasGroup: Boolean,
    glowIntensity: Float,
    buttonColorAlpha: Float,
    morph: MorphFrame?,
    glassAlpha: Float,
    separated: Boolean = false,
): Boolean {
    if (grow) return true
    if (!hasGlass) return false
    if (liquidGlass && (glassButton || separated)) return true
    val noButtonGlow = hasGroup || glowIntensity <= 0.001f
    if (morph != null && liquidGlass) {
        return (morph.settled >= 0.999f || buttonColorAlpha <= 0.001f) && noButtonGlow
    }
    if (glassAlpha < 0.999f) return false
    if (morph != null) return true
    val buttonCoveredOrTransparent = (cover && frameCover >= 1f) || buttonColorAlpha <= 0.001f
    return buttonCoveredOrTransparent && noButtonGlow
}

internal fun solidShadowVisibilityUnderGlass(
    hasGlass: Boolean,
    liquidGlass: Boolean,
    @Suppress("UNUSED_PARAMETER") glassButton: Boolean,
    baseVisibility: Float,
    glassAlpha: Float,
): Float {
    if (!hasGlass) return baseVisibility.coerceIn(0f, 1f)
    if (liquidGlass) return 0f
    return (baseVisibility * (1f - glassAlpha.coerceIn(0f, 1f))).coerceIn(0f, 1f)
}

/** 开合编排里的模糊是 sigma（px）：换成 RenderEffect 的半径（sigma = 0.57735·r + 0.5），太小就不模糊 */
internal fun morphBlur(sigma: Float): androidx.compose.ui.graphics.RenderEffect? {
    if (sigma < 0.6f || !ui.feice.mochi.utils.supportsBlur) return null
    val r = (sigma - 0.5f) / 0.57735f
    return ui.feice.mochi.effect.content.layerBlurEffect(r, r, androidx.compose.ui.graphics.TileMode.Decal)
}

/** 两块矩形是否实际交叠（交叠宽高都超过半个像素，贴边不算） */
internal fun rectsOverlap(a: Rect, b: Rect): Boolean =
    min(a.right, b.right) - max(a.left, b.left) > 0.5f && min(a.bottom, b.bottom) - max(a.top, b.top) > 0.5f

/** 以中心为原点缩放（真按钮 graphicsLayer 的 scale 默认绕中心） */
private fun Rect.scaledAround(s: Float): Rect = if (s == 1f) {
    this
} else {
    Rect(center.x - width * s / 2f, center.y - height * s / 2f, center.x + width * s / 2f, center.y + height * s / 2f)
}

/** 长按预览附件后备层 */
@Composable
private fun AccessoryLayer(
    accessory: @Composable () -> Unit,
    card: Rect,
    panel: Rect,
    upward: Boolean,
    container: Size,
    safeTop: Float,
    safeBottom: Float,
    margin: Float,
    gap: Float,
    align: MochiAlign,
    progress: MochiSpringState,
) {
    val below = remember { BooleanArray(1) }
    Box(
        Modifier
            .layout { measurable, constraints ->
                val maxW = (container.width - margin * 2f).roundToInt().coerceAtLeast(0)
                val p = measurable.measure(Constraints(maxWidth = maxW, maxHeight = constraints.maxHeight))
                val w = p.width.toFloat()
                val h = p.height.toFloat()
                val aboveY = card.top - gap - h
                val belowY = card.bottom + gap
                val panelBelow = !upward && panel.top >= card.center.y
                val y = when {
                    aboveY >= safeTop + margin -> aboveY
                    !panelBelow && belowY + h <= container.height - safeBottom - margin -> belowY
                    else -> safeTop + margin
                }
                below[0] = y > card.top
                val x = if (align == MochiAlign.End) card.right - w else card.left
                val cx = x.coerceIn(margin, max(margin, container.width - margin - w))
                layout(constraints.maxWidth, constraints.maxHeight) { p.place(cx.roundToInt(), y.roundToInt()) }
            }
            .graphicsLayer {
                val v = progress.value
                val k = v.coerceIn(0f, 1.2f)
                val s = 0.5f + 0.5f * k
                compositingStrategy = if (abs(s - 1f) > 0.002f) {
                    CompositingStrategy.Offscreen
                } else {
                    CompositingStrategy.Auto
                }
                scaleX = s
                scaleY = s
                alpha = smoothstep(0.05f, 0.45f, v)
                transformOrigin = TransformOrigin(if (align == MochiAlign.End) 0.9f else 0.1f, if (below[0]) 0f else 1f)
            }
            .keepOnSecondaryClick(),
    ) { accessory() }
}
