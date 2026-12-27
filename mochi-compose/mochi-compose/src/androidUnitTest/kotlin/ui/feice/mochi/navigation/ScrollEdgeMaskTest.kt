// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.effect.mask.MochiFadeEdges
import ui.feice.mochi.effect.mask.mochiProgressiveBlur
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlur
import ui.feice.mochi.renderHardwareBitmap
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ScrollEdgeMaskTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun presetsKeepTheirFillSoftnessAndBlur() {
        val gradientBlur = MochiScrollEdge.of(MochiTopBarStyle.GradientBlur)
        val frosted = MochiScrollEdge.of(MochiTopBarStyle.Frosted)

        assertEquals(MochiTopBarStyle.GradientBlur, gradientBlur.style)
        assertEquals(0.86f, gradientBlur.fill, 1e-4f)
        assertEquals(0.82f, gradientBlur.fillDark, 1e-4f)
        assertEquals(8.dp, gradientBlur.blur)
        assertEquals(28.dp, gradientBlur.softness)
        assertEquals(1.dp, gradientBlur.inset)
        assertEquals(24.dp, gradientBlur.extent)
        assertEquals(28.dp, gradientBlur.softnessBottom)
        assertEquals((-1).dp, gradientBlur.insetBottom)

        assertEquals(0.68f, frosted.fill, 1e-4f)
        assertEquals(0.64f, frosted.fillDark, 1e-4f)
    }

    @Test
    fun translucentFadeDecaysLinearlyAcrossBarAndExtentWithoutFlatTop() {
        val barHeight = 160.dp
        val fadeExtent = 40.dp
        val canvasHeight = 220.dp
        val pixels = captureMaskPixels(
            scrollEdge = MochiScrollEdge(
                fill = 1f,
                fillDark = 1f,
                style = MochiTopBarStyle.TranslucentFade,
                extent = fadeExtent,
            ),
            barHeight = barHeight,
            fadeExtent = fadeExtent,
            canvasHeight = canvasHeight,
        )

        val barHPx = with(rule.density) { barHeight.roundToPx() }
        val totalHPx = barHPx + with(rule.density) { fadeExtent.roundToPx() }
        val midX = pixels.width / 2

        val fractions = floatArrayOf(0.10f, 0.40f, 0.70f, 0.90f)
        val samples = FloatArray(fractions.size)
        for (i in fractions.indices) {
            val frac = fractions[i]
            val yPx = (totalHPx * frac).roundToInt()
            if (frac < 0.80f) {
                assertTrue("Sample at ${frac * 100}% ($yPx px) must be inside bar [0, $barHPx)", yPx < barHPx)
            } else {
                assertTrue("Sample at ${frac * 100}% ($yPx px) must be inside extent ($barHPx, $totalHPx)", yPx in (barHPx + 1)..<totalHPx)
            }
            val luma = pixels[midX, yPx].red
            samples[i] = luma
            val expected = 1f - frac
            assertEquals("Linear decay mismatch at y=${frac * 100}%", expected, luma, 0.03f)
        }

        assertTrue("Expected strictly decreasing luma (10% > 40%)", samples[0] > samples[1])
        assertTrue("Expected strictly decreasing luma (40% > 70%)", samples[1] > samples[2])
        assertTrue("Expected strictly decreasing luma (70% > 90%)", samples[2] > samples[3])
        assertTrue("Bar interior must not have a flat-top constant plateau (10% vs 40%)", samples[0] - samples[1] > 0.24f)
        assertTrue("Bar interior must not have a flat-top constant plateau (40% vs 70%)", samples[1] - samples[2] > 0.24f)

        val outsideY = (totalHPx + 10).coerceAtMost(pixels.height - 1)
        assertEquals(0f, pixels[midX, outsideY].red, 0.01f)
    }

    @Test
    fun translucentFadeDefaultPresetScalesLinearDecayByFill() {
        val preset = MochiScrollEdge.of(MochiTopBarStyle.TranslucentFade)
        val barHeight = 80.dp
        val canvasHeight = 120.dp
        val pixels = captureMaskPixels(
            scrollEdge = preset,
            barHeight = barHeight,
            fadeExtent = preset.extent,
            canvasHeight = canvasHeight,
        )

        val barHPx = with(rule.density) { barHeight.roundToPx() }
        val totalHPx = barHPx + with(rule.density) { preset.extent.roundToPx() }
        val midX = pixels.width / 2

        val fractions = floatArrayOf(0.10f, 0.40f, 0.70f, 0.90f)
        var prev = Float.POSITIVE_INFINITY
        for (frac in fractions) {
            val yPx = (totalHPx * frac).roundToInt()
            val normalizedLuma = pixels[midX, yPx].red / preset.fill
            assertTrue("Expected strictly monotonic decay at y=${frac * 100}%", normalizedLuma < prev)
            assertEquals("Normalized linear decay mismatch at y=${frac * 100}%", 1f - frac, normalizedLuma, 0.03f)
            prev = normalizedLuma
        }
    }

    @Test
    fun solidFadeKeepsOpaqueFlatTopInsideBarAndDecaysOnlyInExtent() {
        val barHeight = 160.dp
        val fadeExtent = 40.dp
        val canvasHeight = 220.dp
        val pixels = captureMaskPixels(
            scrollEdge = MochiScrollEdge(
                style = MochiTopBarStyle.SolidFade,
                extent = fadeExtent,
            ),
            barHeight = barHeight,
            fadeExtent = fadeExtent,
            canvasHeight = canvasHeight,
        )

        val barHPx = with(rule.density) { barHeight.roundToPx() }
        val totalHPx = barHPx + with(rule.density) { fadeExtent.roundToPx() }
        val midX = pixels.width / 2

        for (frac in floatArrayOf(0.10f, 0.40f, 0.70f)) {
            val yPx = (totalHPx * frac).roundToInt()
            assertTrue(yPx < barHPx)
            assertEquals("SolidFade must stay at constant 1.0 inside bar at y=${frac * 100}%", 1f, pixels[midX, yPx].red, 0.01f)
        }

        val y90 = (totalHPx * 0.90f).roundToInt()
        assertTrue(y90 in (barHPx + 1)..<totalHPx)
        val luma90 = pixels[midX, y90].red
        assertTrue("SolidFade must decay inside extent at y=90% (got $luma90)", luma90 in 0.15f..0.85f)

        val outsideY = (totalHPx + 10).coerceAtMost(pixels.height - 1)
        assertEquals(0f, pixels[midX, outsideY].red, 0.01f)
    }

    @Test
    fun bottomTranslucentFadeDecaysLinearlyFromExtentToBarBottom() {
        val barHeight = 160.dp
        val fadeExtent = 40.dp
        val canvasHeight = 220.dp
        val pixels = captureMaskPixels(
            scrollEdge = MochiScrollEdge(
                fill = 1f,
                fillDark = 1f,
                style = MochiTopBarStyle.TranslucentFade,
                extent = fadeExtent,
            ),
            barHeight = barHeight,
            fadeExtent = fadeExtent,
            canvasHeight = canvasHeight,
            bottom = true,
        )

        val canvasHPx = with(rule.density) { canvasHeight.roundToPx() }
        val barHPx = with(rule.density) { barHeight.roundToPx() }
        val totalHPx = barHPx + with(rule.density) { fadeExtent.roundToPx() }
        val maskTopPx = canvasHPx - totalHPx
        val midX = pixels.width / 2

        assertEquals(0f, pixels[midX, (maskTopPx - 8).coerceAtLeast(0)].red, 0.01f)

        val fractions = floatArrayOf(0.10f, 0.40f, 0.70f, 0.90f)
        var prev = -1f
        for (frac in fractions) {
            val yPx = maskTopPx + (totalHPx * frac).roundToInt()
            val luma = pixels[midX, yPx].red
            assertTrue("Expected strictly increasing luma toward bottom edge at frac=$frac", luma > prev)
            assertEquals("Bottom linear fade mismatch at frac=$frac", frac, luma, 0.03f)
            prev = luma
        }
    }

    private fun captureMaskPixels(
        scrollEdge: MochiScrollEdge,
        barHeight: Dp,
        fadeExtent: Dp,
        canvasHeight: Dp,
        bottom: Boolean = false,
    ): PixelMap {
        val canvasWidth = 60.dp
        lateinit var hostView: View
        var boxOrigin = Offset.Zero
        var boxSize = IntSize.Zero
        rule.setContent {
            hostView = LocalView.current
            MochiTheme(
                colors = lightColorScheme(),
                systemBarAppearance = false,
                materials = MochiMaterials(scrollEdge = scrollEdge),
            ) {
                Box(
                    Modifier
                        .size(canvasWidth, canvasHeight)
                        .background(Color.Black)
                        .onGloballyPositioned { coords ->
                            boxOrigin = coords.positionInRoot()
                            boxSize = coords.size
                        },
                ) {
                    Box(
                        Modifier
                            .align(if (bottom) Alignment.BottomCenter else Alignment.TopCenter)
                            .fillMaxWidth()
                            .height(barHeight)
                            .mochiScrollEdgeFade(
                                color = Color.White,
                                bottom = bottom,
                                extent = fadeExtent,
                                alpha = { 1f },
                            ),
                    )
                }
            }
        }
        rule.waitForIdle()
        var pixels: PixelMap? = null
        rule.runOnIdle {
            assertTrue("Expected non-empty measured mask canvas box", boxSize.width > 0 && boxSize.height > 0)
            val originX = boxOrigin.x.roundToInt()
            val originY = boxOrigin.y.roundToInt()
            val bmpW = maxOf(hostView.width, originX + boxSize.width)
            val bmpH = maxOf(hostView.height, originY + boxSize.height)
            val fullBitmap = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(fullBitmap)
            canvas.drawColor(android.graphics.Color.BLACK)
            hostView.draw(canvas)
            val cropped = Bitmap.createBitmap(fullBitmap, originX, originY, boxSize.width, boxSize.height)
            pixels = cropped.asImageBitmap().toPixelMap()
        }
        return checkNotNull(pixels)
    }

    @Test
    @Config(sdk = [35], qualifiers = "xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun progressiveBlurModifierDrawsSharpHorizontalLineWithoutCombMosaic() {
        val horizontalPixels = captureSharpLineThroughEdgeBlur(horizontalLine = true, useGradientTopBar = false)
        val midX = horizontalPixels.width / 2
        val lineY = with(rule.density) { 28.dp.roundToPx() }
        val verticalProfile = FloatArray(36) { d -> horizontalPixels[midX, (lineY - d).coerceAtLeast(0)].red }
        assertMonotonicNonIncreasingWithoutCombPeaks("mochiProgressiveBlur horizontal 2px line", verticalProfile)
    }

    @Test
    @Config(sdk = [35], qualifiers = "xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun gradientBlurModifierDrawsSharpVerticalLineWithoutCombMosaicAndKeepsBelowClear() {
        val verticalPixels = captureSharpLineThroughEdgeBlur(horizontalLine = false, useGradientTopBar = true)
        val lineX = verticalPixels.width / 2
        val sampleY = with(rule.density) { 20.dp.roundToPx() }
        val horizontalProfile = FloatArray(36) { d -> verticalPixels[lineX + 1 + d, sampleY].red }
        assertMonotonicNonIncreasingWithoutCombPeaks("GradientBlur vertical 2px line", horizontalProfile)

        // Below GradientBlur reach, the 2px vertical line must remain completely crisp and unclipped.
        val clearY = verticalPixels.height - 6
        assertEquals(1f, verticalPixels[lineX, clearY].red, 0.02f)
        assertEquals(0f, verticalPixels[lineX + 4, clearY].red, 0.02f)
        // Inside GradientBlur with Liquid Glass OFF (MochiMaterials(scrollEdge = gradientEdge), no glass backdrop),
        // the peak of the 2px line MUST actually be blurred rather than unblurred 1.0f!
        assertTrue(
            "GradientBlur with Liquid Glass OFF must blur top bar content (got peak=${verticalPixels[lineX, sampleY].red})",
            verticalPixels[lineX, sampleY].red < 0.45f,
        )
    }

    private fun captureSharpLineThroughEdgeBlur(horizontalLine: Boolean, useGradientTopBar: Boolean): PixelMap {
        val boxW = 96.dp
        val boxH = 140.dp
        lateinit var hostView: View
        var boxOrigin = Offset.Zero
        var boxSize = IntSize.Zero
        val gradientEdge = MochiScrollEdge.of(MochiTopBarStyle.GradientBlur)
        rule.setContent {
            hostView = LocalView.current
            MochiTheme(
                colors = lightColorScheme(),
                systemBarAppearance = false,
                materials = MochiMaterials(scrollEdge = gradientEdge),
            ) {
                val blurMod = if (useGradientTopBar) {
                    Modifier.mochiScrollEdgeBlur(top = 56.dp, alpha = { 1f })
                } else {
                    Modifier.mochiProgressiveBlur(
                        edges = MochiFadeEdges(top = 64.dp),
                        blur = 8.dp,
                    )
                }
                Box(
                    Modifier
                        .size(boxW, boxH)
                        .background(Color.Black)
                        .onGloballyPositioned { coords ->
                            boxOrigin = coords.positionInRoot()
                            boxSize = coords.size
                        }
                        .then(blurMod),
                ) {
                    ComposeCanvas(Modifier.fillMaxSize()) {
                        if (horizontalLine) {
                            val y = 28.dp.toPx().roundToInt().toFloat()
                            drawRect(Color.White, topLeft = Offset(0f, y), size = Size(size.width, 2f))
                        } else {
                            val x = (size.width / 2f).roundToInt().toFloat()
                            drawRect(Color.White, topLeft = Offset(x, 0f), size = Size(2f, size.height))
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        var pixels: PixelMap? = null
        rule.runOnIdle {
            val originX = boxOrigin.x.roundToInt()
            val originY = boxOrigin.y.roundToInt()
            val bmpW = maxOf(hostView.width, originX + boxSize.width)
            val bmpH = maxOf(hostView.height, originY + boxSize.height)
            val fullBitmap = renderHardwareBitmap(bmpW, bmpH) { rc ->
                rc.drawColor(android.graphics.Color.BLACK)
                hostView.draw(rc)
            }
            val cropped = Bitmap.createBitmap(fullBitmap, originX, originY, boxSize.width, boxSize.height)
            pixels = cropped.asImageBitmap().toPixelMap()
        }
        return checkNotNull(pixels)
    }

    private fun assertMonotonicNonIncreasingWithoutCombPeaks(label: String, profile: FloatArray) {
        val quantizationTol = 0.008f // ~2/255 8-bit quantization tolerance
        for (d in 1 until profile.size) {
            assertTrue(
                "$label must decay monotonically without comb spikes at d=$d (prev=${profile[d - 1]}, cur=${profile[d]})",
                profile[d] <= profile[d - 1] + quantizationTol,
            )
        }
        // Specifically guard against 6..12px Dirac comb secondary peaks following a local valley
        var minSeen = profile[0]
        for (d in 1 until profile.size) {
            if (profile[d] < minSeen) minSeen = profile[d]
            assertTrue(
                "$label detected secondary comb peak at d=$d (val=${profile[d]} rose above valley=$minSeen)",
                profile[d] <= minSeen + quantizationTol,
            )
        }
    }
}
