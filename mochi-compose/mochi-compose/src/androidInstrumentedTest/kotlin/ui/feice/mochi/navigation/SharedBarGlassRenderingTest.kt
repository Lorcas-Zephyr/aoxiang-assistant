// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBarBackdrop
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/** Exercises the real AGSL glass draw path, including shared-bar suppression during navigation. */
@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 33)
class SharedBarGlassRenderingTest {
    @get:Rule val rule = createComposeRule()
    private lateinit var navigator: MochiNavigator

    @Test
    fun darkBackButtonKeepsGlassAfterPushScrollAndReentry() = verifyBackButton(dark = true)

    @Test
    fun lightBackButtonKeepsGlassAfterPushScrollAndReentry() = verifyBackButton(dark = false)

    private fun verifyBackButton(dark: Boolean) {
        rule.setContent {
            MochiTheme(
                colors = if (dark) darkColorScheme() else lightColorScheme(),
                materials = mochiGlassMaterials(),
            ) {
                ProvideMochiOverscroll {
                    navigator = rememberMochiNavigator("home")
                    MochiNavHost(navigator, Modifier.fillMaxSize().testTag("host")) { route ->
                        if (route == "detail") {
                            MochiLazyCompactTitleScaffold(
                                title = "Detail",
                                navigationIcon = { MochiBackButton(Modifier.testTag("back")) },
                            ) {
                                items(12) { section ->
                                    MochiListSection(header = "Section $section") {
                                        repeat(4) { row -> MochiListRow(title = "Row $section/$row") }
                                    }
                                }
                            }
                        } else {
                            Home()
                        }
                    }
                }
            }
        }

        navigateTo("detail") { rule.onNodeWithTag("open").performClick() }
        assertGlassBody("pushed, dark=$dark")
        rule.onNode(hasScrollToIndexAction()).performScrollToIndex(6)
        rule.onNodeWithText("Section 6").assertIsDisplayed()
        rule.waitForIdle()
        assertGlassBody("scrolled, dark=$dark")

        navigateTo("home") { rule.onNodeWithTag("back").performClick() }
        rule.onNodeWithTag("open").assertIsDisplayed()
        rule.onNodeWithTag("back").assertDoesNotExist()
        navigateTo("detail") { rule.onNodeWithTag("open").performClick() }
        assertGlassBody("reentered, dark=$dark")
        navigateTo("home") { rule.onNodeWithTag("back").performClick() }
        rule.onNodeWithTag("open").assertIsDisplayed()
    }

    @Composable
    private fun Home() {
        val background = MochiDefaults.groupedBackground()
        val backdrop = rememberMochiBarBackdrop(background)
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop).background(background))
            MochiTitleBar(
                title = "Home",
                backdrop = backdrop,
                backgroundProgress = { 0f },
                navigationIcon = {
                    MochiBarIconButton(
                        onClick = { navigator.push("detail") },
                        modifier = Modifier.testTag("open"),
                        navId = "detail-entry",
                        contentKey = "detail-entry-icon",
                    ) {
                        Text("D", color = MochiTheme.colorScheme.onSurface)
                    }
                },
            )
        }
    }

    private fun navigateTo(route: String, action: () -> Unit) {
        // Auto-advancing directly to idle can skip Android draws while the shared bar suppresses
        // its page-local glass. Render each intermediate frame to exercise that handoff.
        rule.mainClock.autoAdvance = false
        try {
            action()
            rule.waitUntil(timeoutMillis = 10_000) {
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
                rule.runOnIdle { navigator.current == route && !navigator.isTransitioning }
            }
            rule.waitForIdle()
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }

    private fun assertGlassBody(stage: String) {
        val root = rule.onNodeWithTag("host")
        val origin = root.fetchSemanticsNode().boundsInRoot.topLeft
        val button = rule.onNodeWithTag("back").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.translate(-origin)
        assertTrue("Back button must have measurable bounds", button.width > 0f && button.height > 0f)
        val pixels = root.captureToImage().toPixelMap()

        // Sample inside the 44 dp circle but outside the central 22 dp chevron slot: a visible
        // glyph alone must not pass. Compare at equal heights to cancel the bar's vertical fade.
        val samples = listOf(0.22f to 0.50f, 0.78f to 0.50f, 0.50f to 0.20f, 0.50f to 0.80f)
        val differences = samples.map { (x, y) ->
            val inside = patchMedian(pixels, button, x, y)
            val outside = patchMedian(pixels, button, 1.30f, y)
            maxOf(abs(inside.red - outside.red), abs(inside.green - outside.green), abs(inside.blue - outside.blue))
        }
        assertTrue(
            "$stage: glass body disappeared; RGB differences=${differences.map { (it * 255).roundToInt() }}",
            differences.count { it > 2f / 255f } >= 3,
        )
    }

    private fun patchMedian(pixels: PixelMap, button: Rect, xFraction: Float, yFraction: Float): Color {
        val radius = (button.width * 0.035f).roundToInt().coerceAtLeast(1)
        val x = (button.left + button.width * xFraction).roundToInt()
        val y = (button.top + button.height * yFraction).roundToInt()
        assertTrue(
            "Sample must be inside the capture",
            x - radius >= 0 && y - radius >= 0 && x + radius < pixels.width && y + radius < pixels.height,
        )
        val colors = (y - radius..y + radius).flatMap { row ->
            (x - radius..x + radius).map { column -> pixels[column, row] }
        }
        fun median(channel: (Color) -> Float): Float = colors.map(channel).sorted()[colors.size / 2]
        return Color(median { it.red }, median { it.green }, median { it.blue })
    }
}
