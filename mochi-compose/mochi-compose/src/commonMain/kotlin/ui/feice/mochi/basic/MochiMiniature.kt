// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt

/**
 * 把真实界面整体缩小显示，适合主题和外观设置里的预览。字号、间距和控件会按同一比例缩小，看起来和实际界面一致。
 *
 * 预览里的控件仍然可以点击。只想展示时，把它放进 [MochiSelectFrame]。
 * 预览需要另一套配色时，在 [content] 里用 `MochiTheme` 包一层。
 *
 * @param scale 缩放比例，例如 `0.5f` 显示为一半大小。
 * @param content 要缩小显示的界面。
 */
@Composable
public fun MochiMiniature(scale: Float, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (scale.isNaN() || scale <= 0f) return
    val safeScale = scale.coerceAtLeast(1e-3f)
    Layout(
        content = { Box { content() } },
        modifier = modifier.fillMaxSize(),
    ) { measurables, constraints ->
        if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight) {
            return@Layout layout(constraints.minWidth, constraints.minHeight) {}
        }
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val scaledW = (w / safeScale).roundToInt().coerceAtLeast(1)
        val scaledH = (h / safeScale).roundToInt().coerceAtLeast(1)
        val placeable = measurables[0].measure(Constraints.fixed(scaledW, scaledH))
        val offsetX = (w - scaledW) / 2
        val offsetY = (h - scaledH) / 2
        layout(w, h) {
            placeable.placeWithLayer(offsetX, offsetY) {
                scaleX = safeScale
                scaleY = safeScale
            }
        }
    }
}
