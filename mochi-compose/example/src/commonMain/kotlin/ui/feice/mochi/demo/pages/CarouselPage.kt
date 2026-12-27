// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.MochiCarousel
import ui.feice.mochi.basic.MochiPageControl
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoPhotoImage
import ui.feice.mochi.demo.common.DemoPhotoSet
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.rememberDemoPhotos
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.theme.MochiTheme

/** 轮播：露出相邻卡片的横向翻页，和配套的页面指示器 */
@Composable
fun CarouselPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val pager = rememberPagerState { Stories.size }
    val photos = rememberDemoPhotos(Stories)
    var page by rememberSaveable { mutableIntStateOf(3) }
    val pos = remember { Animatable(page.toFloat()) }
    LaunchedEffect(page) {
        if (pos.targetValue != page.toFloat()) {
            pos.animateTo(page.toFloat(), MochiMotionTokens.Control)
        }
    }
    DemoPanelsPage(entry, modifier) {
        panel {
            DemoSection(null, container = false) {
                MochiCarousel(
                    Stories.size,
                    height = 260.dp,
                    state = pager,
                    modifier = Modifier.semantics {
                        contentDescription = tr("轮播演示")
                    },
                ) { i ->
                    DemoPhotoImage(Stories[i], photos, Modifier.fillMaxSize())
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MochiBlurText(
                        Stories[pager.currentPage].title,
                        style = MochiTheme.textStyles.body,
                        color = cs.onSurface,
                    )
                }
            }
        }
        panel {
            DemoSection(tr("页面指示器"), footer = tr("点左半边或右半边翻一页，按住左右拖动快速翻页。")) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MochiPageControl(
                        pageCount = 15,
                        position = { pos.value },
                        onPageSelect = { page = it },
                        modifier = Modifier.semantics { contentDescription = tr("页面指示器演示") },
                    )
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    MochiBlurText(
                        tr("第 ${page + 1} 页，共 15 页", "Page ${page + 1} of 15", "Página ${page + 1} de 15"),
                        style = MochiTheme.textStyles.subhead,
                        color = cs.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private val Stories = DemoPhotoSet.take(6)
