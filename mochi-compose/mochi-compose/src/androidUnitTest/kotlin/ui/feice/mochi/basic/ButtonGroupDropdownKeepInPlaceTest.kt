// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
@Config(sdk = [32], qualifiers = "w360dp-h640dp-xhdpi")
class ButtonGroupDropdownKeepInPlaceTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun buttonGroupDropdownMatchesRowHeightAndKeepsSingleInPlaceEntryDuringOpenAndClose() {
        var expanded by mutableStateOf(false)
        val items = persistentListOf(MochiItem("按名称"), MochiItem("按时间"), MochiItem("按大小"))
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost(Modifier.fillMaxSize().background(Color(0xFFF2F4F8))) {
                        Box(Modifier.padding(20.dp)) {
                            MochiButtonGroup {
                                MochiButton(onClick = {}, Modifier.testTag("sibling"), style = MochiButtonStyle.Tonal) {
                                    Text("新建")
                                }
                                MochiDropdown(
                                    expanded = expanded,
                                    onExpandedChange = { expanded = it },
                                    items = items,
                                    onItemClick = {},
                                    modifier = Modifier.testTag("dropdown"),
                                ) {
                                    Text("排序")
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val siblingBounds = rule.onNodeWithTag("sibling").getBoundsInRoot()
        val dropdownBounds = rule.onNodeWithTag("dropdown").getBoundsInRoot()
        val siblingH = siblingBounds.bottom - siblingBounds.top
        val dropdownH = dropdownBounds.bottom - dropdownBounds.top
        assertTrue(
            "按钮组内 MochiDropdown 与相邻 MochiButton 高度应一致：sibling=$siblingH, dropdown=$dropdownH",
            abs((siblingH - dropdownH).value) <= 0.5f,
        )

        rule.mainClock.autoAdvance = false
        rule.runOnIdle { expanded = true }
        repeat(45) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        // 菜单项已经展开可见，且面板位于入口按钮下方（分离展开，不遮盖原位按钮）
        val firstItemBounds = rule.onAllNodesWithText("按名称")[0].getBoundsInRoot()
        assertTrue(
            "组内下拉应分离在入口按钮下方展开：dropdownBottom=${dropdownBounds.bottom}, firstItemTop=${firstItemBounds.top}",
            firstItemBounds.top >= dropdownBounds.bottom,
        )

        rule.runOnIdle { expanded = false }
        repeat(45) {
            rule.mainClock.advanceTimeBy(16L)
            rule.waitForIdle()
        }
        assertEquals("收起完成后浮层菜单项应已卸载", 0, rule.onAllNodesWithText("按名称").fetchSemanticsNodes().size)
        assertEquals("原位入口按钮收起后保持一处", 1, rule.onAllNodesWithText("排序").fetchSemanticsNodes().size)
    }
}
