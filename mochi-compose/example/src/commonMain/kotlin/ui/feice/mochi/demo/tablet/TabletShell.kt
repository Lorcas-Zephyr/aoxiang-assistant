// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.demo.tablet

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.LocalMochiSheetPresentation
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.MochiSheetPresentation
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabBarAction
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.LocalCatalogCascade
import ui.feice.mochi.demo.LocalDemoAppearance
import ui.feice.mochi.demo.ReportDemoNavigation
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.CatalogGrid
import ui.feice.mochi.demo.catalog.CatalogSearchRoute
import ui.feice.mochi.demo.catalog.catalog
import ui.feice.mochi.demo.catalog.catalogSearchTitle
import ui.feice.mochi.demo.catalog.catalogShortcuts
import ui.feice.mochi.demo.catalogRoute
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.CatalogIconShape
import ui.feice.mochi.demo.common.DemoBackHandler
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoReflowSpring
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.catalogIconColors
import ui.feice.mochi.demo.isDark
import ui.feice.mochi.demo.mochiCascadeEntrance
import ui.feice.mochi.demo.rememberEnteringCascadeSession
import ui.feice.mochi.demo.rememberSwitchCascadeSession
import ui.feice.mochi.demo.theme.ThemeTab
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.LocalMochiGlassDark
import ui.feice.mochi.effect.glass.MochiGlassContent
import ui.feice.mochi.effect.glass.MochiMorphGlassSurface
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.navigation.LocalMochiTitleBarReservation
import ui.feice.mochi.navigation.MochiHistoryNavHost
import ui.feice.mochi.navigation.MochiNavDefaults
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigationPlacement
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.navigation.MochiNavigationRailDefaults
import ui.feice.mochi.navigation.MochiNavigationRailItem
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiSidebarColors
import ui.feice.mochi.navigation.MochiSidebarDefaults
import ui.feice.mochi.navigation.MochiSidebarItem
import ui.feice.mochi.navigation.MochiSidebarSectionHeader
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.navigation.MochiTitleBarReservation
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ThemeController
import ui.feice.mochi.utils.LocalMochiIgnoreStatusBarInsets

@Immutable
internal data class TabletSidebarController(
    val viewportWidthPx: Int,
    val isSidebarOpen: Boolean,
    val isLandscape: Boolean,
    val onToggleSidebar: () -> Unit,
    /** 横屏展开侧边栏时的离散目标左侧让位宽度（仅在开合触发帧跳变一次，动画途中恒定，杜绝逐帧重测量与 FBO 重建）。 */
    val sidebarInsetDp: Dp = 0.dp,
    /** 横屏侧边栏完整展开时的最大左侧让位宽度（恒定值，供网格预算展开/收起双态列宽并在 GPU 上平滑插值）。 */
    val maxSidebarInsetDp: Dp = 0.dp,
    /** 绘制/图层阶段读取的侧边栏展开进度 `[0f..1f]`，零重组、零测量。 */
    val sidebarOpenProgress: () -> Float = ZeroFloatLambda,
    /** 绘制/图层阶段读取的实时 GPU 位移差值 `(animatedInsetPx - restingInsetPx)`，精确抵消 `contentPadding.start` 离散跳变。 */
    val sidebarSlideOffsetPx: () -> Float = ZeroFloatLambda,
)

private val ZeroFloatLambda: () -> Float = { 0f }

internal val LocalTabletSidebarController = staticCompositionLocalOf<TabletSidebarController?> { null }

internal data class SidebarCategory(val tabIndex: Int, val title: String, val icon: DemoIcon, val count: Int?)

// 侧栏从标签栏胶囊展开的时长，结束时曲线离终点不到半个像素。
private const val SidebarMorphOpenSeconds = 0.50f
private const val SidebarMorphCloseSeconds = 0.50f
private const val SidebarMorphResponse = 0.29f
private const val SidebarMorphBlendDp = 54f
private const val MaxDropletGapDp = 8f
private const val MaxFrameStepNanos = 20_000_000L

private val TopTabHeight = 44.dp
private val TopTabItemWidth = 60.dp
private val TopTabSideButtonWidth = 44.dp
private val TopTabInnerInset = 4.dp

/** [MochiSidebarItem] 标题的左边缘：行外边距、行内边距、20dp 图标和 12dp 间隔。 */
private val SidebarRowTextStart = MochiSidebarDefaults.ItemInset + MochiSidebarDefaults.ItemPadding + 32.dp

private val FloatingSidebarInset = 10.dp
private val FloatingSidebarGap = 8.dp
private val FloatingSidebarCorner = 26.dp
private val DockedSidebarWidth = 304.dp
internal val TabletSplitThreshold = 600.dp + DockedSidebarWidth + FloatingSidebarInset + FloatingSidebarGap

/** 窄侧栏：只放四个分类和搜索。切换导航样式时滑入滑出。 */
@Composable
private fun TabletRail(
    visible: Boolean,
    progress: () -> Float,
    categories: List<SidebarCategory>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onSearch: () -> Unit,
) {
    val present by remember(visible, progress) { derivedStateOf { visible || progress() > 0.001f } }
    if (!present) return
    val items = remember(categories) {
        categories.map { MochiTabItem(it.title) { tint -> Glyph(it.icon, tint, size = 22) } }.toImmutableList()
    }
    val search = catalogSearchTitle()
    MochiNavigationRail(
        items = items,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = Modifier
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start + WindowInsetsSides.Vertical))
            .graphicsLayer {
                val p = progress().coerceIn(0f, 1f)
                translationX = (p - 1f) * size.width
                alpha = p
            },
        footer = {
            MochiNavigationRailItem(
                item = remember(search) { MochiTabItem(search) { tint -> Glyph(DemoIcons.SEARCH, tint, size = 20) } },
                onClick = onSearch,
            )
        },
    )
}

/**
 * [MochiTabBar] 和历史按钮位于页面转场外。侧栏以整个标签栏为起点在 [MochiMorphGlassSurface] 内变形，
 * 宽窗口推开主内容，窄窗口浮在主内容之上。
 */
