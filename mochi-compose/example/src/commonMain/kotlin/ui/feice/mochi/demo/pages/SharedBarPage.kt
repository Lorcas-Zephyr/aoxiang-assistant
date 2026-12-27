// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupDropdownItem
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiBarIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.MoreDots
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.routeTitle
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.list.MochiListSectionFooter
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiIcon
import ui.feice.mochi.theme.MochiTheme

/** 同一对独立按钮分别过渡到文字胶囊、圆形操作或留空的右栏。 */
@Composable
fun SharedBarPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val nav = MochiNavigator.current
    val scope = rememberCoroutineScope()
    val tint = MochiTheme.colorScheme.onSurface
    DemoPanelsPage(
        entry = entry,
        modifier = modifier,
        actions = {
            FolderEditBarActions(
                tint = tint,
                onNewFolder = { nav?.push("bar/folder/0") },
                onEdit = { nav?.push("bar/select") },
            )
        },
    ) {
        panel(key = "folder-coalesce") {
            MochiListSection(header = tr("文件夹", "Folders", "Carpetas")) {
                PushRow(sharedBarRouteTitle("select"), DemoIcons.LIST_EDIT, Tone.Primary) { nav?.push("bar/select") }
                PushRow(sharedBarRouteTitle("folder/0"), DemoIcons.NOTE, Tone.Primary) { nav?.push("bar/folder/0") }
                PushRow(sharedBarRouteTitle("browse"), DemoIcons.FOLDER, Tone.Primary) { nav?.push("bar/browse") }
            }
        }
        panel(key = "multi-step") {
            MochiListSection(header = tr("推进去看")) {
                PushRow(tr("收件箱"), DemoIcons.SHARE, Tone.Primary) { nav?.push("bar/0") }
                // 不等上一页推完，几页同时转场时顶栏也要连续
                PushRow(tr("快速连推到最后一页"), DemoIcons.PLUS, Tone.Secondary) {
                    scope.launch {
                        for (i in SharedSteps.indices) {
                            nav?.push("bar/$i")
                            delay(150)
                        }
                    }
                }
            }
        }
        panel(key = "usage") {
            DemoSection(tr("用法")) {
                Code(
                    "MochiBarButton(\"编辑\", onClick = { … }, navId = \"edit\")\nMochiBarIconButton(onClick = { … }, navId = \"folder.add\", contentKey = \"folder-add\") { … }",
                )
            }
        }
    }
}

/** 共享顶栏演示路由分发（兼容 "bar/0..3" 与 "bar/folder/深度"） */
@Composable
internal fun SharedBarRoutePage(subRoute: String, modifier: Modifier = Modifier) {
    if (subRoute == "select" || subRoute == "browse") {
        FolderPicker(subRoute, modifier)
    } else if (subRoute.startsWith("folder/")) {
        val depth = subRoute.removePrefix("folder/").toIntOrNull() ?: 0
        SharedFolderFlowPage(depth = depth, modifier = modifier)
    } else {
        SharedBarStepPage(step = subRoute.toIntOrNull() ?: 0, modifier = modifier)
    }
}

