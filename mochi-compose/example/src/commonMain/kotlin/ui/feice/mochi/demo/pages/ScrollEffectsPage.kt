// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoNavigationButtons
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.Code
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoPreviewHeight
import ui.feice.mochi.demo.common.demoReadableWidth
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.demoStatusBarTop
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.demo.rememberDemoNavigation
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.mask.MochiSmoothGradient
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.effect.scroll.MochiScrollTransitions
import ui.feice.mochi.effect.scroll.MochiStretchyHeader
import ui.feice.mochi.effect.scroll.MochiStretchyHeaderDefaults
import ui.feice.mochi.effect.scroll.mochiScrollIndicator
import ui.feice.mochi.effect.scroll.mochiScrollTransition
import ui.feice.mochi.effect.scroll.rememberMochiStretchyHeaderState
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiTitleBar
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized

internal const val StretchyHeaderRoute: String = "scroll-effects/header"
internal val StretchyHeaderTitle: String get() = tr("水母馆")

/** 滚动效果 */
@Composable
fun ScrollEffectsPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val nav = rememberDemoNavigation()
    val photos = rememberPreloadedPhotos(PostcardPhotoIds)
    var preset by rememberSaveable { mutableStateOf(TransitionPreset.Carousel) }

    DemoPanelsPage(entry, modifier) {
        panel(key = "indicator") {
            DemoSection(
                title = tr("滚动条"),
                footer = tr("按住右侧滚动条上下拖动可以快速跳行。"),
                padding = 0.dp,
            ) {
                val listState = rememberLazyListState()
                val overscroll = rememberMochiOverscrollEffect()
                val fling = MochiScrollDefaults.flingBehavior()
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(demoPreviewHeight(320.dp))
                        .mochiScrollIndicator(
                            state = listState,
                            insets = PaddingValues(vertical = 10.dp),
                            overscroll = overscroll,
                        )
                        .mochiScrollFadeMask(listState, extent = 16.dp)
                        .mochiContainedScroll(overscroll),
                    state = listState,
                    contentPadding = PaddingValues(vertical = 4.dp),
                    flingBehavior = fling,
                    overscrollEffect = overscroll,
                ) {
                    itemsIndexed(ReadingNotes, key = { _, it -> it.chapter }) { index, note ->
                        NoteRow(note = note, divider = index < ReadingNotes.lastIndex)
                    }
                }
            }
        }

        panel(key = "transition") {
            DemoSettingsSection(title = tr("边缘过渡")) {
                Toggles(
                    label = tr("样式"),
                    options = PresetOptions,
                    value = preset,
                    onChange = { preset = it },
                )
            }
            DemoSection(
                title = null,
                padding = 0.dp,
            ) {
                val rowState = rememberLazyListState()
                val overscroll = rememberMochiOverscrollEffect()
                val fling = MochiScrollDefaults.flingBehavior()
                val transition = remember(preset) {
                    when (preset) {
                        TransitionPreset.Carousel -> MochiScrollTransitions.carousel()
                        TransitionPreset.EdgeFade -> MochiScrollTransitions.edgeFade()
                        TransitionPreset.Parallax -> MochiScrollTransitions.parallax()
                    }
                }
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .mochiScrollIndicator(
                            state = rowState,
                            insets = PaddingValues(horizontal = 16.dp),
                            overscroll = overscroll,
                        )
                        .mochiScrollFadeMask(rowState, extent = 16.dp, vertical = false)
                        .mochiContainedScroll(overscroll),
                    state = rowState,
                    contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    flingBehavior = fling,
                    overscrollEffect = overscroll,
                ) {
                    itemsIndexed(Postcards, key = { _, it -> it.title }) { _, card ->
                        PostcardItem(
                            card = card,
                            bitmap = photos[card.resId],
                            modifier = Modifier.mochiScrollTransition(
                                orientation = Orientation.Horizontal,
                                insets = PaddingValues(horizontal = 16.dp),
                                transition = transition,
                            ),
                        )
                    }
                }
            }
        }

        panel(key = "stretchy") {
            MochiListSection(
                header = tr("弹性头图"),
                footer = tr("在顶部往下拉放大封面，往上滚收进顶栏。"),
            ) {
                val iconColors = Tone.Tertiary.tile()
                MochiListRow(
                    title = StretchyHeaderTitle,
                    subtitle = tr("环境录音专辑，共 10 首"),
                    chevron = true,
                    leadingStyle = MochiListLeadingStyle.Tile,
                    leading = {
                        AppIcon(
                            glyph = DemoIcons.IMAGE,
                            colors = iconColors,
                            size = MochiListDefaults.LeadingSize,
                            corner = MochiListDefaults.LeadingCorner,
                        )
                    },
                    onClick = { nav.open(StretchyHeaderRoute) },
                )
            }
        }

        panel(key = "code") {
            DemoSection(tr("用法")) {
                Code(
                    "Modifier.mochiScrollIndicator(listState, overscroll = overscroll)\n" +
                        "Modifier.mochiScrollTransition(Orientation.Horizontal, transition = MochiScrollTransitions.carousel())\n" +
                        "MochiStretchyHeader(height = 300.dp, state = headerState) { Image(...) }",
                )
            }
        }
    }
}