@Composable
internal fun TabletDemoShell(
    controller: ThemeController,
    initialRoute: String,
    nav: MochiNavigator,
    listMode: Boolean,
    changeView: (Boolean) -> Unit,
    componentEntries: ImmutableList<CatalogEntry>,
    effectEntries: ImmutableList<CatalogEntry>,
    navigationEntries: ImmutableList<CatalogEntry>,
    placement: MochiNavigationPlacement,
    canDockSidebar: Boolean,
    modifier: Modifier = Modifier,
    shortcutsEnabled: Boolean = true,
    routeContent: @Composable (route: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val reduceMotion = mochiReduceMotion()
    val railed = placement == MochiNavigationPlacement.Rail
    val initiallyOpenSidebar = !railed && canDockSidebar
    var isOpen by rememberSaveable { mutableStateOf(initiallyOpenSidebar) }
    var userToggled by rememberSaveable { mutableStateOf(false) }

    val targetProgress = if (isOpen) 1f else 0f
    var isAnimating by remember { mutableStateOf(false) }
    var morphProgress by remember { mutableFloatStateOf(targetProgress) }
    var closeFrom by remember { mutableStateOf<Float?>(null) }
    // 主区和网格的 animateItem 同帧接收新目标，使用同一条 Compose 弹簧。
    // 水滴变形可以等首帧挂载并限制步长，主区不能随它延迟，否则横移会落后于换列。
    val shift = if (reduceMotion) {
        rememberUpdatedState(targetProgress)
    } else {
        animateFloatAsState(targetProgress, DemoReflowSpring, label = "sidebarContent")
    }
    var morphJob by remember { mutableStateOf<Job?>(null) }

    fun setSidebarOpen(target: Boolean) {
        val wasAnimating = isAnimating
        isOpen = target
        val goal = if (target) 1f else 0f
        morphJob?.cancel()
        if (reduceMotion) {
            isAnimating = false
            closeFrom = null
            morphProgress = goal
            return
        }
        if (target) {
            val closing = closeFrom
            if (closing != null && morphProgress > 0f) {
                morphProgress = sidebarMorphReopenProgress(closing, morphProgress)
            }
            closeFrom = null
        } else if (closeFrom == null) {
            closeFrom = morphProgress.coerceAtLeast(1e-3f)
        }
        isAnimating = true
        val morphStart = morphProgress
        val morphDurationSec = if (target) {
            (SidebarMorphOpenSeconds * (1f - morphStart)).coerceAtLeast(0.016f)
        } else {
            val from = (closeFrom ?: 1f).coerceAtLeast(1e-3f)
            (SidebarMorphCloseSeconds * (morphStart / from).coerceIn(0f, 1f)).coerceAtLeast(0.016f)
        }
        morphJob = scope.launch {
            // 从静止态首次切入变形层时，先放行首帧完成玻璃层、侧栏列表与右侧离散重排的挂载测量，
            // 再捕获时间零点并按单帧 <= 20ms 步进推进，确保中间每一帧完整呈现、绝不跳帧瞬移。
            if (!wasAnimating) {
                withFrameNanos { }
            }
            var lastNanos = withFrameNanos { it }
            var elapsedSec = 0f
            while (elapsedSec < morphDurationSec) {
                val now = withFrameNanos { it }
                val dtSec = (now - lastNanos).coerceIn(0L, MaxFrameStepNanos) * 1e-9f
                lastNanos = now
                elapsedSec += dtSec

                val mFrac = (elapsedSec / morphDurationSec).coerceIn(0f, 1f)
                morphProgress = lerp(morphStart, goal, mFrac)
            }
            morphProgress = goal
            if (!target) {
                closeFrom = null
            }
            isAnimating = false
        }
    }

    var lastLandscape by rememberSaveable { mutableStateOf(initiallyOpenSidebar) }
    LaunchedEffect(initiallyOpenSidebar, railed) {
        // 换成窄侧栏后，之前手动收起宽侧栏的选择不再保留
        if (railed) userToggled = false
        if (lastLandscape != initiallyOpenSidebar) {
            lastLandscape = initiallyOpenSidebar
            if (!initiallyOpenSidebar && isOpen) {
                setSidebarOpen(false)
            } else if (!userToggled && isOpen != initiallyOpenSidebar) {
                setSidebarOpen(initiallyOpenSidebar)
            }
        } else if (!userToggled && isOpen != initiallyOpenSidebar) {
            setSidebarOpen(initiallyOpenSidebar)
        }
    }

    val navigation = rememberTabletNavigation(initialRoute, nav)
    val history = navigation.history
    val appearance = LocalDemoAppearance.current
    SideEffect { appearance?.lastRoute = navigation.current }
    ReportDemoNavigation(navigation)
    val pageBg = MochiDefaults.groupedBackground()
    // 统一录制主内容区作为顶部液态玻璃 MochiTabBar 与变形/悬浮液态玻璃侧边栏的实时折射背景源
    val shellBackdrop = if (MochiTheme.materials.bar != null) rememberMochiBackdrop(pageBg) else null

    val shortcuts = modifier.catalogShortcuts(
        enabled = shortcutsEnabled,
        onSearch = { navigation.open(CatalogSearchRoute) },
        onBack = {
            when {
                navigation.sheet.isVisible -> navigation.sheet.hide()
                isOpen && !initiallyOpenSidebar -> setSidebarOpen(false)
                navigation.canGoBack -> navigation.back()
                else -> return@catalogShortcuts false
            }
            true
        },
    )
    val categories = remember(DemoLanguage.locale, componentEntries.size, effectEntries.size, navigationEntries.size) {
        listOf(
            SidebarCategory(0, tr("组件"), DemoIcons.GRID, componentEntries.size),
            SidebarCategory(1, tr("效果"), DemoIcons.EFFECTS, effectEntries.size),
            SidebarCategory(2, tr("导航"), DemoIcons.NAVIGATION, navigationEntries.size),
            SidebarCategory(3, tr("主题"), DemoIcons.PALETTE, null),
        )
    }
    val railShift = animateFloatAsState(
        if (railed) 1f else 0f,
        if (reduceMotion) snap() else DemoReflowSpring,
        label = "railPlacement",
    )
    Box(shortcuts.fillMaxSize().background(pageBg)) {
        TabletRail(
            visible = railed,
            progress = { railShift.value },
            categories = categories,
            selectedIndex = tabletCategory(navigation.current),
            onSelect = { index ->
                val route = catalogRoute(index)
                if (route == navigation.current) scope.launch { history.reselectCurrent() } else navigation.open(route)
            },
            onSearch = { navigation.open(CatalogSearchRoute) },
        )
        // 正文一次排到新宽度，移动只在图层上做
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(if (railed) WindowInsets.safeDrawing.only(WindowInsetsSides.Start) else WindowInsets(0))
                .padding(start = if (railed) MochiNavigationRailDefaults.Width else 0.dp)
                .graphicsLayer {
                    translationX = (railShift.value - if (railed) 1f else 0f) * MochiNavigationRailDefaults.Width.toPx()
                },
        ) {
            val density = LocalDensity.current
            val viewportW = constraints.maxWidth
            val viewportH = constraints.maxHeight
            val viewportWDp = with(density) { viewportW.toDp() }
            val isLandscape = viewportWDp >= TabletSplitThreshold
            val sidebarWDp = if (isLandscape) DockedSidebarWidth else 292.dp
            val stackedBar = viewportWDp < 600.dp
            val sidebarLimit = if (stackedBar) 0.86f else 0.44f
            val sidebarWPx = with(density) { sidebarWDp.toPx() }.coerceAtMost(viewportW * sidebarLimit)
            val floatInsetPx = with(density) { FloatingSidebarInset.toPx() }
            val sidebarGapPx = with(density) { FloatingSidebarGap.toPx() }

            val ignoreStatusBars = LocalMochiIgnoreStatusBarInsets.current
            val statusTopPx = if (ignoreStatusBars) 0f else WindowInsets.statusBars.getTop(density).toFloat()
            val navBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
            val titleBarHeightPx = with(density) { MochiTitleBarDefaults.Height.toPx() }
            val contentLiftPx = if (ignoreStatusBars) 0f else with(density) { MochiTitleBarDefaults.ContentLift.toPx() }
            val capsuleHeightPx = with(density) { TopTabHeight.toPx() }
            val capsuleTopPx = if (ignoreStatusBars) {
                ((titleBarHeightPx - capsuleHeightPx) * 0.5f).coerceAtLeast(0f)
            } else {
                (statusTopPx + (titleBarHeightPx - capsuleHeightPx) * 0.5f - contentLiftPx)
                    .coerceAtLeast(if (statusTopPx < 1f) floatInsetPx else 0f)
            }

            val occupiedLeftPx = (floatInsetPx + sidebarWPx + sidebarGapPx).roundToInt().toFloat()
            val maxSidebarInsetDp = if (isLandscape) {
                with(density) { occupiedLeftPx.toDp() }
            } else {
                0.dp
            }
            val restingInsetPx = if (isLandscape && isOpen) occupiedLeftPx else 0f
            val sidebarInsetDp = if (isLandscape && isOpen) maxSidebarInsetDp else 0.dp
            val openProgressLambda: () -> Float = remember(isLandscape, shift) {
                {
                    if (isLandscape) shift.value.coerceIn(0f, 1f) else 0f
                }
            }
            val slideOffsetLambda: () -> Float = remember(isLandscape, occupiedLeftPx, restingInsetPx, shift) {
                {
                    if (isLandscape) {
                        occupiedLeftPx * shift.value.coerceIn(0f, 1f) - restingInsetPx
                    } else {
                        0f
                    }
                }
            }

            val toggleSidebar: () -> Unit = remember(isOpen, reduceMotion) {
                {
                    userToggled = true
                    setSidebarOpen(!isOpen)
                }
            }
            val tabletController = remember(
                viewportW,
                isOpen,
                isLandscape,
                toggleSidebar,
                sidebarInsetDp,
                maxSidebarInsetDp,
                openProgressLambda,
                slideOffsetLambda,
            ) {
                TabletSidebarController(
                    viewportWidthPx = viewportW,
                    isSidebarOpen = isOpen,
                    isLandscape = isLandscape,
                    onToggleSidebar = toggleSidebar,
                    sidebarInsetDp = sidebarInsetDp,
                    maxSidebarInsetDp = maxSidebarInsetDp,
                    sidebarOpenProgress = openProgressLambda,
                    sidebarSlideOffsetPx = slideOffsetLambda,
                )
            }

            val currentRoute = navigation.current
            val isAtHome = currentRoute.startsWith("home/")
            val activeTabIndex = tabletCategory(currentRoute)

            val topTabItems = remember(categories) {
                categories.map { cat ->
                    MochiTabItem(cat.title) { tint -> Glyph(cat.icon, tint, size = 20) }
                }.toImmutableList()
            }

            // 以右侧内容区为基准。窄窗口给历史、折叠标题和右侧操作预留空间。
            val sideActionsWidth = TopTabSideButtonWidth * 2 + TopTabInnerInset * 2
            // 手机上手动启用平板时让标签独占首行，第二行保留历史、标题和页面操作。
            val barInset = if (stackedBar && !railed) MochiTitleBarDefaults.Height else 0.dp
            val reserved = if (stackedBar) 24.dp else 312.dp
            val itemWidth = ((viewportWDp - reserved - sideActionsWidth) / categories.size).coerceIn(44.dp, TopTabItemWidth)
            val capsuleWidth = itemWidth * categories.size + sideActionsWidth
            val reservation = remember(isOpen, capsuleWidth, stackedBar, railed) {
                MochiTitleBarReservation(108.dp, if (isOpen || stackedBar || railed) 0.dp else capsuleWidth)
            }
            val capsuleWidthPx = with(density) { capsuleWidth.toPx() }
            fun selectDestination(route: String) {
                if (route == currentRoute) {
                    scope.launch { history.reselectCurrent() }
                } else {
                    navigation.open(route)
                }
                if (!isLandscape && isOpen) {
                    userToggled = true
                    setSidebarOpen(false)
                }
            }

            val onSelectCategory: (Int) -> Unit = { selectDestination(catalogRoute(it)) }

            // 只看侧栏自己的动画。正文归位略晚，等它的话中间几帧标签栏和变形层都不画文字，会闪一下空白
            val isMorphActive by remember {
                derivedStateOf {
                    isOpen ||
                        isAnimating ||
                        closeFrom != null ||
                        morphProgress > 0.0005f
                }
            }

            val dstTop = if (ignoreStatusBars) floatInsetPx else capsuleTopPx
            val bottomMarginPx = maxOf(floatInsetPx, navBottomPx + with(density) { 4.dp.toPx() })
            val dstBottom = (viewportH - bottomMarginPx).coerceAtLeast(dstTop + capsuleHeightPx)

            CompositionLocalProvider(
                LocalTabletSidebarController provides tabletController,
                LocalTabletNavigation provides navigation,
                LocalMochiSheetPresentation provides MochiSheetPresentation.Centered,
            ) {
                // 背景录制层：固定保持完整视口尺寸，绝不在开合动画途中逐帧改变尺寸或混入遮罩重录金字塔
                Box(
                    Modifier
                        .fillMaxSize()
                        .mochiBackdropSource(shellBackdrop)
                        .background(pageBg)
                        .padding(top = barInset),
                ) {
                    CompositionLocalProvider(LocalMochiTitleBarReservation provides reservation) {
                        val detail: @Composable (String) -> Unit = { route ->
                            TabletSplitPaneBox(restingInsetPx, slideOffsetLambda) {
                                when (route) {
                                    catalogRoute(3) -> ThemeTab(controller)
                                    "push", "sharedbar" -> MochiNavHost(rememberMochiNavigator(route), content = routeContent)
                                    else -> routeContent(route)
                                }
                            }
                        }
                        // 从卡片切到其他页面时，让同一份详情随目录的历史图层一起退场。
                        // 每个目录独立持有，快速连续切页时不会挪走还在退场的上一张卡片。
                        val renderDetail by rememberUpdatedState(detail)
                        val card = remember(history.current) {
                            movableContentOf { route: String ->
                                Box(Modifier.fillMaxSize().background(pageBg)) { renderDetail(route) }
                            }
                        }
                        MochiNavHost(
                            nav,
                            Modifier.fillMaxSize(),
                            // 目录网格透明，来源转场的衬底要与静止时的目录一致。
                            spec = MochiNavDefaults.spec(backdrop = pageBg),
                            predictiveBack = LocalDemoAppearance.current?.predictiveBack ?: true,
                        ) { layer ->
                            if (layer == "home") {
                                MochiHistoryNavHost(history, Modifier.fillMaxSize(), handleBack = !nav.canPop) { route ->
                                    val active = route == history.current
                                    val cascade = rememberEnteringCascadeSession(active = active)
                                    CompositionLocalProvider(LocalCatalogCascade provides cascade) {
                                        when (route) {
                                            catalogRoute(0) -> CatalogGrid(tr("组件"), componentEntries, listMode, changeView)
                                            catalogRoute(1) -> CatalogGrid(tr("效果"), effectEntries, listMode, changeView)
                                            catalogRoute(2) -> CatalogGrid(tr("导航"), navigationEntries, listMode, changeView)
                                            else -> detail(route)
                                        }
                                    }
                                    // 目录保留滚动位置。只有离开目录时才接手上一次实际显示的详情，
                                    // 普通返回仍由 MochiNavHost 缩回原卡片。
                                    var lastCard by remember { mutableStateOf<(@Composable () -> Unit)?>(null) }
                                    if (active) {
                                        val opened = nav.current.takeIf { nav.canPop }
                                        val surface: (@Composable () -> Unit)? = remember(opened, card) {
                                            if (opened == null) {
                                                null
                                            } else {
                                                @Composable {
                                                    card(opened)
                                                }
                                            }
                                        }
                                        SideEffect { lastCard = surface }
                                    } else {
                                        lastCard?.invoke()
                                    }
                                }
                            } else {
                                card(layer)
                            }
                        }
                    }
                }

                // 历史按钮只挂载一次，跟随内容区平移，竖屏时位于遮罩下方。
                CompositionLocalProvider(LocalMochiBackdrop provides shellBackdrop) {
                    Box(
                        Modifier.offset {
                            val start = MochiButtonDefaults.BarHorizontalPadding.toPx()
                            val y = capsuleTopPx + barInset.toPx()
                            IntOffset((start + occupiedLeftPx * openProgressLambda()).roundToInt(), y.roundToInt())
                        },
                    ) {
                        TabletHistoryButtons(navigation)
                    }
                }

                // 覆盖式侧栏在主区之后登记返回；临时面板在侧栏之后，按可见的层级依次关闭。
                DemoBackHandler(enabled = !isLandscape && isOpen) {
                    userToggled = true
                    setSidebarOpen(false)
                }

                // 竖屏展开侧边栏时的轻柔遮罩（置于 mochiBackdropSource 之外，避免遮罩透明度变化连带触发整页模糊金字塔重录）
                val showingScrim by remember(isLandscape) {
                    derivedStateOf { !isLandscape && isMorphActive }
                }
                if (showingScrim) {
                    val isDark = MochiTheme.colorScheme.isDark
                    val scrimColor = Color.Black.copy(alpha = if (isDark) 0.26f else 0.12f)
                    Spacer(
                        Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val p = shift.value.coerceIn(0f, 1f)
                                if (p > 0.001f) drawRect(scrimColor, alpha = p)
                            }
                            .then(
                                if (isOpen) {
                                    Modifier.pointerInput(Unit) {
                                        detectTapGestures {
                                            userToggled = true
                                            setSidebarOpen(false)
                                        }
                                    }
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }

                // 展开期间由融球层接手整个胶囊，侧栏与可点击的标签栏互斥。
                if (railed) {
                    // 窄侧栏在正文外面
                } else if (!isMorphActive) {
                    val tabBehavior = remember(itemWidth) {
                        MochiTabBarDefaults.behavior(height = TopTabHeight, itemWidth = itemWidth)
                    }
                    val sidebarDesc = tr("打开侧边栏", "Show sidebar", "Mostrar barra lateral")
                    val searchDesc = catalogSearchTitle()
                    val leadingAct = remember(toggleSidebar, sidebarDesc) {
                        MochiTabBarAction(onClick = toggleSidebar, contentDescription = sidebarDesc) { tint ->
                            Glyph(DemoIcons.PANEL_LEFT, tint, size = 19)
                        }
                    }
                    val trailingAct = remember(navigation, searchDesc) {
                        MochiTabBarAction(onClick = { navigation.open(CatalogSearchRoute) }, contentDescription = searchDesc) { tint ->
                            Glyph(DemoIcons.SEARCH, tint, size = 18)
                        }
                    }
                    MochiTabBar(
                        selectedIndex = activeTabIndex,
                        onSelect = onSelectCategory,
                        items = topTabItems,
                        modifier = Modifier.offset { IntOffset(0, capsuleTopPx.roundToInt()) },
                        behavior = tabBehavior,
                        windowInsets = WindowInsets(0),
                        onReselect = onSelectCategory,
                        material = MochiTheme.materials.bar,
                        backdrop = shellBackdrop,
                        textOnly = true,
                        leadingAction = leadingAct,
                        trailingAction = trailingAct,
                    )
                } else {
                    val srcLeft = (viewportW - capsuleWidthPx) * 0.5f
                    val srcRect = Rect(
                        left = srcLeft,
                        top = capsuleTopPx,
                        right = srcLeft + capsuleWidthPx,
                        bottom = capsuleTopPx + capsuleHeightPx,
                    )
                    // 落在整像素上，停下时文字才清楚
                    val dstRect = Rect(
                        left = floatInsetPx.roundToInt().toFloat(),
                        top = dstTop.roundToInt().toFloat(),
                        right = (floatInsetPx + sidebarWPx).roundToInt().toFloat(),
                        bottom = dstBottom.roundToInt().toFloat(),
                    )
                    val dstRadiusPx = with(density) { FloatingSidebarCorner.toPx() }
                    val minEdgePx = with(density) { 2.dp.toPx() }
                    val sweepPadPx = with(density) { 80.dp.toPx() }
                    // 四边均保留充足扫掠与融球外鼓余量，防止 x0/y0 - bulge 越过 holdRect 边界导致模糊金字塔在变形途中逐帧扩缩重建
                    val holdRect = remember(srcRect, dstRect, sweepPadPx) {
                        Rect(
                            left = min(srcRect.left, dstRect.left) - sweepPadPx,
                            top = min(srcRect.top, dstRect.top) - sweepPadPx,
                            right = max(srcRect.right, dstRect.right) + sweepPadPx,
                            bottom = max(srcRect.bottom, dstRect.bottom) + sweepPadPx,
                        )
                    }
                    val srcShortSide = min(srcRect.width, srcRect.height)
                    val dstShortSide = min(dstRect.width, dstRect.height)
                    val dens = density.density
                    val viewportWF = viewportW.toFloat()
                    val viewportHF = viewportH.toFloat()

                    val restingOpenFrame = remember(dstRect, dstRadiusPx) {
                        SidebarMorphFrame(
                            platter = dstRect,
                            radius = dstRadiusPx,
                            droplet = null,
                            blend = 0f,
                            settled = 1f,
                            travel = 1f,
                            contentScale = 1f,
                        )
                    }

                    val morphFrameState = remember(
                        srcRect,
                        dstRect,
                        dstRadiusPx,
                        dens,
                        minEdgePx,
                        viewportWF,
                        viewportHF,
                        restingOpenFrame,
                    ) {
                        derivedStateOf {
                            val v = morphProgress
                            val from = closeFrom
                            if (from == null) {
                                if (isOpen && !isAnimating && v >= 0.9995f) {
                                    restingOpenFrame
                                } else {
                                    sidebarMorphOpen(
                                        t = v * SidebarMorphOpenSeconds,
                                        anchor = srcRect,
                                        card = dstRect,
                                        cardRadius = dstRadiusPx,
                                        density = dens,
                                        minEdgePx = minEdgePx,
                                        viewportW = viewportWF,
                                        viewportH = viewportHF,
                                    )
                                }
                            } else {
                                val t = (1f - v / from.coerceAtLeast(1e-3f)).coerceIn(0f, 1f) * SidebarMorphCloseSeconds
                                sidebarMorphClose(
                                    t = t,
                                    startT = if (from >= 0.9995f) null else from * SidebarMorphOpenSeconds,
                                    anchor = srcRect,
                                    card = dstRect,
                                    cardRadius = dstRadiusPx,
                                    density = dens,
                                    minEdgePx = minEdgePx,
                                    viewportW = viewportWF,
                                    viewportH = viewportHF,
                                )
                            }
                        }
                    }
                    val currentFrame: () -> SidebarMorphFrame = { morphFrameState.value }

                    val slots = remember(capsuleWidthPx, capsuleHeightPx, categories.size) {
                        CapsuleSlots(
                            width = capsuleWidthPx,
                            height = capsuleHeightPx,
                            inset = with(density) { TopTabInnerInset.toPx() },
                            side = with(density) { TopTabSideButtonWidth.toPx() },
                            count = categories.size,
                        )
                    }
                    val travelTargets = remember { SidebarTravelTargets() }
                    val travelMotion = remember(slots, travelTargets, morphFrameState) {
                        SidebarTravel(
                            slots = slots,
                            targets = travelTargets,
                            travel = { morphFrameState.value.travel },
                            droplet = { morphFrameState.value.droplet },
                            platter = { morphFrameState.value.platter },
                            contentScale = { morphFrameState.value.contentScale },
                        )
                    }

                    MochiMorphGlassSurface(
                        bounds = { currentFrame().platter },
                        cornerRadiusPx = { currentFrame().radius },
                        modifier = Modifier.fillMaxSize(),
                        partnerBounds = { currentFrame().droplet },
                        partnerCornerRadiusPx = {
                            val d = currentFrame().droplet
                            if (d == null) 0f else min(d.width, d.height) * 0.5f
                        },
                        smoothBlendPx = { currentFrame().blend },
                        hold = { holdRect },
                        recipeSidePx = {
                            lerp(srcShortSide, dstShortSide, currentFrame().settled)
                        },
                        holdRecipeSidePx = { dstShortSide },
                        material = MochiTheme.materials.bar,
                        backdrop = shellBackdrop,
                        partnerContent = if (isAnimating) {
                            {
                                SidebarTravelLayer(
                                    motion = travelMotion,
                                    categories = categories,
                                    selectedIndex = activeTabIndex,
                                    style = sidebarTravelStyle(),
                                    rowTextStart = with(density) { SidebarRowTextStart.toPx() },
                                    pillInset = with(density) { MochiSidebarDefaults.ItemInset.toPx() },
                                )
                            }
                        } else {
                            null
                        },
                    ) {
                        val dstWInt = dstRect.width.roundToInt().coerceAtLeast(1)
                        val dstHInt = dstRect.height.roundToInt().coerceAtLeast(1)
                        Box(
                            Modifier
                                .layout { measurable, constraints ->
                                    // 报告的大小不能超过外框，超出时会被居中摆放，顶边就对不齐了
                                    val p = measurable.measure(Constraints.fixed(dstWInt, dstHInt))
                                    layout(constraints.constrainWidth(dstWInt), constraints.constrainHeight(dstHInt)) { p.place(0, 0) }
                                }
                                // 贴着外框左上角按外框宽度缩放，下沿展开到哪里就露出到哪里
                                .graphicsLayer {
                                    val m = currentFrame()
                                    val a = travelMotion.contentAlpha
                                    alpha = a
                                    compositingStrategy = if (a < 0.999f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
                                    transformOrigin = TransformOrigin(0f, 0f)
                                    scaleX = m.contentScale
                                    scaleY = m.contentScale
                                },
                        ) {
                            ExpandedSidebarBody(
                                morphing = isAnimating,
                                motion = travelMotion,
                                categories = categories,
                                activeCategoryIndex = activeTabIndex,
                                isAtHome = isAtHome,
                                currentDetailRoute = currentRoute,
                                componentEntries = componentEntries,
                                effectEntries = effectEntries,
                                navigationEntries = navigationEntries,
                                onCollapseSidebar = toggleSidebar,
                                onSelectCategory = onSelectCategory,
                                onSelectEntry = { selectDestination(it.id) },
                                onOpenAbout = { selectDestination("about") },
                            )
                        }
                    }
                }
                TabletTaskPanel(navigation, routeContent)
            }
        }
    }
}

/** 侧栏叠在玻璃上时换成玻璃的文字和选中色。 */
@Composable
private fun shellSidebarColors(): MochiSidebarColors {
    val hasGlass = MochiTheme.materials.bar != null
    val glassDark = LocalMochiGlassDark.current
    val base = MochiSidebarDefaults.colors()
    return remember(hasGlass, glassDark, base) {
        if (!hasGlass) {
            base
        } else {
            base.copy(
                content = MochiGlassContent.label(glassDark),
                secondaryContent = MochiGlassContent.secondary(glassDark),
                selected = if (glassDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f),
                pressed = if (glassDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.05f),
            )
        }
    }
}

@Composable
private fun sidebarTravelStyle(): SidebarTravelStyle {
    val hasGlass = MochiTheme.materials.bar != null
    val glassDark = LocalMochiGlassDark.current
    val tab = MochiTabBarDefaults.colors()
    val row = shellSidebarColors()
    val tabContent = if (hasGlass) MochiGlassContent.label(glassDark) else tab.content
    return SidebarTravelStyle(
        tabText = MochiTheme.textStyles.footnote.copy(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
        rowText = MochiTheme.textStyles.body,
        tabContent = tabContent,
        tabSelectedContent = tab.selectedContent,
        rowContent = row.content,
        headerContent = row.content,
        searchContent = tabContent,
        tabPill = if (hasGlass) Color.Black.copy(alpha = if (glassDark) 0.30f else 0.10f) else tab.indicator,
        rowPill = row.selected,
    )
}

@Composable
private fun ExpandedSidebarBody(
    morphing: Boolean,
    motion: SidebarTravel,
    categories: List<SidebarCategory>,
    activeCategoryIndex: Int,
    isAtHome: Boolean,
    currentDetailRoute: String,
    componentEntries: ImmutableList<CatalogEntry>,
    effectEntries: ImmutableList<CatalogEntry>,
    navigationEntries: ImmutableList<CatalogEntry>,
    onCollapseSidebar: () -> Unit,
    onSelectCategory: (Int) -> Unit,
    onSelectEntry: (CatalogEntry) -> Unit,
    onOpenAbout: () -> Unit,
) {
    val cs = MochiTheme.colorScheme
    val targets = motion.targets
    val hasGlass = MochiTheme.materials.bar != null
    val glassDark = LocalMochiGlassDark.current
    val sidebarColors = shellSidebarColors()
    val pillButtonBg = if (hasGlass) {
        MochiGlassContent.separator(glassDark)
    } else {
        cs.onSurface.copy(alpha = if (cs.isDark) 0.12f else 0.07f)
    }

    var sidebarQuery by rememberSaveable { mutableStateOf("") }
    val sidebarListState = rememberLazyListState()

    val displayedEntries = remember(sidebarQuery, activeCategoryIndex, componentEntries, effectEntries, navigationEntries) {
        val trimmed = sidebarQuery.trim()
        if (trimmed.isNotEmpty()) {
            catalog.filter {
                it.title.contains(trimmed, ignoreCase = true) ||
                    it.id.contains(trimmed, ignoreCase = true) ||
                    it.originalTitle.contains(trimmed, ignoreCase = true)
            }
        } else {
            when (activeCategoryIndex) {
                1 -> effectEntries
                2 -> navigationEntries
                0 -> componentEntries
                else -> emptyList()
            }
        }
    }

    val sectionHeaderTitle = remember(sidebarQuery, activeCategoryIndex, DemoLanguage.locale) {
        if (sidebarQuery.isNotBlank()) {
            tr("匹配组件", "Matching items", "Coincidencias")
        } else {
            when (activeCategoryIndex) {
                0 -> tr("组件目录", "Components", "Componentes")
                1 -> tr("效果目录", "Effects", "Efectos")
                2 -> tr("导航目录", "Navigation", "Navegación")
                else -> null
            }
        }
    }

    // 展开时各行跟着外框露出来，不另外逐行弹入；只有换目录才重新排一遍。
    val sidebarCascade = rememberSwitchCascadeSession(activeCategoryIndex to sidebarQuery.isNotBlank())
    // 开合途中标题、选中底块和收起图标由 SidebarTravelLayer 画
    val categoryColors = if (morphing) {
        sidebarColors.copy(content = Color.Transparent, selected = Color.Transparent)
    } else {
        sidebarColors
    }

    // 侧边栏内部子控件（如搜索框）不再重复对底层页面做二次玻璃折射，直接使用清透的胶囊填充叠在侧边栏整块玻璃之上
    CompositionLocalProvider(LocalMochiBackdrop provides null) {
        Column(
            Modifier
                .fillMaxSize()
                .then(targets.rootModifier())
                .padding(top = 6.dp, bottom = 6.dp),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = motion.headerAlpha }
                    .height(TopTabHeight)
                    .padding(
                        start = MochiSidebarDefaults.ItemInset + 8.dp,
                        end = MochiSidebarDefaults.ItemInset,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    tr("麻薯 Mochi", "Mochi", "Mochi"),
                    style = MochiTheme.textStyles.navTitle,
                    color = sidebarColors.content,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                // 与 26.dp 面板右上圆角同心（10.dp 边距 + 18.dp 半径 = 28/26.dp）的半透胶囊收起按钮
                Box(
                    Modifier
                        .then(targets.modifier(SidebarTravelTargets.PANEL))
                        .size(36.dp)
                        .clip(MochiCapsule)
                        .background(pillButtonBg, MochiCapsule)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Button,
                            onClick = onCollapseSidebar,
                        )
                        .semantics { contentDescription = tr("收起侧边栏", "Hide sidebar", "Ocultar barra lateral") },
                    contentAlignment = Alignment.Center,
                ) {
                    if (!morphing) Glyph(DemoIcons.PANEL_LEFT, sidebarColors.content, size = 19)
                }
            }

            Box(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = motion.headerAlpha }
                    .padding(horizontal = MochiSidebarDefaults.ItemInset, vertical = 6.dp),
            ) {
                MochiSearchBar(
                    query = sidebarQuery,
                    onQueryChange = { sidebarQuery = it },
                    modifier = targets.modifier(SidebarTravelTargets.SEARCH).fillMaxWidth(),
                    placeholder = tr("筛选目录", "Filter catalog", "Filtrar catálogo"),
                )
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .mochiScrollFadeMask(sidebarListState),
                state = sidebarListState,
                contentPadding = PaddingValues(top = 4.dp, bottom = 10.dp),
                flingBehavior = MochiScrollDefaults.flingBehavior(),
            ) {
                if (sidebarQuery.isBlank()) {
                    itemsIndexed(categories, key = { _, cat -> "cat-${cat.tabIndex}" }) { _, cat ->
                        val isHomeCat = isAtHome && activeCategoryIndex == cat.tabIndex
                        val isThemeSubRoute = cat.tabIndex == 3 && activeCategoryIndex == 3
                        val isCatSelected = isHomeCat || isThemeSubRoute
                        MochiSidebarItem(
                            title = cat.title,
                            selected = isCatSelected,
                            onClick = { onSelectCategory(cat.tabIndex) },
                            modifier = targets.modifier(cat.tabIndex).graphicsLayer {
                                // 还没走进列表范围时会被列表上沿切掉，和搜索框一起显出来
                                alpha = motion.headerAlpha
                                translationY = motion.rowShift(cat.tabIndex)
                            },
                            leading = {
                                Glyph(
                                    cat.icon,
                                    if (isCatSelected) cs.primary else sidebarColors.secondaryContent,
                                    size = 20,
                                    filled = isCatSelected,
                                )
                            },
                            trailing = if (cat.count != null) {
                                {
                                    MochiCounterText(
                                        value = cat.count.toLong(),
                                        style = MochiTheme.textStyles.subhead,
                                        color = sidebarColors.secondaryContent,
                                    )
                                }
                            } else {
                                null
                            },
                            colors = categoryColors,
                        )
                    }
                }
                if (sectionHeaderTitle != null && displayedEntries.isNotEmpty()) {
                    item(key = "section-header") {
                        MochiSidebarSectionHeader(
                            sectionHeaderTitle,
                            modifier = Modifier.mochiCascadeEntrance(
                                rank = 0,
                                session = sidebarCascade,
                                minScale = 0.90f,
                                stepMillis = 20L,
                            ),
                            colors = sidebarColors,
                        )
                    }
                    itemsIndexed(displayedEntries, key = { _, entry -> "entry-${entry.id}" }) { idx, entry ->
                        val isSelected = !isAtHome && currentDetailRoute == entry.id
                        MochiSidebarItem(
                            title = entry.title,
                            selected = isSelected,
                            onClick = { onSelectEntry(entry) },
                            modifier = Modifier.mochiCascadeEntrance(
                                rank = 1 + idx,
                                session = sidebarCascade,
                                minScale = 0.86f,
                                stepMillis = 22L,
                                maxDelayMillis = 240L,
                            ),
                            leading = {
                                AppIcon(entry.glyph, catalogIconColors(), 24.dp, shape = CatalogIconShape)
                            },
                            colors = sidebarColors,
                        )
                    }
                }
            }

            Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 2.dp)) {
                val aboutSelected = LocalTabletNavigation.current?.panelRoute == "about"
                MochiSidebarItem(
                    title = tr("关于 Mochi", "About Mochi", "Acerca de Mochi"),
                    selected = aboutSelected,
                    onClick = onOpenAbout,
                    leading = {
                        Glyph(
                            DemoIcons.POPOVER,
                            if (aboutSelected) cs.primary else sidebarColors.secondaryContent,
                            size = 20,
                            filled = aboutSelected,
                        )
                    },
                    colors = sidebarColors,
                )
            }
        }
    }
}

