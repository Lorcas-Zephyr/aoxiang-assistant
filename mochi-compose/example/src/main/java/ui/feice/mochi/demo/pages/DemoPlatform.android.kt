// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import ui.feice.mochi.basic.ProvideMochiTextToolbar
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.CatalogGroup
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.tr

internal val platformCatalogEntries: List<CatalogEntry> = listOf(
    CatalogEntry(
        id = "m3-selection",
        title = "M3 控件",
        group = CatalogGroup.Components,
        glyph = DemoIcons.M3_SELECTION,
        page = { M3ControlsPage(it) },
    ),
    CatalogEntry(
        id = "markdown",
        title = "富文本",
        group = CatalogGroup.Components,
        glyph = DemoIcons.MARKDOWN,
        page = { MarkdownPage(it) },
    ),
    CatalogEntry(
        id = "typed-nav",
        title = "类型化导航",
        group = CatalogGroup.Navigation,
        glyph = DemoIcons.TYPED_NAV,
        page = { TypedNavPage(it) },
    ),
)

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun demoNavigationBars() = WindowInsets.navigationBarsIgnoringVisibility

@Composable
internal fun DemoTextToolbar(arrow: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    ProvideMochiTextToolbar(modifier, arrow = arrow, content = content)
}

internal fun keyboardToolbarFooter() = tr("轻点任一输入框打开键盘。用箭头切换输入框，轻点「完成」收起键盘。")
