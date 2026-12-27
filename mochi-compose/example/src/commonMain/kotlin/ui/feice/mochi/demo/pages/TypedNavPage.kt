// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.catalogTarget
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.LocalMochiNavTitleSharedKey
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiPageTransition
import ui.feice.mochi.navigation.mochiNavSharedElement
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.navigation.typed.MochiTypedNavHost
import ui.feice.mochi.navigation.typed.MochiTypedNavigator
import ui.feice.mochi.navigation.typed.rememberMochiTypedNavigator
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

@Serializable
private object TypedMenuKey

@Serializable
private data class TypedDetailKey(val id: Long)

@Serializable
private data class TypedCardKey(val album: String)

private const val TypedSourceKey = "typednav.source.coast"
private const val TypedCoverKey = "typednav.cover.coast"
private const val TypedTitleKey = "typednav.title.coast"
private const val TypedBarAction = "typednav.action"

private val TypedSourceCardShape = MochiRoundedRectangle(MochiListDefaults.SectionCorner)
private val TypedSourceCoverShape = MochiRoundedRectangle(MochiListDefaults.SectionCorner - MochiListDefaults.RowPadding)

/** 类型化导航：key 即路由，整页自成一个演示栈 */
@Composable
fun TypedNavPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val nav = rememberMochiTypedNavigator(TypedMenuKey)
    MochiTypedNavHost(nav, modifier = modifier) {
        entry<TypedMenuKey> { TypedNavMenu(entry, nav) }
        entry<TypedDetailKey> { key -> TypedNavDetail(nav, key) }
        entry<TypedCardKey> { key -> TypedCardDetail(nav, key) }
    }
}

@Composable
private fun TypedNavMenu(entry: CatalogEntry, nav: MochiTypedNavigator) {
    val scope = rememberCoroutineScope()
    DemoPage(
        entry,
        actions = { TypedStarBarButton() },
    ) {
        demoItem {
            MochiListSection(
                header = tr("类型化推入"),
                footer = tr("往右滑返回；长按返回按钮跳回更早的一页。"),
            ) {
                TypedMenuRow(tr("推入详情页"), value = "DetailKey(1)") { nav.push(TypedDetailKey(1)) }
                TypedMenuRow(tr("连续推入三页"), value = "DetailKey(1..3)") {
                    scope.launch {
                        for (i in 1..3) {
                            nav.push(TypedDetailKey(i.toLong()))
                            delay(120)
                        }
                    }
                }
            }
        }
        demoItem {
            DemoSection(
                tr("从卡片展开"),
                container = false,
                cards = true,
            ) {
                TypedSourceCard(onClick = { nav.push(TypedCardKey("coast"), MochiPageTransition.IosZoom, from = TypedSourceKey) })
            }
        }
        demoItem {
            DemoSection(tr("用法")) {
                Code(
                    "val nav = rememberMochiTypedNavigator(HomeKey)\n" +
                        "MochiTypedNavHost(nav) {\n" +
                        "    entry<HomeKey> { … }\n" +
                        "    entry<DetailKey> { nav.push(DetailKey(id)) }\n" +
                        "}",
                )
            }
        }
    }
}

@Composable
private fun TypedNavDetail(nav: MochiTypedNavigator, key: TypedDetailKey) {
    MochiLazyCompactTitleScaffold(
        title = tr("详情 ${key.id}", "Detail ${key.id}", "Detalle ${key.id}"),
        navigationIcon = {
            MochiBackButton(history = { route -> nav.decodeRoute(route)?.let(::typedNavTitle) ?: route })
        },
        actions = { TypedStarBarButton() },
    ) {
        demoItem {
            MochiListSection(
                header = tr("key 数据"),
            ) {
                MochiListRow(tr("id"), value = key.id.toString())
                MochiListRow(tr("路由"), value = nav.mochiNavigator.current.substringAfter(':'))
                MochiListRow(
                    tr("再推一页"),
                    value = "DetailKey(${key.id + 1})",
                    chevron = true,
                    onClick = { nav.push(TypedDetailKey(key.id + 1)) },
                )
            }
        }
    }
}