/**
 * 以终态宽度排版。左边缘移动 S、右边缘不动，正文中心就移动 S/2。
 * 网格以这个中心为基准自行换列，动画进度只在图层中读取。
 */
@Composable
private fun TabletSplitPaneBox(restingInsetPx: Float, slideOffsetPx: () -> Float, content: @Composable () -> Unit) {
    Layout(
        content = {
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = slideOffsetPx() * 0.5f
                    },
            ) {
                content()
            }
        },
    ) { measurables, c ->
        val insetInt = restingInsetPx.roundToInt().coerceIn(0, c.maxWidth)
        val targetW = (c.maxWidth - insetInt).coerceAtLeast(1)
        val pl = measurables[0].measure(Constraints.fixed(targetW, c.maxHeight))
        layout(c.maxWidth, c.maxHeight) {
            pl.place(insetInt, 0)
        }
    }
}

private const val PlatterInControl = 0.41f
private const val DropletShare = 0.25f
private const val DropletSink = 2.2f
private const val CornersDelay = 0.075f
private const val CornersReachPerWidth = 0.48f
private const val BlendRampSeconds = 0.065f
private const val RimDepthDp = 8f

private val SidebarEaseOut = CubicBezierEasing(0f, 0f, 0.58f, 1f)
private val SidebarEaseInOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private class SidebarMorphFrame(
    val platter: Rect,
    val radius: Float,
    val droplet: Rect?,
    val blend: Float,
    val settled: Float,
    /** 内容走到哪了：0 = 还是标签栏，1 = 已是侧栏。开到一半收起时接着当前值走。 */
    val travel: Float,
    val contentScale: Float,
)

