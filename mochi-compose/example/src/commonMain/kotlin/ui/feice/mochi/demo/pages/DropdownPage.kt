// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.anim.MochiMotions
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownBehavior
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiIconDropdown
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPressStyle
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.Chevron
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.MoreDots
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme

/** 选择列表：单选胶囊和操作菜单，分离与包裹两种展开 */
@Composable
fun DropdownPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var motionIndex by rememberSaveable { mutableIntStateOf(0) }
    var sortIndex by rememberSaveable { mutableIntStateOf(0) }
    var longIndex by rememberSaveable { mutableIntStateOf(28) }
    var trigger by rememberSaveable { mutableStateOf(MochiTrigger.Press) }
    var forceMode by rememberSaveable { mutableStateOf<MochiOpenMode?>(null) }
    var pressStyle by rememberSaveable { mutableStateOf(MochiPressStyle.Grow) }
    val toast = rememberMochiToastState()

    val motion = MochiMotions.all[motionIndex]
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    fun behavior(sceneMode: MochiOpenMode, align: MochiAlign = MochiAlign.Start) = MochiDropdownBehavior(
        openMode = forceMode ?: sceneMode,
        trigger = trigger,
        pressStyle = pressStyle,
        align = align,
    )
    val sorts = remember { persistentListOf(tr("最近编辑"), tr("创建时间"), tr("标题"), tr("文件大小")) }
    val curveItems = remember { MochiMotions.all.map { MochiItem(motionLabel(it.name)) }.toImmutableList() }
    val sortItems = remember(sorts) { sorts.map { MochiItem(it) }.toImmutableList() }
    val longItems = remember { (2026 downTo 1947).map { MochiItem(tr("$it 年", "$it", "$it")) }.toImmutableList() }
    val moreItems = remember(sorts, sortIndex) {
        persistentListOf(
            MochiItem(tr("拷贝链接"), onClick = { toast.show(tr("已拷贝链接")) }, icon = { Glyph(DemoIcons.LINK, it) }),
            MochiItem(tr("置顶"), onClick = { toast.show(tr("已置顶")) }, icon = { Glyph(DemoIcons.PIN, it) }),
            MochiItem(tr("重命名"), onClick = { toast.show(tr("进入重命名")) }, icon = { Glyph(DemoIcons.EDIT, it) }),
            MochiItem(
                tr("排序"),
                submenu = sorts.mapIndexed { index, title ->
                    MochiItem(title, checked = sortIndex == index, onClick = {
                        sortIndex = index
                        toast.show(tr("按「$title」排序", "Sorted by $title", "Ordenado por $title"))
                    })
                }.toImmutableList(),
            ),
            MochiItem(tr("删除"), onClick = { toast.show(tr("已移到回收站")) }, destructive = true, icon = { Glyph(DemoIcons.TRASH, it) }),
        )
    }
    val fabItems = remember {
        persistentListOf(
            MochiItem(tr("新建笔记"), icon = { Glyph(DemoIcons.NOTE, it) }),
            MochiItem(tr("拍照"), icon = { Glyph(DemoIcons.CAMERA, it) }),
            MochiItem(tr("扫描文稿"), icon = { Glyph(DemoIcons.SCAN, it) }),
            MochiItem(tr("录音"), icon = { Glyph(DemoIcons.MIC, it) }),
        )
    }

    DemoPanelsPage(entry, modifier) {
        panel {
            DemoSection(
                tr("菜单", "Menus", "Menús"),
                footer = tr("按住按钮直接滑到选项上，松手即选中。"),
                padding = 0.dp,
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiDropdown(
                            expanded = open == "curve",
                            onExpandedChange = { open = if (it) "curve" else null },
                            items = curveItems,
                            onItemClick = { motionIndex = it },
                            modifier = Modifier,
                            selectedIndex = motionIndex,
                            behavior = behavior(MochiOpenMode.Detach),
                            motion = motion,
                        ) {
                            MochiBlurText(motionLabel(motion.name), style = ts.labelLarge)
                            Spacer(Modifier.width(8.dp))
                            Chevron(up = open == "curve")
                        }

                        MochiIconDropdown(
                            expanded = open == "more",
                            onExpandedChange = { open = if (it) "more" else null },
                            items = moreItems,
                            onItemClick = {},
                            modifier = Modifier,
                            behavior = behavior(MochiOpenMode.Cover, MochiAlign.End),
                            motion = motion,
                        ) { MoreDots() }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiDropdown(
                            expanded = open == "sort",
                            onExpandedChange = { open = if (it) "sort" else null },
                            items = sortItems,
                            onItemClick = { sortIndex = it },
                            modifier = Modifier,
                            selectedIndex = sortIndex,
                            behavior = behavior(MochiOpenMode.Detach),
                            motion = motion,
                            menuWidth = 220.dp,
                        ) {
                            MochiBlurText(
                                tr("排序：${sorts[sortIndex]}", "Sort: ${sorts[sortIndex]}", "Orden: ${sorts[sortIndex]}"),
                                style = ts.labelLarge,
                            )
                            Spacer(Modifier.width(8.dp))
                            Chevron(up = open == "sort")
                        }

                        MochiIconDropdown(
                            expanded = open == "fab",
                            onExpandedChange = { open = if (it) "fab" else null },
                            items = fabItems,
                            onItemClick = { toast.show(FabMessages[it]) },
                            modifier = Modifier,
                            colors = MochiDropdownDefaults.dropdownColors(
                                buttonColor = cs.primaryContainer,
                                buttonContentColor = cs.onPrimaryContainer,
                            ),
                            behavior = behavior(MochiOpenMode.Detach, MochiAlign.End),
                            motion = motion,
                            size = 56.dp,
                        ) { Glyph(DemoIcons.PLUS, LocalContentColor.current, size = 24) }
                    }
                }
            }
            DemoSection(tr("出生年份", "Birth year", "Año de nacimiento")) {
                MochiDropdown(
                    expanded = open == "long",
                    onExpandedChange = { open = if (it) "long" else null },
                    items = longItems,
                    onItemClick = { longIndex = it },
                    selectedIndex = longIndex,
                    behavior = behavior(MochiOpenMode.Cover),
                    motion = motion,
                ) {
                    MochiBlurText(longItems[longIndex].label, style = ts.labelLarge)
                    Spacer(Modifier.width(8.dp))
                    Chevron(up = open == "long")
                }
            }
        }
        panel {
            DemoSettingsSection(tr("交互")) {
                Toggles(tr("打开方式"), TriggerOptions, trigger) { trigger = it }
                Toggles(tr("展开形式"), OpenModeOptions, forceMode) {
                    forceMode = it
                    open = null
                }
                Toggles(tr("按压反馈"), PressStyleOptions, pressStyle) { pressStyle = it }
            }
        }
    }
    MochiToastHost(toast)
}

/** 库里的名字带估计、参考等注记，菜单里只留名字。 */
private fun motionLabel(name: String): String = tr(name).substringBefore('（').substringBefore(" (")

private val FabMessages get() = listOf(tr("新建了一条笔记"), tr("打开相机"), tr("打开文稿扫描"), tr("开始录音"))
private val TriggerOptions get() = listOf(tr("按下即开") to MochiTrigger.Press, tr("长按开") to MochiTrigger.LongPress)
private val OpenModeOptions get() = listOf(tr("按场景") to null, tr("全部分离") to MochiOpenMode.Detach, tr("全部包裹") to MochiOpenMode.Cover)
private val PressStyleOptions get() = listOf(tr("放大", "Grow", "Ampliar") to MochiPressStyle.Grow, tr("缩小") to MochiPressStyle.Shrink)
