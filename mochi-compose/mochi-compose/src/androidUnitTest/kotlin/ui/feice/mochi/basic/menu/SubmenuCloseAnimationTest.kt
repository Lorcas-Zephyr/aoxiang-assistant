// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.MochiTrigger
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiStyle
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SubmenuCloseAnimationTest {
    @get:Rule
    val rule = createComposeRule()

    private fun primeAnimationStart() {
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
    }

    @Composable
    private fun SubmenuTestHarness(
        expanded: Boolean,
        onExpandedChange: (Boolean) -> Unit,
        items: ImmutableList<MochiItem>,
        onEngine: (MochiEngine) -> Unit,
        reduceMotion: Boolean = false,
        dismissDelayMillis: Long = 0L,
        onItemClick: (Int) -> Unit = {},
    ) {
        CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                MochiPageMenuHost {
                    val colors = MochiDropdownDefaults.dropdownColors()
                    val behavior = MochiDropdownDefaults.behavior(dismissDelayMillis = dismissDelayMillis)
                    val physics = MochiDropdownDefaults.physics()
                    val style = mochiStyle(colors, behavior, physics, MochiDropdownDefaults.MenuWidth)
                    val motion = MochiTheme.motionScheme.menu
                    val anchorRect = Rect(24f, 24f, 164f, 72f)
                    val engine = rememberMochiEngine(
                        expanded = expanded,
                        onExpandedChange = onExpandedChange,
                        items = items,
                        onItemClick = onItemClick,
                        style = style,
                        motion = motion,
                        dismissDelayMillis = dismissDelayMillis,
                        anchorSize = { anchorRect.size },
                    )
                    SideEffect { onEngine(engine) }
                    engine.Overlay(
                        anchorOnScreen = { anchorRect },
                        trigger = MochiTrigger.Press,
                        items = items,
                        selectedIndex = -1,
                        motion = motion,
                        anchorShape = CircleShape,
                        anchorPadding = MochiDropdownDefaults.ButtonPadding,
                    ) {
                        Text("More")
                    }
                }
            }
        }
    }

    @Test
    fun returningToParentMenuHasZeroRevealMidwayAndNoTriggerHeaderGhost() {
        var expanded by mutableStateOf(true)
        var rootActionClicks = 0
        var headerIconInstances = 0
        lateinit var engine: MochiEngine
        val items = persistentListOf(
            MochiItem(
                label = "Sort",
                icon = {
                    DisposableEffect(Unit) {
                        headerIconInstances++
                        onDispose { headerIconInstances-- }
                    }
                },
                submenu = persistentListOf(
                    MochiItem("Newest"),
                    MochiItem("Oldest"),
                ),
            ),
            MochiItem("Root action", onClick = { rootActionClicks++ }),
        )

        rule.setContent {
            SubmenuTestHarness(
                expanded = expanded,
                onExpandedChange = { expanded = it },
                items = items,
                onEngine = { engine = it },
            )
        }
        rule.waitForIdle()
        assertEquals(1, headerIconInstances)

        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()
        assertEquals(1, engine.submenus.pages.size)
        val page = engine.submenus.pages.single()
        assertEquals(1f, page.currentReveal(), 0.01f)
        // 仅存在父菜单原入口行与子菜单列表首行返回头 2 份实例，不存在第 3 份水滴触发项克隆重影层
        assertEquals(2, headerIconInstances)
        assertEquals(1, rule.onAllNodesWithText("Sort").fetchSemanticsNodes().size)

        rule.mainClock.autoAdvance = false
        // 点击子菜单首行返回头退回上一级菜单
        rule.onNodeWithText("Sort").performClick()
        primeAnimationStart()

        // 120ms 时刻：显影通道已归零且无重影克隆层
        rule.mainClock.advanceTimeBy(120L)
        rule.waitForIdle()
        assertTrue(page.exiting)
        assertEquals(1, engine.submenus.pages.size)
        assertEquals(0f, page.currentReveal(), 0.001f)
        assertEquals(0f, page.currentContentAlpha(), 0.001f)
        assertEquals(2, headerIconInstances)
        assertEquals(1, rule.onAllNodesWithText("Sort").fetchSemanticsNodes().size)
        rule.onNodeWithText("Root action").assertExists()

        // 200ms 时刻
        rule.mainClock.advanceTimeBy(80L)
        rule.waitForIdle()
        assertEquals(1, engine.submenus.pages.size)
        assertEquals(0f, page.currentReveal(), 0.001f)
        assertEquals(0f, page.currentContentAlpha(), 0.001f)
        assertEquals(2, headerIconInstances)
        assertEquals(1, rule.onAllNodesWithText("Sort").fetchSemanticsNodes().size)

        // 320ms 时刻
        rule.mainClock.advanceTimeBy(120L)
        rule.waitForIdle()
        assertEquals(1, engine.submenus.pages.size)
        assertEquals(0f, page.currentReveal(), 0.001f)
        assertEquals(0f, page.currentContentAlpha(), 0.001f)
        assertEquals(2, headerIconInstances)

        // 动画走完后子菜单从栈中移除，父菜单保持展开且可交互
        rule.mainClock.advanceTimeBy(300L)
        rule.waitForIdle()
        assertTrue(engine.submenus.pages.isEmpty())
        assertEquals(1, headerIconInstances)
        assertTrue(expanded)

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText("Root action").performClick()
        rule.waitForIdle()
        assertEquals(1, rootActionClicks)
    }

    @Test
    fun selectingSubmenuLeafZeroesSubmenuContentWithin110msAndClearsStackAfterClose() {
        var expanded by mutableStateOf(true)
        var leafClicked = false
        lateinit var engine: MochiEngine
        val items = persistentListOf(
            MochiItem(
                label = "Sort",
                submenu = persistentListOf(
                    MochiItem("Newest", onClick = { leafClicked = true }),
                    MochiItem("Oldest"),
                ),
            ),
            MochiItem("Root action"),
        )

        rule.setContent {
            SubmenuTestHarness(
                expanded = expanded,
                onExpandedChange = { expanded = it },
                items = items,
                onEngine = { engine = it },
            )
        }
        rule.waitForIdle()
        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()

        val page = engine.submenus.pages.single()
        val openPanelBounds = page.currentPanelBounds()
        assertEquals(1f, page.currentContentAlpha(), 0.01f)

        rule.mainClock.autoAdvance = false
        // 直接点选子菜单叶子项关闭整个根菜单
        rule.onNodeWithText("Newest").performClick()
        rule.waitForIdle()
        assertTrue(leafClicked)
        assertFalse(expanded)

        primeAnimationStart()
        // 根菜单进入关闭后的 110ms 时刻：子菜单内容可见度已与一级菜单同步彻底归零，且面板向根菜单收敛
        rule.mainClock.advanceTimeBy(110L)
        rule.waitForIdle()
        assertTrue(engine.overlayVisible)
        assertEquals(0f, page.currentContentAlpha(), 0.001f)
        assertTrue(page.currentPanelBounds().height < openPanelBounds.height)

        // 关闭动画走完后浮层隐藏且 submenus 栈清空
        rule.mainClock.advanceTimeBy(500L)
        rule.waitForIdle()
        assertFalse(engine.overlayVisible)
        assertTrue(engine.submenus.pages.isEmpty())
    }

    @Test
    fun reopeningRootMenuMidCloseAt180msClearsPreviousSubmenus() {
        var expanded by mutableStateOf(true)
        lateinit var engine: MochiEngine
        val items = persistentListOf(
            MochiItem(
                label = "Sort",
                submenu = persistentListOf(
                    MochiItem("Newest"),
                    MochiItem("Oldest"),
                ),
            ),
            MochiItem("Root action"),
        )

        rule.setContent {
            SubmenuTestHarness(
                expanded = expanded,
                onExpandedChange = { expanded = it },
                items = items,
                onEngine = { engine = it },
            )
        }
        rule.waitForIdle()
        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()
        assertEquals(1, engine.submenus.pages.size)

        rule.mainClock.autoAdvance = false
        rule.runOnIdle { expanded = false }
        primeAnimationStart()

        // 推进到根菜单关闭中途约 180ms（此时关闭尚未走完，旧子菜单仍在随根菜单收敛）
        rule.mainClock.advanceTimeBy(180L)
        rule.waitForIdle()
        assertTrue(engine.overlayVisible)
        assertEquals(1, engine.submenus.pages.size)

        // 关闭中途重新置 expanded = true，旧子菜单必须立即清空，不得残留在新会话上
        rule.runOnIdle { expanded = true }
        primeAnimationStart()
        assertTrue(engine.submenus.pages.isEmpty())
        assertFalse(engine.submenus.hasActive)

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertTrue(expanded)
        assertTrue(engine.overlayVisible)
        assertTrue(engine.submenus.pages.isEmpty())
        rule.onNodeWithText("Root action").assertExists()
        rule.onNodeWithText("Newest").assertDoesNotExist()
    }
}