private class SidebarOpening(val platter: Rect, val radius: Float, val droplet: Rect, val progress: Float)

/**
 * 外框、水滴和圆角共用的进度，与正文横移的 [DemoReflowSpring] 一样是临界阻尼，只略快一点，免得到位前一直压着正文标题。
 * 不冲过终点：侧栏紧挨窗口边缘，冲过去会被边缘挡住，左边停了右边还在动。
 */
private fun sidebarSettle(t: Float): Float {
    if (t <= 0f) return 0f
    val x = 2f * PI.toFloat() / SidebarMorphResponse * t
    return 1f - (1f + x) * exp(-x)
}

private fun sidebarBeyondRound(anchor: Rect): Size = Size(max(0f, anchor.width - anchor.height), max(0f, anchor.height - anchor.width))

private fun sidebarRectAt(center: Offset, w: Float, h: Float): Rect =
    Rect(center.x - w * 0.5f, center.y - h * 0.5f, center.x + w * 0.5f, center.y + h * 0.5f)

private fun clampPlatterToViewport(raw: Rect, minEdgePx: Float, viewportW: Float, viewportH: Float): Rect {
    val l = raw.left.coerceAtLeast(minEdgePx)
    val t = raw.top.coerceAtLeast(minEdgePx)
    val r = raw.right.coerceAtMost((viewportW - minEdgePx).coerceAtLeast(l + 1f)).coerceAtLeast(l + 1f)
    val b = raw.bottom.coerceAtMost((viewportH - minEdgePx).coerceAtLeast(t + 1f)).coerceAtLeast(t + 1f)
    return if (l == raw.left && t == raw.top && r == raw.right && b == raw.bottom) raw else Rect(l, t, r, b)
}

