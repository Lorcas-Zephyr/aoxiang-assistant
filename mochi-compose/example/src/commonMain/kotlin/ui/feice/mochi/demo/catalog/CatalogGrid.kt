// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiPageMenuHost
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
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiScrollEdgeDefaults
import ui.feice.mochi.navigation.MochiTabReselectHandler
import ui.feice.mochi.navigation.MochiTabScaffoldDefaults
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.theme.LocalMochiContentMaxWidth
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiWidthClass
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.theme.mochiOpticalLeading

private const val CatalogBounceFillKey = "catalog-bounce-fill"
private const val CatalogTitleOpticalLeadingEm = 0.04f
private val CatalogGridSpacing = 12.dp

/** 首页一个标签的目录，向上滚动时大标题交接到紧凑顶栏。 */
@Composable
internal fun CatalogGrid(
    title: String,
    entries: ImmutableList<CatalogEntry>,
    listMode: Boolean,
    onListModeChange: (Boolean) -> Unit,
    state: LazyGridState = rememberLazyGridState(),
) {
    if (LocalTabletSidebarController.current != null) {
        TabletCatalogGrid(title, entries, listMode, onListModeChange, state)
        return
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        CatalogContents(title, entries, listMode, onListModeChange, state, maxWidth)
    }
}

@Composable
private fun CatalogContents(
    title: String,
    entries: ImmutableList<CatalogEntry>,
    listMode: Boolean,
    onListModeChange: (Boolean) -> Unit,
    state: LazyGridState,
    availableWidth: Dp,
) {
    val compactHeight = MochiDefaults.isCompactHeight()
    val placement = if (mochiReduceMotion()) null else DemoItemPlacement
    val listPadding = MochiDefaults.PageHorizontalPadding + (availableWidth - LocalMochiContentMaxWidth.current).coerceAtLeast(0.dp) / 2
    val countSubtitle = tr("共 ${entries.size} 个", "${entries.size} items", "${entries.size} elementos")
    val sections = remember(entries, DemoLanguage.locale) { catalogSections(entries) }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottom = MochiTabScaffoldDefaults.contentBottomPadding()
    val overscroll = rememberMochiOverscrollEffect()
    val spacingPx = with(density) { CatalogGridSpacing.roundToPx() }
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
    val titleProgress = remember(state, listState, listMode, compactHeight) {
        {
            if (compactHeight) {
                1f
            } else if (listMode) {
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
    val nav = MochiNavigator.current
    MochiPageMenuHost {
        if (listMode) {
            LazyColumn(
                state = listState,
                modifier = contentModifier,
                flingBehavior = MochiScrollDefaults.flingBehavior(),
                contentPadding = PaddingValues(
                    start = listPadding,
                    end = listPadding,
                    top = top + MochiTitleBarDefaults.Height + 12.dp,
                    bottom = bottom,
                ),
            ) {
                item(key = "catalog-title") { if (!compactHeight) CatalogHeader(title, countSubtitle, largeTitleReveal) }
                for (section in sections) {
                    mochiListSection(key = section.title, header = section.title) {
                        rows(section.entries, key = { it.id }) { entry ->
                            val open: () -> Unit = { nav?.push(entry.id) }
                            MochiListRow(
                                entry.title,
                                modifier = Modifier.catalogTarget(onActivate = open),
                                onClick = open,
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
                columns = when (MochiDefaults.widthClass(availableWidth)) {
                    MochiWidthClass.Compact -> GridCells.Fixed(if (availableWidth < 320.dp) 1 else 2)
                    MochiWidthClass.Medium, MochiWidthClass.Expanded -> GridCells.Adaptive(176.dp)
                },
                state = state,
                modifier = contentModifier,
                flingBehavior = MochiScrollDefaults.flingBehavior(),
                overscrollEffect = overscroll,
                contentPadding = PaddingValues(
                    start = MochiDefaults.PageHorizontalPadding,
                    end = MochiDefaults.PageHorizontalPadding,
                    top = top + MochiTitleBarDefaults.Height + if (compactHeight) 0.dp else CatalogGridSpacing,
                    bottom = (bottom - CatalogGridSpacing).coerceAtLeast(0.dp),
                ),
                horizontalArrangement = Arrangement.spacedBy(CatalogGridSpacing),
                verticalArrangement = Arrangement.spacedBy(CatalogGridSpacing),
            ) {
                item(key = "catalog-title", span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
                    if (compactHeight) return@item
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
                                    if (largeTitleStyle.fontSize.isSpecified) {
                                        val shift = largeTitleStyle.fontSize.toPx() * CatalogTitleOpticalLeadingEm
                                        translationX = if (rtl) shift else -shift
                                    }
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
                            modifier = Modifier.mochiBlurReveal(largeTitleReveal),
                        )
                    }
                }
                for (section in sections) {
                    item(key = "section-${section.title}", span = { GridItemSpan(maxLineSpan) }, contentType = "section") {
                        CatalogSectionTitle(section.title)
                    }
                    items(section.entries, key = { it.id }, contentType = { "card" }) {
                        CatalogCard(it, compactHeight, Modifier.gridPlacement(this, placement))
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
            subtitle = countSubtitle,
            navigationIcon = { CatalogControls(listMode, onListModeChange) },
            actions = { AboutButton() },
            titleProgress = titleProgress,
            // 底色和渐隐跟着内容是否滚进顶栏下面（比小标题出现得早）：一滚上去状态栏后面就有底色
            backgroundProgress = edgeProgress,
            backdrop = barBackdrop,
        )
    }
}

private fun catalogRevealBlur(visible: Float, blur: Dp = 4.dp): Dp {
    val v = visible.coerceIn(0f, 1f)
    return if (v < 0.02f) 0.dp else blur * (1f - v)
}

/** 目录里的分段小标题 */
@Composable
internal fun CatalogSectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        modifier = modifier.padding(top = 12.dp),
        style = MochiTheme.textStyles.titleMedium,
        color = MochiTheme.colorScheme.onSurfaceVariant,
    )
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
    val nav = MochiNavigator.current
    val tint = MochiTheme.colorScheme.onSurface
    var expanded by rememberSaveable { mutableStateOf(false) }
    val grid = tr("网格", "Grid", "Cuadrícula")
    val list = tr("列表", "List", "Lista")
    val menu = remember(grid, list) {
        persistentListOf(
            MochiItem(grid, icon = { Glyph(DemoIcons.GRID, it) }),
            MochiItem(list, icon = { Glyph(DemoIcons.LIST, it) }),
        )
    }
    val viewIcon = if (listMode) DemoIcons.LIST else DemoIcons.GRID
    MochiBarGroup(navId = "catalog-controls") {
        MochiBarGroupItem(
            onClick = { nav?.push(CatalogSearchRoute) },
            modifier = Modifier.catalogTarget().semantics { contentDescription = catalogSearchTitle() },
            navId = CatalogSearchRoute,
            contentKey = DemoIcons.SEARCH,
        ) { Glyph(DemoIcons.SEARCH, tint) }
        MochiBarGroupDropdownItem(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            items = menu,
            onItemClick = { onListModeChange(it == 1) },
            selectedIndex = if (listMode) 1 else 0,
            modifier = Modifier.catalogTarget().semantics { contentDescription = tr("目录视图", "Catalog view", "Vista del catálogo") },
            navId = "catalog-view",
            contentKey = viewIcon,
        ) { Glyph(viewIcon, tint) }
    }
}

private fun catalogTitleProgress(index: Int, offset: Int, height: Int): Float {
    if (index > 0) return 1f
    if (height <= 0) return 0f
    val progress = (offset.toFloat() / height * 2f - 1f).coerceIn(0f, 1f)
    return progress * progress * (3f - 2f * progress)
}

/** 目录卡片，同时是打开页面的转场来源。 */
@Composable
private fun CatalogCard(entry: CatalogEntry, compactHeight: Boolean, modifier: Modifier = Modifier) {
    val ts = MochiTheme.textStyles
    val titleStyle = remember(ts.titleMedium) { ts.titleMedium.emphasized() }
    val nav = MochiNavigator.current
    val bg = MochiDefaults.groupedContainer()
    val radius = 28.dp
    val shape = MochiTheme.shapes.extraLarge
    val glow = rememberMochiGlowState()
    val onClick: () -> Unit = remember(nav, entry.id) {
        {
            nav?.push(entry.id, from = entry.id)
            Unit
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
            .heightIn(min = if (compactHeight) 116.dp else 184.dp)
            .mochiPressGlow(glow, shape)
            .catalogTarget(shape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(MochiDefaults.PageHorizontalPadding),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        AppIcon(entry.glyph, catalogIconColors(), if (compactHeight) 44.dp else 56.dp, shape = CatalogIconShape)
        Spacer(Modifier.height(8.dp))
        Text(entry.title, style = titleStyle, modifier = Modifier)
    }
}
