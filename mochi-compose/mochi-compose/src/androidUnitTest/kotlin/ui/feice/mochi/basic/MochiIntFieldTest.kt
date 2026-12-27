// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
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
class MochiIntFieldTest {
    @get:Rule val rule = createComposeRule()

    private val field
        get() = rule.onNode(SemanticsMatcher.keyIsDefined(SemanticsProperties.EditableText), useUnmergedTree = true)

    private fun assertInput(text: String) {
        assertEquals(text, field.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
    }

    @Test
    fun clearingSignsAndOverflowStayLocalUntilThereIsAnIntegerInRange() {
        var value by mutableIntStateOf(3)
        val changes = mutableListOf<Int>()
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    MochiIntField(
                        value,
                        onValueChange = {
                            changes.add(it)
                            value = it
                        },
                        valueRange = -10..20,
                        rangeError = "Out of range",
                    )
                }
            }
        }
        field.performClick()
        field.performTextReplacement("")
        assertInput("")
        field.performTextReplacement("-")
        assertInput("-")
        field.performTextReplacement("-8")
        assertInput("-8")
        field.performTextReplacement("2.5")
        assertInput("-8")
        field.performTextReplacement("21")
        assertEquals("Out of range", field.fetchSemanticsNode().config[SemanticsProperties.Error])
        field.performTextReplacement("2147483648")
        assertInput("2147483648")
        field.performImeAction()
        assertInput("-8")
        assertEquals(listOf(-8), changes)
    }

    @Test
    fun losingFocusDisablingOrReplacingExternalStateDiscardsTheDraft() {
        var enabled by mutableStateOf(true)
        var value by mutableIntStateOf(12)
        var range by mutableStateOf(10..99)
        lateinit var focus: FocusManager
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    focus = LocalFocusManager.current
                    MochiIntField(value, { value = it }, enabled = enabled, valueRange = range)
                }
            }
        }
        field.performClick()
        field.performTextReplacement("-1")
        assertInput("12")
        field.performTextReplacement("1")
        assertInput("1")
        rule.runOnIdle { focus.clearFocus() }
        assertInput("12")
        field.performClick()
        field.performTextReplacement("100")
        rule.runOnIdle { range = 1..100 }
        assertInput("12")
        field.performTextReplacement("101")
        rule.runOnIdle { value = 44 }
        assertInput("44")
        field.performTextReplacement("")
        rule.runOnIdle { enabled = false }
        field.assertIsNotEnabled()
        assertInput("44")
        rule.runOnIdle { enabled = true }
        assertInput("44")
    }

    @Test
    fun restorationKeepsTheLastAcceptedNumberAndDropsAnUnfinishedEdit() {
        val restore = StateRestorationTester(rule)
        restore.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                    var value by rememberSaveable { mutableIntStateOf(4) }
                    MochiIntField(value, { value = it })
                }
            }
        }
        field.performClick()
        field.performTextReplacement(Int.MIN_VALUE.toString())
        assertInput(Int.MIN_VALUE.toString())
        field.performTextReplacement("-")
        assertInput("-")
        restore.emulateSavedInstanceStateRestore()
        assertInput(Int.MIN_VALUE.toString())
    }
}