private fun sunkDropletCenter(anchor: Rect, card: Rect, density: Float): Offset {
    val blendPx = SidebarMorphBlendDp * density
    val rimPx = RimDepthDp * density
    val insetX = min(card.width * 0.44f, anchor.width * DropletShare * 0.5f + blendPx + rimPx)
    val insetY = min(card.height * 0.38f, anchor.height * DropletShare * 0.5f + blendPx + rimPx * 2f)
    val sunk = Offset(
        lerp(anchor.center.x, card.center.x, 0.55f),
        lerp(anchor.center.y, card.center.y, 0.36f),
    )
    val minX = card.left + insetX
    val maxX = max(minX, card.right - insetX)
    val minY = card.top + insetY
    val maxY = max(minY, card.bottom - insetY)
    return Offset(sunk.x.coerceIn(minX, maxX), sunk.y.coerceIn(minY, maxY))
}

/**
 * 保留 418 版两块独立玻璃球在斜向飞行途中的双球姿态与凹腰融球拉丝（允许两球外边缘拉开最多 [maxGapPx] 的间距，不强行吞并），
 * 仅在跨屏距离过大、间距即将超过 `maxGapPx`（远小于 `smin` 断裂阈值 `blend / 2 = 27dp`）时轻柔拉近水滴，使两块玻璃离得更近、融球颈不断裂。
 */
