// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist")

package ui.feice.mochi.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.launch
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.LocalTabBarLink
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabBarBehavior
import ui.feice.mochi.basic.MochiTabBarColors
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.TabBarLink
import ui.feice.mochi.basic.rememberMochiTabBarScrollBehavior
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.glassOn
import ui.feice.mochi.effect.glass.mochiBottomBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.theme.LocalMochiReflowSpec
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiWidthClass
import ui.feice.mochi.utils.bakesOffscreenSnapshots
import ui.feice.mochi.utils.legacyFrostedGlass
import ui.feice.mochi.utils.usesGlsl

/**
 * 底部栏（标签栏、底部工具栏）从屏幕底边往上占了多高，包括导航栏和栏四周的留白。
 * [MochiTabScaffold] 提供；Mochi 的标题骨架据此把正文底部留够，最后一项不会停在标签栏下面。
 * 自己写的滚动页用 [MochiTabScaffoldDefaults.contentBottomPadding] 取底部留白，不要手写 `Spacer(112.dp)`。
 */
public val LocalMochiBottomBarInset: ProvidableCompositionLocal<Dp> = compositionLocalOf { 0.dp }

/** [MochiTabScaffold] 的选中状态。程序里切标签（比如从详情页跳到「检测」）用 [select] */
@Stable
public class MochiTabScaffoldState internal constructor(initialIndex: Int) {
    /** 当前标签的序号，从 0 开始。 */
    public var selectedIndex: Int by mutableIntStateOf(initialIndex)
        private set

    internal val pages = mutableStateMapOf<Int, TabPageSlot>()

    /** 切换到指定的标签。 */
    public fun select(index: Int) {
        selectedIndex = index
    }

    internal companion object {
        val Saver: Saver<MochiTabScaffoldState, Int> = Saver(save = { it.selectedIndex }, restore = { MochiTabScaffoldState(it) })
    }
}

/**
 * 创建并记住当前标签，旋转屏幕后仍会恢复。
 *
 * @param initialIndex 第一次显示哪个标签。
 */
@Composable
public fun rememberMochiTabScaffoldState(initialIndex: Int = 0): MochiTabScaffoldState =
    rememberSaveable(saver = MochiTabScaffoldState.Saver) { MochiTabScaffoldState(initialIndex) }

/** 为标签页正文计算避开底栏和系统导航栏的留白。 */
public object MochiTabScaffoldDefaults {
    /** 底部栏和正文最后一项之间留的空 */
    public val BarClearance: Dp = 16.dp

    /** 没有底部栏时，正文底部在导航栏之上留的空 */
    public val EndPadding: Dp = 40.dp

    /** 滚动内容底部需要留出的距离，避免被标签栏或系统导航栏遮住。库里的页面骨架已经处理。 */
    @Composable
    public fun contentBottomPadding(): Dp {
        val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val bar = LocalMochiBottomBarInset.current
        return if (bar > 0.dp) maxOf(nav + EndPadding, bar + BarClearance) else nav + EndPadding
    }
}

/**
 * 应用的主要页面框架：窄屏在底部显示标签栏，宽屏自动换成侧边导航栏。
 * 每个标签分别保存自己的状态和滚动位置，再次点击当前标签会回到顶部。
 *
 * 放在 [MochiNavHost] 的根页面里，打开下一级页面时标签栏会自动隐藏：
 *
 * ```kotlin
 * MochiNavHost(navigator) { route ->
 *     when (route) {
 *         "home" -> MochiTabScaffold(tabs) { index ->
 *             if (index == 0) LibraryPage() else SettingsPage()
 *         }
 *         "detail" -> DetailPage()
 *     }
 * }
 * ```
 *
 * 页面骨架会自动为标签栏留出底部空间。自己写滚动页面时，用 [MochiTabReselectHandler] 处理回到顶部，
 * 底部留白用 [LocalMochiBottomBarInset]。需要始终使用底栏时，用带 `adaptiveNavigation` 参数的重载。
 *
 * @param items 标签列表。
 * @param state 保存当前标签。需要由代码切换标签时自己创建并传入。
 * @param onSelect 标签切换后调用，点击和左右滑动都会触发。
 * @param behavior 底部标签栏的尺寸和动画。
 * @param background 页面底色。
 * @param swipeBetweenTabs 是否可以左右滑动切换标签。
 * @param collapseOnScroll 向下滚动时是否收起底部标签栏。
 * @param railBehavior 侧栏的尺寸和文字显示方式。
 * @param railStyle 侧栏紧贴屏幕边缘还是浮在内容旁边。
 * @param railIndicator 侧栏选中背景的形状。
 * @param railSolidSelected 侧栏选中项是否有底色。
 * @param railColors 侧栏的颜色。
 * @param railDividersAfter 侧栏在哪些序号的后面显示分隔线。
 * @param railFooter 侧栏底部的固定内容，使用 [MochiNavigationRailItem]。
 * @param content 根据标签序号显示页面。
 */
