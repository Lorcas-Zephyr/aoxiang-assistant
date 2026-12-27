// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiSearchBar
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.about.AboutButton
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.CatalogIconShape
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoItemPlacement
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.catalogIconColors
import ui.feice.mochi.demo.common.gridPlacement
import ui.feice.mochi.demo.demoStatusBarTop
import ui.feice.mochi.demo.mochiCascadeEntrance
import ui.feice.mochi.demo.rememberDemoNavigation
import ui.feice.mochi.demo.tablet.LocalTabletSidebarController
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.mochiBlurAlpha
import ui.feice.mochi.effect.content.mochiBlurReveal
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.navigation.MochiTabReselectHandler
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.theme.mochiOpticalLeading

private const val CatalogBounceFillKey = "catalog-bounce-fill"
private const val CatalogTitleOpticalLeadingEm = 0.04f
private val TabletCatalogGridSpacing = 14.dp
private val TabletCatalogMinCellWidth = 160.dp

/** 首页一个标签的目录，向上滚动时大标题交接到紧凑顶栏；平板下切换为多列自适应网格与大屏阅读版心。 */
@Composable
internal fun TabletCatalogGrid(
    title: String,
    entries: ImmutableList<CatalogEntry>,
    listMode: Boolean,
    onListModeChange: (Boolean) -> Unit,
    state: LazyGridState,
) {
    val tablet = checkNotNull(LocalTabletSidebarController.current)
    val placement = if (mochiReduceMotion()) null else DemoItemPlacement
    var inlineQuery by rememberSaveable(title) { mutableStateOf("") }
    val filteredEntries = remember(entries, inlineQuery) {
        val q = inlineQuery.trim()
        if (q.isEmpty()) {
            entries
        } else {
            entries.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.id.contains(q, ignoreCase = true) ||
                    it.originalTitle.contains(q, ignoreCase = true)
            }
        }
    }
    val searching = inlineQuery.isNotBlank()
    val sections = remember(filteredEntries, searching, DemoLanguage.locale) {
        if (searching) listOf(CatalogSection("", filteredEntries.toImmutableList())) else catalogSections(filteredEntries)
    }
    val countSubtitle = tr("共 ${filteredEntries.size} 个", "${filteredEntries.size} items", "${filteredEntries.size} elementos")
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val top = demoStatusBarTop()
    val bottom = MochiTabScaffoldDefaults.contentBottomPadding()
    val overscroll = rememberMochiOverscrollEffect()
    val gridSpacing = TabletCatalogGridSpacing
    val gridSidePadding = 20.dp
    val cardHeight = 168.dp
    val effectiveWidthPx = tablet.viewportWidthPx
    val sidebarInsetDp = tablet.sidebarInsetDp
    val maxSidebarInsetDp = tablet.maxSidebarInsetDp
    val openProgressPx = tablet.sidebarOpenProgress
    val slideOffsetPx = tablet.sidebarSlideOffsetPx
    val availablePaneWidthDp = (with(density) { effectiveWidthPx.toDp() } - sidebarInsetDp).coerceAtLeast(0.dp)
    val listSidePadding = if (effectiveWidthPx > 0) {
        MochiTitleBarDefaults.readableHorizontalPadding(availablePaneWidthDp)
    } else {
        16.dp
    }
    val entryRanks = remember(sections) {
        sections.flatMap { it.entries }.withIndex().associate { (idx, item) -> item.id to idx }
    }
    val gridCols = run {
        val contentWidthDp = (availablePaneWidthDp - gridSidePadding * 2).coerceAtLeast(TabletCatalogMinCellWidth)
        ((contentWidthDp + gridSpacing) / (TabletCatalogMinCellWidth + gridSpacing)).toInt().coerceAtLeast(2)
    }
    val spacingPx = with(density) { gridSpacing.roundToPx() }
    val sidePadPx = with(density) { gridSidePadding.roundToPx() }
    val minCellPx = with(density) { TabletCatalogMinCellWidth.roundToPx() }
    val maxInsetPx = with(density) { maxSidebarInsetDp.roundToPx() }
    val closedCardWidthPx = remember(effectiveWidthPx, sidePadPx, spacingPx, minCellPx) {
        if (effectiveWidthPx <= 0) {
            0f
        } else {
            adaptiveGridCellWidthPx(effectiveWidthPx - sidePadPx * 2, spacingPx, minCellPx)
        }
    }
    val openCardWidthPx = remember(effectiveWidthPx, maxInsetPx, sidePadPx, spacingPx, minCellPx) {
        if (effectiveWidthPx <= 0) {
            0f
        } else {
            adaptiveGridCellWidthPx(effectiveWidthPx - maxInsetPx - sidePadPx * 2, spacingPx, minCellPx)
        }
    }
    val restingCardWidthPx = if (sidebarInsetDp > 0.dp) openCardWidthPx else closedCardWidthPx
    // 不满一屏时补齐高度，保证能下拉回弹
    val fill by remember(state, spacingPx) {
        derivedStateOf {
            if (state.firstVisibleItemIndex > 0) return@derivedStateOf 0
            val info = state.layoutInfo
            val items = info.visibleItemsInfo
            if (items.isEmpty()) return@derivedStateOf 0
            val first = items[0]
            if (first.index != 0) return@derivedStateOf 0
            val count = info.totalItemsCount
            val lastItem = items[items.lastIndex]
            if (lastItem.index < count - 2) return@derivedStateOf 0
            val lastReal = if (lastItem.key != CatalogBounceFillKey) {
                lastItem
            } else if (items.size >= 2) {
                items[items.lastIndex - 1]
            } else {
                return@derivedStateOf 0
            }
            if (lastReal.index < count - 2) return@derivedStateOf 0
            val realEnd = lastReal.offset.y + lastReal.size.height - first.offset.y
            val room = info.viewportSize.height - info.beforeContentPadding - info.afterContentPadding
            (room - realEnd - spacingPx + 1).coerceAtLeast(0)
        }
    }
    MochiTabReselectHandler { if (listMode) listState.animateScrollToItem(0) else state.animateScrollToItem(0) }
    val edgeProgress = if (listMode) MochiScrollEdgeDefaults.progress(listState) else MochiScrollEdgeDefaults.progress(state)
    val titleProgress = remember(state, listState, listMode) {
        {
            if (listMode) {
                catalogTitleProgress(
                    listState.firstVisibleItemIndex,
                    listState.firstVisibleItemScrollOffset,
                    listState.layoutInfo.visibleItemsInfo.firstOrNull()?.takeIf { it.index == 0 }?.size ?: 0,
                )
            } else {
                catalogTitleProgress(
                    state.firstVisibleItemIndex,
                    state.firstVisibleItemScrollOffset,
                    state.layoutInfo.visibleItemsInfo.firstOrNull()?.takeIf { it.index == 0 }?.size?.height ?: 0,
                )
            }
        }
    }
    val largeTitleReveal = remember(titleProgress) { { 1f - titleProgress() } }
    val titleBlurRadius = remember(largeTitleReveal) { { catalogRevealBlur(largeTitleReveal()) } }
    // 顶栏按钮是玻璃时，取样的是这份列表录制
    val barBackdrop = rememberMochiBarBackdrop()
    // 顶栏玻璃取样模糊之后的样子
    val contentModifier = Modifier
        .fillMaxSize()
        .mochiBackdropSource(barBackdrop)
        .mochiScrollEdgeBlur(top + MochiTitleBarDefaults.Height, edgeProgress)
    val nav = rememberDemoNavigation()
    // Menus use the window overlay above the persistent tablet controls.
    Box(Modifier.fillMaxSize()) {
        if (listMode) {
            // 展开后触及最小页边距时，列表起点不再只移动侧栏宽度的一半。
            val closedWidth = with(density) { effectiveWidthPx.toDp() }
            val closedPadding = MochiTitleBarDefaults.readableHorizontalPadding(closedWidth)
            val openPadding = MochiTitleBarDefaults.readableHorizontalPadding(closedWidth - maxSidebarInsetDp)
            val distance = maxSidebarInsetDp + openPadding - closedPadding
            val target = if (tablet.isSidebarOpen) 1f else 0f
            LazyColumn(
                state = listState,
                modifier = contentModifier.graphicsLayer { translationX = distance.toPx() * (openProgressPx() - target) },
                flingBehavior = MochiScrollDefaults.flingBehavior(),
                contentPadding = PaddingValues(
                    start = sidebarInsetDp + listSidePadding,
                    end = listSidePadding,
                    top = top + MochiTitleBarDefaults.Height + 12.dp,
                    bottom = bottom,
                ),
            ) {
                item(key = "catalog-title") {
                    Column {
                        CatalogHeader(title, countSubtitle, largeTitleReveal)
                        MochiSearchBar(
                            query = inlineQuery,
                            onQueryChange = { inlineQuery = it },
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 14.dp),
                            placeholder = tr("搜索", "Search", "Buscar"),
                        )
                    }
                }
                for (section in sections) {
                    mochiListSection(key = "section-${section.title}", header = section.title.ifEmpty { null }) {
                        rows(section.entries, key = { it.id }) { entry ->
                            MochiListRow(
                                entry.title,
                                modifier = Modifier.mochiCascadeEntrance(
                                    rank = entryRanks[entry.id] ?: 0,
                                    minScale = 0.88f,
                                    stepMillis = 24L,
                                ),
                                onClick = { nav.open(entry.id) },
                                leading = {
                                    AppIcon(
                                        entry.glyph,
                                        catalogIconColors(),
                                        MochiListDefaults.LeadingSize,
                                        corner = MochiListDefaults.LeadingCorner,
                                    )
                                },
                                chevron = true,
                            )
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = TabletCatalogMinCellWidth),
                state = state,
                modifier = contentModifier,
                flingBehavior = MochiScrollDefaults.flingBehavior(),
                overscrollEffect = overscroll,
                contentPadding = PaddingValues(
                    start = sidebarInsetDp + gridSidePadding,
                    end = gridSidePadding,
                    top = top + MochiTitleBarDefaults.Height + 12.dp,
                    bottom = (bottom - gridSpacing).coerceAtLeast(0.dp),
                ),
                horizontalArrangement = Arrangement.spacedBy(gridSpacing),
                verticalArrangement = Arrangement.spacedBy(gridSpacing),
            ) {
                item(key = "catalog-title", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                    val largeTitleStyle = MochiTheme.textStyles.largeTitle
                    Column(Modifier.padding(bottom = 8.dp)) {
                        Text(
                            title,
                            style = largeTitleStyle,
                            modifier = Modifier
                                .graphicsLayer {
                                    val vis = largeTitleReveal()
                                    mochiBlurAlpha(vis, catalogRevealBlur(vis))
                                    val rtl = layoutDirection == LayoutDirection.Rtl
                                    val opticalShift = if (largeTitleStyle.fontSize.isSpecified) {
                                        val s = largeTitleStyle.fontSize.toPx() * CatalogTitleOpticalLeadingEm
                                        if (rtl) s else -s
                                    } else {
                                        0f
                                    }
                                    translationX = opticalShift + slideOffsetPx()
                                    val pull = overscroll.offset.y.coerceAtLeast(0f)
                                    val s = 1f + (pull / 160.dp.toPx()).coerceAtMost(1f) * 0.12f
                                    scaleX = s
                                    scaleY = s
                                    transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 1f)
                                }
                                .mochiBlur(radius = titleBlurRadius),
                        )
                        Text(
                            countSubtitle,
                            style = MochiTheme.textStyles.bodyLarge,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .then(
                                    Modifier.graphicsLayer { translationX = slideOffsetPx() },
                                )
                                .mochiBlurReveal(largeTitleReveal),
                        )
                        MochiSearchBar(
                            query = inlineQuery,
                            onQueryChange = { inlineQuery = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp, bottom = 4.dp)
                                .then(
                                    if (slideOffsetPx != null) {
                                        Modifier.layout { measurable, constraints ->
                                            val dx = slideOffsetPx().roundToInt()
                                            val barW = (constraints.maxWidth - dx).coerceAtLeast(1)
                                            val pl = measurable.measure(
                                                Constraints(
                                                    minWidth = barW,
                                                    maxWidth = barW,
                                                    minHeight = constraints.minHeight,
                                                    maxHeight = constraints.maxHeight,
                                                ),
                                            )
                                            layout(constraints.maxWidth, pl.height) {
                                                pl.place(dx, 0)
                                            }
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                            placeholder = tr("搜索", "Search", "Buscar"),
                        )
                    }
                }
                for (section in sections) {
                    if (section.title.isNotEmpty()) {
                        item(key = "section-${section.title}", span = { GridItemSpan(maxLineSpan) }, contentType = "section") {
                            CatalogSectionTitle(section.title, Modifier.graphicsLayer { translationX = slideOffsetPx() })
                        }
                    }
                    itemsIndexed(section.entries, key = { _, it -> it.id }, contentType = { _, _ -> "card" }) { column, entry ->
                        val index = entryRanks[entry.id] ?: column
                        CatalogCard(
                            entry,
                            modifier = Modifier
                                .gridPlacement(this, placement)
                                .then(
                                    Modifier.graphicsLayer {
                                        // Compose `LazyLayoutItemAnimator` 仅记录相对 `contentPadding.start` 的局部偏移；
                                        // 在此叠加实时 `slideOffsetPx = animatedInsetPx - restingInsetPx`，恰好逐帧抵消
                                        // `contentPadding.start` 的离散跳变，使全部卡片从原屏幕像素位置零跳变连续飞入目标网格槽位。
                                        translationX = slideOffsetPx()
                                        if (restingCardWidthPx > 1f) {
                                            val p = openProgressPx()
                                            val curW = closedCardWidthPx + (openCardWidthPx - closedCardWidthPx) * p
                                            scaleX = curW / restingCardWidthPx
                                            transformOrigin = TransformOrigin(0f, 0.5f)
                                        }
                                    },
                                )
                                .mochiCascadeEntrance(
                                    rank = index / gridCols,
                                    minScale = 0.84f,
                                    stepMillis = 36L,
                                    extraDelayMillis = (index % gridCols) * 14L,
                                    maxDelayMillis = 280L,
                                ),
                            cardHeight = cardHeight,
                        )
                    }
                }
                item(key = CatalogBounceFillKey, span = { GridItemSpan(maxLineSpan) }, contentType = CatalogBounceFillKey) {
                    Spacer(
                        Modifier.fillMaxWidth().layout { m, c ->
                            val p = m.measure(c.copy(minHeight = 0, maxHeight = fill.coerceAtLeast(0)))
                            layout(p.width, fill) { p.place(0, 0) }
                        },
                    )
                }
            }
        }
        MochiTitleBar(
            title,
            modifier = if (sidebarInsetDp > 0.dp) Modifier.padding(start = sidebarInsetDp) else Modifier,
            subtitle = countSubtitle,
            actions = {
                CatalogControls(listMode, onListModeChange)
                AboutButton()
            },
            titleProgress = titleProgress,
            // 底色和渐隐跟着内容是否滚进顶栏下面（比小标题出现得早）：一滚上去状态栏后面就有底色
            backgroundProgress = edgeProgress,
            backdrop = barBackdrop,
        )
    }
}

private fun adaptiveGridCellWidthPx(availableWidthPx: Int, spacingPx: Int, minCellWidthPx: Int): Float {
    val avail = availableWidthPx.coerceAtLeast(1)
    val denom = (minCellWidthPx + spacingPx).coerceAtLeast(1)
    val cols = ((avail + spacingPx) / denom).coerceAtLeast(1)
    val totalCellsPx = (avail - spacingPx * (cols - 1)).coerceAtLeast(cols)
    return totalCellsPx.toFloat() / cols.toFloat()
}

private fun catalogRevealBlur(visible: Float, blur: Dp = 4.dp): Dp {
    val v = visible.coerceIn(0f, 1f)
    return if (v < 0.02f) 0.dp else blur * (1f - v)
}

@Composable
private fun CatalogHeader(title: String, subtitle: String, reveal: () -> Float) {
    Column(Modifier.padding(bottom = 8.dp).mochiBlurReveal(reveal)) {
        Text(title, style = MochiTheme.textStyles.largeTitle, modifier = Modifier.mochiOpticalLeading(MochiTheme.textStyles.largeTitle))
        Text(subtitle, style = MochiTheme.textStyles.bodyLarge, color = MochiTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CatalogControls(listMode: Boolean, onListModeChange: (Boolean) -> Unit) {
    val tint = MochiTheme.colorScheme.onSurface
    var expanded by remember { mutableStateOf(false) }
    val grid = tr("网格", "Grid", "Cuadrícula")
    val list = tr("列表", "List", "Lista")
    val menu = remember(grid, list) {
        persistentListOf(
            MochiItem(grid, icon = { Glyph(DemoIcons.GRID, it) }),
            MochiItem(list, icon = { Glyph(DemoIcons.LIST, it) }),
        )
    }
    val viewIcon = if (listMode) DemoIcons.LIST else DemoIcons.GRID
    val label = tr("目录视图", "Catalog view", "Vista del catálogo")
    val viewModifier = Modifier.semantics { contentDescription = label }
    val select: (Int) -> Unit = { onListModeChange(it == 1) }
    MochiBarIconDropdown(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        items = menu,
        onItemClick = select,
        selectedIndex = if (listMode) 1 else 0,
        modifier = viewModifier,
        navId = "catalog-view",
        contentKey = viewIcon,
    ) { Glyph(viewIcon, tint) }
}

private fun catalogTitleProgress(index: Int, offset: Int, height: Int): Float {
    if (index > 0) return 1f
    if (height <= 0) return 0f
    val progress = (offset.toFloat() / height * 2f - 1f).coerceIn(0f, 1f)
    return progress * progress * (3f - 2f * progress)
}

/** 目录卡片，同时是打开页面的转场来源。 */
@Composable
private fun CatalogCard(entry: CatalogEntry, cardHeight: Dp, modifier: Modifier = Modifier) {
    val ts = MochiTheme.textStyles
    val titleStyle = remember(ts.titleMedium) { ts.titleMedium.emphasized() }
    val nav = rememberDemoNavigation()
    val bg = MochiDefaults.groupedContainer()
    val radius = 28.dp
    val shape = MochiTheme.shapes.extraLarge
    val glow = rememberMochiGlowState()
    val onClick: () -> Unit = remember(nav, entry.id) {
        {
            nav.open(entry.id, from = entry.id)
        }
    }
    Column(
        modifier
            .fillMaxWidth()
            // 按压写在来源卡片外面：整张卡片一起缩小，页面也从按下后的大小展开
            .mochiPressDeform()
            .mochiNavSource(entry.id, radius, bg)
            // 不裁切：G2 路径的抗锯齿裁切每次变形都要在 CPU 上重做遮罩，滚动和转场时很费电
            .background(bg, shape)
            .height(cardHeight)
            .mochiPressGlow(glow, shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(16.dp),
    ) {
        AppIcon(entry.glyph, catalogIconColors(), 56.dp, Modifier, shape = CatalogIconShape)
        Spacer(Modifier.weight(1f))
        Text(entry.title, style = titleStyle, modifier = Modifier)
    }
}