/** 弹性头图详情页 */
@Composable
fun StretchyHeaderDemoPage(modifier: Modifier = Modifier) {
    val bg = MochiDefaults.groupedBackground()
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val photos = rememberPreloadedPhotos(HeaderPhotos)
    val cover = photos[R.drawable.photo_jellyfish]

    val listState = rememberLazyListState()
    val overscroll = rememberMochiOverscrollEffect()
    val fling = MochiScrollDefaults.flingBehavior()
    val headerState = rememberMochiStretchyHeaderState(listState)

    var parallaxMode by rememberSaveable { mutableIntStateOf(1) }
    var playingTrack by rememberSaveable { mutableIntStateOf(1) }
    var liked by rememberSaveable { mutableStateOf(false) }

    val parallaxRatio = when (parallaxMode) {
        0 -> 0f
        2 -> 0.8f
        else -> MochiStretchyHeaderDefaults.ParallaxRatio
    }

    val statusTop = demoStatusBarTop()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val barBottom = statusTop + MochiTitleBarDefaults.Height
    val barAlpha = MochiStretchyHeaderDefaults.barProgress(headerState, barBottom)
    val backdrop = rememberMochiBarBackdrop(bg)

    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .background(bg)
            .demoReadableWidth(),
    ) {
        val inset = MochiTitleBarDefaults.readableHorizontalPadding(maxWidth)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(backdrop)
                .mochiScrollEdgeBlur(top = barBottom, alpha = barAlpha)
                .mochiScrollIndicator(
                    state = listState,
                    insets = PaddingValues(top = barBottom, bottom = navBottom),
                    overscroll = overscroll,
                ),
            state = listState,
            contentPadding = PaddingValues(bottom = navBottom + 28.dp),
            flingBehavior = fling,
            overscrollEffect = overscroll,
        ) {
            item(key = "header") {
                MochiStretchyHeader(
                    height = demoPreviewHeight(320.dp),
                    state = headerState,
                    overscroll = overscroll,
                    parallaxRatio = parallaxRatio,
                    overlay = {
                        Box(
                            Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .background(
                                    MochiSmoothGradient.vertical(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.72f),
                                        startY = 0f,
                                        endY = 420f,
                                    ),
                                )
                                .padding(horizontal = inset.coerceAtLeast(20.dp), vertical = 20.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    StretchyHeaderTitle,
                                    style = ts.largeTitle,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    tr("在水族馆各展区录制，共 10 首曲目"),
                                    style = ts.subhead,
                                    color = Color.White.copy(alpha = 0.82f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    },
                ) {
                    if (cover != null) {
                        Image(
                            bitmap = cover,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(cs.surfaceContainerHighest))
                    }
                }
            }

            item(key = "settings") {
                DemoSettingsSection(
                    title = tr("设置"),
                    modifier = Modifier
                        .padding(horizontal = inset)
                        .padding(top = 20.dp),
                ) {
                    Toggles(
                        label = tr("视差"),
                        options = ParallaxOptions,
                        value = parallaxMode,
                        onChange = { parallaxMode = it },
                    )
                }
            }

            item(key = "tracks") {
                MochiListSection(
                    header = tr("曲目"),
                    modifier = Modifier
                        .padding(horizontal = inset)
                        .padding(top = MochiListDefaults.SectionSpacing),
                ) {
                    AlbumTracks.forEach { track ->
                        MochiListRow(
                            title = track.title,
                            subtitle = track.subtitle,
                            value = track.duration,
                            checked = playingTrack == track.number,
                            onClick = { playingTrack = track.number },
                        )
                    }
                }
            }
        }

        MochiTitleBar(
            title = StretchyHeaderTitle,
            navigationIcon = { DemoNavigationButtons() },
            actions = {
                val tint = cs.onSurface
                MochiBarGroup(navId = "stretchy.trailing") {
                    MochiBarGroupItem(
                        onClick = { liked = !liked },
                        navId = "stretchy.like",
                        contentKey = liked,
                    ) {
                        Glyph(
                            icon = DemoIcons.HEART,
                            tint = if (liked) cs.primary else tint,
                            size = 22,
                            filled = liked,
                        )
                    }
                    MochiBarGroupItem(
                        onClick = {},
                        navId = "stretchy.share",
                        contentKey = DemoIcons.SHARE,
                    ) {
                        Glyph(DemoIcons.SHARE, tint, size = 22)
                    }
                }
            },
            background = bg,
            titleProgress = barAlpha,
            backgroundProgress = barAlpha,
            backdrop = backdrop,
        )
    }
}