@Composable
public fun MochiTabScaffold(
    items: ImmutableList<MochiTabItem>,
    modifier: Modifier = Modifier,
    state: MochiTabScaffoldState = rememberMochiTabScaffoldState(),
    onSelect: (Int) -> Unit = {},
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
    behavior: MochiTabBarBehavior = MochiTabBarDefaults.behavior(),
    background: Color = MochiDefaults.groupedBackground(),
    swipeBetweenTabs: Boolean = true,
    collapseOnScroll: Boolean = true,
    railBehavior: MochiTabBarBehavior = MochiNavigationRailDefaults.behavior(),
    railStyle: MochiNavigationRailStyle = MochiNavigationRailDefaults.Style,
    railIndicator: MochiNavigationRailIndicator = MochiNavigationRailDefaults.Indicator,
    railSolidSelected: Boolean = MochiNavigationRailDefaults.SolidSelected,
    railColors: MochiTabBarColors = MochiNavigationRailDefaults.colors(solidSelected = railSolidSelected, style = railStyle),
    railDividersAfter: Set<Int> = emptySet(),
    railFooter: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable (index: Int) -> Unit,
) {
    MochiTabScaffold(
        items = items,
        adaptiveNavigation = true,
        modifier = modifier,
        state = state,
        onSelect = onSelect,
        colors = colors,
        behavior = behavior,
        background = background,
        swipeBetweenTabs = swipeBetweenTabs,
        collapseOnScroll = collapseOnScroll,
        railBehavior = railBehavior,
        railStyle = railStyle,
        railIndicator = railIndicator,
        railSolidSelected = railSolidSelected,
        railColors = railColors,
        railDividersAfter = railDividersAfter,
        railFooter = railFooter,
        content = content,
    )
}

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun MochiTabScaffold(
    items: ImmutableList<MochiTabItem>,
    modifier: Modifier = Modifier,
    state: MochiTabScaffoldState = rememberMochiTabScaffoldState(),
    onSelect: (Int) -> Unit = {},
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
    behavior: MochiTabBarBehavior = MochiTabBarDefaults.behavior(),
    background: Color = MochiDefaults.groupedBackground(),
    swipeBetweenTabs: Boolean = true,
    collapseOnScroll: Boolean = true,
    content: @Composable (index: Int) -> Unit,
) {
    MochiTabScaffold(
        items = items,
        adaptiveNavigation = true,
        modifier = modifier,
        state = state,
        onSelect = onSelect,
        colors = colors,
        behavior = behavior,
        background = background,
        swipeBetweenTabs = swipeBetweenTabs,
        collapseOnScroll = collapseOnScroll,
        content = content,
    )
}

