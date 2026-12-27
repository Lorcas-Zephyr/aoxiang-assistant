// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPhotoImage
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.demoItem
import ui.feice.mochi.demo.common.demoPhoto
import ui.feice.mochi.demo.common.demoPreviewHeight
import ui.feice.mochi.demo.common.rememberDemoPhotos
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiNavDisplay
import ui.feice.mochi.shape.MochiRoundedRectangle

/** 内层的页面用类型表示，参数就是属性 */
private sealed interface AlbumScreen {
    data object Albums : AlbumScreen

    data class Album(val index: Int) : AlbumScreen

    data class Photo(val id: String) : AlbumScreen
}

internal const val NestedStackRoute = "push-nested"

internal val NestedStackTitle: String get() = tr("相册", "Albums", "Álbumes")

/** 侧推页打开的一页，里面自带一组页面：返回先退里面的，退到相册列表再返回才离开 */
@Composable
internal fun NestedStackPage(modifier: Modifier = Modifier) {
    val stack = rememberSaveable(
        saver = listSaver(
            save = { list -> list.map(::encode) },
            restore = { saved -> saved.map(::decode).toMutableStateList() },
        ),
    ) { mutableStateListOf<AlbumScreen>(AlbumScreen.Albums) }

    MochiNavDisplay(stack, onBack = { stack.removeAt(stack.lastIndex) }, modifier = modifier) { screen ->
        when (screen) {
            AlbumScreen.Albums -> ScreenFrame(NestedStackTitle) {
                demoItem {
                    MochiListSection(
                        footer = tr(
                            "往右滑，先退回相册列表，再滑一次离开相册。",
                            "Swipe right to return to the album list. Swipe again to leave Albums.",
                            "Desliza a la derecha para volver a la lista. Desliza otra vez para salir de Álbumes.",
                        ),
                    ) {
                        AlbumPhotos.indices.forEach { index ->
                            PushRow(albumTitle(index), DemoIcons.IMAGE, Tone.Primary, value = "${AlbumPhotos[index].size}") {
                                stack += AlbumScreen.Album(index)
                            }
                        }
                    }
                }
            }

            is AlbumScreen.Album -> ScreenFrame(albumTitle(screen.index)) {
                demoItem {
                    MochiListSection {
                        AlbumPhotos[screen.index].forEach { id ->
                            PushRow(demoPhoto(id).title, DemoIcons.IMAGE, Tone.Neutral) { stack += AlbumScreen.Photo(id) }
                        }
                    }
                }
            }

            is AlbumScreen.Photo -> PhotoScreen(screen.id)
        }
    }
}

@Composable
private fun PhotoScreen(id: String) {
    val photo = demoPhoto(id)
    val photos = rememberDemoPhotos(remember(photo) { listOf(photo) })
    ScreenFrame(photo.title) {
        demoItem {
            DemoPhotoImage(photo, photos, Modifier.fillMaxWidth().demoPreviewHeight(1.2f, 420.dp).clip(PhotoShape))
        }
    }
}

@Composable
private fun ScreenFrame(title: String, content: LazyListScope.() -> Unit) {
    MochiLazyCompactTitleScaffold(title = title, navigationIcon = { MochiBackButton() }, content = content)
}

private val PhotoShape = MochiRoundedRectangle(MochiListDefaults.SectionCorner)

private val AlbumPhotos = listOf(
    listOf("kingfisher", "lorikeet", "jellyfish", "ladybug", "bumblebee"),
    listOf("blood_oranges", "blueberries", "strawberries", "lemons", "macarons"),
)

private fun albumTitle(index: Int): String = if (index == 0) tr("动物", "Animals", "Animales") else tr("食物", "Food", "Comida")

private fun encode(screen: AlbumScreen): String = when (screen) {
    AlbumScreen.Albums -> ""
    is AlbumScreen.Album -> "album/${screen.index}"
    is AlbumScreen.Photo -> "photo/${screen.id}"
}

private fun decode(saved: String): AlbumScreen = when {
    saved.startsWith("album/") -> AlbumScreen.Album(saved.removePrefix("album/").toInt())
    saved.startsWith("photo/") -> AlbumScreen.Photo(saved.removePrefix("photo/"))
    else -> AlbumScreen.Albums
}
