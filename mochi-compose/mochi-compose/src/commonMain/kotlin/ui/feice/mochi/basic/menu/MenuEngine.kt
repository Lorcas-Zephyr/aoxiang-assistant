// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.awaitFrameSettle
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.anim.rememberFramePeriodNanos
import ui.feice.mochi.basic.BarGroupHandle
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPressStyle
import ui.feice.mochi.basic.MochiStyle
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.effect.glow.MochiGlowDefaults
import ui.feice.mochi.effect.glow.MochiGlowSpec
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.gesture.MochiCallbacks
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.overlay.InWindowOverlay
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.rememberMochiHaptics

/**
 * 融球菜单的「引擎」：开关动画（motion 的空间 / 显影两条弹簧或 DropdownMorph 水滴托盘时钟）、
 * 按压放大和发光（按钮上、面板上两种大小）、按住滑选的指针状态、滑过选项轻震、多级子菜单栈、
 * 选中后延迟关闭、返回键，以及浮层本身（[MochiOverlay]）。
 */
@Stable
internal class MochiEngine(
    style: MochiStyle,
    val controller: MochiController,
    val progress: MochiSpringState,
    val effects: MochiSpringState,
    val press: Animatable<Float, *>,
    val glow: MochiGlowState,
    val callbacks: MochiCallbacks,
    val submenus: SubmenuStack,
    val tickHaptic: () -> Unit,
    val confirmHaptic: () -> Unit,
    val selectSubmenuLeaf: (MochiItem) -> Unit,
    elastic: Float,
    /** 下拉与按钮组统一复用 DropdownMorph 水滴托盘时钟；false = 上下文长按预览菜单编排 */
    morph: Boolean = true,
    /** 非包裹且入口留在原位（按钮组或直接位于栏胶囊内的下拉：不隐藏原入口、不另画收缩水滴，面板仍走同一套水滴托盘开合） */
    keepAnchorInPlace: Boolean = false,
) {
    /** 面板不盖住入口时的几根弹簧（见 DetachedMorph）；包裹走线性时钟，不用它 */
    val response = MenuMorphResponse()

    var style by mutableStateOf(style)
        internal set

    var elastic by mutableFloatStateOf(elastic)
        internal set

    var morph by mutableStateOf(morph)
        internal set

    var keepAnchorInPlace by mutableStateOf(keepAnchorInPlace)
        internal set

    /** 开始收起时的进度（morph：收起按它折算时间）；null = 在打开 */
    var closeFrom by mutableStateOf<Float?>(null)
        internal set

    /** 浮层在不在（关闭动画途中还在） */
    var overlayVisible by mutableStateOf(false)
        internal set

    /** 浮层已经就绪（首帧测量完成） */
    var overlayReady by mutableStateOf(false)
        internal set

    /** 一级菜单展开后，浮层挂上它的坐标换算，用来按触发行弹出二级菜单 */
    var openRootSubmenu: ((index: Int, item: MochiItem) -> Unit)? = null
        internal set

    /** 每次展开递增会话号，防止旧的选中延迟关闭协程把重新打开的新菜单误关掉 */
    var openSession: Int = 0
        internal set

    /** 当前打开会话是否已触发过叶子项选中并正在等待延迟关闭 */
    var closingScheduled: Boolean = false
        internal set

    /** 当前是否处于收起动画途中，供收起中途重新打开时清空残留子菜单栈 */
    var closing: Boolean = false
        internal set

    /**
     * 浮层按面板最终几何判定：这次打开面板不盖住入口，入口留在原位（[keepAnchorInPlace] 之外的另一条来源）。
     * 浮层每次挂上时判定一次并锁定到这次会话结束，入口隐藏与否、按压形变跟着它走
     */
    var anchorKept by mutableStateOf(false)
        internal set

    /** 浮层这次打开已经按几何判定过入口留不留原位：判定前包裹的时钟先走着 */
    internal var anchorDecided by mutableStateOf(false)

    /**
     * 浮层会话号，每次收起完加一。安卓的浮层在单独的 View 里，挂上和拆掉都可能晚几帧；
     * 带着旧会话号的上报和清理一律作废，不影响下一次打开。
     */
    internal var overlaySession by mutableIntStateOf(0)
        private set

    /** 留在原位的纯色入口由浮层接着画（和面板融在一起），原位的这时藏起来 */
    var overlayOwnsAnchor by mutableStateOf(false)
        internal set

    /** 轻点富预览提交的瞬间锁住的画面；非 null 时预览原地淡出、入口立刻复位 */
    internal var commitTick by mutableStateOf<ContextMenuMorphTick?>(null)

    /** 入口此刻是否留在原位：调用方指定的留原位，或浮层按最终几何判定的不覆盖 */
    val anchorStays: Boolean get() = keepAnchorInPlace || anchorKept

    /** 原位的入口此刻要不要自己画 */
    val anchorShown: Boolean get() = anchorStays && !overlayOwnsAnchor

    internal var onDismissComplete: (() -> Unit)? = null

    internal fun hideOverlay() {
        overlayVisible = false
        overlayReady = false
        anchorKept = false
        overlayOwnsAnchor = false
        anchorDecided = false
        commitTick = null
        overlaySession++
        onDismissComplete?.invoke()
    }
}

