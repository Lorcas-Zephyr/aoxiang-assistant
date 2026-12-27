// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class MochiLogViewTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun nestedLogKeepsReadingPositionUnlessFollowingNewEntries() {
        val lines = mutableStateOf(List(100) { "log-$it" }.toPersistentList())
        val follow = mutableStateOf(false)
        lateinit var state: LazyListState
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                state = rememberLazyListState()
                assertEquals(FontFamily.Monospace, MochiLogViewDefaults.textStyle().fontFamily)
                LazyColumn {
                    item { MochiLogView(lines.value, Modifier.testTag("log"), state, follow.value) }
                }
            }
        }
        val log = rule.onNodeWithTag("log")
        log.assertHeightIsEqualTo(MochiLogViewDefaults.MaxHeight)
        rule.onNodeWithText("log-99").assertDoesNotExist()
        log.performScrollToIndex(20)
        rule.runOnIdle { lines.value = lines.value.adding("new") }
        rule.runOnIdle {
            assertEquals(20, state.firstVisibleItemIndex)
            follow.value = true
        }
        rule.onNodeWithText("new").assertIsDisplayed()
        rule.runOnIdle { lines.value = lines.value.adding("latest") }
        rule.onNodeWithText("latest").assertIsDisplayed()
        rule.runOnIdle { assertFalse(state.canScrollForward) }
    }

    @Test
    fun followsLongEntryFromEmptyListAndHandlesClearing() {
        val lines = mutableStateOf(persistentListOf<String>())
        lateinit var state: LazyListState
        rule.setContent {
            state = rememberLazyListState()
            MochiLogView(lines.value, Modifier.height(100.dp), state, followTail = true)
        }
        rule.runOnIdle { lines.value = persistentListOf("record\n".repeat(32)) }
        rule.runOnIdle {
            assertTrue(state.canScrollBackward)
            assertFalse(state.canScrollForward)
            lines.value = persistentListOf()
        }
        rule.runOnIdle { assertEquals(0, state.layoutInfo.totalItemsCount) }
    }
}
