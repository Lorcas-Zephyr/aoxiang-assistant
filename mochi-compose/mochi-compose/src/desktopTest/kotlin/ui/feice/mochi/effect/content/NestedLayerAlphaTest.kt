// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class NestedLayerAlphaTest {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun blurAlphaFadesNestedRecordingsAllTheWayToZero() {
        val opacity = mutableFloatStateOf(1f)
        val scene = ImageComposeScene(width = 48, height = 48, layoutDirection = LayoutDirection.Ltr) {
            val inner = rememberGraphicsLayer()
            Canvas(Modifier.fillMaxSize().graphicsLayer { mochiBlurAlpha(opacity.floatValue, 10.dp) }) {
                inner.record { drawRect(Color.Red) }
                drawLayer(inner)
            }
        }
        try {
            for (a in listOf(1f, 0.5f, 0f, 0.25f, 1f)) {
                opacity.floatValue = a
                Snapshot.sendApplyNotifications()
                scene.render().use { image ->
                    assertEquals(a, image.toComposeImageBitmap().toPixelMap()[24, 24].alpha, 0.01f)
                }
            }
        } finally {
            scene.close()
        }
    }
}
