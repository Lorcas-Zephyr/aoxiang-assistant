// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPage
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.rememberReflowPlacement
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.navigation.MochiGuideHost
import ui.feice.mochi.navigation.MochiGuideStep
import ui.feice.mochi.navigation.mochiGuideAnchor
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

private val AlbumPhotos = listOf(R.drawable.photo_kingfisher, R.drawable.photo_lorikeet, R.drawable.photo_blood_oranges)
private const val NextPhoto = "album.next"
private const val FavoritePhoto = "album.favorite"

@Composable
fun GuideHostPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val bitmaps = rememberPreloadedPhotos(AlbumPhotos)
    var index by rememberSaveable { mutableIntStateOf(0) }
    var favorites by rememberSaveable { mutableIntStateOf(0) }
    var stage by rememberSaveable { mutableIntStateOf(0) }
    val favorite = (favorites and (1 shl index)) != 0
    val next = tr("下一张", "Next photo", "Foto siguiente")
    val toggle = if (favorite) {
        tr("取消收藏", "Remove from favorites", "Quitar de favoritos")
    } else {
        tr("收藏照片", "Add to favorites", "Añadir a favoritos")
    }
    val step = when (stage) {
        1 -> MochiGuideStep(NextPhoto, tr("查看下一张照片", "View the next photo", "Ver la foto siguiente"))
        2 -> MochiGuideStep(FavoritePhoto, toggle)
        else -> null
    }
    MochiGuideHost(step, onDismiss = { stage = 0 }, modifier = modifier) {
        DemoPage(entry) {
            demoItem {
                BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    val expanded = maxWidth >= 520.dp
                    val motion = rememberReflowPlacement()
                    Layout(
                        modifier = Modifier.fillMaxWidth(),
                        content = {
                            AlbumPhoto(index, bitmaps, Modifier.fillMaxWidth())
                            AlbumControls(
                                index, favorite, next, toggle,
                                previous = { index = (index + AlbumPhotos.lastIndex) % AlbumPhotos.size },
                                advance = {
                                    index = (index + 1) % AlbumPhotos.size
                                    if (stage == 1) stage = 2
                                },
                                toggleFavorite = {
                                    favorites = favorites xor (1 shl index)
                                    if (stage == 2) stage = 0
                                },
                                guide = { stage = if (stage == 0) 1 else 0 },
                                guiding = stage != 0,
                            )
                        },
                    ) { children, constraints ->
                        val width = constraints.maxWidth
                        val gap = MochiDefaults.SectionSpacing.roundToPx()
                        val loose = constraints.copy(minWidth = 0)
                        val controls = children[1].measure(loose)
                        val side = minOf(((width - gap) * 0.6f).roundToInt(), width - gap - controls.width)
                        val split = expanded && side > 0
                        val photo = children[0].measure(loose.copy(maxWidth = if (split) side else width))
                        val inset = if (split) (width - side - gap - controls.width) / 2 else 0
                        val height = if (split) maxOf(photo.height, controls.height) else photo.height + gap + controls.height
                        layout(width, height) {
                            motion.place(this, photo, 0, inset, if (split) (height - photo.height) / 2 else 0)
                            val x = if (split) inset + side + gap else (width - controls.width) / 2
                            val y = if (split) (height - controls.height) / 2 else photo.height + gap
                            motion.place(this, controls, 1, x, y)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AlbumPhoto(index: Int, bitmaps: Map<Int, ImageBitmap>, modifier: Modifier = Modifier) {
    MochiBlurCrossfade(index, modifier.aspectRatio(1.5f).clip(MochiTheme.shapes.extraLarge)) { page ->
        val bitmap = bitmaps[AlbumPhotos[page]]
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                modifier = Modifier.fillMaxWidth().aspectRatio(1.5f),
                contentScale = ContentScale.Fit,
            )
        } else {
            Box(Modifier.fillMaxWidth().aspectRatio(1.5f).background(MochiTheme.colorScheme.surfaceContainerHighest))
        }
    }
}

@Composable
private fun AlbumControls(
    index: Int,
    favorite: Boolean,
    next: String,
    toggle: String,
    previous: () -> Unit,
    advance: () -> Unit,
    toggleFavorite: () -> Unit,
    guide: () -> Unit,
    guiding: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MochiTheme.colorScheme
    val title = when (index) {
        0 -> tr("普通翠鸟", "Common kingfisher", "Martín pescador")
        1 -> tr("彩虹吸蜜鹦鹉", "Rainbow lorikeet", "Lori arcoíris")
        else -> tr("一篮血橙", "Blood oranges", "Naranjas sanguinas")
    }
    Column(
        modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        MochiBlurText(title, style = MochiTheme.textStyles.titleLarge, color = colors.onSurface)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            MochiIconButton(previous, Modifier.semantics { contentDescription = tr("上一张", "Previous photo", "Foto anterior") }) {
                Glyph(DemoIcons.BACK, colors.onSurface)
            }
            MochiIconButton(toggleFavorite, Modifier.mochiGuideAnchor(FavoritePhoto).semantics { contentDescription = toggle }) {
                MochiBlurCrossfade(favorite) { filled ->
                    Glyph(DemoIcons.HEART, if (filled) colors.error else colors.onSurface, filled = filled)
                }
            }
            MochiIconButton(advance, Modifier.mochiGuideAnchor(NextPhoto).semantics { contentDescription = next }) {
                Glyph(DemoIcons.CHEVRON_RIGHT, colors.onSurface)
            }
        }
        MochiButton(guide, style = MochiButtonStyle.Text) {
            MochiBlurText(
                if (guiding) tr("结束引导", "End tour", "Finalizar guía") else tr("开始引导", "Start tour", "Iniciar guía"),
            )
        }
    }
}
