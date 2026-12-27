// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoPhoto
import ui.feice.mochi.demo.common.DemoPhotoImage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoPhoto
import ui.feice.mochi.demo.common.demoPreviewHeight
import ui.feice.mochi.demo.common.rememberDemoPhotos
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

/** 越界回弹：竖向收件箱和横向相簿。 */
@Composable
fun OverscrollPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    DemoPanelsPage(entry, modifier) {
        panel {
            DemoSection(tr("收件箱"), footer = tr("拖出顶部或底部，或者用力甩到头。"), padding = 0.dp) {
                val effect = rememberMochiOverscrollEffect()
                val fling = MochiScrollDefaults.flingBehavior()
                LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .height(demoPreviewHeight(360.dp))
                        // 只在自己里面回弹，不带动外面的页面
                        .mochiContainedScroll(effect),
                    contentPadding = PaddingValues(vertical = 6.dp),
                    flingBehavior = fling,
                    overscrollEffect = effect,
                ) {
                    itemsIndexed(Mails) { i, mail -> MailRow(mail, divider = i < Mails.lastIndex) }
                }
            }
        }
        panel {
            DemoSection(tr("相簿"), padding = 0.dp) {
                val listState = rememberLazyListState()
                val effect = rememberMochiOverscrollEffect()
                val fling = MochiScrollDefaults.flingBehavior()
                val albumPhotos = rememberDemoPhotos(AlbumPhotos)
                LazyRow(
                    Modifier
                        .fillMaxWidth()
                        .mochiScrollFadeMask(listState, extent = 16.dp, vertical = false)
                        .mochiContainedScroll(effect),
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    flingBehavior = fling,
                    overscrollEffect = effect,
                ) {
                    itemsIndexed(Albums) { _, album -> AlbumCover(album, albumPhotos) }
                }
            }
        }
    }
}

private class Mail(val from: String, val subject: String, val time: String, val tone: Tone, val unread: Boolean)

private val Mails get() = listOf(
    Mail(tr("设计组"), tr("评审改到明天下午 3 点"), "09:41", Tone.Primary, true),
    Mail(tr("小明"), tr("周末去爬山吗？天气不错"), "09:12", Tone.Tertiary, true),
    Mail(tr("Mochi 商店"), tr("你的订单已发货"), tr("昨天"), Tone.Secondary, false),
    Mail(tr("妈妈"), tr("到家了吗"), tr("昨天"), Tone.Tertiary, false),
    Mail(tr("日历"), tr("牙医预约，周三 10:00"), tr("周一"), Tone.Neutral, false),
    Mail(tr("读书会"), tr("本月书单：《看不见的城市》"), tr("周一"), Tone.Primary, false),
    Mail(tr("银行"), tr("10 月账单已出"), tr("周日"), Tone.Secondary, false),
    Mail(tr("旅行社"), tr("行程单：杭州 3 日"), tr("周六"), Tone.Tertiary, false),
    Mail(tr("健身房"), tr("下周课表更新"), tr("周五"), Tone.Neutral, false),
    Mail(tr("小红"), tr("照片发你了"), tr("周四"), Tone.Primary, false),
    Mail(tr("物业"), tr("停水通知"), tr("周三"), Tone.Secondary, false),
    Mail(tr("公司 IT"), tr("密码将在 7 天后过期"), tr("周二"), Tone.Neutral, false),
)

@Composable
private fun MailRow(mail: Mail, divider: Boolean) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val colors = mail.tone.tile()
    Column {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(40.dp).background(colors.container, CircleShape), contentAlignment = Alignment.Center) {
                Text(mail.from.take(1), style = ts.subhead.emphasized(), color = colors.content)
            }
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(mail.from, style = ts.body.emphasized(), color = cs.onSurface, maxLines = 1, modifier = Modifier.weight(1f))
                    Text(mail.time, style = ts.footnote, color = cs.onSurfaceVariant)
                }
                Text(mail.subject, style = ts.subhead, color = cs.onSurfaceVariant, maxLines = 1)
            }
            Box(Modifier.size(8.dp).background(if (mail.unread) cs.primary else cs.primary.copy(alpha = 0f), CircleShape))
        }
        if (divider) {
            Box(
                Modifier
                    .padding(start = 68.dp)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(MochiListDefaults.colors().divider),
            )
        }
    }
}

private class Album(val title: String, val count: Int, val cover: DemoPhoto)

private val AlbumPhotos = listOf(
    "bumblebee",
    "jellyfish",
    "kingfisher",
    "strawberries",
    "lorikeet",
    "macarons",
    "ladybug",
    "lemons",
).map(::demoPhoto)

private val Albums get() = listOf(
    Album(tr("最近项目"), 1284, AlbumPhotos[0]),
    Album(tr("水族馆", "Aquarium", "Acuario"), 96, AlbumPhotos[1]),
    Album(tr("湿地", "Wetland", "Humedal"), 312, AlbumPhotos[2]),
    Album(tr("早餐", "Breakfast", "Desayuno"), 57, AlbumPhotos[3]),
    Album(tr("鸟", "Birds", "Aves"), 208, AlbumPhotos[4]),
    Album(tr("甜点", "Desserts", "Postres"), 143, AlbumPhotos[5]),
    Album(tr("昆虫", "Insects", "Insectos"), 41, AlbumPhotos[6]),
    Album(tr("水果", "Fruit", "Fruta"), 23, AlbumPhotos[7]),
)

@Composable
private fun AlbumCover(album: Album, photos: Map<Int, ImageBitmap>) {
    Column(Modifier.width(112.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DemoPhotoImage(album.cover, photos, Modifier.size(112.dp).clip(MochiRoundedRectangle(16.dp)))
        Text(album.title, style = MochiTheme.textStyles.subhead.emphasized(), color = MochiTheme.colorScheme.onSurface, maxLines = 1)
        Text("${album.count}", style = MochiTheme.textStyles.footnote, color = MochiTheme.colorScheme.onSurfaceVariant)
    }
}
