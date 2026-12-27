// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiHeroIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.CatalogGroup
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.pages.DropdownPage
import ui.feice.mochi.demo.pages.MaskPage
import ui.feice.mochi.demo.pages.MetaballPage
import ui.feice.mochi.demo.pages.SliderPage
import ui.feice.mochi.effect.content.MochiThemeRevealHost
import ui.feice.mochi.effect.content.mochiBlur
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState
import ui.feice.mochi.effect.mask.MochiFadeEdges
import ui.feice.mochi.effect.mask.mochiProgressiveBlur
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.metaball.MochiMetaballColors
import ui.feice.mochi.effect.metaball.MochiMetaballFrame
import ui.feice.mochi.effect.metaball.drawMochiMetaball
import ui.feice.mochi.effect.metaball.rememberMochiMetaballRenderer
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.ios.LocalIosPalette
import ui.feice.mochi.ios.MochiIosTheme
import ui.feice.mochi.list.MochiListIconTile
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyLargeTitleScaffold
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.ProvideMochiIcons

@Composable
internal fun EffectsDemo(start: String = "home", onDarkChange: (Boolean) -> Unit = {}) {
    var dark by remember { mutableStateOf(false) }
    LaunchedEffect(dark, onDarkChange) { onDarkChange(dark) }
    val reveal = rememberMochiThemeRevealState()
    val scenes = remember(reveal) {
        listOf(
            CatalogEntry("glass", tr("液态玻璃", "Liquid Glass", "Vidrio líquido"), CatalogGroup.Effects, DemoIcons.VIBRANCY) {
                EffectsGallery(it.title)
            },
            CatalogEntry("blur", tr("模糊", "Blur", "Desenfoque"), CatalogGroup.Effects, DemoIcons.BLUR_FX) {
                BlurScene(it.title)
            },
            CatalogEntry("reveal", tr("主题揭幕", "Theme reveal", "Cambio de tema"), CatalogGroup.Effects, DemoIcons.MOON) {
                RevealScene(it.title) { reveal.reveal { dark = !dark } }
            },
            CatalogEntry("ball", tr("融球与阴影", "Metaball shadows", "Sombras"), CatalogGroup.Effects, DemoIcons.LINK) {
                BallScene(it.title)
            },
        )
    }
    val pages = remember(scenes) { (scenes + OriginalPages).associateBy { it.id } }
    val nav = rememberMochiNavigator(if (start in pages) start else "home")
    MochiThemeRevealHost(reveal, Modifier.fillMaxSize()) {
        MochiIosTheme(isDark = dark, glass = true, blur = true) {
            ProvideMochiIcons(MochiLucide.Provider) {
                ProvideMochiOverscroll {
                    MochiNavHost(nav, Modifier.fillMaxSize(), predictiveBack = true) { route ->
                        val page = pages[route]
                        if (page == null) {
                            MochiLazyLargeTitleScaffold(title = tr("效果", "Effects", "Efectos")) {
                                item { EffectsLinks(scenes) { nav.push(it) } }
                                item { EffectsLinks(OriginalPages) { nav.push(it) } }
                            }
                        } else {
                            page.page(page)
                        }
                    }
                }
            }
        }
    }
}

private val OriginalPages = listOf(
    CatalogEntry("metaball", "融球连接", CatalogGroup.Effects, DemoIcons.METABALL) { MetaballPage(it) },
    CatalogEntry("mask", "渐变遮罩", CatalogGroup.Effects, DemoIcons.MASK) { MaskPage(it) },
    CatalogEntry("dropdown", "选择列表", CatalogGroup.Components, DemoIcons.DROPDOWN) { DropdownPage(it) },
    CatalogEntry("slider", "滑块", CatalogGroup.Components, DemoIcons.SLIDER) { SliderPage(it) },
)

@Composable
private fun EffectsLinks(entries: List<CatalogEntry>, open: (String) -> Unit) {
    val palette = LocalIosPalette.current
    MochiListSection {
        entries.forEach { entry ->
            val color = when (entry.id) {
                "glass" -> palette.teal
                "blur" -> palette.blue
                "reveal" -> palette.indigo
                "ball" -> palette.pink
                "metaball" -> palette.purple
                "mask" -> palette.orange
                "dropdown" -> palette.green
                else -> palette.blue
            }
            MochiListRow(
                title = entry.title,
                onClick = { open(entry.id) },
                leading = {
                    MochiListIconTile(color) { MochiLucideIcon(entry.glyph.name, size = 18.dp) }
                },
                leadingStyle = MochiListLeadingStyle.Tile,
                chevron = true,
            )
        }
    }
}

@Composable
internal fun EffectsTitle(title: String) {
    MochiTitleBar(title = title, navigationIcon = { MochiBackButton(history = ::routeTitle) })
}

@Composable
private fun BlurScene(title: String) {
    Column(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).navigationBarsPadding()) {
        EffectsTitle(title)
        Column(Modifier.weight(1f).padding(horizontal = MochiDefaults.PageHorizontalPadding).padding(bottom = 16.dp)) {
            val strip = Modifier.weight(1f).fillMaxWidth()
            BlurStrip(tr("背景", "Background", "Fondo"), strip, Modifier.mochiBlur { 7.dp })
            BlurStrip(
                tr("渐进", "Progressive", "Progresivo"),
                strip,
                Modifier.mochiProgressiveBlur(MochiFadeEdges(bottom = 112.dp)),
            )
            BlurStrip(tr("滚动边缘", "Scroll edge", "Borde"), strip, Modifier.mochiScrollEdgeBlur(top = 72.dp))
        }
    }
}

@Composable
private fun BlurStrip(label: String, modifier: Modifier = Modifier, effectModifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, Modifier.padding(start = 12.dp, top = 12.dp, bottom = 6.dp), style = MochiTheme.textStyles.subhead)
        EffectsPrint(0, Modifier.fillMaxSize().clip(MochiTheme.shapes.extraLarge).then(effectModifier))
    }
}

@Composable
private fun RevealScene(title: String, toggle: () -> Unit) {
    val dark = MochiTheme.colorScheme.isDark
    Box(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
        EffectsPrint(0, Modifier.fillMaxSize())
        EffectsTitle(title)
        MochiHeroIconButton(onClick = toggle, modifier = Modifier.align(Alignment.Center), size = MochiButtonDefaults.IconSizeHero) {
            MochiLucideIcon(
                if (dark) "sun" else "moon",
                size = 34.dp,
                contentDescription = if (dark) tr("浅色", "Light", "Claro") else tr("深色", "Dark", "Oscuro"),
            )
        }
    }
}

@Composable
private fun BallScene(title: String) {
    val palette = LocalIosPalette.current
    val scheme = MochiTheme.colorScheme
    val renderer = rememberMochiMetaballRenderer()
    val shadow = MochiTheme.shadows.floating.resolve(LocalDensity.current, scheme.isDark)
    val colors = MochiMetaballColors(palette.blue, palette.indigo, scheme.shadow)
    Box(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground())) {
        Canvas(Modifier.fillMaxSize()) {
            val unit = minOf(size.minDimension / 360f, 1.5.dp.toPx())
            val left = center + Offset(-53f, 15f) * unit
            val right = center + Offset(83f, -23f) * unit
            fun circle(at: Offset, radius: Float) = MochiBlob(Rect(at, radius * unit), radius * unit)
            val frame = MochiMetaballFrame(circle(left, 82f), circle(right, 53f), fuse = 60f * unit)
            drawMochiMetaball(renderer, frame, colors, shadow)
        }
        EffectsTitle(title)
    }
}
