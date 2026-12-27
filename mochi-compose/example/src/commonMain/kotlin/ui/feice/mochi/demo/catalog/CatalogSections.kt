// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.catalog

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.demo.tr

/** 目录里的一小段：小标题和它下面的条目 */
@Immutable
internal class CatalogSection(val title: String, val entries: ImmutableList<CatalogEntry>)

/** 按用途分段，每段里按常用程度排；没列进来的条目（平台专属页面）跟在最后一段 */
internal fun catalogSections(entries: List<CatalogEntry>): List<CatalogSection> {
    val rest = entries.associateByTo(LinkedHashMap()) { it.id }
    val sections = SectionIds.mapNotNull { (title, ids) ->
        val found = ids.mapNotNull { rest.remove(it) }
        if (found.isEmpty()) null else title to found
    }
    return sections.mapIndexed { index, (title, found) ->
        CatalogSection(title(), (if (index == sections.lastIndex) found + rest.values else found).toImmutableList())
    }
}

private val SectionIds: List<Pair<() -> String, List<String>>> = listOf(
    { tr("按钮与选择", "Buttons and selection", "Botones y selección") } to listOf("button", "chip", "segmented", "switch", "slider", "stepper"),
    { tr("输入", "Input", "Entrada") } to listOf("textinput", "composer-bar", "keyboard", "picker", "calendar", "color"),
    { tr("菜单与弹窗", "Menus and dialogs", "Menús y diálogos") } to
        listOf("dropdown", "contextmenu", "edit-menu", "popover", "dialog", "sheet", "share-sheet", "toast"),
    { tr("列表与卡片", "Lists and cards", "Listas y tarjetas") } to
        listOf("list", "list-edit", "index-bar", "refresh", "card-stack", "editable-grid"),
    { tr("内容展示", "Content", "Contenido") } to
        listOf("avatar", "carousel", "chart", "loading", "icons", "log-view", "markdown", "color-migration", "custom-controls"),
    { tr("栏", "Bars", "Barras") } to listOf("navbar", "sharedbar", "toolbar", "tabbar"),
    { tr("页面", "Pages", "Páginas") } to listOf("push", "page-transitions", "typed-nav", "browser", "guide-host"),
    { tr("宽屏与窗口", "Wide screens and windows", "Pantallas anchas y ventanas") } to
        listOf("wide-screen", "navigation-rail", "sidebar", "desktop-window"),
    { tr("动效", "Motion", "Movimiento") } to listOf("glow", "elastic", "metaball", "content", "symbol-effect", "shapes"),
    { tr("滚动", "Scrolling", "Desplazamiento") } to listOf("overscroll", "scroll-effects", "mask", "blur-fx"),
    { tr("外观", "Appearance", "Apariencia") } to listOf("corners", "vibrancy", "privacy"),
)
