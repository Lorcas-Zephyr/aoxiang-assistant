// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.catalogTarget
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoPhoto
import ui.feice.mochi.demo.common.DemoPhotoImage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.demoPhoto
import ui.feice.mochi.demo.common.demoPreviewHeight
import ui.feice.mochi.demo.common.rememberDemoPhotos
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.routeTitle
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glow.mochiPressGlow
import ui.feice.mochi.effect.glow.rememberMochiGlowState
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.LocalMochiNavTitleSharedKey
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.mochiNavSharedElement
import ui.feice.mochi.navigation.mochiNavSource
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 侧推与卡片展开 */
@Composable
fun PushPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val nav = MochiNavigator.current
    val scope = rememberCoroutineScope()
    DemoPanelsPage(entry, modifier) {
        panel(key = "push") {
            MochiListSection(
                header = tr("推入"),
                footer = tr("往右滑返回；长按返回按钮跳回更早的一页。"),
            ) {
                PushRow(tr("推入下一页"), DemoIcons.TRANSITION, Tone.Primary) { nav?.push("push/1") }
                PushRow(tr("连续推入三页"), DemoIcons.PLUS, Tone.Secondary) {
                    // 故意不等上一页推完
                    scope.launch {
                        for (i in 1..3) {
                            nav?.push("push/$i")
                            delay(120)
                        }
                    }
                }
            }
        }
        panel(key = "nested") {
            MochiListSection(
                header = tr("页面里再套页面", "Pages inside a page", "Páginas dentro de una página"),
                footer = tr(
                    "返回先退里面的页面，退完才离开。",
                    "Back closes the inner pages first, then leaves.",
                    "Volver cierra primero las páginas interiores y luego sale.",
                ),
            ) {
                PushRow(NestedStackTitle, DemoIcons.IMAGE, Tone.Primary) { nav?.push(NestedStackRoute) }
            }
        }
        panel(key = "source") {
            DemoSection(
                tr("从卡片展开"),
                container = false,
                cards = true,
            ) {
                SourceCards.forEachIndexed { index, card ->
                    SourceDemoCard(
                        card = card,
                        onClick = { nav?.push("push/${-index}", from = card.sourceKey) },
                    )
                }
            }
        }
        panel(key = "code") {
            DemoSection(tr("用法")) {
                Code(
                    "Modifier.mochiNavSource(key, radius, bg)\n" +
                        "Modifier.mochiNavSharedElement(coverKey, shape)\n" +
                        "nav.push(route, from = key)",
                )
            }
        }
    }
}

