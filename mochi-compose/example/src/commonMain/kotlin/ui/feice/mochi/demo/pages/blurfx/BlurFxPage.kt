// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages.blurfx

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.MochiLightboxState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.catalog.catalogTarget
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

internal val BlurPhotoIds = listOf(
    R.drawable.photo_jellyfish,
    R.drawable.photo_macarons,
    R.drawable.photo_lorikeet,
    R.drawable.photo_blueberries,
    R.drawable.photo_ladybug,
    R.drawable.photo_blood_oranges,
)

/** 模糊特效演示页。 */
@Composable
fun BlurFxPage(entry: CatalogEntry, modifier: Modifier = Modifier, initialSection: Int = -1) {
    val photos = rememberPreloadedPhotos(BlurPhotoIds)
    val pageBackdrop = rememberMochiBackdrop()
    val listState = rememberLazyListState()
    val lightboxState = rememberMochiLightboxState()

    LaunchedEffect(initialSection) {
        if (initialSection >= 0) {
            // 跳过顶部大标题项（索引 0），直接对齐对应舞台
            listState.scrollToItem(initialSection + 1)
        }
    }

    Box(modifier.fillMaxSize()) {
        DemoPage(
            entry = entry,
            list = listState,
            modifier = Modifier
                .fillMaxSize()
                .mochiBackdropSource(pageBackdrop),
        ) {
            demoItem(key = "fx-velocity") {
                VelocityBlurSection()
            }
            demoItem(key = "fx-portal") {
                BlurPortalSection(photos)
            }
            demoItem(key = "fx-lightbox") {
                LightboxGallerySection(photos, lightboxState)
            }
            demoItem(key = "fx-reveal-text") {
                BlurRevealTextSection()
            }
            demoItem(key = "fx-progressive-image") {
                ProgressiveImageSection(photos)
            }
            demoItem(key = "fx-focus-lens") {
                FocusLensSection(photos)
            }
        }

        MochiLightbox(
            state = lightboxState,
            backdrop = pageBackdrop,
            caption = { key ->
                val title = LightboxItems.firstOrNull { it.id == key }?.title ?: ""
                Text(
                    text = title,
                    style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.Medium),
                    color = Color.White,
                )
            },
        ) { key ->
            val resId = LightboxItems.firstOrNull { it.id == key }?.resId ?: R.drawable.photo_jellyfish
            val bmp = photos[resId]
            if (bmp != null) {
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize().background(MochiTheme.colorScheme.primaryContainer))
            }
        }
    }
}

private data class LightboxEntry(val id: String, val title: String, val resId: Int)

private val LightboxItems get() = listOf(
    LightboxEntry("jellyfish", tr("海月水母"), R.drawable.photo_jellyfish),
    LightboxEntry("macarons", tr("马卡龙"), R.drawable.photo_macarons),
    LightboxEntry("lorikeet", tr("彩虹吸蜜鹦鹉"), R.drawable.photo_lorikeet),
)

@Composable
private fun LightboxGallerySection(photos: Map<Int, ImageBitmap>, state: MochiLightboxState) {
    DemoSection(
        title = tr("看图"),
        footer = tr("点击缩略图打开，下滑关闭。"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val thumbShape = MochiRoundedRectangle(16.dp)
            for (item in LightboxItems) {
                val bmp = photos[item.resId]
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .mochiLightboxSource(state, item.id, cornerRadius = 16.dp)
                        .clip(thumbShape)
                        .background(MochiTheme.colorScheme.surfaceContainerHigh)
                        .catalogTarget(thumbShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = mochiPressIndication(thumbShape),
                        ) { state.open(item.id) },
                ) {
                    if (bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }
}