private fun clampDropletMaxGap(droplet: Rect, platter: Rect, platterRadius: Float, maxGapPx: Float): Rect {
    val pr = min(platterRadius, min(platter.width, platter.height) * 0.5f)
    val dr = min(droplet.width, droplet.height) * 0.5f
    val pMinX = platter.left + pr
    val pMaxX = max(pMinX, platter.right - pr)
    val pMinY = platter.top + pr
    val pMaxY = max(pMinY, platter.bottom - pr)

    val dHalfInnerW = max(0f, droplet.width * 0.5f - dr)
    val dHalfInnerH = max(0f, droplet.height * 0.5f - dr)
    val dcx = droplet.center.x
    val dcy = droplet.center.y

    val cxClamped = dcx.coerceIn(pMinX, pMaxX)
    val cyClamped = dcy.coerceIn(pMinY, pMaxY)
    val dx = cxClamped.coerceIn(dcx - dHalfInnerW, dcx + dHalfInnerW)
    val dy = cyClamped.coerceIn(dcy - dHalfInnerH, dcy + dHalfInnerH)
    val px = dx.coerceIn(pMinX, pMaxX)
    val py = dy.coerceIn(pMinY, pMaxY)

    val vx = px - dx
    val vy = py - dy
    val coreDist = sqrt(vx * vx + vy * vy)
    val maxAllowedCoreDist = pr + dr + maxGapPx
    if (coreDist <= maxAllowedCoreDist || coreDist <= 1e-3f) return droplet

    val pull = coreDist - maxAllowedCoreDist
    val inv = 1f / coreDist
    return droplet.translate(vx * inv * pull, vy * inv * pull)
}