@Composable
private fun TypedCardDetail(nav: MochiTypedNavigator, key: TypedCardKey) {
    val tile = Tone.Tertiary.tile()
    CompositionLocalProvider(LocalMochiNavTitleSharedKey provides TypedTitleKey) {
        MochiLazyCompactTitleScaffold(
            title = typedAlbumTitle(key.album),
            navigationIcon = {
                MochiBackButton(history = { route -> nav.decodeRoute(route)?.let(::typedNavTitle) ?: route })
            },
            actions = { TypedStarBarButton() },
        ) {
            demoItem(key = "cover") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.6f)
                        .mochiNavSharedElement(TypedCoverKey, shape = TypedSourceCardShape)
                        .background(tile.container, TypedSourceCardShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Glyph(DemoIcons.SUN, tile.content, size = 84, filled = true)
                }
            }
            demoItem(key = "meta") {
                MochiListSection(header = tr("详情"), footer = tr("往右滑可跟手缩回原卡片。")) {
                    MochiListRow(tr("地点"), value = tr("东山岛"))
                    MochiListRow(tr("日期"), value = tr("5 月 12 日"))
                    MochiListRow(tr("数量"), value = tr("18 张"))
                }
            }
        }
    }
}

@Composable
private fun TypedStarBarButton() {
    var starred by rememberSaveable { mutableStateOf(false) }
    MochiBarIconButton(onClick = { starred = !starred }, navId = TypedBarAction, contentKey = "star") {
        MochiLucideIcon(
            "star",
            style = if (starred) MochiIconStyle.Filled else MochiIconStyle.Outline,
            contentDescription = tr("收藏"),
        )
    }
}

@Composable
private fun TypedMenuRow(title: String, value: String, onClick: () -> Unit) {
    MochiListRow(
        title,
        onClick = onClick,
        value = value,
        chevron = true,
        leadingStyle = MochiListLeadingStyle.Tile,
        leading = {
            AppIcon(DemoIcons.TYPED_NAV, Tone.Primary.tile(), MochiListDefaults.LeadingSize, corner = MochiListDefaults.LeadingCorner)
        },
    )
}

@Composable
private fun TypedSourceCard(onClick: () -> Unit) {
    val bg = MochiDefaults.groupedContainer()
    val glow = rememberMochiGlowState()
    val tile = Tone.Tertiary.tile()
    Row(
        Modifier
            .fillMaxWidth()
            .mochiPressDeform()
            .mochiNavSource(TypedSourceKey, MochiListDefaults.SectionCorner, bg)
            .background(bg, TypedSourceCardShape)
            .mochiPressGlow(glow, TypedSourceCardShape)
            .catalogTarget(TypedSourceCardShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(MochiListDefaults.RowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MochiListDefaults.RowPadding),
    ) {
        Box(
            Modifier
                .size(width = 96.dp, height = 60.dp)
                .mochiNavSharedElement(TypedCoverKey, shape = TypedSourceCoverShape)
                .background(tile.container, TypedSourceCoverShape),
            contentAlignment = Alignment.Center,
        ) {
            Glyph(DemoIcons.SUN, tile.content, size = 28, filled = true)
        }
        Column(Modifier.weight(1f)) {
            Text(
                tr("海岸日出"),
                style = MochiTheme.textStyles.navTitle,
                color = MochiTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.mochiNavSharedElement(TypedTitleKey, contentScale = ContentScale.Fit),
            )
            Text(
                tr("18 张照片"),
                style = MochiTheme.textStyles.subhead,
                color = MochiTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Glyph(DemoIcons.CHEVRON_RIGHT, MochiListDefaults.colors().chevron, size = 18)
    }
}

private fun typedNavTitle(key: Any): String = when (key) {
    TypedMenuKey -> tr("类型化导航", "Typed Navigation", "Navegación tipada")
    is TypedDetailKey -> tr("详情 ${key.id}", "Detail ${key.id}", "Detalle ${key.id}")
    is TypedCardKey -> typedAlbumTitle(key.album)
    else -> key.toString()
}

private fun typedAlbumTitle(album: String): String = when (album) {
    "coast" -> tr("海岸日出")
    else -> album
}
