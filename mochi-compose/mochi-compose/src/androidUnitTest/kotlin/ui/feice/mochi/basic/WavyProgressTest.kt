// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class WavyProgressTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun determinateAndIndeterminateSemanticsReportExpectedRanges() {
        var barDeterminate by mutableStateOf(true)
        var barValue by mutableFloatStateOf(0.45f)
        var ringDeterminate by mutableStateOf(false)
        var ringValue by mutableFloatStateOf(0f)

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Column {
                    MochiWavyProgressBar(
                        progress = if (barDeterminate) barValue else null,
                        modifier = Modifier.width(240.dp).testTag("wavy-bar"),
                    )
                    MochiWavyProgressRing(
                        progress = if (ringDeterminate) ringValue else null,
                        modifier = Modifier.testTag("wavy-ring"),
                    ) {
                        Text("45%")
                    }
                }
            }
        }
        rule.waitForIdle()

        val barDetInfo = rule.onNodeWithTag("wavy-bar").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        val ringIndetInfo = rule.onNodeWithTag("wavy-ring").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(0.45f, barDetInfo.current, 0.001f)
        assertEquals(0f..1f, barDetInfo.range)
        assertEquals(ProgressBarRangeInfo.Indeterminate, ringIndetInfo)

        rule.runOnIdle {
            barDeterminate = false
            ringDeterminate = true
            ringValue = 1.4f
        }
        rule.waitForIdle()

        val barIndetInfo = rule.onNodeWithTag("wavy-bar").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        val ringClampedInfo = rule.onNodeWithTag("wavy-ring").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(ProgressBarRangeInfo.Indeterminate, barIndetInfo)
        assertEquals(1f, ringClampedInfo.current, 0.001f)

        rule.runOnIdle {
            ringValue = Float.NaN
        }
        rule.waitForIdle()
        val nanInfo = rule.onNodeWithTag("wavy-ring").fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo]
        assertEquals(0f, nanInfo.current, 0.001f)
    }

    @Test
    fun waveFactorAndEnvelopeAnchorEndpointsAndFlattenOnPauseCompletionAndReduceMotion() {
        assertEquals(1f, resolveTargetWaveFactor(active = true, reduceMotion = false, progress = 0.5f), 0.0001f)
        assertEquals(1f, resolveTargetWaveFactor(active = true, reduceMotion = false, progress = null), 0.0001f)
        assertEquals(0f, resolveTargetWaveFactor(active = false, reduceMotion = false, progress = 0.5f), 0.0001f)
        assertEquals(0f, resolveTargetWaveFactor(active = true, reduceMotion = false, progress = 1f), 0.0001f)
        assertEquals(0f, resolveTargetWaveFactor(active = true, reduceMotion = true, progress = 0.5f), 0.0001f)

        assertEquals(0f, wavyEndpointEnvelope(s = 0f, activeLen = 120f, taperLen = 16f), 0.0001f)
        assertEquals(0f, wavyEndpointEnvelope(s = 120f, activeLen = 120f, taperLen = 16f), 0.0001f)
        assertEquals(1f, wavyEndpointEnvelope(s = 60f, activeLen = 120f, taperLen = 16f), 0.0001f)

        val wavyPath = Path()
        buildLinearWavyPath(
            outPath = wavyPath,
            startX = 10f,
            endX = 190f,
            centerY = 20f,
            totalWidth = 200f,
            amplitudePx = 8f,
            wavelengthPx = 32f,
            strokePx = 4f,
            phaseRad = 0.7f,
            rtl = false,
        )
        val wavyBounds = wavyPath.getBounds()
        assertTrue("活跃波浪路径纵向跨度应明显大于 0: $wavyBounds", wavyBounds.height > 10f)

        val flatPath = Path()
        buildLinearWavyPath(
            outPath = flatPath,
            startX = 10f,
            endX = 190f,
            centerY = 20f,
            totalWidth = 200f,
            amplitudePx = 0f,
            wavelengthPx = 32f,
            strokePx = 4f,
            phaseRad = 0.7f,
            rtl = false,
        )
        assertEquals(0f, flatPath.getBounds().height, 0.01f)

        val ringPath = Path()
        buildCircularWavyPath(
            outPath = ringPath,
            centerX = 50f,
            centerY = 50f,
            baseRadius = 32f,
            startAngleRad = (-PI / 2.0).toFloat(),
            sweepAngleRad = PI.toFloat(),
            amplitudePx = 4f,
            waves = 8,
            phaseRad = 0.5f,
        )
        assertTrue(ringPath.getBounds().width > 20f && ringPath.getBounds().height > 50f)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun wavyBarRenderedPixelsFlattenOnPauseFullProgressAndReduceMotion() {
        lateinit var hostView: View
        var capturePos = Offset.Zero
        var captureSize = IntSize.Zero
        var active by mutableStateOf(true)
        var progress by mutableFloatStateOf(0.65f)
        var reduceMotion by mutableStateOf(false)

        rule.mainClock.autoAdvance = false
        rule.setContent {
            hostView = LocalView.current
            CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        modifier = Modifier
                            .background(Color.White)
                            .onGloballyPositioned {
                                capturePos = it.positionInRoot()
                                captureSize = it.size
                            },
                    ) {
                        MochiWavyProgressBar(
                            progress = progress,
                            modifier = Modifier.width(240.dp),
                            active = active,
                            color = Color(0f, 0f, 1f, 1f),
                            trackColor = Color.Transparent,
                            strokeWidth = 3.dp,
                            amplitude = 6.dp,
                            wavelength = 24.dp,
                        )
                    }
                }
            }
        }

        repeat(4) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        val activeSpread = measureBlueVerticalSpan(captureViewPixels(hostView, capturePos, captureSize))

        // 1. active = false 暂停后经由 Settle 弹簧平滑拉直
        rule.runOnIdle { active = false }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        val pausedSpread = measureBlueVerticalSpan(captureViewPixels(hostView, capturePos, captureSize))
        assertTrue(
            "active=true 纵向像素跨度 ($activeSpread) 应明显大于暂停拉直后跨度 ($pausedSpread)",
            activeSpread >= pausedSpread + 8,
        )

        // 2. 恢复运行后再推进至 progress = 1f，波幅同样平滑拉直
        rule.runOnIdle { active = true }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        rule.runOnIdle { progress = 1f }
        repeat(35) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        val completedSpread = measureBlueVerticalSpan(captureViewPixels(hostView, capturePos, captureSize))
        assertTrue("100% 完成态纵向像素跨度应拉直为单线宽 ($completedSpread vs $activeSpread)", completedSpread <= pausedSpread + 2)

        // 3. LocalMochiReduceMotion = true 在活跃半程进度下立即拉直
        rule.runOnIdle {
            progress = 0.65f
            reduceMotion = true
        }
        rule.mainClock.advanceTimeBy(16L)
        rule.waitForIdle()
        val reducedSpread = measureBlueVerticalSpan(captureViewPixels(hostView, capturePos, captureSize))
        assertTrue("开启减弱动态效果时应立即平展为直线 ($reducedSpread)", reducedSpread <= pausedSpread + 2)
    }

    @Test
    fun zeroAndTinySizesRenderCleanlyInLtrAndRtlWithoutCrashing() {
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Column {
                        MochiWavyProgressBar(progress = 0.5f, modifier = Modifier.size(0.dp).testTag("zero-bar"))
                        MochiWavyProgressBar(progress = null, modifier = Modifier.size(2.dp, 1.dp))
                        MochiWavyProgressBar(progress = 0f, strokeWidth = 0.dp, amplitude = 0.dp, wavelength = 0.dp, gap = 0.dp)
                        MochiWavyProgressRing(progress = 0.5f, size = 0.dp, modifier = Modifier.testTag("zero-ring"))
                        MochiWavyProgressRing(progress = null, size = 3.dp, strokeWidth = 4.dp, waves = 0)
                    }
                }
            }
        }
        rule.waitForIdle()

        val zeroBarBounds = rule.onNodeWithTag("zero-bar").fetchSemanticsNode().boundsInRoot
        val zeroRingBounds = rule.onNodeWithTag("zero-ring").fetchSemanticsNode().boundsInRoot
        assertEquals(0f, zeroBarBounds.width, 0.01f)
        assertEquals(0f, zeroRingBounds.width, 0.01f)
    }

    private fun captureViewPixels(hostView: View, pos: Offset, size: IntSize): PixelMap {
        var map: PixelMap? = null
        rule.runOnIdle {
            val w = max(hostView.width, (pos.x + size.width).roundToInt()).coerceAtLeast(1)
            val h = max(hostView.height, (pos.y + size.height).roundToInt()).coerceAtLeast(1)
            val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(full)
            canvas.drawColor(android.graphics.Color.WHITE)
            hostView.draw(canvas)
            val left = pos.x.roundToInt().coerceIn(0, w - 1)
            val top = pos.y.roundToInt().coerceIn(0, h - 1)
            val cropW = size.width.coerceIn(1, w - left)
            val cropH = size.height.coerceIn(1, h - top)
            val cropped = Bitmap.createBitmap(full, left, top, cropW, cropH)
            map = cropped.asImageBitmap().toPixelMap()
        }
        return checkNotNull(map)
    }

    private fun measureBlueVerticalSpan(pixels: PixelMap): Int {
        var minY = Int.MAX_VALUE
        var maxY = Int.MIN_VALUE
        for (y in 0 until pixels.height) {
            for (x in 0 until pixels.width) {
                val c = pixels[x, y]
                if (c.blue > 0.7f && c.red < 0.35f) {
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        assertTrue("应绘制至少一行蓝色进度像素", maxY >= minY)
        return maxY - minY + 1
    }
}
