// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiHeroIconButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassBlobs
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.effect.metaball.MochiBlob
import ui.feice.mochi.effect.overscroll.MochiScrollDefaults
import ui.feice.mochi.icons.MochiLucideIcon
import ui.feice.mochi.ios.LocalIosPalette
import ui.feice.mochi.navigation.MochiTitleBarDefaults
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun EffectsGallery(title: String) {
    val backdrop = rememberMochiBackdrop()
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + MochiTitleBarDefaults.Height
    val current by remember(list) {
        derivedStateOf {
            val first = list.firstVisibleItemIndex
            val height = list.layoutInfo.viewportSize.height
            if (height > 0 && list.firstVisibleItemScrollOffset > height / 2) (first + 1).coerceAtMost(PrintCount - 1) else first
        }
    }
    var favorites by rememberSaveable { mutableIntStateOf(0) }
    val bit = 1 shl current
    Box(Modifier.fillMaxSize()) {
        // 滚动边缘只录顶带。整页取样放在父节点，底部玻璃也能读到海报。
        Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().mochiScrollEdgeBlur(top),
                state = list,
                flingBehavior = MochiScrollDefaults.flingBehavior(),
            ) {
                items(PrintCount) { index ->
                    EffectsPrint(index, Modifier.fillMaxWidth().fillParentMaxHeight())
                }
            }
        }
        CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
            EffectsTitle(title)
            GalleryControls(
                favorite = favorites and bit != 0,
                onFavorite = { favorites = favorites xor bit },
                onStep = { step ->
                    val target = (current + step + PrintCount) % PrintCount
                    scope.launch { list.animateScrollToItem(target) }
                },
                modifier = Modifier.align(BiasAlignment(0f, 0.65f)).navigationBarsPadding(),
            )
        }
    }
}

private val SideSize = 60.dp
private val HeartSize = MochiButtonDefaults.IconSizeHero
private val Gap = 4.dp
private val GalleryGlass = MochiGlass(adaptive = false)

@Composable
private fun GalleryControls(favorite: Boolean, onFavorite: () -> Unit, onStep: (Int) -> Unit, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val blobs = remember(density) {
        with(density) {
            val radius = HeartSize.toPx() / 2f
            val side = SideSize.toPx() / 2f
            val center = Offset(SideSize.toPx() + Gap.toPx() + radius, radius)
            val offset = Offset(radius + side + Gap.toPx(), 0f)
            listOf(
                MochiBlob(Rect(center, radius), radius),
                MochiBlob(Rect(center - offset, side), side),
                MochiBlob(Rect(center + offset, side), side),
            )
        }
    }
    val fuse = with(density) { 36.dp.toPx() }
    val ink = MochiTheme.colorScheme.onSurface
    val action = if (favorite) tr("取消收藏", "Remove from favorites", "Quitar de favoritos") else tr("收藏", "Favorite", "Favorito")
    Box(modifier) {
        MochiGlassBlobs(
            blobs = { blobs },
            modifier = Modifier.matchParentSize(),
            fuse = { fuse },
            material = GalleryGlass,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.CenterVertically) {
            MochiIconButton({ onStep(-1) }, style = MochiButtonStyle.Text, size = SideSize) {
                MochiLucideIcon("chevron-up", tint = ink, size = 26.dp, contentDescription = tr("上一张", "Previous", "Anterior"))
            }
            MochiHeroIconButton(
                onClick = onFavorite,
                modifier = Modifier.semantics { contentDescription = action },
                style = MochiButtonStyle.Text,
                size = HeartSize,
            ) {
                MochiMorphIcon(
                    icon = DemoIcons.HEART.vector(filled = favorite),
                    tint = if (favorite) LocalIosPalette.current.red else ink,
                    size = 32.dp,
                )
            }
            MochiIconButton({ onStep(1) }, style = MochiButtonStyle.Text, size = SideSize) {
                MochiLucideIcon("chevron-down", tint = ink, size = 26.dp, contentDescription = tr("下一张", "Next", "Siguiente"))
            }
        }
    }
}