private enum class TransitionPreset { Carousel, EdgeFade, Parallax }

private val PresetOptions get() = listOf(
    tr("轮播") to TransitionPreset.Carousel,
    tr("淡出") to TransitionPreset.EdgeFade,
    tr("视差") to TransitionPreset.Parallax,
)

private val ParallaxOptions get() = listOf(
    tr("关闭") to 0,
    tr("半速") to 1,
    tr("深视差") to 2,
)

private class ReadingNote(val chapter: Int, val title: String, val location: String, val pages: String, val icon: DemoIcon, val tone: Tone)

private val ReadingNotes get() = listOf(
    ReadingNote(1, tr("示能"), tr("第 1 章"), tr("第 12 页"), DemoIcons.HOME, Tone.Primary),
    ReadingNote(2, tr("意符"), tr("第 1 章"), tr("第 14 页"), DemoIcons.METABALL, Tone.Secondary),
    ReadingNote(3, tr("映射"), tr("第 1 章"), tr("第 21 页"), DemoIcons.NAVBAR, Tone.Tertiary),
    ReadingNote(4, tr("反馈"), tr("第 1 章"), tr("第 24 页"), DemoIcons.CHIP, Tone.Neutral),
    ReadingNote(5, tr("概念模型"), tr("第 1 章"), tr("第 26 页"), DemoIcons.VIBRANCY, Tone.Primary),
    ReadingNote(6, tr("执行鸿沟与评估鸿沟"), tr("第 2 章"), tr("第 38 页"), DemoIcons.MOON, Tone.Secondary),
    ReadingNote(7, tr("行动的七个阶段"), tr("第 2 章"), tr("第 41 页"), DemoIcons.PICKER, Tone.Tertiary),
    ReadingNote(8, tr("头脑中的知识"), tr("第 3 章"), tr("第 73 页"), DemoIcons.SUN, Tone.Neutral),
    ReadingNote(9, tr("四种约束"), tr("第 4 章"), tr("第 125 页"), DemoIcons.LINK, Tone.Primary),
    ReadingNote(10, tr("强制功能"), tr("第 4 章"), tr("第 141 页"), DemoIcons.PULSE, Tone.Secondary),
    ReadingNote(11, tr("失误与错误"), tr("第 5 章"), tr("第 170 页"), DemoIcons.SEARCH, Tone.Tertiary),
    ReadingNote(12, tr("检查清单"), tr("第 5 章"), tr("第 189 页"), DemoIcons.NOTE, Tone.Neutral),
    ReadingNote(13, tr("双钻模型"), tr("第 6 章"), tr("第 220 页"), DemoIcons.GLOW, Tone.Primary),
    ReadingNote(14, tr("以人为本的设计"), tr("第 6 章"), tr("第 222 页"), DemoIcons.SNOW, Tone.Secondary),
    ReadingNote(15, tr("功能蔓延"), tr("第 7 章"), tr("第 266 页"), DemoIcons.FLAG, Tone.Tertiary),
)