/**
 * 可以选择是否在宽屏上换成侧边导航栏的页面框架，其余用法相同。
 *
 * @param items 标签列表。
 * @param adaptiveNavigation 宽屏上是否使用侧边导航栏。为 `false` 时始终使用底部标签栏。
 * @param state 保存当前标签。需要由代码切换标签时自己创建并传入。
 * @param onSelect 标签切换后调用，点击和左右滑动都会触发。
 * @param behavior 底部标签栏的尺寸和动画。
 * @param background 页面底色。
 * @param swipeBetweenTabs 是否可以左右滑动切换标签。
 * @param collapseOnScroll 向下滚动时是否收起底部标签栏。
 * @param railBehavior 侧栏的尺寸和文字显示方式。
 * @param railStyle 侧栏紧贴屏幕边缘还是浮在内容旁边。
 * @param railIndicator 侧栏选中背景的形状。
 * @param railSolidSelected 侧栏选中项是否有底色。
 * @param railColors 侧栏的颜色。
 * @param railDividersAfter 侧栏在哪些序号的后面显示分隔线。
 * @param railFooter 侧栏底部的固定内容，使用 [MochiNavigationRailItem]。
 * @param content 根据标签序号显示页面。
 */
@Composable
public fun MochiTabScaffold(
    items: ImmutableList<MochiTabItem>,
    adaptiveNavigation: Boolean,
    modifier: Modifier = Modifier,
    state: MochiTabScaffoldState = rememberMochiTabScaffoldState(),
    onSelect: (Int) -> Unit = {},
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
    behavior: MochiTabBarBehavior = MochiTabBarDefaults.behavior(),
    background: Color = MochiDefaults.groupedBackground(),
    swipeBetweenTabs: Boolean = true,
    collapseOnScroll: Boolean = true,
    railBehavior: MochiTabBarBehavior = MochiNavigationRailDefaults.behavior(),
    railStyle: MochiNavigationRailStyle = MochiNavigationRailDefaults.Style,
    railIndicator: MochiNavigationRailIndicator = MochiNavigationRailDefaults.Indicator,
    railSolidSelected: Boolean = MochiNavigationRailDefaults.SolidSelected,
    railColors: MochiTabBarColors = MochiNavigationRailDefaults.colors(solidSelected = railSolidSelected, style = railStyle),
    railDividersAfter: Set<Int> = emptySet(),
    railFooter: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable (index: Int) -> Unit,
) {
    if (items.isEmpty()) return
    val scrollBehavior = rememberMochiTabBarScrollBehavior()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    // 按标签栏高度 + 上下留白 + 底部导航栏预估首帧高度，消除首帧 onSizeChanged 触发的整棵标签页二次重组
    val navigationBars = WindowInsets.navigationBars
    val navBottomPx = navigationBars.getBottom(density)
    val estimatedBarPx = navBottomPx + with(density) { (behavior.height + TabBarVerticalPadding * 2).roundToPx() }
    var barPx by remember { mutableIntStateOf(estimatedBarPx) }
    val bottomCaptureMinPx = with(density) { BottomBackdropCaptureHeight.roundToPx() }
    val bottomCapturePaddingPx = with(density) { BottomBackdropCapturePadding.roundToPx() }
    val refreshBottomBackdropOnScroll = legacyFrostedGlass || usesGlsl || bakesOffscreenSnapshots
    // 给高底栏 / 大字体 / accessory 留足玻璃采样半径，避免顶部 CLAMP 拉花；
    // 需主动刷新快照的平台在此订阅在场标签页的滚动位置，确保 scrollBy / animateScrollToItem 等程序化滚动同样实时更新底栏玻璃背景
    val bottomCaptureHeight = remember(
        state,
        density,
        navigationBars,
        bottomCaptureMinPx,
        bottomCapturePaddingPx,
        refreshBottomBackdropOnScroll,
    ) {
        {
            if (refreshBottomBackdropOnScroll) {
                for (slot in state.pages.values) {
                    if (slot.hasTopBar) slot.topBarProgress()
                }
            }
            val navBottom = navigationBars.getBottom(density)
            maxOf(barPx, bottomCaptureMinPx + navBottom) + bottomCapturePaddingPx
        }
    }
    val currentOnSelect by rememberUpdatedState(onSelect)
    val select: (Int) -> Unit = remember(state, scrollBehavior) {
        { index ->
            state.select(index)
            scrollBehavior.expand()
            currentOnSelect(index)
        }
    }
    val reselect: (Int) -> Unit = { index ->
        scrollBehavior.expand()
        scope.launch { state.pages[index]?.action?.invoke() }
    }
    val pages = remember(items.size) { List(items.size) { it } }
    // 页面转场和标签栏共用一个时钟：选中块等页面预热完起步再出发，拖页面时跟手、松手接页面的速度
    val link = remember(state) { TabBarLink(state.selectedIndex) }
    val safeInsets = WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures)
    BoxWithConstraints(
        modifier.fillMaxSize().background(background).windowInsetsPadding(safeInsets.only(WindowInsetsSides.Horizontal)),
    ) {
        val useRail = adaptiveNavigation && MochiDefaults.widthClass(maxWidth) != MochiWidthClass.Compact
        val selected = state.selectedIndex.coerceIn(0, items.lastIndex.coerceAtLeast(0))
        val reduce = mochiReduceMotion()
        val target = if (useRail) 1f else 0f
        // Activity 重建时沿用离开前的布局位置。连续调窗则由同一条弹簧接着走。
        val placement = rememberSaveable(saver = NavigationPlacementSaver) { Animatable(target) }
        val reflow = LocalMochiReflowSpec.current
        val placementSpec = reflow ?: MochiMotionTokens.Page
        LaunchedEffect(useRail, reduce, placementSpec) {
            if (reduce) placement.snapTo(target) else placement.animateTo(target, placementSpec)
        }
        val fraction = { if (reduce) target else placement.value.coerceIn(0f, 1f) }
        val opacity = rememberSaveable(saver = NavigationPlacementSaver) { Animatable(target) }
        LaunchedEffect(useRail, reduce) {
            if (reduce) opacity.snapTo(target) else opacity.animateTo(target, MochiMotionTokens.Fade)
        }
        val railOpacity = { if (reduce) target else opacity.value }
        val showBottom by remember(useRail, reduce, placement) {
            derivedStateOf { !useRail || (!reduce && placement.value < 1f) }
        }
        val backdrop = if (showBottom && glassOn(GlassRole.Bar)) rememberMochiBackdrop(background) else null
        val insetFraction = if (reflow == null) fraction() else target
        val bottomInset = with(density) { barPx.toDp() * (1f - insetFraction) }
        // 只替换导航控件，页面始终在同一组合位置，调整窗口大小时保留列表和输入状态。
        val showRail by remember(useRail, reduce, placement) {
            derivedStateOf { useRail || (!reduce && placement.value > 0f) }
        }
        // 先组合页面再组合侧栏：页面始终固定在第 0 组合槽位（调窗时不重建），且首帧即可同步向侧栏提供顶栏高度与材质状态。
        Layout(
            modifier = Modifier.fillMaxSize(),
            content = {
                CompositionLocalProvider(LocalMochiBottomBarInset provides bottomInset) {
                    MochiTabPageTransition(
                        targetState = selected,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(
                                if (backdrop != null) {
                                    Modifier.mochiBottomBackdropSource(backdrop, bottomCaptureHeight)
                                } else {
                                    Modifier
                                },
                            )
                            .then(
                                if (!useRail && collapseOnScroll) {
                                    Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
                                } else {
                                    Modifier
                                },
                            ),
                        pages = if (swipeBetweenTabs) pages else null,
                        onPageChange = select,
                        background = background,
                        link = link,
                        linkIndex = { it },
                    ) { page ->
                        if (page !in items.indices) return@MochiTabPageTransition
                        val slot = remember(state, page) { TabPageSlot().also { state.pages[page] = it } }
                        DisposableEffect(state, page, slot) {
                            state.pages[page] = slot
                            onDispose { if (state.pages[page] === slot) state.pages.remove(page) }
                        }
                        // 底部条带 backdrop 仅供底部标签栏取样，不覆写子页面的 LocalGlassSources.page
                        CompositionLocalProvider(LocalMochiTabPage provides slot) { content(page) }
                    }
                }
                if (showRail) {
                    val activeSlot = state.pages[selected]
                    // 页面转场、重建期间顶栏会短暂注销；见过一次顶栏就一直留出这段高度，导航项不上下跳。
                    val hasTopBar = state.pages.values.any { it.hasTopBar }
                    var reserveTopBar by remember(state) { mutableStateOf(hasTopBar) }
                    if (hasTopBar && !reserveTopBar) reserveTopBar = true
                    val extendTopBar = railStyle == MochiNavigationRailStyle.Docked && reserveTopBar
                    var lastTopBarHeight by remember(state) { mutableStateOf(MochiTitleBarDefaults.Height) }
                    val topBarHeight = activeSlot?.takeIf { it.hasTopBar }?.topBarHeight ?: lastTopBarHeight
                    SideEffect { lastTopBarHeight = topBarHeight }
                    val topBarColor = activeSlot?.takeIf { it.hasTopBar && it.topBarBackground != Color.Unspecified }
                        ?.topBarBackground ?: background
                    val railTopBarAlpha: () -> Float = remember(state, link) {
                        {
                            val sel = state.selectedIndex
                            val focusFn = link.pageFocus
                            var inTransition = false
                            var remaining = 1f
                            if (focusFn != null) {
                                for ((idx, pageSlot) in state.pages) {
                                    val pageAlpha = focusFn(idx)
                                    if (pageAlpha.isFinite()) {
                                        inTransition = true
                                        if (pageAlpha > 0f && pageSlot.hasTopBar) {
                                            val p = pageSlot.topBarProgress().coerceIn(0f, 1f)
                                            remaining *= 1f - pageAlpha * p
                                        }
                                    }
                                }
                            }
                            if (inTransition) {
                                (1f - remaining).coerceIn(0f, 1f)
                            } else {
                                val cur = state.pages[sel]
                                if (cur != null && cur.hasTopBar) cur.topBarProgress().coerceIn(0f, 1f) else 0f
                            }
                        }
                    }
                    CompositionLocalProvider(LocalTabBarLink provides link) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .then(if (useRail) Modifier else Modifier.clearAndSetSemantics {})
                                .graphicsLayer { alpha = railOpacity() },
                        ) {
                            if (extendTopBar) {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .mochiScrollEdgeFade(topBarColor, alpha = railTopBarAlpha),
                                ) {
                                    Spacer(
                                        Modifier
                                            .fillMaxWidth()
                                            .statusBarsPadding()
                                            .height(topBarHeight),
                                    )
                                }
                            }
                            NavigationRail(
                                items = items,
                                selectedIndex = selected,
                                onSelect = { if (it == selected) reselect(it) else select(it) },
                                enabled = useRail,
                                behavior = railBehavior,
                                style = railStyle,
                                indicator = railIndicator,
                                solidSelected = railSolidSelected,
                                colors = railColors,
                                dividersAfter = railDividersAfter,
                                footer = railFooter,
                                modifier = Modifier
                                    .weight(1f)
                                    .windowInsetsPadding(
                                        safeInsets.only(
                                            if (extendTopBar) WindowInsetsSides.Bottom else WindowInsetsSides.Vertical,
                                        ),
                                    ),
                            )
                        }
                    }
                }
            },
        ) { measurables, constraints ->
            val railMeasurable = measurables.getOrNull(1)
            val railWidth = if (railMeasurable != null) {
                minOf(MochiNavigationRailDefaults.Width.roundToPx(), constraints.maxWidth)
            } else {
                0
            }
            val railPlaceable = railMeasurable?.measure(
                constraints.copy(minWidth = railWidth, maxWidth = railWidth),
            )
            // 开启网格换列动画时，正文按终点宽度测量；只有摆放阶段跟随侧栏位移。
            val reserved = (railWidth * insetFraction).roundToInt()
            val pageWidth = (constraints.maxWidth - reserved).coerceAtLeast(0)
            val pagePlaceable = measurables[0].measure(
                constraints.copy(minWidth = pageWidth, maxWidth = pageWidth),
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                val visibleRailWidth = (railWidth * fraction()).roundToInt()
                railPlaceable?.placeRelative(visibleRailWidth - railWidth, 0)
                pagePlaceable.placeRelative(visibleRailWidth, 0)
            }
        }
        if (!showBottom) return@BoxWithConstraints
        CompositionLocalProvider(LocalTabBarLink provides link) {
            MochiTabBar(
                selectedIndex = selected,
                enabled = !useRail,
                onSelect = select,
                items = items,
                colors = colors,
                behavior = behavior,
                backdrop = backdrop,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (useRail) Modifier.clearAndSetSemantics {} else Modifier)
                    .graphicsLayer {
                        alpha = 1f - railOpacity()
                        translationY = size.height * fraction()
                    }
                    // 量的是含留白的整块高度；收起、推入新页时的位移不影响它，正文底部不跟着跳
                    .onSizeChanged { barPx = it.height }
                    .mochiHideWhenCovered()
                    .padding(horizontal = 24.dp, vertical = TabBarVerticalPadding),
                scrollBehavior = if (collapseOnScroll) scrollBehavior else null,
                onReselect = reselect,
            )
        }
    }
}

