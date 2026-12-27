// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
@OptIn(ExperimentalTestApi::class)
class MochiListRowKeyTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun clickableRowActivatesOnEnterAndSpaceAndCancelsOnFocusLoss() {
        val info = ListItemInfo(0.dp)
        val rowFocus = FocusRequester()
        val otherFocus = FocusRequester()
        var clicks by mutableIntStateOf(0)

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Column {
                    CompositionLocalProvider(LocalListRowGeometry provides info) {
                        MochiListRow(
                            title = "无线局域网",
                            modifier = Modifier.testTag("clickableRow").focusRequester(rowFocus),
                            onClick = { clicks++ },
                            chevron = true,
                        )
                    }
                    MochiListRow(
                        title = "静态说明行",
                        modifier = Modifier.testTag("staticRow"),
                    )
                    Box(Modifier.size(16.dp).testTag("otherBox").focusRequester(otherFocus).focusable())
                }
            }
        }

        // 非可点击行不注册键盘焦点节点
        assertFalse(SemanticsProperties.Focused in rule.onNodeWithTag("staticRow").fetchSemanticsNode().config)

        val other = rule.onNodeWithTag("otherBox")
        val row = rule.onNodeWithTag("clickableRow")

        // 在其他焦点按下 Enter、焦点转移到本行后再抬起：孤立的 KeyUp 不得误触发点击
        rule.runOnIdle { otherFocus.requestFocus() }
        other.performKeyInput { keyDown(Key.Enter) }
        rule.runOnIdle { rowFocus.requestFocus() }
        row.assertIsFocused()
        row.performKeyInput { keyUp(Key.Enter) }
        rule.runOnIdle { assertEquals(0, clicks) }

        // 按下 Enter 点亮高亮，抬起触发点击并淡出
        row.performKeyInput { keyDown(Key.Enter) }
        rule.runOnIdle {
            assertEquals(1f, info.pressValue, 0.001f)
            assertEquals(0, clicks)
        }
        row.performKeyInput { keyUp(Key.Enter) }
        rule.runOnIdle {
            assertEquals(1, clicks)
            assertEquals(0f, info.pressValue, 0.001f)
        }

        // 按下 Spacebar 同样可激活
        row.performKeyInput {
            keyDown(Key.Spacebar)
            keyUp(Key.Spacebar)
        }
        rule.runOnIdle { assertEquals(2, clicks) }

        // 按下中途失焦：取消待激活状态并复位高亮，后续抬起不触发
        row.performKeyInput { keyDown(Key.NumPadEnter) }
        rule.runOnIdle {
            assertEquals(1f, info.pressValue, 0.001f)
            otherFocus.requestFocus()
        }
        row.assertIsNotFocused()
        other.performKeyInput { keyUp(Key.NumPadEnter) }
        rule.runOnIdle {
            assertEquals(0f, info.pressValue, 0.001f)
            assertEquals(2, clicks)
        }
    }

    @Test
    fun disabledClickableRowIsNotFocusable() {
        var enabled by mutableStateOf(false)
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                MochiListRow(
                    title = "已禁用行",
                    modifier = Modifier.testTag("disabledRow"),
                    onClick = {},
                    enabled = enabled,
                )
            }
        }
        assertFalse(SemanticsProperties.Focused in rule.onNodeWithTag("disabledRow").fetchSemanticsNode().config)
    }
}
