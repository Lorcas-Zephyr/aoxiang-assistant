// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.parts.drawG2Capsule
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.shape.G2PathCache

/** 根菜单和子菜单都把滚动条放在右侧内边距中央，越界时压短靠边。 */
@Composable
internal fun MenuScrollbar(
    controller: MochiController,
    alpha: () -> Float,
    contentHeight: Float,
    panelPadding: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val path = remember { G2PathCache() }
    Spacer(
        modifier.fillMaxSize().drawBehind {
            val a = alpha()
            if (a <= 0.01f) return@drawBehind
            // 像素取整后选项可能正好放得下，以最终绘制高度为准。
            val maxScroll = contentHeight - size.height
            if (maxScroll <= 0f || size.height <= 0f) return@drawBehind
            val scroll = controller.scroll
            val over = when {
                scroll < 0f -> -scroll
                scroll > maxScroll -> scroll - maxScroll
                else -> 0f
            }
            val w = 3.dp.toPx()
            val h = (size.height * size.height / contentHeight - over).coerceAtLeast(w * 3f)
            val y = (scroll.coerceIn(0f, maxScroll) / maxScroll) * (size.height - h)
            val x = size.width + panelPadding / 2f - w / 2f
            drawG2Capsule(path, Offset(x, y), Size(w, h), color, alpha = 0.35f * a)
        },
    )
}