private fun sidebarOpening(
    t: Float,
    anchor: Rect,
    card: Rect,
    cardRadius: Float,
    density: Float,
    minEdgePx: Float,
    viewportW: Float,
    viewportH: Float,
): SidebarOpening {
    val progress = sidebarSettle(t)
    val cw = card.width.coerceAtLeast(1f)
    val scale = lerp(PlatterInControl * min(anchor.width, anchor.height) / cw, 1f, progress)
    val height = lerp(card.width, card.height, progress)
    val beyond = sidebarBeyondRound(anchor)
    val left = (1f - progress).coerceIn(0f, 1f)
    val center = Offset(lerp(anchor.center.x, card.center.x, progress), lerp(anchor.center.y, card.center.y, progress))
    val rawPlatter =
        sidebarRectAt(center, max(1f, card.width * scale + beyond.width * left), max(1f, height * scale + beyond.height * left))
    val platter = clampPlatterToViewport(rawPlatter, minEdgePx, viewportW, viewportH)
    val corners = cardRadius + card.width * CornersReachPerWidth * (1f - sidebarSettle(t - CornersDelay))
    val platterRadius = max(0f, min(height * 0.5f, corners) * scale)
    val settled = progress.coerceIn(0f, 1f)
    // 水滴横向对准外框、比它更早收小，融在一起的轮廓才左右匀称。两者错开时会顶在一角鼓出个尖
    val dropletMove = 1f - (1f - settled).pow(DropletSink)
    val extent = lerp(1f, DropletShare, dropletMove)
    val target = sunkDropletCenter(anchor, card, density)
    val rawDroplet = sidebarRectAt(
        Offset(platter.center.x, lerp(anchor.center.y, target.y, dropletMove)),
        max(1f, anchor.width * extent),
        max(1f, anchor.height * extent),
    )
    val droplet = clampDropletMaxGap(rawDroplet, platter, platterRadius, MaxDropletGapDp * density)
    return SidebarOpening(platter, platterRadius, droplet, progress)
}

