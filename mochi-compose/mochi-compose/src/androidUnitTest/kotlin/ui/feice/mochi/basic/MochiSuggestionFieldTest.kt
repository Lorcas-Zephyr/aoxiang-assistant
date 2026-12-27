// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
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
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class MochiSuggestionFieldTest {
    @get:Rule val rule = createComposeRule()
    private val field get() = rule.onNode(hasSetTextAction(), useUnmergedTree = true)

    @Test
    fun theListRequiresFocusAndTheDefaultSelectionWritesBackOnce() {
        val options = persistentListOf("Oslo", "Oxford")
        var value by mutableStateOf("O")
        val changes = mutableListOf<String>()
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    MochiSuggestionField(
                        value,
                        onValueChange = {
                            changes.add(it)
                            value = it
                        },
                        suggestions = options,
                    )
                }
            }
        }
        rule.onNodeWithText("Oslo").assertDoesNotExist()
        field.performClick()
        rule.onNodeWithText("Oslo").performClick()
        field.assertIsNotFocused()
        assertEquals("Oslo", field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        assertEquals(listOf("Oslo"), changes)
        rule.onAllNodesWithText("Oslo").assertCountEquals(1)
        rule.onNodeWithText("Oxford").assertDoesNotExist()
    }

    @Test
    fun searchUsesRawInputAndNewResultsRequireAnEnabledFocusedField() {
        var value by mutableStateOf("")
        var enabled by mutableStateOf(true)
        var options by mutableStateOf(persistentListOf("Apple", "Apricot"))
        val searches = mutableListOf<String>()
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    MochiSuggestionField(value, { value = it }, options, enabled = enabled, onSearch = { searches.add(it) })
                }
            }
        }
        field.performClick()
        rule.onNodeWithText("Apricot").assertExists()
        field.performTextReplacement("berry")
        rule.runOnIdle { options = persistentListOf() }
        rule.onNodeWithText("Apricot").assertDoesNotExist()
        field.performImeAction()
        field.assertIsNotFocused()
        assertEquals(listOf("berry"), searches)
        rule.runOnIdle { options = persistentListOf("Blueberry") }
        rule.onNodeWithText("Blueberry").assertDoesNotExist()
        field.performClick()
        rule.onNodeWithText("Blueberry").assertExists()
        rule.runOnIdle { enabled = false }
        rule.onNodeWithText("Blueberry").assertDoesNotExist()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun keyboardSelectionScrollsAndCustomSelectionDoesNotEditTheQuery() {
        val options = (1..30).map { "Item $it" }.toImmutableList()
        val chosen = mutableListOf<String>()
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    MochiSuggestionField(
                        "Item",
                        onValueChange = { error("Selection is handled separately") },
                        suggestions = options,
                        onSuggestionSelect = { chosen.add(it) },
                        maxHeight = 104.dp,
                    )
                }
            }
        }
        field.performClick()
        repeat(4) { field.performKeyInput { pressKey(Key.DirectionDown) } }
        rule.onNodeWithText("Item 4").assertExists()
        field.performKeyInput { pressKey(Key.Enter) }
        field.assertIsNotFocused()
        assertEquals(listOf("Item 4"), chosen)
        assertEquals("Item", field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }
}