@Deprecated("Binary compatibility bridge", level = DeprecationLevel.HIDDEN)
@Composable
public fun MochiTabScaffold(
    items: ImmutableList<MochiTabItem>,
    adaptiveNavigation: Boolean,
    modifier: Modifier = Modifier,
    state: MochiTabScaffoldState = rememberMochiTabScaffoldState(),
    onSelect: (Int) -> Unit = {},
    colors: MochiTabBarColors = MochiTabBarDefaults.colors(),
    behavior: MochiTabBarBehavior = MochiTabBarDefaults.behavior(),
    background: Color = MochiDefaults.groupedBackground(),
    swipeBetweenTabs: Boolean = true,
    collapseOnScroll: Boolean = true,
    content: @Composable (index: Int) -> Unit,
) {
    MochiTabScaffold(
        items = items,
        adaptiveNavigation = adaptiveNavigation,
        modifier = modifier,
        state = state,
        onSelect = onSelect,
        colors = colors,
        behavior = behavior,
        background = background,
        swipeBetweenTabs = swipeBetweenTabs,
        collapseOnScroll = collapseOnScroll,
        content = content,
    )
}

private val NavigationPlacementSaver = Saver<Animatable<Float, AnimationVector1D>, Float>(
    save = { it.value },
    restore = { Animatable(it) },
)

