// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.demo.tr
import ui.feice.mochi.theme.MochiTheme

/** 示例里反复用到的真实照片。标题只写画面里看得到的东西。 */
@Immutable
internal class DemoPhoto(val id: String, val resId: Int, private val names: Triple<String, String, String>, val animal: Boolean) {
    val title: String get() = tr(names.first, names.second, names.third)
}

internal val DemoPhotoSet = listOf(
    DemoPhoto("jellyfish", R.drawable.photo_jellyfish, Triple("海月水母", "Moon jellyfish", "Medusa luna"), true),
    DemoPhoto("kingfisher", R.drawable.photo_kingfisher, Triple("普通翠鸟", "Common kingfisher", "Martín pescador"), true),
    DemoPhoto("lorikeet", R.drawable.photo_lorikeet, Triple("彩虹吸蜜鹦鹉", "Rainbow lorikeet", "Lori arcoíris"), true),
    DemoPhoto("ladybug", R.drawable.photo_ladybug, Triple("瓢虫", "Ladybug", "Mariquita"), true),
    DemoPhoto("bumblebee", R.drawable.photo_bumblebee, Triple("熊蜂", "Bumblebee", "Abejorro"), true),
    DemoPhoto("blood_oranges", R.drawable.photo_blood_oranges, Triple("血橙", "Blood oranges", "Naranjas sanguinas"), false),
    DemoPhoto("blueberries", R.drawable.photo_blueberries, Triple("蓝莓", "Blueberries", "Arándanos"), false),
    DemoPhoto("strawberries", R.drawable.photo_strawberries, Triple("草莓", "Strawberries", "Fresas"), false),
    DemoPhoto("lemons", R.drawable.photo_lemons, Triple("柠檬", "Lemons", "Limones"), false),
    DemoPhoto("macarons", R.drawable.photo_macarons, Triple("马卡龙", "Macarons", "Macarons"), false),
)

internal fun demoPhoto(id: String): DemoPhoto = DemoPhotoSet.first { it.id == id }

@Composable
internal fun rememberDemoPhotos(photos: List<DemoPhoto>): Map<Int, ImageBitmap> =
    rememberPreloadedPhotos(remember(photos) { photos.map { it.resId } })

/** 铺满裁切的照片，解码完成前先垫一层底色。 */
@Composable
internal fun DemoPhotoImage(photo: DemoPhoto, loaded: Map<Int, ImageBitmap>, modifier: Modifier = Modifier) {
    Box(modifier.background(MochiTheme.colorScheme.surfaceContainerHighest)) {
        loaded[photo.resId]?.let { Image(it, photo.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}
