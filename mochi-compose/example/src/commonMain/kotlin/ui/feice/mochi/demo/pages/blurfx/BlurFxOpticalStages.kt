// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages.blurfx

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.demo.R
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.DemoSettingsSection
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiProgressiveImage
import ui.feice.mochi.effect.content.createMochiBlurThumbnail
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

@Composable
internal fun BlurRevealTextSection() {
    var unit by rememberSaveable { mutableStateOf(MochiBlurRevealUnit.Character) }
    var visible by rememberSaveable { mutableStateOf(true) }
    var replaySeed by rememberSaveable { mutableIntStateOf(0) }
    var quoteIndex by rememberSaveable { mutableIntStateOf(0) }
    val quotes = remember {
        listOf(
            tr("早晨雨停之后，院子里的空气很干净。"),
            tr("下午三点开评审会，记得带上样品。"),
        )
    }

    DemoSettingsSection(title = tr("文字渐显")) {
        Toggles(
            label = tr("粒度"),
            options = listOf(
                tr("按字") to MochiBlurRevealUnit.Character,
                tr("按词") to MochiBlurRevealUnit.Word,
                tr("按行") to MochiBlurRevealUnit.Line,
            ),
            value = unit,
            onChange = {
                unit = it
                replaySeed++
            },
        )
    }
    DemoSection(
        title = null,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(92.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            MochiBlurRevealText(
                text = quotes[quoteIndex],
                visible = visible,
                trigger = replaySeed,
                unit = unit,
                style = MochiTheme.textStyles.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MochiTheme.colorScheme.onSurface,
            )
        }
        MochiButtonGroup(Modifier.fillMaxWidth()) {
            MochiButton(
                onClick = { visible = !visible },
                modifier = Modifier.weight(1f),
                style = MochiButtonStyle.Tonal,
            ) {
                Text(if (visible) tr("隐藏") else tr("显示"))
            }
            MochiButton(
                onClick = {
                    visible = true
                    replaySeed++
                },
                modifier = Modifier.weight(1f),
                style = MochiButtonStyle.Tonal,
            ) {
                Text(tr("重播"))
            }
            MochiButton(
                onClick = {
                    visible = true
                    quoteIndex = (quoteIndex + 1) % quotes.size
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(tr("换句"))
            }
        }
    }
}

@Composable
internal fun ProgressiveImageSection(photos: Map<Int, ImageBitmap>) {
    var photoIdx by rememberSaveable { mutableIntStateOf(0) }
    var loading by rememberSaveable { mutableStateOf(false) }
    val resId = BlurPhotoIds[photoIdx % BlurPhotoIds.size]
    val fullBmp = photos[resId]
    val tinyThumb = remember(fullBmp) { fullBmp?.createMochiBlurThumbnail(maxDimension = 28) }

    LaunchedEffect(loading, photoIdx) {
        if (loading) {
            delay(650L)
            loading = false
        }
    }

    DemoSection(
        title = tr("图片渐显"),
    ) {
        MochiProgressiveImage(
            image = if (loading) null else fullBmp,
            thumbnail = tinyThumb,
            skipIfCached = false,
            shape = MochiRoundedRectangle(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(188.dp),
        )
        MochiButtonGroup(Modifier.fillMaxWidth()) {
            MochiButton(
                onClick = { loading = true },
                modifier = Modifier.weight(1f),
                style = MochiButtonStyle.Tonal,
            ) {
                Text(tr("重新加载"))
            }
            MochiButton(
                onClick = {
                    photoIdx = (photoIdx + 1) % BlurPhotoIds.size
                    loading = true
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(tr("下一张"))
            }
        }
    }
}

@Composable
internal fun FocusLensSection(photos: Map<Int, ImageBitmap>) {
    val lensState = rememberMochiFocusLensState(pinned = false)
    val ts = MochiTheme.textStyles
    val bmp = photos[R.drawable.photo_blueberries]

    DemoSettingsSection(title = tr("放大镜")) {
        Toggles(
            label = tr("模式"),
            options = listOf(tr("按住弹出") to false, tr("常驻拖动") to true),
            value = lensState.pinned,
            onChange = { lensState.pinned = it },
        )
    }
    DemoSection(
        title = null,
        footer = tr("在画面上按住拖动查看放大细节。"),
        padding = 0.dp,
    ) {
        MochiFocusLens(
            state = lensState,
            modifier = Modifier
                .fillMaxWidth()
                .height(236.dp)
                .clip(MochiRoundedRectangle(28.dp)),
        ) {
            Box(Modifier.fillMaxSize()) {
                if (bmp != null) {
                    Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.36f))
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = tr("蓝莓"),
                        style = ts.subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(tr("市集上的纸盒装蓝莓"), style = ts.footnote, color = Color.White.copy(alpha = 0.85f))
                        Spacer(Modifier.weight(1f))
                        Text(tr("按住查看细节"), style = ts.footnote, color = Color.White.copy(alpha = 0.85f))
                    }
                }
            }
        }
    }
}