/**
 * @param anchorSize 锚点（按钮 / 卡片）此刻的大小，按它算按钮上的光有多大
 * @param onTap 长按触发时的轻点动作；null = 轻点也打开菜单
 */
@Composable
internal fun rememberMochiEngine(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    items: List<MochiItem>,
    onItemClick: (Int) -> Unit,
    style: MochiStyle,
    motion: MochiMotion,
    dismissDelayMillis: Long,
    anchorSize: () -> Size,
    onTap: (() -> Unit)? = null,
    morph: Boolean = true,
    keepAnchorInPlace: Boolean = false,
    allowSubmenuPanel: Boolean = false,
): MochiEngine {
    val progress = remember { MochiSpringState(0f) }
    val effects = remember { MochiSpringState(0f) }
    val press = remember { Animatable(1f) }
    val controller = remember { MochiController() }
    val submenus = remember { SubmenuStack() }
    val glowSpec = remember(style.glowColor) { MochiGlowSpec(style.glowColor) }
    val glow = rememberMochiGlowState(glowSpec, pointer = { controller.touchOnScreen })
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val haptics = rememberMochiHaptics(style.hapticProfile)
    val reduceMotion = mochiReduceMotion()

    val currentExpanded by rememberUpdatedState(expanded)
    val currentOnExpandedChange by rememberUpdatedState(onExpandedChange)
    val currentItems by rememberUpdatedState(items)
    val currentOnItemClick by rememberUpdatedState(onItemClick)
    val currentAllowPanel by rememberUpdatedState(allowSubmenuPanel)
    val currentHaptics by rememberUpdatedState(haptics)
    val currentDismissDelay by rememberUpdatedState(dismissDelayMillis)
    val currentPressStyle by rememberUpdatedState(style.pressStyle)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentAnchorSize by rememberUpdatedState(anchorSize)
    val currentReduceMotion by rememberUpdatedState(reduceMotion)

    controller.itemCount = items.size
    controller.itemHeightPx = with(density) { style.itemHeight.toPx() }
    controller.dividerSpacePx = with(density) { MenuDividerSpace.toPx() }
    controller.items = items
    controller.paddingPx = with(density) { style.panelPadding.toPx() }
    controller.contentReady = { effects.value > 0.3f || currentReduceMotion }
    controller.isItemEnabled = { i -> currentItems.getOrNull(i)?.itemEnabled != false }

    val anchorGlow = { MochiGlowDefaults.radius(currentAnchorSize(), density) }
    val panelGlowPx = { MochiGlowDefaults.radius(controller.panelOnScreen.size, density) }

    val engineHolder = remember { arrayOfNulls<MochiEngine>(1) }
    val tickHaptic = remember { { currentHaptics.tick() } }
    val confirmHaptic = remember { { currentHaptics.confirm() } }
    val selectSubmenuLeaf = remember {
        { item: MochiItem ->
            val eng = engineHolder[0]
            if (item.itemEnabled && eng?.closingScheduled != true) {
                eng?.closingScheduled = true
                val session = eng?.openSession ?: 0
                val topSub = eng?.submenus?.pages?.lastOrNull { !it.exiting }
                val alreadyTicked = topSub?.controller?.tickedInGesture == true
                topSub?.controller?.tickedInGesture = false
                if (!alreadyTicked) currentHaptics.confirm()
                item.onClick?.invoke()
                scope.launch {
                    if (!currentReduceMotion && currentDismissDelay > 0L) delay(currentDismissDelay)
                    if (engineHolder[0]?.openSession == session && currentExpanded) {
                        currentOnExpandedChange(false)
                    }
                }
            }
            Unit
        }
    }

    val callbacks = remember {
        MochiCallbacks(
            isExpanded = { currentExpanded },
            open = { long ->
                if (long) currentHaptics.longPress() else currentHaptics.tapOpen()
                currentOnExpandedChange(true)
            },
            close = { currentOnExpandedChange(false) },
            select = { i ->
                val item = currentItems.getOrNull(i) ?: return@MochiCallbacks
                if (!item.itemEnabled) return@MochiCallbacks
                if (item.submenu != null || (currentAllowPanel && item.panel != null)) {
                    currentHaptics.tick()
                    controller.hover = -1
                    engineHolder[0]?.openRootSubmenu?.invoke(i, item)
                    return@MochiCallbacks
                }
                val eng = engineHolder[0]
                if (eng?.closingScheduled == true) return@MochiCallbacks
                eng?.closingScheduled = true
                val session = eng?.openSession ?: 0
                val alreadyTicked = controller.tickedInGesture
                controller.tickedInGesture = false
                if (!alreadyTicked) currentHaptics.confirm()
                item.onClick?.invoke()
                currentOnItemClick(i)
                scope.launch {
                    if (!currentReduceMotion && currentDismissDelay > 0L) delay(currentDismissDelay)
                    if (engineHolder[0]?.openSession == session && currentExpanded) {
                        currentOnExpandedChange(false)
                    }
                }
            },
            pressed = { down ->
                if (!down) glow.markReleased()
                scope.launch {
                    if (down) {
                        val grow = currentPressStyle == MochiPressStyle.Grow
                        launch { press.animateTo(if (grow) 1.06f else 0.94f, MochiMotionTokens.PressDown) }
                        if (grow) launch { glow.press(radius = anchorGlow()) }
                    } else {
                        launch { press.animateTo(1f, MochiMotionTokens.PressRelease) }
                        launch { glow.release() }
                    }
                }
            },
            panelPressed = { down ->
                if (!down) glow.markReleased()
                scope.launch {
                    if (down && currentPressStyle == MochiPressStyle.Grow) {
                        glow.press(radius = panelGlowPx(), intensity = MochiGlowDefaults.SurfaceIntensity)
                    } else if (!down) {
                        glow.release()
                    }
                }
            },
            tap = if (onTap == null) null else ({ currentOnTap?.invoke() }),
        )
    }
    val engine = remember(callbacks) {
        MochiEngine(
            style = style,
            controller = controller,
            progress = progress,
            effects = effects,
            press = press,
            glow = glow,
            callbacks = callbacks,
            submenus = submenus,
            tickHaptic = tickHaptic,
            confirmHaptic = confirmHaptic,
            selectSubmenuLeaf = selectSubmenuLeaf,
            elastic = if (reduceMotion) 0f else 1f,
            morph = morph,
            keepAnchorInPlace = keepAnchorInPlace,
        )
    }
    val nextElastic = if (reduceMotion) 0f else 1f
    SideEffect {
        engine.style = style
        engine.elastic = nextElastic
        engine.morph = morph
        engine.keepAnchorInPlace = keepAnchorInPlace
    }
    engineHolder[0] = engine

    val framePeriod = rememberFramePeriodNanos()
    LaunchedEffect(expanded, motion, reduceMotion) {
        if (expanded) {
            engine.openSession++
            engine.closingScheduled = false
            engine.commitTick = null
            val closing = engine.closeFrom
            val fresh = !engine.overlayVisible
            val fromClosing = engine.closing || closing != null
            engine.closing = false
            if (fresh || fromClosing) {
                engine.submenus.clear()
                controller.hover = -1
            }
            if (reduceMotion) {
                engine.closeFrom = null
                engine.overlayVisible = true
                engine.response.reset(1f)
                progress.snapTo(1f)
                effects.snapTo(1f)
                return@LaunchedEffect
            }
            if (engine.morph && closing != null && progress.value > 0f) {
                progress.snapTo(morphReopenProgress(closing, progress.value))
            }
            engine.closeFrom = null
            if (fresh) {
                effects.snapTo(0f)
            }
            engine.overlayVisible = true
            if (fresh) {
                awaitFrameSettle(framePeriod)
                var settleFrames = 0
                while (!engine.morph && !engine.overlayReady && settleFrames < 4) {
                    withFrameNanos {}
                    settleFrames++
                }
            }
            if (engine.morph && engine.anchorStays) {
                engine.response.animate(progress, effects, expanded = true, reduceMotion = false)
                return@LaunchedEffect
            }
            if (engine.morph) {
                coroutineScope {
                    val clock = launch {
                        val ms = (MorphOpenSeconds * 1000f * (1f - progress.value)).toInt().coerceAtLeast(1)
                        progress.animateTo(1f, tween(ms, easing = LinearEasing))
                    }
                    val reveal = launch { effects.animateTo(1f, tween(300, easing = LinearEasing)) }
                    // 不能只等几帧：浮层晚一点才判定出入口留在原位时，画面已按分离动画画，
                    // 时钟却还是线性的，圆角弹簧没人启动，面板会停成一个圆
                    snapshotFlow { engine.anchorDecided }.first { it }
                    if (engine.anchorStays) {
                        clock.cancelAndJoin()
                        reveal.cancelAndJoin()
                        progress.snapTo(0f)
                        effects.snapTo(0f)
                        engine.response.animate(progress, effects, expanded = true, reduceMotion = false)
                    }
                }
                return@LaunchedEffect
            }
            coroutineScope {
                launch { progress.animateTo(1f, motion.openSpatial) }
                launch {
                    snapshotFlow { progress.value }.first { it >= motion.contentAt }
                    effects.animateTo(1f, motion.openEffects)
                }
            }
        } else if (engine.overlayVisible) {
            engine.closingScheduled = false
            engine.closing = true
            if (reduceMotion) {
                engine.closing = false
                engine.closeFrom = null
                controller.hover = -1
                controller.pointer = null
                glow.markReleased()
                effects.snapTo(0f)
                engine.response.reset(0f)
                progress.snapTo(0f)
                engine.hideOverlay()
                engine.submenus.clear()
                return@LaunchedEffect
            }
            if (engine.morph && engine.anchorStays) {
                controller.hover = -1
                controller.pointer = null
                glow.markReleased()
                engine.response.animate(progress, effects, expanded = false, reduceMotion = false)
                engine.closing = false
                engine.hideOverlay()
                engine.submenus.clear()
                return@LaunchedEffect
            }
            if (engine.morph) {
                engine.closeFrom = progress.value.coerceAtLeast(1e-3f)
                controller.hover = -1
                controller.pointer = null
                glow.markReleased()
                coroutineScope {
                    launch { effects.animateTo(0f, tween(100, easing = LinearEasing)) }
                    launch { progress.animateTo(0f, tween((MorphCloseSeconds * 1000f).toInt(), easing = LinearEasing)) }
                }
                engine.closing = false
                engine.hideOverlay()
                engine.submenus.clear()
                return@LaunchedEffect
            }
            coroutineScope {
                launch { effects.animateTo(0f, motion.closeEffects) }
                launch { progress.animateTo(0f, motion.closeSpatial) }
            }
            controller.hover = -1
            controller.pointer = null
            glow.markReleased()
            engine.closing = false
            engine.hideOverlay()
            engine.submenus.clear()
        }
    }

    val cover = !keepAnchorInPlace && style.openMode == MochiOpenMode.Cover
    LaunchedEffect(controller, cover) {
        snapshotFlow {
            val p = controller.pointer
            val inPanel = p != null && controller.panelOnScreen.contains(p)
            glow.held && glow.intensity > 0.01f && (inPanel || (cover && progress.value > 0.15f))
        }.distinctUntilChanged().collectLatest { onPanel ->
            if (!onPanel || currentPressStyle != MochiPressStyle.Grow) return@collectLatest
            glow.grow(panelGlowPx(), MochiGlowDefaults.SurfaceIntensity)
        }
    }

    LaunchedEffect(controller, submenus) {
        snapshotFlow {
            val rootReady = controller.pointer != null && controller.isReady()
            val topSub = submenus.pages.lastOrNull { !it.exiting }
            val subReady = topSub != null && topSub.controller.pointer != null && topSub.controller.isReady()
            rootReady to (if (subReady) topSub else null)
        }.collect { (rootReady, readySub) ->
            if (rootReady) controller.retrackIfReady()
            readySub?.controller?.retrackIfReady()
        }
    }

    LaunchedEffect(controller) {
        snapshotFlow { controller.hover }.collect {
            if (it >= 0 && controller.dragging) {
                controller.tickedInGesture = true
                currentHaptics.tick()
            }
        }
    }

    BackHandler(enabled = expanded) {
        if (!submenus.popTop()) currentOnExpandedChange(false)
    }
    return engine
}

