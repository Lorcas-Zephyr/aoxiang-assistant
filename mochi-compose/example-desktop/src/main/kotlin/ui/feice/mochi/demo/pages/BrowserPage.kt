// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.demo.browserUnavailable
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.catalogTarget
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection

@Composable
fun BrowserPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val handler = LocalUriHandler.current
    val toast = rememberMochiToastState()
    DemoPage(entry, modifier, overlay = { MochiToastHost(toast) }) {
        demoItem("online") {
            MochiListSection(
                header = tr("在线网页"),
                footer = tr(
                    "桌面版没有内置 WebView，链接在默认浏览器中打开。",
                    "Desktop has no embedded WebView. Links open in your default browser.",
                    "La versión de escritorio no incluye WebView. Los enlaces se abren en el navegador predeterminado.",
                ),
            ) {
                listOf(
                    tr("Mochi 开源仓库") to "github.com/feice11/mochi-compose",
                    tr("Android 开发者文档") to "developer.android.com/jetpack/compose",
                    tr("MDN Web 文档") to "developer.mozilla.org",
                ).forEach { (title, address) ->
                    val openLink = {
                        val url = "https://$address"
                        runCatching { handler.openUri(url) }.onFailure { toast.show(browserUnavailable()) }
                        Unit
                    }
                    MochiListRow(
                        title,
                        modifier = Modifier.catalogTarget(onActivate = openLink),
                        subtitle = address,
                        chevron = true,
                        onClick = openLink,
                    )
                }
            }
        }
    }
}
