// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.demo.DemoNavigationButtons
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.tablet.LocalTabletSidebarController
import ui.feice.mochi.navigation.MochiLazyGridLargeTitleScaffold
import ui.feice.mochi.theme.LocalMochiContentMaxWidth
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiWidthClass

/** 每个面板都是独立的网格项。切换列数只改变目标布局，交叉移动由首页同款 animateItem 处理。 */
@Composable
internal fun DemoPanelsPage(
    entry: CatalogEntry,
    modifier: Modifier = Modifier,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: DemoPanels.() -> Unit,
) {
    val safe = WindowInsets.safeDrawing.union(WindowInsets.mandatorySystemGestures).only(WindowInsetsSides.Horizontal)
    // 先铺底色再避让：反过来刘海和手势条那一侧会露出后面的黑底
    BoxWithConstraints(modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).windowInsetsPadding(safe)) {
        val columns = if (MochiDefaults.widthClass(maxWidth) == MochiWidthClass.Expanded) 2 else 1
        val limit = LocalMochiContentMaxWidth.current
        val bodyWidth = limit - MochiDefaults.PageHorizontalPadding * 2
        val placement = if (mochiReduceMotion()) null else DemoItemPlacement
        val grid = rememberLazyGridState()
        val sidebar = LocalTabletSidebarController.current
        val panels = DemoPanels().apply(content).panels
        val gridWidthLimit = limit * columns
        // 奇数个面板的末项独占整行。animateItem 只跟踪整行的左边缘，正文居中产生的位移要和网格同帧过渡。
        // 在网格上保存进度，让刚回到视口的末项也能接上正在进行的动画。
        val centeredRow = if (panels.size % 2 == 1 && sidebar?.isLandscape == true && placement != null) {
            val inset = (minOf(maxWidth, gridWidthLimit) - limit).coerceAtLeast(0.dp)
            val target = with(LocalDensity.current) { inset.toPx() * 0.5f }
            val center = animateFloatAsState(target, DemoReflowSpring, label = "panelCenter")
            Modifier.graphicsLayer { translationX = center.value - target }
        } else {
            Modifier
        }
        // 在双栏第一次测量前，只记录上一次单栏的可见范围。正常滚动不重新取样。
        val returning = remember(grid, columns, sidebar, placement) {
            if (placement == null || columns != 2 || sidebar == null || !sidebar.isLandscape || sidebar.isSidebarOpen) {
                null
            } else {
                val old = Snapshot.withoutReadObservation { grid.layoutInfo }
                val items = old.visibleItemsInfo
                if (old.maxSpan == 1 && items.isNotEmpty()) {
                    ReturningPanels(grid, items, sidebar.sidebarOpenProgress)
                } else {
                    null
                }
            }
        }
        CompositionLocalProvider(LocalMochiContentMaxWidth provides gridWidthLimit) {
            MochiLazyGridLargeTitleScaffold(
                title = entry.title,
                columns = GridCells.Fixed(columns),
                gridState = grid,
                navigationIcon = { DemoNavigationButtons() },
                actions = actions,
            ) {
                panels.forEachIndexed { index, panel ->
                    val single = index == panels.lastIndex && index % 2 == 0
                    item(
                        key = panel.id,
                        span = { GridItemSpan(if (single) maxLineSpan else 1) },
                    ) {
                        CompositionLocalProvider(LocalMochiContentMaxWidth provides limit) {
                            Column(
                                modifier = Modifier
                                    .gridPlacement(this, placement)
                                    .then(returning?.run { Modifier.motion(panel.id) } ?: Modifier)
                                    .fillMaxWidth()
                                    .wrapContentWidth()
                                    .then(if (single) centeredRow else Modifier)
                                    .widthIn(max = bodyWidth)
                                    .fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(MochiDefaults.SectionSpacing),
                                content = panel.content,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** animateItem 没有已回收面板的起点。按单栏顺序从视口上下两端接回，只移动新进入的面板。 */
private class ReturningPanels(grid: LazyGridState, items: List<LazyGridItemInfo>, private val progress: () -> Float) {
    private val previous = items.first().index..items.last().index
    private val retained = items.mapTo(mutableSetOf()) { it.key }
    private val active = derivedStateOf { progress() > 0f }
    private val offsets = derivedStateOf {
        val layout = grid.layoutInfo
        val visible = layout.visibleItemsInfo
        buildMap<Any, IntOffset> {
            var bottom = layout.viewportEndOffset
            for (item in visible) {
                if (item.index <= previous.last) continue
                put(item.key, IntOffset(-item.offset.x, bottom - item.offset.y))
                bottom += item.size.height + layout.mainAxisItemSpacing
            }
            var top = layout.viewportStartOffset
            for (item in visible.asReversed()) {
                if (item.index >= previous.first) continue
                top -= item.size.height
                put(item.key, IntOffset(-item.offset.x, top - item.offset.y))
                top -= layout.mainAxisItemSpacing
            }
        }
    }

    @Composable
    fun Modifier.motion(key: Any): Modifier {
        if (key in retained || !active.value) return this
        return graphicsLayer {
            val remaining = progress()
            val from = offsets.value[key] ?: IntOffset.Zero
            translationX = from.x * remaining
            translationY = from.y * remaining
        }
    }
}

internal class DemoPanels {
    internal class Panel(val id: Any, val content: @Composable ColumnScope.() -> Unit)

    internal val panels = mutableListOf<Panel>()

    fun panel(key: Any = panels.size, content: @Composable ColumnScope.() -> Unit) {
        panels += Panel(key, content)
    }
}
