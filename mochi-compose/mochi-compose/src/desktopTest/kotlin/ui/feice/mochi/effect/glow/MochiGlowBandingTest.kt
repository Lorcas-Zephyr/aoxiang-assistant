// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glow

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.use
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import org.junit.Assert.assertTrue
import org.junit.Test

/** 按压高光只跨十几级亮度，相邻两级之间要交错过渡，不能是一圈圈台阶。 */
@OptIn(ExperimentalComposeUiApi::class)
class MochiGlowBandingTest {
    @Test
    fun levelsBlendIntoEachOther() {
        val row = renderRow()
        val slope = row.slice(60..200)
        val changes = slope.zipWithNext().count { (a, b) -> a != b }
        assertTrue("同一级亮度连成了整片，只变化了 $changes 次", changes > 40)
        assertTrue("抖动不能超过一级", slope.zipWithNext().all { (a, b) -> abs(a - b) <= 1 })
    }

    @Test
    fun averageBrightnessFollowsTheCurve() {
        val row = renderRow()
        for (x in 20..240 step 20) {
            val average = row.slice(x - 10..x + 10).average() - Base
            val r = x / Radius
            val expected = 0.85 * exp(-r * r * r * 1.6) * Alpha * GlowPlusWeight * 255
            assertTrue("距离 $x 处亮度 $average，应为 $expected", abs(average - expected) < 0.6)
        }
    }

    /** 从光心向右一行的亮度。 */
    private fun renderRow(): List<Int> = ImageComposeScene(width = 300, height = 60, density = Density(1f)) {
        Box(
            Modifier.fillMaxSize().background(Color(Base, Base, Base)).drawBehind {
                drawGlowBody(Outline.Rectangle(Rect(Offset.Zero, size)), Color.White, Alpha, Offset(0f, 30f), Radius)
            },
        )
    }.use { scene ->
        val image = scene.render()
        val pixels = image.toComposeImageBitmap().toPixelMap()
        image.close()
        List(300) { (pixels[it, 30].red * 255f).roundToInt() }
    }

    private companion object {
        const val Base = 48
        const val Alpha = 0.22f
        const val Radius = 160f
    }
}
