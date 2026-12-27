// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class GuideHostTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun unplacedOldAnchorDoesNotRemoveReplacement() {
        val anchors = GuideAnchors()
        val old = Any()
        val new = Any()
        val replacement = Rect(30f, 40f, 80f, 90f)
        anchors.place("photo", old, Rect(10f, 20f, 60f, 70f))
        anchors.place("photo", new, replacement)
        anchors.remove("photo", old)
        assertEquals(replacement, anchors.bounds("photo"))
        anchors.place("photo", new, Rect.Zero)
        assertNull(anchors.bounds("photo"))
    }

    @Test
    fun waitsForTargetAndRoutesTouchesToTheRealControlOrDismissal() {
        var step by mutableStateOf<MochiGuideStep?>(null)
        var targetVisible by mutableStateOf(false)
        var outsideClicks = 0
        var targetClicks = 0
        var cancellations = 0
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    MochiGuideHost(
                        step,
                        onDismiss = {
                            cancellations++
                            step = null
                        },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Box(
                            Modifier.align(Alignment.Center).size(48.dp).testTag("outside")
                                .clickable { outsideClicks++ },
                        )
                        if (targetVisible) {
                            Box(
                                Modifier.align(Alignment.BottomEnd).size(80.dp).testTag("favorite")
                                    .mochiGuideAnchor("favorite")
                                    .clickable {
                                        targetClicks++
                                        step = MochiGuideStep("next", "下一张")
                                    },
                            )
                        }
                        Box(
                            Modifier.align(Alignment.TopStart).size(80.dp).testTag("next")
                                .mochiGuideAnchor("next")
                                .clickable { targetClicks++ },
                        )
                    }
                }
            }
        }
        rule.onNodeWithText("收藏").assertDoesNotExist()
        rule.runOnIdle { step = MochiGuideStep("favorite", "收藏") }
        rule.onNodeWithText("收藏").assertDoesNotExist()
        val outside = rule.onNodeWithTag("outside")
        outside.performTouchInput { click() }
        rule.runOnIdle {
            assertEquals(1, outsideClicks)
            assertEquals(0, cancellations)
            targetVisible = true
        }
        val first = rule.onNodeWithText("收藏").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val target = rule.onNodeWithTag("favorite")
        assertTrue(first.bottom < target.fetchSemanticsNode().boundsInRoot.top)
        target.performTouchInput { click() }
        val second = rule.onNodeWithText("下一张").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        assertTrue(second.top > rule.onNodeWithTag("next").fetchSemanticsNode().boundsInRoot.bottom)
        outside.performTouchInput { click() }
        rule.onNodeWithText("下一张").assertDoesNotExist()
        rule.runOnIdle {
            assertEquals(1, targetClicks)
            assertEquals(1, outsideClicks)
            assertEquals(1, cancellations)
            assertNull(step)
        }
    }

    @Test
    fun equalKeysResolveLocallyAndAReusedNodeDoesNotKeepItsOldKey() {
        var key by mutableStateOf("photo")
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    Row(Modifier.fillMaxSize()) {
                        MochiGuideHost(MochiGuideStep("photo", "左边"), {}, Modifier.weight(1f).fillMaxSize()) {
                            Box(Modifier.align(Alignment.Center).size(48.dp).mochiGuideAnchor(key))
                        }
                        MochiGuideHost(MochiGuideStep("photo", "右边"), {}, Modifier.weight(1f).fillMaxSize()) {
                            Box(Modifier.align(Alignment.Center).size(48.dp).mochiGuideAnchor("photo"))
                        }
                    }
                }
            }
        }
        rule.onNodeWithText("左边").assertIsDisplayed()
        rule.onNodeWithText("右边").assertIsDisplayed()
        rule.runOnIdle { key = "recycled" }
        rule.onNodeWithText("左边").assertDoesNotExist()
        rule.onNodeWithText("右边").assertIsDisplayed()
        rule.runOnIdle { key = "photo" }
        rule.onNodeWithText("左边").assertIsDisplayed()
    }
}
