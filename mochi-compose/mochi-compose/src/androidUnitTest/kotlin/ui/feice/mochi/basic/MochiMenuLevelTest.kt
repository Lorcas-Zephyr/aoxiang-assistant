// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import ui.feice.mochi.R
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.menu.MenuDividerSpace
import ui.feice.mochi.basic.menu.MochiPx
import ui.feice.mochi.basic.menu.computeSubmenuTarget
import ui.feice.mochi.basic.menu.computeTarget
import ui.feice.mochi.basic.menu.dividersBefore
import ui.feice.mochi.basic.menu.hasDividerBefore
import ui.feice.mochi.basic.menu.itemSlotTopPx
import ui.feice.mochi.basic.menu.itemTopPx
import ui.feice.mochi.basic.menu.itemsContentHeightPx
import ui.feice.mochi.basic.menu.scaledAround
import ui.feice.mochi.basic.menu.submenuSourceRowRect
import ui.feice.mochi.basic.menu.totalDividers
import ui.feice.mochi.gesture.MochiController
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class MochiMenuLevelTest {
    @get:Rule val rule = createComposeRule()
    private val backToParentMenu get() = RuntimeEnvironment.getApplication().getString(R.string.mochi_back_to_parent_menu)
    private val closeMenu get() = RuntimeEnvironment.getApplication().getString(R.string.mochi_close_menu)

    @Test fun keepsParentComposedAndUsesParentRowAsSubmenuHeader() {
        var expanded by mutableStateOf(true)
        var rootRowComposed = false
        val items = persistentListOf(
            MochiItem("Sort", submenu = persistentListOf(MochiItem("Newest"), MochiItem("Oldest"))),
            MochiItem(
                "Root action",
                icon = {
                    DisposableEffect(Unit) {
                        rootRowComposed = true
                        onDispose { rootRowComposed = false }
                    }
                },
            ),
        )
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = items,
                            onItemClick = {},
                        ) { Text("More") }
                    }
                }
            }
        }

        val submenuTitle = RuntimeEnvironment.getApplication().getString(R.string.mochi_submenu)
        val submenuPane = SemanticsMatcher.expectValue(SemanticsProperties.PaneTitle, submenuTitle)
        rule.onNodeWithText("Sort").assertExists()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Sort").performClick()
        repeat(4) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        val midWidth = rule.onNode(submenuPane).fetchSemanticsNode().boundsInRoot.width
        rule.runOnIdle { assertTrue(rootRowComposed) }

        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        val settledWidth = rule.onNode(submenuPane).fetchSemanticsNode().boundsInRoot.width
        assertTrue(settledWidth > midWidth)
        // Parent stays composed underneath while hidden from accessibility.
        rule.runOnIdle { assertTrue(rootRowComposed) }
        rule.onNodeWithText("Sort").assertExists()
        rule.onNodeWithText("Newest").assertExists()
        rule.onNodeWithText("Root action").assertDoesNotExist()

        // Clicking the header row collapses the submenu and restores the parent.
        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Root action").assertExists()
        rule.onNodeWithText("Newest").assertDoesNotExist()
        assertTrue(expanded)
    }

    @Test fun backdropClickPopsSubmenuThenClosesRoot() {
        var expanded by mutableStateOf(true)
        val items = persistentListOf(
            MochiItem("Sort", submenu = persistentListOf(MochiItem("Newest"))),
            MochiItem("Root action"),
        )
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = items,
                            onItemClick = {},
                        ) { Text("More") }
                    }
                }
            }
        }

        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Newest").assertExists()

        rule.onNodeWithContentDescription(backToParentMenu).performClick()
        rule.waitForIdle()
        assertTrue(expanded)
        rule.onNodeWithText("Root action").assertExists()
        rule.onNodeWithText("Newest").assertDoesNotExist()

        rule.onNodeWithContentDescription(closeMenu).performClick()
        rule.waitForIdle()
        assertFalse(expanded)
    }

    @Test fun returningSubmenuCanReopenBeforeCollapseFinishes() {
        var expanded by mutableStateOf(true)
        val items = persistentListOf(
            MochiItem("Sort", submenu = persistentListOf(MochiItem("Newest"))),
            MochiItem("Root action"),
        )
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = items,
                            onItemClick = {},
                        ) { Text("More") }
                    }
                }
            }
        }

        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription(backToParentMenu).performClick()
        repeat(3) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        rule.onNodeWithText("Root action").assertExists()
        rule.onNodeWithText("Sort").performClick()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText("Newest").assertExists()
        rule.onNodeWithText("Root action").assertDoesNotExist()
        assertTrue(expanded)
    }

    @Test fun outsideClickDuringSubmenuCollapseImmediatelyClosesRoot() {
        var expanded by mutableStateOf(true)
        val items = persistentListOf(
            MochiItem("Sort", submenu = persistentListOf(MochiItem("Newest"))),
            MochiItem("Root action"),
        )
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = items,
                            onItemClick = {},
                        ) { Text("More") }
                    }
                }
            }
        }

        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.onNodeWithContentDescription(backToParentMenu).performClick()
        repeat(2) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        rule.onNodeWithContentDescription(closeMenu).performClick()
        rule.runOnIdle { assertFalse(expanded) }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    @Test fun selectingSubmenuLeafOnlyInvokesLeafCallbackAndCloses() {
        var expanded by mutableStateOf(true)
        var rootClicked = false
        var leafClicked = false
        val items = persistentListOf(
            MochiItem("Sort", submenu = persistentListOf(MochiItem("Newest", onClick = { leafClicked = true }))),
            MochiItem("Root action"),
        )
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = items,
                            onItemClick = { rootClicked = true },
                        ) { Text("More") }
                    }
                }
            }
        }

        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Newest").performClick()
        rule.waitForIdle()
        assertTrue(leafClicked)
        assertFalse(rootClicked)
        assertFalse(expanded)
    }

    @Test fun nestedSubmenuStackPopsOneLevelAtATime() {
        var expanded by mutableStateOf(true)
        val items = persistentListOf(
            MochiItem(
                "Sort",
                submenu = persistentListOf(
                    MochiItem("Order", submenu = persistentListOf(MochiItem("Ascending"), MochiItem("Descending"))),
                    MochiItem("Name"),
                ),
            ),
            MochiItem("Root action"),
        )
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = items,
                            onItemClick = {},
                        ) { Text("More") }
                    }
                }
            }
        }

        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Order").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Ascending").assertExists()
        rule.onNodeWithText("Name").assertDoesNotExist()

        // Clicking header row pops level 2 back to level 1.
        rule.onNodeWithText("Order").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Name").assertExists()
        rule.onNodeWithText("Ascending").assertDoesNotExist()
        rule.onNodeWithText("Root action").assertDoesNotExist()

        // Clicking header row pops level 1 back to root.
        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Root action").assertExists()
        assertTrue(expanded)
    }

    @Test fun submenuGeometryKeepsParentWidthAndClampsIntoSafeArea() {
        val density = Density(2f)
        val style = mochiStyle(
            MochiDropdownColors(
                buttonColor = androidx.compose.ui.graphics.Color.White,
                buttonContentColor = androidx.compose.ui.graphics.Color.Black,
                panelColor = androidx.compose.ui.graphics.Color.White,
                panelContentColor = androidx.compose.ui.graphics.Color.Black,
                selectedColor = androidx.compose.ui.graphics.Color.Gray,
                selectedContentColor = androidx.compose.ui.graphics.Color.Black,
                highlightColor = androidx.compose.ui.graphics.Color.LightGray,
                destructiveColor = androidx.compose.ui.graphics.Color.Red,
                shadowColor = androidx.compose.ui.graphics.Color.Black,
                glowColor = androidx.compose.ui.graphics.Color.White,
            ),
            MochiDropdownBehavior(),
            MochiDropdownPhysics(),
            MochiDropdownDefaults.MenuWidth,
        )
        val px = MochiPx(style, density)
        val parent = Rect(100f, 500f, 564f, 948f)
        val row = submenuSourceRowRect(parent, index = 2, px = px, headerPx = 0f, scroll = 0f)
        assertEquals(parent.left + px.panelPadding, row.left, 0.5f)
        assertEquals(parent.right - px.panelPadding, row.right, 0.5f)
        assertEquals(px.itemHeight, row.height, 0.5f)

        val target = computeSubmenuTarget(
            parentTarget = parent,
            sourceRow = row,
            container = Size(720f, 1000f),
            itemCount = 6,
            px = px,
            safeTop = 48f,
            safeBottom = 48f,
            overlapPx = 24f,
        )
        assertEquals(parent.width, target.width, 0.5f)
        assertEquals(parent.left, target.left, 0.5f)
        assertTrue(target.top >= 48f + px.margin - 0.5f)
        assertTrue(target.bottom <= 1000f - 48f - px.margin + 0.5f)

        val shrunk = parent.scaledAround(Offset(parent.left, parent.top), 0.94f)
        assertEquals(parent.left, shrunk.left, 0.01f)
        assertEquals(parent.top, shrunk.top, 0.01f)
        assertEquals(parent.width * 0.94f, shrunk.width, 0.01f)
        assertEquals(parent.height * 0.94f, shrunk.height, 0.01f)
    }

    @Test fun menusFitEvenWhenTheKeyboardLeavesLessThanOneRow() {
        val px = MochiPx(testMenuStyle(), Density(1f))
        val window = Size(720f, 320f)
        val anchor = Rect(590f, 230f, 720f, 280f)
        val top = 24f
        val bottom = 232f
        val (root, _) = computeTarget(
            anchor,
            window,
            5,
            MochiOpenMode.Cover,
            px,
            safeTop = top,
            safeBottom = bottom,
        )
        val child = computeSubmenuTarget(root, anchor, window, 10, px, top, bottom, overlapPx = 8f)
        for (panel in listOf(root, child)) {
            assertTrue(panel.top >= top + px.margin)
            assertTrue(panel.bottom <= window.height - bottom - px.margin)
            assertTrue(panel.right <= window.width - px.margin)
            assertTrue(panel.height > 0f)
        }
    }

    @Test fun confirmationDialogBoxDisabledActionStaysDisabledAndDoesNotDismiss() {
        var expanded by mutableStateOf(true)
        var disabledClicked = false
        var enabledClicked = false
        val actions = persistentListOf(
            MochiDialogAction("Delete", role = MochiDialogActionRole.Destructive, enabled = false) {
                disabledClicked = true
            },
            MochiDialogAction("Archive", enabled = true) {
                enabledClicked = true
            },
        )
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost {
                        MochiConfirmationDialogBox(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            actions = actions,
                            title = "Confirm",
                        ) { Text("Actions") }
                    }
                }
            }
        }

        rule.onNodeWithText("Delete").assertIsNotEnabled()
        rule.onNodeWithText("Delete").performClick()
        rule.waitForIdle()
        assertFalse(disabledClicked)
        assertTrue(expanded)

        rule.onNodeWithText("Archive").performClick()
        rule.waitForIdle()
        assertTrue(enabledClicked)
        assertFalse(expanded)
    }

    @Test fun dividerSpacingGeometryMatchesRootAndSubmenuWithoutDoubleCountingHeader() {
        val density = Density(2.75f)
        val style = testMenuStyle()
        val px = MochiPx(style, density)
        assertEquals(with(density) { MenuDividerSpace.roundToPx().toFloat() }, px.dividerSpace, 0.001f)
        assertEquals(with(density) { style.itemHeight.roundToPx().toFloat() }, px.itemHeight, 0.001f)

        val childItems = persistentListOf(
            MochiItem("Link", divider = true),
            MochiItem("QR Code"),
            MochiItem("Revoke", divider = true),
        )
        val rootItems = persistentListOf(
            MochiItem("Copy", divider = true),
            MochiItem("Duplicate"),
            MochiItem("Move", divider = true),
            MochiItem("Share", submenu = childItems),
            MochiItem("Delete", destructive = true, divider = true),
        )
        assertFalse(rootItems.hasDividerBefore(0))
        assertFalse(rootItems.hasDividerBefore(1))
        assertTrue(rootItems.hasDividerBefore(2))
        assertFalse(rootItems.hasDividerBefore(3))
        assertTrue(rootItems.hasDividerBefore(4))
        assertEquals(2, rootItems.totalDividers())
        assertEquals(0, rootItems.dividersBefore(1))
        assertEquals(1, rootItems.dividersBefore(2))
        assertEquals(1, rootItems.dividersBefore(3))
        assertEquals(2, rootItems.dividersBefore(4))
        assertEquals(2 * px.itemHeight, rootItems.itemSlotTopPx(2, px.itemHeight, px.dividerSpace), 0.001f)
        assertEquals(2 * px.itemHeight + px.dividerSpace, rootItems.itemTopPx(2, px.itemHeight, px.dividerSpace), 0.001f)
        assertEquals(
            5 * px.itemHeight + 2 * px.dividerSpace,
            rootItems.itemsContentHeightPx(px.itemHeight, px.dividerSpace),
            0.001f,
        )

        val anchor = Rect(40f, 80f, 220f, 160f)
        val container = Size(1080f, 2400f)
        val (rootTarget, upward) = computeTarget(
            button = anchor,
            container = container,
            itemCount = rootItems.size,
            mode = MochiOpenMode.Detach,
            px = px,
            dividerCount = rootItems.totalDividers(),
        )
        assertFalse(upward)
        assertEquals(
            rootItems.itemsContentHeightPx(px.itemHeight, px.dividerSpace) + px.panelPadding * 2f,
            rootTarget.height,
            0.001f,
        )

        val shareRow = submenuSourceRowRect(rootTarget, index = 3, px = px, headerPx = 0f, scroll = 0f, items = rootItems)
        val deleteRow = submenuSourceRowRect(rootTarget, index = 4, px = px, headerPx = 0f, scroll = 0f, items = rootItems)
        assertEquals(rootTarget.top + px.panelPadding + 3 * px.itemHeight + px.dividerSpace, shareRow.top, 0.001f)
        assertEquals(px.itemHeight, shareRow.height, 0.001f)
        assertEquals(rootTarget.top + px.panelPadding + 4 * px.itemHeight + 2 * px.dividerSpace, deleteRow.top, 0.001f)

        // shownItems[0].back && shownItems[1].divider 同时为真时只计 1 条分割线
        val shownItems = listOf(MochiItem.submenuHeader(rootItems[3])) + childItems
        assertTrue(shownItems[0].back)
        assertTrue(shownItems[1].divider)
        assertTrue(shownItems.hasDividerBefore(1))
        assertEquals(1, shownItems.dividersBefore(1))
        assertEquals(1, shownItems.dividersBefore(2))
        assertEquals(2, shownItems.dividersBefore(3))
        assertEquals(2, shownItems.totalDividers())

        val subTarget = computeSubmenuTarget(
            parentTarget = rootTarget,
            sourceRow = shareRow,
            container = container,
            itemCount = shownItems.size,
            px = px,
            safeTop = 48f,
            safeBottom = 48f,
            overlapPx = 24f,
            dividerCount = shownItems.totalDividers(),
        )
        assertEquals(
            shownItems.itemsContentHeightPx(px.itemHeight, px.dividerSpace) + px.panelPadding * 2f,
            subTarget.height,
            0.001f,
        )
        val revokeRow = submenuSourceRowRect(subTarget, index = 3, px = px, headerPx = 0f, scroll = 0f, items = shownItems)
        assertEquals(subTarget.top + px.panelPadding + 3 * px.itemHeight + 2 * px.dividerSpace, revokeRow.top, 0.001f)
    }

    @Test fun composedMenuAndSubmenuRenderExactDividerMarginsWithoutDoubleDivider() {
        var expanded by mutableStateOf(true)
        val items = persistentListOf(
            MochiItem("First", divider = true),
            MochiItem("Second"),
            MochiItem(
                "Sort",
                divider = true,
                submenu = persistentListOf(
                    MochiItem("Newest", divider = true),
                    MochiItem("Oldest"),
                    MochiItem("Reset", divider = true),
                ),
            ),
        )
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPageMenuHost {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = items,
                            onItemClick = {},
                        ) { Text("More") }
                    }
                }
            }
        }

        val dividerPx = with(rule.density) { MenuDividerSpace.roundToPx().toFloat() }
        val firstBounds = rule.onNodeWithText("First").fetchSemanticsNode().boundsInRoot
        val secondBounds = rule.onNodeWithText("Second").fetchSemanticsNode().boundsInRoot
        val sortBounds = rule.onNodeWithText("Sort").fetchSemanticsNode().boundsInRoot
        assertEquals(0f, secondBounds.top - firstBounds.bottom, 0.5f)
        assertEquals(dividerPx, sortBounds.top - secondBounds.bottom, 0.5f)

        rule.onNodeWithText("Sort").performClick()
        rule.waitForIdle()
        val headerBounds = rule.onNodeWithText("Sort").fetchSemanticsNode().boundsInRoot
        val newestBounds = rule.onNodeWithText("Newest").fetchSemanticsNode().boundsInRoot
        val oldestBounds = rule.onNodeWithText("Oldest").fetchSemanticsNode().boundsInRoot
        val resetBounds = rule.onNodeWithText("Reset").fetchSemanticsNode().boundsInRoot
        assertEquals(dividerPx, newestBounds.top - headerBounds.bottom, 0.5f)
        assertEquals(0f, oldestBounds.top - newestBounds.bottom, 0.5f)
        assertEquals(dividerPx, resetBounds.top - oldestBounds.bottom, 0.5f)
    }

    @Test fun controllerHitTestSplitsDividerGapAtMidlineWithoutReturningNegativeOne() {
        val itemH = 104f
        val dividerH = 16f
        val pad = 16f
        val shownItems = listOf(
            MochiItem.submenuHeader(MochiItem("Sort")),
            MochiItem("Newest", divider = true),
            MochiItem("Oldest"),
            MochiItem("By size", divider = true),
            MochiItem("Reset", divider = true),
        )
        val contentHeight = shownItems.itemsContentHeightPx(itemH, dividerH)
        val panel = Rect(100f, 200f, 500f, 200f + contentHeight + pad * 2f)
        val controller = MochiController().apply {
            panelOnScreen = panel
            itemCount = shownItems.size
            itemHeightPx = itemH
            dividerSpacePx = dividerH
            items = shownItems
            paddingPx = pad
            contentReady = { true }
        }
        val x = panel.center.x
        val y0 = panel.top + pad

        // 多条分割线累加后各行中心与底边附近绝不错行
        assertEquals(0, controller.hitTest(Offset(x, y0 + 50f)))
        assertEquals(1, controller.hitTest(Offset(x, y0 + 120f + 50f)))
        assertEquals(2, controller.hitTest(Offset(x, y0 + 320f)))
        assertEquals(3, controller.hitTest(Offset(x, y0 + 440f)))
        assertEquals(4, controller.hitTest(Offset(x, y0 + 464f + 50f)))

        // 第 0/1 行之间的 8dp 分割线区 [104, 120]，中线 112：上半归 0，下半归 1
        assertEquals(0, controller.hitTest(Offset(x, y0 + 104.1f)))
        assertEquals(0, controller.hitTest(Offset(x, y0 + 108f)))
        assertEquals(0, controller.hitTest(Offset(x, y0 + 111.9f)))
        assertEquals(1, controller.hitTest(Offset(x, y0 + 112f)))
        assertEquals(1, controller.hitTest(Offset(x, y0 + 116f)))
        assertEquals(1, controller.hitTest(Offset(x, y0 + 119.9f)))

        // 第 2/3 行之间的 8dp 分割线区 [328, 344]，中线 336：上半归 2，下半归 3
        assertEquals(2, controller.hitTest(Offset(x, y0 + 328.1f)))
        assertEquals(2, controller.hitTest(Offset(x, y0 + 335.9f)))
        assertEquals(3, controller.hitTest(Offset(x, y0 + 336f)))
        assertEquals(3, controller.hitTest(Offset(x, y0 + 343.9f)))

        // 第 3/4 行之间的 8dp 分割线区 [448, 464]，中线 456：上半归 3，下半归 4
        assertEquals(3, controller.hitTest(Offset(x, y0 + 448.1f)))
        assertEquals(3, controller.hitTest(Offset(x, y0 + 455.9f)))
        assertEquals(4, controller.hitTest(Offset(x, y0 + 456f)))
        assertEquals(4, controller.hitTest(Offset(x, y0 + 463.9f)))

        // 从首行顶边一路滑到末行底边：hover 单调不减，任何分割线缝隙均不返回 -1
        var prev = 0
        var y = 0f
        while (y <= contentHeight) {
            controller.track(Offset(x, y0 + y))
            assertTrue("Expected hover >= 0 at contentY=$y", controller.hover >= 0)
            assertTrue("Expected monotonic hover at contentY=$y", controller.hover >= prev)
            prev = controller.hover
            y += 1f
        }
        assertEquals(4, prev)

        // 面板上下留白外侧仍正常返回 -1
        assertEquals(-1, controller.hitTest(Offset(x, y0 - 1f)))
        assertEquals(-1, controller.hitTest(Offset(x, y0 + contentHeight + 1f)))

        // 带滚动偏移时同样精确命中分割线上下半区
        val scrolledViewport = 300f
        controller.panelOnScreen = Rect(100f, 200f, 500f, 200f + scrolledViewport + pad * 2f)
        controller.maxScroll = contentHeight - scrolledViewport
        controller.scroll = 200f
        assertEquals(2, controller.hitTest(Offset(x, y0 + (335.9f - 200f))))
        assertEquals(3, controller.hitTest(Offset(x, y0 + (336f - 200f))))
    }

    private fun testMenuStyle(): MochiStyle = mochiStyle(
        MochiDropdownColors(
            buttonColor = Color.White,
            buttonContentColor = Color.Black,
            panelColor = Color.White,
            panelContentColor = Color.Black,
            selectedColor = Color.Gray,
            selectedContentColor = Color.Black,
            highlightColor = Color.LightGray,
            destructiveColor = Color.Red,
            shadowColor = Color.Black,
            glowColor = Color.White,
        ),
        MochiDropdownBehavior(),
        MochiDropdownPhysics(),
        MochiDropdownDefaults.MenuWidth,
    )
}
