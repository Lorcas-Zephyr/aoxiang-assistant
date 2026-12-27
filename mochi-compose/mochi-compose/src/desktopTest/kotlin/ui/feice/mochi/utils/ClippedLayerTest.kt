// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class ClippedLayerTest {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun clipTracksFirstRecordingAndBothResizes() {
        val frames = listOf(
            IntSize(12, 8) to Color.Red,
            IntSize(26, 20) to Color.Green,
            IntSize(9, 14) to Color.Blue,
        )
        val frame = mutableStateOf(frames.first())
        val scene = ImageComposeScene(width = 32, height = 32, layoutDirection = LayoutDirection.Ltr) {
            val layer = rememberGraphicsLayer()
            Canvas(Modifier.fillMaxSize()) {
                val (bounds, color) = frame.value
                val canvasSize = size
                layer.clip = true
                layer.recordClipped(this, layoutDirection, bounds) {
                    // 故意画满外层画布，才能检查缩小时是否还沿用旧的裁剪范围。
                    drawRect(color, size = canvasSize)
                }
                drawLayer(layer)
            }
        }
        try {
            for (current in frames) {
                frame.value = current
                Snapshot.sendApplyNotifications()
                val (bounds, color) = current
                scene.render().use { image ->
                    val pixels = image.toComposeImageBitmap().toPixelMap()
                    for (y in 0 until pixels.height) {
                        for (x in 0 until pixels.width) {
                            val expected = if (x < bounds.width && y < bounds.height) color else Color.Transparent
                            assertEquals("layer $bounds at ($x, $y)", expected, pixels[x, y])
                        }
                    }
                }
            }
        } finally {
            scene.close()
        }
    }
}
