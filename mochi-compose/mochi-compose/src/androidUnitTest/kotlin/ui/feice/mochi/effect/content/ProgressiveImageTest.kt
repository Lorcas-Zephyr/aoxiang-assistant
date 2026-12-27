// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w320dp-h480dp-mdpi")
class ProgressiveImageTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun replacingAnOpaqueImageDoesNotShowTheNextBitmapAtFullOpacityForOneFrame() {
        fun solid(color: Color) = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888).apply {
            eraseColor(color.toArgb())
        }.asImageBitmap()

        val red = solid(Color.Red)
        val blue = solid(Color.Blue)
        var source by mutableStateOf(Triple<ImageBitmap?, ImageBitmap, Boolean>(red, red, false))
        var applied: Triple<ImageBitmap?, ImageBitmap, Boolean>? = null
        lateinit var host: View
        var at = Offset.Zero
        rule.mainClock.autoAdvance = false
        rule.setContent {
            host = LocalView.current
            val inputs = source
            val (image, thumb, reduce) = inputs
            SideEffect { applied = inputs }
            CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
                MochiProgressiveImage(
                    image = image,
                    thumbnail = thumb,
                    placeholderColor = Color.White,
                    maxBlur = 0.dp,
                    modifier = Modifier.size(64.dp).onGloballyPositioned { at = it.positionInRoot() },
                )
            }
        }

        fun replace(image: ImageBitmap?, thumb: ImageBitmap, reduce: Boolean = false) {
            val expected = Triple(image, thumb, reduce)
            rule.runOnIdle {
                source = expected
                Snapshot.sendApplyNotifications()
            }
            // 首次提交新参数后立即取样，不等动画结束。
            rule.mainClock.advanceTimeUntil(1_000) { applied == expected }
        }

        fun sample(): Int = rule.runOnIdle {
            val output = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            try {
                host.draw(Canvas(output))
                output.getPixel(at.x.roundToInt() + 32, at.y.roundToInt() + 32)
            } finally {
                output.recycle()
            }
        }

        rule.mainClock.advanceTimeBy(64)
        assertEquals(Color.Red.toArgb(), sample())
        replace(blue, blue)
        assertEquals(Color.Red.toArgb(), sample())
        rule.mainClock.advanceTimeBy(64)
        replace(red, red)
        rule.mainClock.advanceTimeBy(600)
        assertEquals(Color.Red.toArgb(), sample())
        replace(null, blue)
        assertEquals(Color.Red.toArgb(), sample())
        rule.mainClock.advanceTimeBy(600)
        assertEquals(Color.Blue.toArgb(), sample())
        replace(red, blue, reduce = true)
        assertEquals(Color.Red.toArgb(), sample())
    }
}