/** 侧推子页（depth > 0）与卡片详情页（depth <= 0） */
@Composable
fun PushStepPage(depth: Int, modifier: Modifier = Modifier) {
    val nav = MochiNavigator.current
    val card = if (depth <= 0) SourceCards[(-depth).coerceIn(0, SourceCards.lastIndex)] else null
    val photos = rememberDemoPhotos(SourcePhotos)
    val neutralTile = if (card != null) Tone.Neutral.tile() else null
    CompositionLocalProvider(LocalMochiNavTitleSharedKey provides card?.titleKey) {
        MochiLazyCompactTitleScaffold(
            title = card?.title ?: tr("第 $depth 页", "Page $depth", "Página $depth"),
            modifier = modifier,
            navigationIcon = { MochiBackButton(history = ::routeTitle) },
        ) {
            if (card != null && neutralTile != null) {
                demoItem(key = "cover") {
                    DemoPhotoImage(
                        card.photo,
                        photos,
                        Modifier
                            .fillMaxWidth()
                            .demoPreviewHeight(1.6f, 300.dp)
                            .mochiNavSharedElement(card.coverKey, shape = SourceCardShape)
                            .clip(SourceCardShape),
                    )
                }
                demoItem(key = "meta") {
                    MochiListSection(
                        header = tr("详情"),
                    ) {
                        MochiListRow(
                            tr("地点"),
                            value = card.location,
                            leadingStyle = MochiListLeadingStyle.Tile,
                            leading = {
                                AppIcon(DemoIcons.PIN, neutralTile, MochiListDefaults.LeadingSize, corner = MochiListDefaults.LeadingCorner)
                            },
                        )
                        MochiListRow(
                            tr("日期"),
                            value = card.date,
                            leadingStyle = MochiListLeadingStyle.Tile,
                            leading = {
                                AppIcon(
                                    DemoIcons.CALENDAR,
                                    neutralTile,
                                    MochiListDefaults.LeadingSize,
                                    corner = MochiListDefaults.LeadingCorner,
                                )
                            },
                        )
                        MochiListRow(
                            tr("数量"),
                            value = card.count,
                            leadingStyle = MochiListLeadingStyle.Tile,
                            leading = {
                                AppIcon(
                                    DemoIcons.IMAGE,
                                    neutralTile,
                                    MochiListDefaults.LeadingSize,
                                    corner = MochiListDefaults.LeadingCorner,
                                )
                            },
                        )
                    }
                }
            } else {
                demoItem {
                    MochiListSection(
                        header = tr("侧推"),
                        footer = tr("转场途中点返回或再点「下一页」。"),
                    ) {
                        PushRow(
                            tr("下一页"),
                            DemoIcons.TRANSITION,
                            Tone.Primary,
                            value = tr("第 ${depth + 1} 页", "Page ${depth + 1}", "Página ${depth + 1}"),
                        ) {
                            nav?.push("push/${depth + 1}")
                        }
                    }
                }
                demoItem {
                    MochiListSection {
                        Rows.forEach { (title, icon) -> PushRow(title, icon, Tone.Neutral) {} }
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceDemoCard(card: SourceCardSpec, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bg = MochiDefaults.groupedContainer()
    val glow = rememberMochiGlowState()
    val photos = rememberDemoPhotos(SourcePhotos)
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val listColors = MochiListDefaults.colors()
    Row(
        modifier
            .fillMaxWidth()
            .mochiPressDeform()
            .mochiNavSource(card.sourceKey, MochiListDefaults.SectionCorner, bg)
            .background(bg, SourceCardShape)
            .mochiPressGlow(glow, SourceCardShape)
            .catalogTarget(SourceCardShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(MochiListDefaults.RowPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MochiListDefaults.RowPadding),
    ) {
        DemoPhotoImage(
            card.photo,
            photos,
            Modifier
                .size(width = 96.dp, height = 60.dp)
                .mochiNavSharedElement(card.coverKey, shape = SourceCoverShape)
                .clip(SourceCoverShape),
        )
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(MochiListDefaults.SupportingTextGap),
        ) {
            Text(
                card.title,
                style = ts.navTitle,
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.mochiNavSharedElement(card.titleKey, contentScale = ContentScale.Fit),
            )
            Text(
                card.subtitle,
                style = ts.subhead,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Glyph(DemoIcons.CHEVRON_RIGHT, listColors.chevron, size = 18)
    }
}

@Immutable
private class SourceCardSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val photo: DemoPhoto,
    val location: String,
    val date: String,
    val count: String,
) {
    val sourceKey: String = "push.source.$id"
    val coverKey: String = "push.cover.$id"
    val titleKey: String = "push.title.$id"
}

private val SourceCardShape = MochiRoundedRectangle(MochiListDefaults.SectionCorner)
private val SourceCoverShape = MochiRoundedRectangle(MochiListDefaults.SectionCorner - MochiListDefaults.RowPadding)

private val SourcePhotos = listOf(demoPhoto("kingfisher"), demoPhoto("lorikeet"))

private val SourceCards get() = listOf(
    SourceCardSpec(
        id = "kingfisher",
        title = demoPhoto("kingfisher").title,
        subtitle = tr("18 张照片"),
        photo = demoPhoto("kingfisher"),
        location = tr("西溪湿地", "Xixi Wetland", "Humedal Xixi"),
        date = tr("5 月 12 日"),
        count = tr("18 张"),
    ),
    SourceCardSpec(
        id = "lorikeet",
        title = demoPhoto("lorikeet").title,
        subtitle = tr("9 张照片"),
        photo = demoPhoto("lorikeet"),
        location = tr("布里斯班", "Brisbane", "Brisbane"),
        date = tr("6 月 3 日"),
        count = tr("9 张"),
    ),
)

private val Rows get() = listOf(
    tr("便签") to DemoIcons.NOTE,
    tr("相机") to DemoIcons.CAMERA,
    tr("收藏") to DemoIcons.HEART,
    tr("地点") to DemoIcons.PIN,
    tr("提醒") to DemoIcons.BELL,
    tr("链接") to DemoIcons.LINK,
)

/** 侧推和共享顶栏演示共用的行 */
@Composable
internal fun PushRow(title: String, icon: DemoIcon, tone: Tone, value: String? = null, onClick: () -> Unit) {
    MochiListRow(
        title,
        onClick = onClick,
        value = value,
        chevron = true,
        leadingStyle = MochiListLeadingStyle.Tile,
        leading = { AppIcon(icon, tone.tile(), MochiListDefaults.LeadingSize, corner = MochiListDefaults.LeadingCorner) },
    )
}
