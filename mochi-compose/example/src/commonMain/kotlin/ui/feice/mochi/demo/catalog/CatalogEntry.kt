// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.tr

/** 目录里的分组 */
enum class CatalogGroup(internal val originalTitle: String) {
    Components("组件"),
    Effects("效果"),
    Navigation("导航"),
    ;

    val title: String get() = tr(originalTitle)
}

/**
 * 目录里的一项。
 * id 同时是路由和卡片的转场 key。
 * @param glyph 卡片和页面头部的图标（见 [DemoIcons]），目录里每项一个、不重复
 */
@Immutable
class CatalogEntry(
    val id: String,
    title: String,
    val group: CatalogGroup,
    val glyph: DemoIcon,
    val page: @Composable (entry: CatalogEntry) -> Unit,
) {
    internal val originalTitle = title
    val title: String get() = tr(originalTitle)
}
