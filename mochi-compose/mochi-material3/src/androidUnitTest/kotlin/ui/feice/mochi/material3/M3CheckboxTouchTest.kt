// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 用真实触摸点击勾选框：可交互时自己切换，仅展示时把点击交给所在的行。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "xhdpi")
class M3CheckboxTouchTest {

    @get:Rule val rule = createComposeRule()

    @Test
    fun interactiveCheckboxTogglesViaRealTouch() {
        val checked = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Checkbox(checked.value, { checked.value = it }, Modifier.testTag("box"))
                }
            }
        }
        rule.onNodeWithTag("box").assertIsOff()
        rule.onNodeWithTag("box").performTouchInput { click(center) }
        rule.runOnIdle { assertEquals(true, checked.value) }
        rule.onNodeWithTag("box").assertIsOn()
    }

    @Test
    fun displayOnlyCheckboxInsideRowPassesTouchToParent() {
        val checked = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    Row(Modifier.toggleable(checked.value, role = Role.Checkbox) { checked.value = it }.testTag("row")) {
                        Text("行")
                        M3Checkbox(checked.value, null, Modifier.testTag("box"))
                    }
                }
            }
        }
        // 直接点在勾选框上：事件应落到父行（展示态语义被父行合并，用未合并树定位）
        rule.onNodeWithTag("box", useUnmergedTree = true).performTouchInput { click(center) }
        rule.runOnIdle { assertEquals(true, checked.value) }
    }
}
