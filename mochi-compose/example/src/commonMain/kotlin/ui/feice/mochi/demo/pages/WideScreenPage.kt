// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiTabRow
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.rememberReflowPlacement
import ui.feice.mochi.demo.common.tab
import ui.feice.mochi.demo.tablet.LocalTabletSidebarController
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.navigation.MochiListDetailScaffold
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.navigation.MochiNavigationRailDefaults
import ui.feice.mochi.theme.LocalMochiContentMaxWidth
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiWidthClass

@Composable
fun WideScreenPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var limit by rememberSaveable { mutableIntStateOf(2) }
    val widths = listOf(320.dp, 480.dp, MochiDefaults.ContentMaxWidth)
    val maxBodyWidth = widths[limit]
    val tabs = persistentListOf(
        DemoIcons.DESKTOP.tab(tr("窗口", "Window", "Ventana")),
        DemoIcons.NOTE.tab(tr("正文", "Content", "Contenido")),
        DemoIcons.NAVIGATION_RAIL.tab(tr("导航")),
    )
    // 这里的页面以左边缘对齐。宿主已经移动了版心，补齐从版心到左边缘的另一半位移。
    val sidebar = LocalTabletSidebarController.current
    val page = if (sidebar != null && sidebar.isLandscape) {
        modifier.graphicsLayer { translationX = sidebar.sidebarSlideOffsetPx() * 0.5f }
    } else {
        modifier
    }
    CompositionLocalProvider(LocalMochiContentMaxWidth provides Dp.Infinity) {
        DemoPage(entry, page) {
            demoItem {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    // A docked sidebar can leave less space than the window suggests.
                    val paneWidth = maxWidth
                    val split = MochiDefaults.widthClass(paneWidth) == MochiWidthClass.Expanded
                    val motion = rememberReflowPlacement()
                    MochiListDetailScaffold(
                        showDetail = true,
                        listWidth = MochiNavigationRailDefaults.Width,
                        listPane = {
                            MochiNavigationRail(
                                tabs,
                                selected,
                                { selected = it },
                                Modifier.height(256.dp),
                            )
                        },
                    ) {
                        val window = MochiDefaults.availableWidth()
                        BoxWithConstraints(Modifier.fillMaxWidth()) {
                            val body = minOf(maxWidth, maxBodyWidth)
                            val value = when (selected) {
                                0 -> window.label()
                                1 -> body.label()
                                else -> if (split) tr("双栏", "Two panes", "Dos paneles") else tr("单栏", "One pane", "Un panel")
                            }
                            val caption = when (selected) {
                                0 -> when (MochiDefaults.widthClass(window)) {
                                    MochiWidthClass.Compact -> tr("紧凑", "Compact", "Compacta")
                                    MochiWidthClass.Medium -> tr("中等", "Medium", "Mediana")
                                    MochiWidthClass.Expanded -> tr("展开", "Expanded", "Ampliada")
                                }

                                1 -> tr("正文宽度", "Content width", "Ancho del contenido")

                                else -> if (split) tr("常驻侧栏") else tr("页内标签")
                            }
                            Layout(
                                modifier = Modifier.fillMaxWidth(),
                                content = {
                                    if (!split) {
                                        MochiTabRow(tabs.map { it.label }.toImmutableList(), selected, { selected = it })
                                    }
                                    Column(
                                        Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        MochiBlurText(value, style = MochiTheme.textStyles.headlineLarge)
                                        MochiBlurText(caption, color = MochiTheme.colorScheme.onSurfaceVariant)
                                        if (selected == 2 && paneWidth < window) {
                                            val width = paneWidth.label()
                                            Text(
                                                tr("可用宽度 $width", "Available width $width", "Ancho disponible $width"),
                                                style = MochiTheme.textStyles.subhead,
                                                color = MochiTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(tr("正文宽度上限", "Content width limit", "Ancho máximo"), style = MochiTheme.textStyles.subhead)
                                        MochiSegmentedControl(
                                            selectedIndex = limit,
                                            onSelect = { limit = it },
                                            items = widths.map { it.label() }.toImmutableList(),
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                },
                            ) { children, constraints ->
                                val width = minOf(constraints.maxWidth, body.roundToPx())
                                val left = (constraints.maxWidth - width) / 2
                                val cell = constraints.copy(minWidth = width, maxWidth = width, minHeight = 0)
                                val row = if (split) null else children.first().measure(cell)
                                val content = children.last().measure(cell)
                                val top = if (row == null) 0 else row.height + 12.dp.roundToPx()
                                layout(constraints.maxWidth, top + content.height) {
                                    if (row != null) motion.place(this, row, 1, left, 0)
                                    motion.place(this, content, 0, left, top)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Dp.label(): String = "${value.roundToInt()} dp"