@Composable
private fun FolderPicker(subRoute: String, modifier: Modifier = Modifier) {
    val nav = MochiNavigator.current
    val picking = subRoute == "select"
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val routes = listOf("folder/0", "0", "2")
    MochiPageMenuHost(modifier) {
        MochiLazyCompactTitleScaffold(
            title = sharedBarRouteTitle(subRoute),
            navigationIcon = { MochiBackButton(history = ::routeTitle) },
            actions = {
                if (picking) {
                    MochiBarButton(
                        tr("选取", "Select", "Elegir"),
                        onClick = { nav?.push("bar/${routes[selected]}") },
                        navId = "select",
                    )
                }
            },
        ) {
            demoItem {
                MochiListSection {
                    routes.forEachIndexed { i, route ->
                        MochiListRow(
                            title = sharedBarRouteTitle(route),
                            onClick = { if (picking) selected = i else nav?.push("bar/$route") },
                            checked = picking && selected == i,
                            chevron = !picking,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SharedFolderFlowPage(depth: Int, modifier: Modifier = Modifier) {
    val nav = MochiNavigator.current
    val isSingleMore = depth % 2 == 0
    val title = if (isSingleMore) tr("所有备忘录", "All Notes", "Todas las notas") else tr("文件夹", "Folders", "Carpetas")
    val subtitle = if (isSingleMore) {
        tr("单圆更多按钮", "Single More button", "Botón único Más")
    } else {
        tr("编辑与新建文件夹", "Edit and New Folder", "Editar y Nueva carpeta")
    }
    val nextRoute = "bar/folder/${depth + 1}"
    val tint = MochiTheme.colorScheme.onSurface

    MochiPageMenuHost(modifier) {
        MochiLazyCompactTitleScaffold(
            title = title,
            subtitle = subtitle,
            navigationIcon = { MochiBackButton(history = ::routeTitle) },
            actions = {
                if (isSingleMore) {
                    var expanded by rememberSaveable { mutableStateOf(false) }
                    val enterFolderLabel = tr("进入下一层文件夹", "Open Next Folder", "Abrir carpeta siguiente")
                    val shareFolderLabel = tr("共享文件夹", "Share Folder", "Compartir carpeta")
                    val deleteLabel = tr("删除")
                    val menuItems = remember(enterFolderLabel, shareFolderLabel, deleteLabel) {
                        persistentListOf(
                            MochiItem(enterFolderLabel, icon = { Glyph(DemoIcons.FOLDER, it) }),
                            MochiItem(shareFolderLabel, icon = { Glyph(DemoIcons.SHARE, it) }),
                            MochiItem(deleteLabel, destructive = true, icon = { Glyph(DemoIcons.TRASH, it) }),
                        )
                    }
                    MochiBarIconDropdown(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        items = menuItems,
                        onItemClick = { index ->
                            expanded = false
                            if (index == 0) nav?.push(nextRoute)
                        },
                        modifier = Modifier.semantics { contentDescription = tr("更多操作", "More actions", "Más acciones") },
                        navId = "trailing",
                        contentKey = "more",
                    ) {
                        MoreDots(tint)
                    }
                } else {
                    FolderEditBarActions(
                        tint = tint,
                        onNewFolder = { nav?.push(nextRoute) },
                        onEdit = { nav?.push(nextRoute) },
                    )
                }
            },
        ) {
            demoItem(key = "next-hop") {
                MochiListSection(header = tr("顶栏转场", "Toolbar Transition", "Transición de barra superior")) {
                    PushRow(sharedBarRouteTitle(nextRoute.removePrefix("bar/")), DemoIcons.TRANSITION, Tone.Primary) {
                        nav?.push(nextRoute)
                    }
                }
            }
        }
    }
}

/** 共享顶栏按钮的一页（路由 "bar/序号"） */
@Composable
fun SharedBarStepPage(step: Int, modifier: Modifier = Modifier) {
    val nav = MochiNavigator.current
    val s = SharedSteps[step.coerceIn(0, SharedSteps.lastIndex)]
    MochiPageMenuHost(modifier) {
        MochiLazyCompactTitleScaffold(
            title = s.title,
            subtitle = s.note,
            navigationIcon = { MochiBackButton(history = ::routeTitle) },
            actions = { StepActions(s.layout) { nav?.push("bar/${step + 1}") } },
        ) {
            demoItem {
                if (step < SharedSteps.lastIndex) {
                    MochiListSection(header = tr("顶栏")) {
                        val next = SharedSteps[step + 1]
                        PushRow(tr("推入「${next.title}」", "Open ${next.title}", "Abrir ${next.title}"), DemoIcons.TRANSITION, Tone.Primary) {
                            nav?.push("bar/${step + 1}")
                        }
                    }
                } else {
                    MochiListSectionFooter(tr("用返回手势拖一半再松开。"))
                }
            }
        }
    }
}

@Composable
private fun FolderEditBarActions(tint: Color, onNewFolder: () -> Unit, onEdit: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MochiBarButton(tr("编辑"), onClick = onEdit, navId = "edit")
        MochiBarIconButton(
            onClick = onNewFolder,
            modifier = Modifier.semantics { contentDescription = tr("新建文件夹", "New folder", "Nueva carpeta") },
            navId = "folder.add",
            contentKey = "folder-add",
        ) {
            FolderAddIcon(tint)
        }
    }
}

/**
 * 1:1 对应参考视频圆钮内的 `folder.badge.plus` 符号图标（实测墨迹宽约 30dp、高约 22dp、描边 1.85dp、右上加号实心圆章直径约 10.8dp）。
 */
@Composable
private fun FolderAddIcon(color: Color = LocalContentColor.current) {
    MochiIcon("folder-add", Modifier.size(width = 30.dp, height = 22.dp), tint = color) { slot ->
        Spacer(
            slot.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithCache {
                val w = size.width
                val h = size.height
                val stroke = Stroke(width = 1.85.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val left = w * 0.06f
                val right = w * 0.80f
                val topTab = h * 0.14f
                val topBody = h * 0.28f
                val bottom = h * 0.88f
                val r = h * 0.125f

                // 前盖和外框共用同一条轮廓，避免两组不同的圆角叠在一起。
                val front = MochiRoundedRectangle(r.toDp()).createOutline(
                    Size(right - left, bottom - topBody),
                    layoutDirection,
                    this,
                )
                val tab = Path().apply {
                    moveTo(left, (topBody + bottom) / 2f)
                    lineTo(left, topTab + r)
                    quadraticTo(left, topTab, left + r, topTab)
                    lineTo(w * 0.33f, topTab)
                    cubicTo(w * 0.39f, topTab, w * 0.41f, topBody, w * 0.47f, topBody)
                }
                val badgeCenter = Offset(w * 0.80f, h * 0.29f)
                val badgeRadius = 5.35.dp.toPx()
                val haloRadius = badgeRadius + 1.45.dp.toPx()
                onDrawBehind {
                    drawPath(tab, color, style = stroke)
                    translate(left, topBody) { drawOutline(front, color, style = stroke) }
                    drawCircle(
                        color = Color.Transparent,
                        radius = haloRadius,
                        center = badgeCenter,
                        blendMode = BlendMode.Clear,
                    )
                    drawCircle(
                        color = color,
                        radius = badgeRadius,
                        center = badgeCenter,
                    )
                    val arm = badgeRadius * 0.52f
                    val plusStroke = 1.65.dp.toPx()
                    drawLine(
                        color = Color.Transparent,
                        start = Offset(badgeCenter.x - arm, badgeCenter.y),
                        end = Offset(badgeCenter.x + arm, badgeCenter.y),
                        strokeWidth = plusStroke,
                        cap = StrokeCap.Round,
                        blendMode = BlendMode.Clear,
                    )
                    drawLine(
                        color = Color.Transparent,
                        start = Offset(badgeCenter.x, badgeCenter.y - arm),
                        end = Offset(badgeCenter.x, badgeCenter.y + arm),
                        strokeWidth = plusStroke,
                        cap = StrokeCap.Round,
                        blendMode = BlendMode.Clear,
                    )
                }
            },
        )
    }
}

/** 每一页顶栏右侧的布局（照 iOS 26 录屏） */
private enum class BarLayout { ShareMoreGroup, More, PlusEdit, HeartTrashGroup }

@Composable
private fun StepActions(layout: BarLayout, onNext: () -> Unit) {
    val tint = MochiTheme.colorScheme.onSurface
    when (layout) {
        BarLayout.ShareMoreGroup -> MochiBarGroup(navId = "trailing") {
            var more by rememberSaveable { mutableStateOf(false) }
            val nextLabel = tr("打开下一页")
            val favLabel = tr("收藏")
            val delLabel = tr("删除")
            val items = remember(nextLabel, favLabel, delLabel) {
                persistentListOf(
                    MochiItem(nextLabel, icon = { Glyph(DemoIcons.TRANSITION, it) }),
                    MochiItem(favLabel, icon = { Glyph(DemoIcons.HEART, it) }),
                    MochiItem(delLabel, destructive = true, icon = { Glyph(DemoIcons.TRASH, it) }),
                )
            }
            MochiBarGroupItem(
                onClick = {},
                modifier = Modifier.semantics { contentDescription = tr("分享") },
                navId = "share",
                contentKey = DemoIcons.SHARE,
            ) { Glyph(DemoIcons.SHARE, tint, size = 22) }
            MochiBarGroupDropdownItem(
                expanded = more,
                onExpandedChange = { more = it },
                items = items,
                onItemClick = { index ->
                    more = false
                    if (index == 0) onNext()
                },
                modifier = Modifier.semantics { contentDescription = tr("更多操作", "More actions", "Más acciones") },
                navId = "more",
                contentKey = "more",
            ) { MoreDots(tint) }
        }

        BarLayout.More -> MochiBarIconButton(
            onClick = onNext,
            modifier = Modifier.semantics { contentDescription = tr("更多操作", "More actions", "Más acciones") },
            navId = "trailing",
            contentKey = "more",
        ) { MoreDots(tint) }

        BarLayout.PlusEdit -> FolderEditBarActions(tint = tint, onNewFolder = onNext, onEdit = onNext)

        BarLayout.HeartTrashGroup -> MochiBarGroup(navId = "trailing") {
            MochiBarGroupItem(
                onClick = {},
                modifier = Modifier.semantics { contentDescription = tr("添加到收藏", "Add to favorites", "Añadir a favoritos") },
                navId = "heart",
                contentKey = DemoIcons.HEART,
            ) { Glyph(DemoIcons.HEART, tint, size = 22) }
            MochiBarGroupItem(
                onClick = {},
                modifier = Modifier.semantics { contentDescription = tr("删除") },
                navId = "trash",
                contentKey = DemoIcons.TRASH,
            ) { Glyph(DemoIcons.TRASH, tint, size = 22) }
        }
    }
}

private class SharedStep(val title: String, val layout: BarLayout, val note: String)

private val SharedSteps
    get() = listOf(
        SharedStep(tr("收件箱"), BarLayout.ShareMoreGroup, tr("分享和更多组成一组")),
        SharedStep(tr("邮件"), BarLayout.More, tr("只有更多按钮")),
        SharedStep(
            tr("附件"),
            BarLayout.PlusEdit,
            tr("编辑与新建文件夹", "Edit and New Folder", "Editar y Nueva carpeta"),
        ),
        SharedStep(tr("预览"), BarLayout.HeartTrashGroup, tr("收藏和删除组成一组")),
    )

internal fun sharedBarTitle(step: Int): String =
    SharedSteps.getOrNull(step)?.title ?: tr("第 ${step + 1} 页", "Page ${step + 1}", "Página ${step + 1}")

internal fun sharedBarRouteTitle(subRoute: String): String = when {
    subRoute == "select" -> tr("选取文件夹", "Choose Folder", "Elegir carpeta")

    subRoute == "browse" -> tr("浏览文件夹", "Browse Folders", "Explorar carpetas")

    subRoute.startsWith("folder/") -> {
        val depth = subRoute.removePrefix("folder/").toIntOrNull() ?: 0
        if (depth % 2 == 0) tr("所有备忘录", "All Notes", "Todas las notas") else tr("文件夹", "Folders", "Carpetas")
    }

    else -> sharedBarTitle(subRoute.toIntOrNull() ?: 0)
}