private val TabBarVerticalPadding = 12.dp
private val BottomBackdropCaptureHeight = 136.dp
private val BottomBackdropCapturePadding = 48.dp

/**
 * 设置再次点击当前标签时的操作，通常是滚回顶部。库里的页面骨架已经处理，自己写滚动页面时才需要：
 *
 * `MochiTabReselectHandler { listState.animateScrollToItem(0) }`
 *
 * 每个页面只使用最先设置的一个。
 *
 * @param onReselect 再次点击当前标签时执行。
 */
@Composable
public fun MochiTabReselectHandler(onReselect: suspend () -> Unit) {
    val slot = LocalMochiTabPage.current ?: return
    val current by rememberUpdatedState(onReselect)
    val token = remember { Any() }
    DisposableEffect(slot, token) {
        if (slot.owner == null) {
            slot.owner = token
            slot.action = { current() }
        }
        onDispose {
            if (slot.owner === token) {
                slot.owner = null
                slot.action = null
            }
        }
    }
}

@Stable
internal class TabPageSlot {
    var owner: Any? = null
    var action: (suspend () -> Unit)? = null

    /** 可观察：占着登记的旧栏注销后，同页新栏会重组并接手，留白不会消失。 */
    var topBarOwner: Any? by mutableStateOf(null)
    var hasTopBar: Boolean by mutableStateOf(false)
    var topBarBackground: Color by mutableStateOf(Color.Unspecified)
    var topBarHeight: Dp by mutableStateOf(MochiTitleBarDefaults.Height)
    var topBarProgress: () -> Float by mutableStateOf({ 0f })
}

internal val LocalMochiTabPage = staticCompositionLocalOf<TabPageSlot?> { null }
