// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoPhoto
import ui.feice.mochi.demo.common.DemoPhotoImage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.demoPhoto
import ui.feice.mochi.demo.common.demoPreviewHeight
import ui.feice.mochi.demo.common.rememberDemoPhotos
import ui.feice.mochi.demo.routeTitle
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

internal const val PageTransitionsRoutePrefix = "page-transitions/"

/** 页面切换动画全预设独立演示页（Android 与桌面端共用） */
@Composable
fun PageTransitionsPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val nav = MochiNavigator.current
    var slowMotion by rememberSaveable { mutableStateOf(false) }
    val targetScale = if (slowMotion) 3f else 1f
    val platformDefault = MochiPageTransition.PlatformDefault

    SideEffect {
        nav?.durationScale = targetScale
    }
    DisposableEffect(nav) {
        onDispose {
            if (nav != null && nav.backStack.none { it == "page-transitions" || it.startsWith(PageTransitionsRoutePrefix) }) {
                nav.durationScale = 1f
            }
        }
    }

    DemoPanelsPage(entry, modifier) {
        panel(key = "speed-and-desktop") {
            MochiListSection {
                MochiListRow(
                    title = tr("放慢 3 倍", "3x slow motion", "Cámara lenta 3x"),
                    onClick = {
                        val next = !slowMotion
                        slowMotion = next
                        nav?.durationScale = if (next) 3f else 1f
                    },
                    toggleableState = ToggleableState(slowMotion),
                    role = Role.Switch,
                    trailing = {
                        MochiSwitch(checked = slowMotion, onCheckedChange = null)
                    },
                )
            }

            MochiListSection(
                header = tr("桌面", "Desktop", "Escritorio"),
            ) {
                PresetRow(
                    spec = presetDemoSpec(MochiPageTransition.DesktopVertical),
                    platformDefault = platformDefault,
                    onClick = {
                        nav?.push(
                            "$PageTransitionsRoutePrefix${MochiPageTransition.DesktopVertical.name}",
                            MochiPageTransition.DesktopVertical,
                        )
                    },
                )
            }
        }

        panel(key = "card-morph") {
            DemoSection(
                title = tr("从卡片展开", "Expand from card", "Expandir desde tarjeta"),
                container = false,
                cards = true,
            ) {
                val cardLiftSpec = presetDemoSpec(MochiPageTransition.MochiCardLift)
                val cardLiftSourceKey = "page-transitions.source.mochi-card-lift"
                MochiListCard(
                    modifier = Modifier.mochiNavSource(
                        key = cardLiftSourceKey,
                        cornerRadius = MochiListDefaults.SectionCorner,
                        color = MochiDefaults.groupedContainer(),
                    ),
                ) {
                    PresetRow(
                        spec = cardLiftSpec,
                        platformDefault = platformDefault,
                        onClick = {
                            nav?.push(
                                route = "$PageTransitionsRoutePrefix${MochiPageTransition.MochiCardLift.name}",
                                transition = MochiPageTransition.MochiCardLift,
                                from = cardLiftSourceKey,
                            )
                        },
                    )
                }

                val zoomSpec = presetDemoSpec(MochiPageTransition.IosZoom)
                val zoomSourceKey = "page-transitions.source.ios-zoom"
                MochiListCard(
                    modifier = Modifier.mochiNavSource(
                        key = zoomSourceKey,
                        cornerRadius = MochiListDefaults.SectionCorner,
                        color = MochiDefaults.groupedContainer(),
                    ),
                ) {
                    PresetRow(
                        spec = zoomSpec,
                        platformDefault = platformDefault,
                        onClick = {
                            nav?.push(
                                route = "$PageTransitionsRoutePrefix${MochiPageTransition.IosZoom.name}",
                                transition = MochiPageTransition.IosZoom,
                                from = zoomSourceKey,
                            )
                        },
                    )
                }

                val containerSpec = presetDemoSpec(MochiPageTransition.MaterialContainerTransform)
                val containerSourceKey = "page-transitions.source.m3-container"
                MochiListCard(
                    modifier = Modifier.mochiNavSource(
                        key = containerSourceKey,
                        cornerRadius = MochiListDefaults.SectionCorner,
                        color = MochiDefaults.groupedContainer(),
                    ),
                ) {
                    PresetRow(
                        spec = containerSpec,
                        platformDefault = platformDefault,
                        onClick = {
                            nav?.push(
                                route = "$PageTransitionsRoutePrefix${MochiPageTransition.MaterialContainerTransform.name}",
                                transition = MochiPageTransition.MaterialContainerTransform,
                                from = containerSourceKey,
                            )
                        },
                    )
                }
            }
        }

        panel(key = "ios") {
            MochiListSection(
                header = tr("Mochi", "Mochi", "Mochi"),
            ) {
                listOf(
                    MochiPageTransition.MochiDepthPush,
                    MochiPageTransition.MochiBottomPush,
                    MochiPageTransition.MochiBlurFade,
                ).forEach { preset ->
                    val spec = presetDemoSpec(preset)
                    PresetRow(
                        spec = spec,
                        platformDefault = platformDefault,
                        onClick = { nav?.push("$PageTransitionsRoutePrefix${preset.name}", preset) },
                    )
                }
            }

            MochiListSection(
                header = tr("iOS", "iOS", "iOS"),
            ) {
                listOf(
                    MochiPageTransition.IosPush,
                    MochiPageTransition.IosModal,
                    MochiPageTransition.IosCover,
                ).forEach { preset ->
                    val spec = presetDemoSpec(preset)
                    PresetRow(
                        spec = spec,
                        platformDefault = platformDefault,
                        onClick = { nav?.push("$PageTransitionsRoutePrefix${preset.name}", preset) },
                    )
                }
            }
        }

        panel(key = "material3") {
            MochiListSection(
                header = tr("Material 3", "Material 3", "Material 3"),
            ) {
                listOf(
                    MochiPageTransition.MaterialSharedAxisX,
                    MochiPageTransition.MaterialSharedAxisY,
                    MochiPageTransition.MaterialSharedAxisZ,
                    MochiPageTransition.MaterialFadeThrough,
                    MochiPageTransition.MaterialFade,
                ).forEach { preset ->
                    val spec = presetDemoSpec(preset)
                    PresetRow(
                        spec = spec,
                        platformDefault = platformDefault,
                        onClick = { nav?.push("$PageTransitionsRoutePrefix${preset.name}", preset) },
                    )
                }
            }
        }
    }
}

