// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoPhoto
import ui.feice.mochi.demo.common.DemoPhotoImage
import ui.feice.mochi.demo.common.DemoPhotoSet
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.rememberDemoPhotos
import ui.feice.mochi.demo.common.tab
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.navigation.MochiNavigationRailDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalMochiContentMaxWidth
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.window.MochiDesktopTopBar
import ui.feice.mochi.window.MochiDesktopTopBarScaffold
import ui.feice.mochi.window.MochiWindowControlLabels
import ui.feice.mochi.window.MochiWindowControlsStyle
import ui.feice.mochi.window.MochiWindowTrafficLightOrder

private val ControlsStyleOptions
    get() = listOf(
        tr("圆点", "Dots", "Puntos") to MochiWindowControlsStyle.TrafficLights,
        tr("图标", "Icons", "Iconos") to MochiWindowControlsStyle.Windows,
    )

private val TrafficLightOrderOptions
    get() = listOf(
        tr("最右", "Right", "Derecha") to MochiWindowTrafficLightOrder.RightAligned,
        tr("最左", "Left", "Izquierda") to MochiWindowTrafficLightOrder.MacOs,
    )

private val StageMaxWidth = 960.dp

/** 桌面窗口：一个能点的图库小应用，顶栏横跨侧栏和正文，标题栏、返回和层级都在同一条里 */
@Composable
internal fun DesktopWindowPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var controlsStyle by rememberSaveable { mutableStateOf(MochiWindowControlsStyle.TrafficLights) }
    var dotOrder by rememberSaveable { mutableStateOf(MochiWindowTrafficLightOrder.RightAligned) }
    var active by rememberSaveable { mutableStateOf(true) }
    val narrow = LocalMochiContentMaxWidth.current

    CompositionLocalProvider(LocalMochiContentMaxWidth provides StageMaxWidth + MochiDefaults.PageHorizontalPadding * 2) {
        DemoPage(entry, modifier) {
            demoItem(key = "stage") {
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    GalleryWindow(
                        controlsStyle = controlsStyle,
                        dotOrder = dotOrder,
                        active = active,
                        modifier = Modifier.fillMaxWidth().height(if (maxWidth < 600.dp) 420.dp else 520.dp),
                    )
                }
            }
            demoItem(key = "controls") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(Modifier.widthIn(max = narrow)) {
                        DemoSettingsSection(tr("窗口按钮", "Window buttons", "Botones de ventana")) {
                            Toggles(tr("样式", "Style", "Estilo"), ControlsStyleOptions, controlsStyle) { controlsStyle = it }
                            if (controlsStyle == MochiWindowControlsStyle.TrafficLights) {
                                Toggles(tr("关闭按钮", "Close button", "Botón de cierre"), TrafficLightOrderOptions, dotOrder) { dotOrder = it }
                            }
                            MochiListRow(
                                title = tr("窗口在前台", "Window focused", "Ventana activa"),
                                trailing = { MochiSwitch(active, { active = it }) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryWindow(
    controlsStyle: MochiWindowControlsStyle,
    dotOrder: MochiWindowTrafficLightOrder,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    var section by rememberSaveable { mutableIntStateOf(0) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    val photos = rememberDemoPhotos(DemoPhotoSet)
    val surface = MochiDefaults.groupedContainer()
    val shown = when (section) {
        1 -> DemoPhotoSet.filter { it.animal }
        2 -> DemoPhotoSet.filterNot { it.animal }
        else -> DemoPhotoSet
    }
    val names = listOf(
        tr("全部照片", "All photos", "Todas"),
        tr("动物", "Animals", "Animales"),
        tr("食物", "Food", "Comida"),
    )
    val photo = shown.firstOrNull { it.id == opened }
    val rail = persistentListOf(
        DemoIcons.IMAGE.tab(names[0]),
        DemoIcons.HEART.tab(names[1]),
        DemoIcons.SUN.tab(names[2]),
    )

    MochiDesktopTopBarScaffold(
        modifier = modifier.clip(MochiTheme.shapes.extraLarge),
        background = surface,
        topBar = {
            MochiDesktopTopBar(
                breadcrumbs = if (photo == null) persistentListOf(names[section]) else persistentListOf(names[section], photo.title),
                onMinimize = {},
                onToggleMaximize = {},
                onClose = {},
                windowActive = active,
                canNavigateBack = photo != null,
                onNavigateBack = { opened = null },
                onBreadcrumbClick = { opened = null },
                background = surface,
                backgroundProgress = { 0f },
                controlsStyle = controlsStyle,
                trafficLightOrder = dotOrder,
                labels = MochiWindowControlLabels(
                    back = tr("返回"),
                    close = tr("关闭", "Close", "Cerrar"),
                    minimize = tr("最小化", "Minimize", "Minimizar"),
                    maximize = tr("最大化", "Maximize", "Maximizar"),
                    restore = tr("还原", "Restore", "Restaurar"),
                ),
            )
        },
        navigationRail = {
            MochiNavigationRail(
                items = rail,
                selectedIndex = section,
                onSelect = {
                    section = it
                    opened = null
                },
                modifier = Modifier.fillMaxHeight(),
                colors = MochiNavigationRailDefaults.colors(container = surface),
            )
        },
    ) {
        MochiBlurCrossfade(section to photo?.id, Modifier.fillMaxSize()) { (_, id) ->
            val open = DemoPhotoSet.firstOrNull { it.id == id }
            if (open != null) {
                DemoPhotoImage(
                    open,
                    photos,
                    Modifier
                        .fillMaxSize()
                        .padding(end = StageInset, bottom = StageInset)
                        .clip(PhotoShape),
                )
            } else {
                PhotoGrid(shown, photos) { opened = it.id }
            }
        }
    }
}

private val StageInset = 12.dp

// 与窗口外框同心：外框圆角减去四周留白
private val PhotoShape = MochiRoundedRectangle(16.dp)

@Composable
private fun PhotoGrid(items: List<DemoPhoto>, loaded: Map<Int, ImageBitmap>, onOpen: (DemoPhoto) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(148.dp),
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyGridState(),
        contentPadding = PaddingValues(end = StageInset, bottom = StageInset),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        flingBehavior = MochiScrollDefaults.flingBehavior(),
    ) {
        items(items, key = { it.id }) { photo ->
            DemoPhotoImage(
                photo,
                loaded,
                Modifier.aspectRatio(1f).clip(PhotoShape).clickable { onOpen(photo) },
            )
        }
    }
}
