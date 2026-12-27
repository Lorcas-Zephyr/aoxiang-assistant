// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MochiHistoryNavHostTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun outgoingCatalogCannotSupplyAReturnTargetDuringHistoryTransition() {
        lateinit var history: MochiNavigationHistory
        lateinit var catalogShown: () -> Boolean
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                history = rememberMochiNavigationHistory("catalog")
                MochiHistoryNavHost(history, Modifier.fillMaxSize()) { route ->
                    if (route == "catalog") catalogShown = LocalMochiTabPageShown.current
                    Text(route)
                }
            }
        }
        rule.runOnIdle {
            assertTrue(catalogShown())
            history.navigate("another")
            assertFalse(catalogShown())
            history.goBack()
            assertTrue(catalogShown())
        }
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun cardReturnUsesOnlyTheVisibleDestination() {
        lateinit var nav: MochiNavigator
        lateinit var history: MochiNavigationHistory
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                nav = rememberMochiNavigator("home")
                history = rememberMochiNavigationHistory("catalog")
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { layer ->
                        if (layer == "home") {
                            MochiHistoryNavHost(history, Modifier.fillMaxSize()) { route ->
                                if (route == "catalog") {
                                    Box(Modifier.size(112.dp).mochiNavSource("tile", 20.dp, Color.White))
                                } else {
                                    Text("another")
                                }
                            }
                        } else {
                            Text("detail")
                        }
                    }
                }
            }
        }
        for (samePage in listOf(true, false)) {
            rule.runOnIdle {
                assertTrue("Source must be placed on the current catalog", nav.source("tile")?.placed == true)
                nav.push("detail", from = "tile")
            }
            rule.waitForIdle()
            val detail = nav.entries.last()
            rule.runOnIdle {
                assertTrue("Opened detail needs a live source", detail.callerSnapshot?.targetBounds() != null)
            }
            rule.mainClock.autoAdvance = false
            rule.runOnIdle {
                if (!samePage) history.navigate("another")
                nav.pop()
            }
            repeat(6) {
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
            }
            rule.runOnIdle {
                if (samePage) {
                    assertTrue(
                        "source=${detail.callerSnapshot?.targetBounds()}, side=${detail.callerSideExit}, progress=${detail.progress.value}",
                        detail.callerReturnStarted,
                    )
                    assertTrue(detail.callerSideExit == null)
                } else {
                    assertFalse(detail.callerReturnStarted)
                    assertTrue(detail.callerSideExit != null)
                }
            }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()
        }
    }

    @Test
    fun stateFollowsRouteThroughRestorationAndIsDiscardedWhenBranchIsPruned() {
        lateinit var history: MochiNavigationHistory
        val restoration = StateRestorationTester(rule)
        restoration.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                history = rememberMochiNavigationHistory("catalog")
                MochiHistoryNavHost(history, Modifier.fillMaxSize()) { route ->
                    var count by rememberSaveable { mutableIntStateOf(0) }
                    Text("$route $count", Modifier.clickable { count++ })
                }
            }
        }
        rule.onNodeWithText("catalog 0").performClick()
        rule.runOnIdle { history.navigate("A") }
        rule.onNodeWithText("A 0").performClick()
        rule.runOnIdle { history.goBack() }
        rule.onNodeWithText("catalog 1").assertIsDisplayed()
        restoration.emulateSavedInstanceStateRestore()
        rule.runOnIdle { history.goForward() }
        rule.onNodeWithText("A 1").assertIsDisplayed()
        rule.runOnIdle { history.goBack() }
        rule.runOnIdle { history.navigate("B") }
        rule.onNodeWithText("B 0").assertIsDisplayed()
        rule.runOnIdle { history.navigate("A") }
        rule.onNodeWithText("A 0").assertIsDisplayed()
    }
}