@Composable
internal fun MochiEngine.Overlay(
    anchorOnScreen: () -> Rect,
    trigger: MochiTrigger,
    items: List<MochiItem>,
    selectedIndex: Int,
    motion: MochiMotion,
    anchorShape: Shape,
    anchorPadding: PaddingValues,
    scrim: Color = Color.Transparent,
    matchAnchorWidth: Boolean = true,
    header: String? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    group: BarGroupHandle? = null,
    allowSubmenuPanel: Boolean = false,
    detach: Boolean = false,
    blurBackdrop: Boolean = false,
    previewCornerRadius: Dp = 24.dp,
    onPreviewClick: (() -> Unit)? = null,
    preview: (@Composable () -> Unit)? = null,
    accessory: (@Composable () -> Unit)? = null,
    /** 面板最终几何不盖住入口时入口留在原位（选择列表入口用；包裹仍走胶囊变形） */
    keepAnchorWhenApart: Boolean = false,
    anchorContent: @Composable RowScope.() -> Unit,
) {
    // 同一个读引擎状态的 lambda：交给按钮组判断藏不藏，重组时不换实例（不反复重挂）
    val visible = remember(this) { { overlayVisible } }
    if (!overlayVisible) return
    val session = overlaySession
    // 收起完紧接着又打开时，这里可能没经过一次移除；换会话就重新挂，按新位置重新判定方向和入口
    key(session) {
        InWindowOverlay(leaving = { !callbacks.isExpanded() }) {
            MochiOverlay(
                MochiOverlayArgs(
                    anchorOnScreen = anchorOnScreen,
                    progress = progress,
                    effects = { effects.value },
                    press = { press.value },
                    glow = glow,
                    controller = controller,
                    callbacks = callbacks,
                    submenus = submenus,
                    tickHaptic = tickHaptic,
                    confirmHaptic = confirmHaptic,
                    selectSubmenuLeaf = selectSubmenuLeaf,
                    onAttachRootSubmenu = { openRootSubmenu = it },
                    trigger = trigger,
                    items = items,
                    selectedIndex = selectedIndex,
                    style = style,
                    motion = motion,
                    elastic = elastic,
                    buttonShape = anchorShape,
                    buttonPadding = anchorPadding,
                    scrim = scrim,
                    matchAnchorWidth = matchAnchorWidth,
                    morph = if (morph) ({ closeFrom }) else null,
                    keepAnchorInPlace = keepAnchorInPlace,
                    keepAnchorWhenApart = keepAnchorWhenApart,
                    onAnchorKeep = { keep, owns ->
                        if (session == overlaySession) {
                            anchorKept = keep
                            overlayOwnsAnchor = owns
                            anchorDecided = true
                        }
                    },
                    response = response,
                    onReady = { if (session == overlaySession) overlayReady = true },
                    onDisposeOverlay = {
                        if (session == overlaySession) {
                            overlayReady = false
                            anchorKept = false
                            overlayOwnsAnchor = false
                            anchorDecided = false
                        }
                    },
                    overlayVisible = visible,
                    header = header,
                    content = content,
                    contentPadding = contentPadding,
                    group = group,
                    allowSubmenuPanel = allowSubmenuPanel,
                    detach = detach,
                    blurBackdrop = blurBackdrop,
                    previewCornerRadius = previewCornerRadius,
                    onPreviewClick = onPreviewClick,
                    preview = preview,
                    accessory = accessory,
                    commitTick = { commitTick },
                    onCommitPreview = { commitTick = it },
                    interactive = true,
                    buttonContent = anchorContent,
                ),
            )
        }
    }
}
