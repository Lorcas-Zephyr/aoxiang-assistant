// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiIntensitySlider
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.MochiGlassGroup
import ui.feice.mochi.effect.glass.MochiGlassSurface
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.mochiGlassItem
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.glass.rememberMochiGlassGroupState
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle

/** 在同一张截图上比对玻璃内外的色带中心。只由 debug Activity 的 tracking 参数进入。 */
@Composable
internal fun GlassTracking() {
    val source = rememberMochiBackdrop()
    val group = rememberMochiGlassGroupState()
    val left = remember(group) { group.item() }
    val right = remember(group) { group.item() }
    var position by remember { mutableFloatStateOf(0.5f) }
    var intensity by remember { mutableFloatStateOf(0.92f) }
    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            detectDragGestures { change, _ ->
                position = (change.position.x / size.width).coerceIn(0.15f, 0.85f)
            }
        },
    ) {
        Canvas(Modifier.fillMaxSize().mochiBackdropSource(source)) {
            drawRect(Color(0xFF1645AE))
            drawRect(
                Color(0xFFFF642D),
                topLeft = Offset(size.width * (position - 0.065f), 0f),
                size = Size(size.width * 0.13f, size.height),
            )
        }
        MochiGlassGroup(
            state = group,
            modifier = Modifier.fillMaxWidth().height(120.dp).align(Alignment.TopCenter).onSizeChanged {
                val w = it.height * 0.55f
                group.place(left, Offset(it.width * 0.5f - w * 0.52f, it.height * 0.65f), Size(w, w), snap = true)
                group.place(right, Offset(it.width * 0.5f + w * 0.52f, it.height * 0.65f), Size(w, w), snap = true)
            },
            backdrop = source,
        ) {
            Box(Modifier.mochiGlassItem(group, left), contentAlignment = Alignment.Center) { Text("A") }
            Box(Modifier.mochiGlassItem(group, right), contentAlignment = Alignment.Center) { Text("B") }
        }
        for (style in listOf(MochiGlassStyle.Regular, MochiGlassStyle.Thick, MochiGlassStyle.Frosted)) {
            val y = when (style) {
                MochiGlassStyle.Regular -> 0f
                MochiGlassStyle.Thick -> -0.42f
                MochiGlassStyle.Frosted -> 0.42f
            }
            MochiGlassSurface(
                modifier = Modifier.align(androidx.compose.ui.BiasAlignment(0f, y)).fillMaxWidth(0.9f).height(100.dp),
                material = MochiGlass(style = style, adaptive = false),
                backdrop = source,
                cornerRadius = 30.dp,
            ) {}
        }
        MochiIntensitySlider(
            intensity,
            { intensity = it },
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 32.dp, vertical = 88.dp),
        )
    }
}
