// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.utils.glFilter

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w320dp-h480dp-mdpi")
class GlContentEffectTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun switchingBetweenDisplacementAndNativeBlurDoesNotFilterTheInputTwice() {
        lateinit var host: View
        lateinit var input: GraphicsLayer
        var at = Offset.Zero
        var width by mutableStateOf(24.dp)
        var mounted by mutableStateOf(true)

        // 用纯色返回值单独验证 Compose 的图层顺序。着色器编译和采样由设备测试覆盖。
        fun solid(color: Color) = glFilter { layer, _ ->
            input = layer
            assertNull(layer.renderEffect)
            Bitmap.createBitmap(layer.size.width, layer.size.height, Bitmap.Config.ARGB_8888).apply {
                eraseColor(color.toArgb())
            }
        }

        val blue = solid(Color.Blue)
        val green = solid(Color.Green)
        var effect by mutableStateOf<RenderEffect?>(blue)
        rule.setContent {
            host = LocalView.current
            if (mounted) {
                Box(
                    Modifier
                        .size(width, 16.dp)
                        .onGloballyPositioned { at = it.positionInRoot() }
                        .glContentEffect { effect }
                        .background(Color.Red),
                )
            }
        }

        fun sample(): Int = rule.runOnIdle {
            val output = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            host.draw(Canvas(output))
            output.getPixel(at.x.roundToInt() + 4, at.y.roundToInt() + 4)
        }

        assertEquals(Color.Blue.toArgb(), sample())
        val original = input
        assertEquals(IntSize(24, 16), input.size)
        val native = layerBlurEffect(2f, 2f, TileMode.Decal)
        effect = native
        sample()
        assertSame(native, original.renderEffect)
        effect = green
        assertEquals(Color.Green.toArgb(), sample())
        assertSame(original, input)
        width = 40.dp
        assertEquals(Color.Green.toArgb(), sample())
        assertEquals(IntSize(40, 16), input.size)
        effect = glFilter { _, _ -> null }
        assertEquals(Color.Red.toArgb(), sample())
        assertNull(input.renderEffect)
        effect = null
        assertEquals(Color.Red.toArgb(), sample())
        assertTrue(original.isReleased)
        effect = blue
        assertEquals(Color.Blue.toArgb(), sample())
        assertNotSame(original, input)
        mounted = false
        rule.runOnIdle { assertTrue(input.isReleased) }
    }
}