@Composable
private fun NoteRow(note: ReadingNote, divider: Boolean) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val tileColors = note.tone.tile()
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MochiListDefaults.RowPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MochiListDefaults.LeadingGap),
        ) {
            AppIcon(
                glyph = note.icon,
                colors = tileColors,
                size = MochiListDefaults.LeadingSize,
                corner = MochiListDefaults.LeadingCorner,
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = note.title,
                        style = ts.body,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(text = note.pages, style = ts.footnote, color = cs.onSurfaceVariant)
                }
                Text(
                    text = note.location,
                    style = ts.subhead,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (divider) {
            Box(
                Modifier
                    .padding(start = MochiListDefaults.RowPadding + MochiListDefaults.LeadingSize + MochiListDefaults.LeadingGap)
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(MochiListDefaults.colors().divider),
            )
        }
    }
}

private class Postcard(val title: String, val region: String, @param:DrawableRes val resId: Int)

private val Postcards get() = listOf(
    Postcard(tr("海月水母"), tr("温哥华水族馆"), R.drawable.photo_jellyfish),
    Postcard(tr("蓝莓"), tr("市集上的纸盒装蓝莓"), R.drawable.photo_blueberries),
    Postcard(tr("瓢虫"), tr("荷兰 阿珀尔多伦"), R.drawable.photo_ladybug),
    Postcard(tr("草莓"), tr("玻璃碗，深色背景"), R.drawable.photo_strawberries),
    Postcard(tr("熊蜂"), tr("悬停在毛地黄花旁"), R.drawable.photo_bumblebee),
    Postcard(tr("马卡龙"), tr("黄、粉、绿三种颜色"), R.drawable.photo_macarons),
)

private val PostcardPhotoIds = Postcards.map { it.resId }
private val HeaderPhotos = listOf(R.drawable.photo_jellyfish)
private val PostcardShape = MochiRoundedRectangle(20.dp)

@Composable
private fun PostcardItem(card: Postcard, bitmap: ImageBitmap?, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    Column(
        modifier = modifier.width(216.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(136.dp)
                .clip(PostcardShape)
                .background(cs.surfaceContainerHighest),
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = card.title,
                style = ts.body.emphasized(),
                color = cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = card.region,
                style = ts.footnote,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private class AlbumTrack(val number: Int, val title: String, val subtitle: String, val duration: String)

private val AlbumTracks get() = listOf(
    AlbumTrack(1, tr("开馆前"), tr("入口大厅"), "04:18"),
    AlbumTrack(2, tr("水母缸"), tr("水母展区"), "05:06"),
    AlbumTrack(3, tr("珊瑚缸"), tr("热带珊瑚礁展区"), "03:52"),
    AlbumTrack(4, tr("海獭喂食"), tr("海獭池"), "06:14"),
    AlbumTrack(5, tr("循环水泵"), tr("设备间"), "04:41"),
    AlbumTrack(6, tr("鱼群"), tr("海底隧道"), "03:39"),
    AlbumTrack(7, tr("触摸池"), tr("潮间带展区"), "05:27"),
    AlbumTrack(8, tr("企鹅"), tr("企鹅馆"), "04:33"),
    AlbumTrack(9, tr("闭馆广播"), tr("广播室"), "05:12"),
    AlbumTrack(10, tr("夜间巡检"), tr("后场通道"), "04:55"),
)
