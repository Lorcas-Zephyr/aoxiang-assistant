// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.LocalMochiSheetPresentation
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiLazySheetScaffold
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSheetHeader
import ui.feice.mochi.basic.MochiSheetPresentation
import ui.feice.mochi.basic.MochiSheetScaffold
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberSaveableMochiSheetState
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.demoSheetPresentation
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListCard
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.mochiListSection
import ui.feice.mochi.list.rows
import ui.feice.mochi.navigation.MochiNavDefaults
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 底部面板 */
@Composable
fun SheetPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val both = rememberSaveableMochiSheetState()
    val large = rememberSaveableMochiSheetState(detents = listOf(MochiSheetDetent.Large))
    var largeOnly by rememberSaveable { mutableStateOf(false) }
    val active = if (largeOnly) large else both
    var last by rememberSaveable { mutableStateOf<String?>(null) }
    var presentation by rememberSaveable { mutableStateOf(MochiSheetPresentation.Adaptive) }
    val resolved = if (presentation == MochiSheetPresentation.Adaptive) demoSheetPresentation() else presentation
    val usesCentered = resolved == MochiSheetPresentation.Centered

    // 始终挂在根上，切换面板只换 state，避免重组根修饰符链
    DemoPage(entry, modifier.mochiSheetBackdrop(active)) {
        demoItem {
            DemoSection(
                null,
                container = false,
                footer = if (usesCentered) {
                    tr(
                        "在正文顶部向下甩动，或轻点面板外侧关闭。",
                        "Fling down at the top of the content or tap outside to dismiss.",
                        "Desliza hacia abajo al principio del contenido o toca fuera para cerrar.",
                    )
                } else {
                    tr("往上拉到全屏，往下甩关闭。")
                },
            ) {
                if (usesCentered) {
                    MochiButton(
                        onClick = {
                            largeOnly = false
                            both.show()
                        },
                        style = MochiButtonStyle.ProminentGlass,
                    ) { Text(tr("打开居中面板", "Open centered sheet", "Abrir panel centrado")) }
                } else {
                    MochiButtonGroup {
                        MochiButton(
                            onClick = {
                                largeOnly = false
                                both.show()
                            },
                            style = MochiButtonStyle.ProminentGlass,
                        ) { Text(tr("半屏 / 全屏")) }
                        MochiButton(
                            onClick = {
                                largeOnly = true
                                large.show()
                            },
                            style = MochiButtonStyle.Glass,
                        ) { Text(tr("只有全屏")) }
                    }
                }
            }
            DemoSettingsSection(tr("呈现形态", "Presentation", "Presentación")) {
                Toggles(
                    tr("面板样式", "Sheet style", "Estilo de panel"),
                    listOf(
                        tr("自适应", "Adaptive", "Adaptable") to MochiSheetPresentation.Adaptive,
                        tr("居中面板", "Centered", "Centrado") to MochiSheetPresentation.Centered,
                        tr("底部抽屉", "Bottom", "Inferior") to MochiSheetPresentation.Bottom,
                    ),
                    presentation,
                    stackWhenNarrow = true,
                ) {
                    presentation = it
                    last = null
                }
            }
        }
    }

    // 仅预览面板允许覆盖宿主的统一形态。搜索、分享和其他页面仍沿用平板设置。
    CompositionLocalProvider(LocalMochiSheetPresentation provides null) {
        NetworkSheet(both, resolved) { last = it }
        NetworkSheet(large, resolved) { last = it }
    }
}

