// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import ui.feice.mochi.effect.glass.engine.GlassBody
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme

/**
 * 胶囊形的玻璃背景，宽高相等时是圆形，适合浮在图片或地图上的小块信息。
 * 只有外观，不处理点击。需要点击时用 [ui.feice.mochi.basic.MochiIconButton]，其他形状用 [MochiGlassSurface]。
 *
 * @param backdrop 玻璃背后的内容。传 `null` 时使用纯色。
 * @param material 玻璃材质。
 * @param contentAlignment 内容在胶囊里的位置。
 * @param content 玻璃上的内容。
 */
@Composable
public fun MochiGlassCapsule(
    backdrop: MochiBackdrop?,
    modifier: Modifier = Modifier,
    material: MochiGlass? = MochiTheme.materials.bar,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = material.resolved()
    if (glass == null || backdrop == null) {
        Box(
            modifier.background(
                glass?.fallbackColor(MochiTheme.colorScheme.isDark) ?: MochiTheme.colorScheme.surfaceContainer,
                MochiCapsule,
            ),
            contentAlignment,
            content = content,
        )
        return
    }
    GlassBody(backdrop.layer, glass, modifier, faceBackdrop = backdrop.face) {
        Box(Modifier.matchParentSize(), contentAlignment, content = content)
    }
}
