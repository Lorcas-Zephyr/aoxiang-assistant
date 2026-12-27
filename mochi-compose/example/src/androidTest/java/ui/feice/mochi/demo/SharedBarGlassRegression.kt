// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.test.filters.SdkSuppress
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.ios.MochiIosTheme
import ui.feice.mochi.ios.iosMaterials
import ui.feice.mochi.navigation.MochiBackButton
import ui.feice.mochi.navigation.MochiCompactTitleScaffold
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.theme.MochiGlassDefaults

@SdkSuppress(minSdkVersion = 33)
class SharedBarGlassRegression {
    @get:Rule
    val ui = createAndroidComposeRule<MainActivity>()

    @Test
    fun backAndTrailingGlassSurviveRepeatedPushAndPop() {
        lateinit var nav: MochiNavigator
        val materials = iosMaterials().copy(control = MochiGlassDefaults.TintedBlue.copy(adaptive = false))
        ui.activityRule.scenario.onActivity { activity ->
            activity.setContent {
                MochiIosTheme(isDark = false, materials = materials) {
                    nav = rememberMochiNavigator("home")
                    MochiNavHost(nav) { route ->
                        MochiCompactTitleScaffold(
                            title = route,
                            navigationIcon = {
                                if (route != "home") MochiBackButton(Modifier.testTag("$route-back"), history = { it })
                            },
                            actions = {
                                MochiBarIconButton(
                                    onClick = {},
                                    modifier = Modifier.testTag("$route-action"),
                                    navId = "more",
                                    contentKey = "more",
                                ) { Box(Modifier.size(8.dp).background(Color.Black)) }
                            },
                        ) {}
                    }
                }
            }
        }
        assertGlass("home-action")
        repeat(2) {
            ui.runOnIdle { nav.push("inbox") }
            ui.waitForIdle()
            assertGlass("inbox-back")
            assertGlass("inbox-action")
            ui.runOnIdle { nav.pop() }
            ui.waitForIdle()
            assertGlass("home-action")
        }
    }

    private fun assertGlass(tag: String) {
        val pixels = ui.onNodeWithTag(tag).captureToImage().toPixelMap()
        for (x in listOf(pixels.width / 4, pixels.width * 3 / 4)) {
            val face = pixels[x, pixels.height / 2]
            assertTrue("$tag lost its blue glass face at x=$x ($face)", face.blue - face.red > 0.07f)
        }
    }
}
