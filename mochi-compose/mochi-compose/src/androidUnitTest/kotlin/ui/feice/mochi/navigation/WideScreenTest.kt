// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.LocalMochiContentMaxWidth
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiWidthClass
import ui.feice.mochi.theme.horizontalSafeInsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w920dp-h400dp-land-mdpi")
class WideScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun breakpointsUseAvailableWidth() {
        assertEquals(MochiWidthClass.Compact, MochiDefaults.widthClass(599.9.dp))
        assertEquals(MochiWidthClass.Medium, MochiDefaults.widthClass(600.dp))
        assertEquals(MochiWidthClass.Medium, MochiDefaults.widthClass(839.9.dp))
        assertEquals(MochiWidthClass.Expanded, MochiDefaults.widthClass(840.dp))
    }

    @Test
    fun splitUsesParentWidthAndRestoresHiddenPane() {
        var width by mutableStateOf(840.dp)
        var detail by mutableStateOf(false)
        var initial = "original"
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiListDetailScaffold(
                    showDetail = detail,
                    modifier = Modifier.width(width).consumeWindowInsets(horizontalSafeInsets()),
                    listPane = { Text(rememberSaveable { initial }, Modifier.fillMaxWidth().testTag("list")) },
                ) {
                    Text("Detail", Modifier.fillMaxWidth().testTag("detail"))
                }
            }
        }
        rule.onNodeWithTag("list").assertWidthIsEqualTo(320.dp)
        rule.onNodeWithTag("detail").assertWidthIsEqualTo(492.dp)
        rule.runOnIdle {
            width = 839.dp
            detail = true
            initial = "changed"
        }
        rule.onNodeWithTag("list").assertDoesNotExist()
        rule.onNodeWithTag("detail").assertWidthIsEqualTo(839.dp)
        rule.runOnIdle { detail = false }
        rule.onNodeWithTag("detail").assertDoesNotExist()
        rule.onNodeWithText("original").assertExists()
    }

    @Test
    fun shortWindowCollapsesTitleAndCentersCappedBody() {
        var limit by mutableStateOf(MochiDefaults.ContentMaxWidth)
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiContentMaxWidth provides limit) {
                    MochiLazyLargeTitleScaffold(
                        title = "Wide",
                        modifier = Modifier.width(900.dp).consumeWindowInsets(horizontalSafeInsets()),
                    ) {
                        item { Box(Modifier.fillMaxWidth().height(42.dp).testTag("body")) }
                    }
                }
            }
        }
        rule.onAllNodesWithText("Wide", useUnmergedTree = true).assertCountEquals(1)
        val body = rule.onNodeWithTag("body")
        body.assertWidthIsEqualTo(608.dp)
        assertEquals(146f, body.fetchSemanticsNode().boundsInRoot.left, 1f)
        rule.runOnIdle { limit = Dp.Infinity }
        body.assertWidthIsEqualTo(868.dp)
    }
}
