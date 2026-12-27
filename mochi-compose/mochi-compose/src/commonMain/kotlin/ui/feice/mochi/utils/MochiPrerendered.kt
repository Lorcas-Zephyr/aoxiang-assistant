// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/**
 * 把绘制开销很大的内容转成一张图片，滚动时更流畅，适合列表里的主题预览等静态内容。
 * 转换后不能点击，也不会再更新，内容变化时需要改变 [key]。
 *
 * @param key 内容的标识，改变后重新生成图片。
 * @param settleMillis 生成图片前等待多久，单位为毫秒。玻璃和模糊需要一点时间才能显示完整。
 * @param content 要转换的内容。
 */
@Composable
public fun MochiPrerendered(key: Any, modifier: Modifier = Modifier, settleMillis: Long = 250L, content: @Composable BoxScope.() -> Unit) {
    var image by remember(key) { mutableStateOf<ImageBitmap?>(null) }
    var hasDrawn by remember(key) { mutableStateOf(false) }
    val shot = image
    if (shot != null) {
        Image(shot, contentDescription = null, modifier = modifier, contentScale = ContentScale.FillBounds)
        return
    }
    val layer = rememberGraphicsLayer()
    Box(
        modifier.drawWithContent {
            if (size.width >= 1f && size.height >= 1f) {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
                if (!hasDrawn) {
                    hasDrawn = true
                }
            } else {
                drawContent()
            }
        },
        content = content,
    )
    LaunchedEffect(key) {
        // 在列表里被预取但还没画过（滚在屏幕外时只组合不绘制）时先挂起，不以 120Hz 空转轮询
        snapshotFlow { hasDrawn }.first { it }
        repeat(4) { withFrameNanos { } }
        delay(settleMillis)
        while (layer.size.width <= 0 || layer.size.height <= 0) {
            hasDrawn = false
            snapshotFlow { hasDrawn }.first { it }
        }
        image = runCatching { layer.toImageBitmap() }.getOrNull()
    }
}