private fun sidebarRoundedDist(outer: Rect, outerR: Float, p: Offset): Float {
    val r = min(outerR, min(outer.width, outer.height) * 0.5f)
    val qx = abs(p.x - outer.center.x) - (outer.width * 0.5f - r)
    val qy = abs(p.y - outer.center.y) - (outer.height * 0.5f - r)
    val ox = max(qx, 0f)
    val oy = max(qy, 0f)
    return sqrt(ox * ox + oy * oy) + min(max(qx, qy), 0f) - r
}

private fun sidebarMerged(platter: Rect, radius: Float, droplet: Rect, blend: Float): Boolean {
    val outermost = maxOf(
        sidebarRoundedDist(platter, radius, droplet.topLeft),
        sidebarRoundedDist(platter, radius, droplet.topRight),
        sidebarRoundedDist(platter, radius, droplet.bottomLeft),
        sidebarRoundedDist(platter, radius, droplet.bottomRight),
    )
    return -outermost - blend >= 0f
}

private fun sidebarInsideGap(outer: Rect, outerR: Float, inner: Rect): Float = -maxOf(
    sidebarRoundedDist(outer, outerR, inner.topLeft),
    sidebarRoundedDist(outer, outerR, inner.topRight),
    sidebarRoundedDist(outer, outerR, inner.bottomLeft),
    sidebarRoundedDist(outer, outerR, inner.bottomRight),
)

private fun sidebarContainedBlend(blend: Float, platter: Rect, radius: Float, droplet: Rect): Float {
    if (blend <= 0f) return 0f
    val pill = min(droplet.width, droplet.height) * 0.5f
    val c = max(sidebarInsideGap(droplet, pill, platter), sidebarInsideGap(platter, radius, droplet))
    return min(blend, abs(c))
}

private fun sidebarMorphOpen(
    t: Float,
    anchor: Rect,
    card: Rect,
    cardRadius: Float,
    density: Float,
    minEdgePx: Float,
    viewportW: Float,
    viewportH: Float,
): SidebarMorphFrame {
    val o = sidebarOpening(t, anchor, card, cardRadius, density, minEdgePx, viewportW, viewportH)
    val settled = o.progress.coerceIn(0f, 1f)
    val blendPx = SidebarMorphBlendDp * density
    val ramp = SidebarEaseOut.transform((t / BlendRampSeconds).coerceIn(0f, 1f))
    val isMerged = sidebarMerged(o.platter, o.radius, o.droplet, blendPx)
    val blend = if (isMerged) 0f else sidebarContainedBlend(blendPx * ramp, o.platter, o.radius, o.droplet)
    return SidebarMorphFrame(
        platter = o.platter,
        radius = o.radius,
        droplet = o.droplet,
        blend = blend,
        settled = settled,
        travel = settled,
        contentScale = o.platter.width / card.width.coerceAtLeast(1f),
    )
}

private fun sidebarMorphClose(
    t: Float,
    startT: Float?,
    anchor: Rect,
    card: Rect,
    cardRadius: Float,
    density: Float,
    minEdgePx: Float,
    viewportW: Float,
    viewportH: Float,
): SidebarMorphFrame {
    val o = startT?.let { sidebarOpening(it, anchor, card, cardRadius, density, minEdgePx, viewportW, viewportH) }
    val from = o?.platter ?: card
    val fromRadius = o?.radius ?: cardRadius
    val fromDroplet = o?.droplet ?: sidebarRectAt(
        sunkDropletCenter(anchor, from, density),
        max(1f, anchor.width * DropletShare),
        max(1f, anchor.height * DropletShare),
    )
    val progress = sidebarSettle(t)
    val maxFrom = max(from.width, from.height).coerceAtLeast(1f)
    val scale = lerp(1f, PlatterInControl * min(anchor.width, anchor.height) / maxFrom, progress)
    val beyond = sidebarBeyondRound(anchor)
    val pc = progress.coerceIn(0f, 1f)
    val rawPlatter = sidebarRectAt(
        Offset(lerp(from.center.x, anchor.center.x, progress), lerp(from.center.y, anchor.center.y, progress)),
        max(1f, from.width * scale + beyond.width * pc),
        max(1f, lerp(from.height, from.width, progress) * scale + beyond.height * pc),
    )
    val platter = clampPlatterToViewport(rawPlatter, minEdgePx, viewportW, viewportH)
    val radius = max(0f, lerp(fromRadius, from.width * 0.5f, progress) * scale)
    val emerge = pc.pow(DropletSink)
    val rawDroplet = sidebarRectAt(
        Offset(
            platter.center.x,
            lerp(fromDroplet.center.y, anchor.center.y, emerge),
        ),
        max(1f, lerp(fromDroplet.width, anchor.width, emerge)),
        max(1f, lerp(fromDroplet.height, anchor.height, emerge)),
    )
    val droplet = clampDropletMaxGap(rawDroplet, platter, radius, MaxDropletGapDp * density)
    val absorbed = SidebarEaseInOut.transform(((t / SidebarMorphCloseSeconds - 0.6f) / 0.3f).coerceIn(0f, 1f))
    val blend = sidebarContainedBlend(SidebarMorphBlendDp * density * min(1f, t / 0.06f) * (1f - absorbed), platter, radius, droplet)
    return SidebarMorphFrame(
        platter = platter,
        radius = radius,
        droplet = droplet,
        blend = blend,
        settled = (1f - progress).coerceIn(0f, 1f),
        travel = (1f - progress).coerceIn(0f, 1f) * (o?.progress?.coerceIn(0f, 1f) ?: 1f),
        contentScale = platter.width / card.width.coerceAtLeast(1f),
    )
}

private fun sidebarMorphReopenProgress(closeFrom: Float, value: Float): Float {
    val t = (1f - value / closeFrom.coerceAtLeast(1e-3f)).coerceIn(0f, 1f) * SidebarMorphCloseSeconds
    val opened = if (closeFrom >= 0.9995f) 1f else sidebarSettle(closeFrom * SidebarMorphOpenSeconds).coerceIn(0f, 1f)
    val settled = (1f - sidebarSettle(t)) * opened
    var lo = 0f
    var hi = SidebarMorphOpenSeconds
    if (sidebarSettle(hi) < settled) return hi / SidebarMorphOpenSeconds
    repeat(20) {
        val mid = (lo + hi) * 0.5f
        if (sidebarSettle(mid) < settled) lo = mid else hi = mid
    }
    return (hi / SidebarMorphOpenSeconds).coerceIn(0f, 1f)
}

private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

private fun smoothstep(e0: Float, e1: Float, x: Float): Float {
    if (e1 <= e0) return if (x >= e1) 1f else 0f
    val t = ((x - e0) / (e1 - e0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}