@Composable
private fun NetworkSheet(state: MochiSheetState, presentation: MochiSheetPresentation, onDismiss: (String) -> Unit) {
    var session by rememberSaveable { mutableIntStateOf(0) }
    var result by rememberSaveable { mutableStateOf(tr("面板关了")) }
    var network by rememberSaveable { mutableStateOf(NearbyNetworks.first()) }
    var security by rememberSaveable { mutableStateOf("WPA3") }
    var auto by rememberSaveable { mutableStateOf(true) }
    var ip by rememberSaveable { mutableStateOf(tr("自动（DHCP）")) }
    val cs = MochiTheme.colorScheme
    // 每次关闭重置页栈，重新打开不停在上次的子页
    key(session) {
        val nav = rememberMochiNavigator("network")
        MochiSheet(state, navigator = nav, presentation = presentation, onDismiss = {
            onDismiss(result)
            result = tr("面板关了")
            session++
        }) {
            // 要在面板里面读：玻璃面板里它是透明的，底色由面板画
            val surface = MochiDefaults.sheetBackground()
            MochiNavHost(
                nav,
                spec = MochiNavDefaults.spec(pushBackdrop = surface),
                // 不在导航主机外加导航栏 padding，否则转场图层会被截短
            ) { route ->
                val root = route == "network"
                val page = Modifier.fillMaxSize().background(surface)
                val header: @Composable () -> Unit = {
                    NetworkHeader(
                        title = networkTitle(route),
                        root = root,
                        onBack = { if (root) state.hide() else nav.pop() },
                        onDone = {
                            if (root) {
                                result = tr("已加入网络")
                                state.hide()
                            } else {
                                nav.pop()
                            }
                        },
                    )
                }
                if (route == "networks") {
                    MochiLazySheetScaffold(header = header, modifier = page) {
                        mochiListSection("networks") {
                            rows(NearbyNetworks, key = { it }) { name ->
                                MochiListRow(name, checked = name == network, onClick = { network = name })
                            }
                        }
                    }
                    return@MochiNavHost
                }
                MochiSheetScaffold(
                    header = header,
                    modifier = page,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    when (route) {
                        "network" -> {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                Glyph(DemoIcons.WIFI, cs.primary, size = 64, filled = true)
                            }
                            MochiListCard {
                                MochiListRow(
                                    tr("网络", "Network", "Red"),
                                    value = network,
                                    chevron = true,
                                    onClick = { nav.push("networks") },
                                )
                                MochiListRow(tr("安全性"), value = security, chevron = true, onClick = { nav.push("security") })
                                MochiListRow(tr("自动加入"), trailing = { MochiSwitch(auto, { auto = it }) })
                                MochiListRow(tr("高级设置"), chevron = true, onClick = { nav.push("advanced") })
                            }
                        }

                        "security" -> {
                            MochiListCard {
                                SecurityOptions.forEach { value ->
                                    MochiListRow(value, checked = security == value, onClick = { security = value })
                                }
                            }
                        }

                        "advanced" -> {
                            MochiListCard {
                                MochiListRow(tr("自动加入"), trailing = { MochiSwitch(auto, { auto = it }) })
                                MochiListRow(tr("IP 设置"), value = ip, chevron = true, onClick = { nav.push("ip") })
                            }
                        }

                        "ip" -> {
                            MochiListCard {
                                IpOptions.forEach { value ->
                                    MochiListRow(value, checked = ip == value, onClick = { ip = value })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val NearbyNetworks = listOf(
    "HONOR-1059", "Studio-5G", "Archer_AX20", "ZTE-F61D", "ZTE-F61D_5G", "Home-24",
    "Home-5G", "TP-LINK_83A1", "HUAWEI-8BE7", "Office-Guest", "Office", "2F-West",
    "Linksys-314", "Maple", "Maple_5G", "Xiaomi_19C0", "ASUS-BC88", "ASUS-BC88_5G",
    "Pixel 9", "HUAWEI-C29D", "PrintRoom", "Cafe-WiFi", "Cafe-Guest", "NETGEAR40",
    "NETGEAR40-5G", "TP-LINK_A1B2", "TP-LINK_A1B2_5G", "2F-East", "Loft", "Loft-Guest",
)

private val SecurityOptions get() = listOf(tr("无"), "WPA2", "WPA3")
private val IpOptions get() = listOf(tr("自动（DHCP）"), tr("手动"))

private fun networkTitle(route: String): String = when (route) {
    "networks" -> tr("选择网络", "Choose a network", "Elegir red")
    "security" -> tr("安全性")
    "advanced" -> tr("高级设置")
    "ip" -> tr("IP 设置")
    else -> tr("加入网络")
}

@Composable
private fun NetworkHeader(title: String, root: Boolean, onBack: () -> Unit, onDone: () -> Unit) {
    val cs = MochiTheme.colorScheme
    val leading = if (root) DemoIcons.CLOSE else DemoIcons.BACK
    MochiSheetHeader(
        title,
        navigationIcon = {
            MochiBarIconButton(
                onClick = onBack,
                modifier = Modifier.semantics { contentDescription = if (root) tr("关闭面板") else tr("返回上一级") },
                navId = "sheet.leading",
                contentKey = leading,
            ) { Glyph(leading, cs.onSurface, size = 22) }
        },
        actions = {
            if (root) {
                MochiBarIconButton(
                    onClick = onDone,
                    modifier = Modifier.semantics { contentDescription = tr("加入网络") },
                    colors = MochiButtonDefaults.colors(MochiButtonStyle.Filled),
                    navId = "sheet.trailing",
                    contentKey = DemoIcons.CHECK,
                ) { Glyph(DemoIcons.CHECK, cs.onPrimary, size = 22) }
            } else {
                MochiBarButton(tr("完成"), onClick = onDone, navId = "sheet.trailing")
            }
        },
    )
}