/** 各转场打开的详情页：一张照片，方便看清位移、缩放和圆角 */
@Composable
fun PageTransitionDetailPage(presetKey: String, modifier: Modifier = Modifier) {
    val preset = MochiPageTransition.entries.firstOrNull { it.name.equals(presetKey, ignoreCase = true) }
        ?: MochiPageTransition.PlatformDefault
    val spec = presetDemoSpec(preset)
    val photos = remember(spec.photo) { listOf(spec.photo) }
    val loaded = rememberDemoPhotos(photos)

    MochiLazyCompactTitleScaffold(
        title = spec.rowTitle,
        modifier = modifier,
        navigationIcon = { MochiBackButton(history = ::routeTitle) },
    ) {
        demoItem(key = "photo") {
            DemoPhotoImage(
                spec.photo,
                loaded,
                Modifier
                    .fillMaxWidth()
                    .demoPreviewHeight(0.9f, 440.dp)
                    .clip(MochiTheme.shapes.extraLarge),
            )
        }
        demoItem(key = "preset") {
            MochiListSection {
                MochiListRow(title = tr("照片"), value = spec.photo.title)
                MochiListRow(title = "MochiPageTransition", value = preset.name)
            }
        }
    }
}

internal fun pageTransitionRouteTitle(presetKey: String): String {
    val preset = MochiPageTransition.entries.firstOrNull { it.name.equals(presetKey, ignoreCase = true) }
        ?: return presetKey
    return presetDemoSpec(preset).rowTitle
}

@Composable
private fun PresetRow(spec: PresetDemoSpec, platformDefault: MochiPageTransition, onClick: () -> Unit) {
    MochiListRow(
        title = spec.rowTitle,
        value = if (spec.preset == platformDefault) tr("默认", "Default", "Predet.") else null,
        chevron = true,
        onClick = onClick,
    )
}

@Immutable
private class PresetDemoSpec(val preset: MochiPageTransition, val rowTitle: String, val photo: DemoPhoto)

private fun presetDemoSpec(preset: MochiPageTransition): PresetDemoSpec {
    val (title, photo) = when (preset) {
        MochiPageTransition.DesktopVertical -> tr("纵向共享轴", "Vertical shared axis", "Eje compartido vertical") to "macarons"
        MochiPageTransition.IosPush -> tr("横向侧推", "Horizontal push", "Empuje horizontal") to "lemons"
        MochiPageTransition.IosModal -> tr("底部模态面板", "Modal sheet", "Hoja modal") to "blueberries"
        MochiPageTransition.IosCover -> tr("全屏覆盖", "Full-screen cover", "Cubierta completa") to "jellyfish"
        MochiPageTransition.IosZoom -> tr("卡片缩放", "Card zoom", "Zoom desde tarjeta") to "kingfisher"
        MochiPageTransition.MochiDepthPush -> tr("景深侧推", "Depth push", "Empuje con profundidad") to "bumblebee"
        MochiPageTransition.MochiCardLift -> tr("卡片抬升", "Card lift", "Elevación de tarjeta") to "lorikeet"
        MochiPageTransition.MochiBottomPush -> tr("底部上推", "Bottom push", "Empuje inferior") to "strawberries"
        MochiPageTransition.MochiBlurFade -> tr("柔焦交叉", "Blur crossfade", "Fundido con desenfoque") to "ladybug"
        MochiPageTransition.MaterialSharedAxisX -> tr("水平共享轴", "Shared axis X", "Eje compartido X") to "blood_oranges"
        MochiPageTransition.MaterialSharedAxisY -> tr("垂直共享轴", "Shared axis Y", "Eje compartido Y") to "macarons"
        MochiPageTransition.MaterialSharedAxisZ -> tr("纵深共享轴", "Shared axis Z", "Eje compartido Z") to "lemons"
        MochiPageTransition.MaterialFadeThrough -> tr("淡入穿透", "Fade through", "Fundido cruzado") to "blueberries"
        MochiPageTransition.MaterialFade -> tr("淡入淡出", "Fade", "Fundido") to "jellyfish"
        MochiPageTransition.MaterialContainerTransform -> tr("容器变换", "Container transform", "Transformación de contenedor") to "kingfisher"
    }
    return PresetDemoSpec(preset, title, demoPhoto(photo))
}
