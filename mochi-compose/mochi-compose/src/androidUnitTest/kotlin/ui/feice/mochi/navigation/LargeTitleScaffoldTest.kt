// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiOpticalLeading

@RunWith(RobolectricTestRunner::class)
// 这里验证展开大标题的对齐和下拉缩放，低窗口的紧凑标题另见 WideScreenTest。
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class LargeTitleScaffoldTest {
    @get:Rule val rule = createComposeRule()

    @Test
    @Config(sdk = [35], qualifiers = "w1133dp-h744dp-land-mdpi")
    fun sidebarResizingKeepsTheReadableWidthOnEveryMeasure() {
        var paneWidth by mutableStateOf(1133.dp)
        val widths = mutableListOf<Int>()
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                MochiLazyCompactTitleScaffold(title = "Title", modifier = Modifier.width(paneWidth).testTag("pane")) {
                    item {
                        Box(Modifier.fillMaxWidth().onSizeChanged { widths.add(it.width) }.padding(8.dp))
                    }
                }
            }
        }
        val pane = rule.onNodeWithTag("pane")
        pane.assertWidthIsEqualTo(1133.dp)
        rule.runOnIdle { paneWidth = 811.dp }
        pane.assertWidthIsEqualTo(811.dp)
        rule.runOnIdle { paneWidth = 1133.dp }
        pane.assertWidthIsEqualTo(1133.dp)
        // 正文宽度上限包含两侧页边距，顶栏控件有独立的宽度上限。
        val expected = with(rule.density) {
            MochiDefaults.ContentMaxWidth.roundToPx() - 2 * MochiDefaults.PageHorizontalPadding.roundToPx()
        }
        assertTrue("Unexpected body widths: $widths", widths.isNotEmpty() && widths.all { kotlin.math.abs(it - expected) <= 1 })
    }

    @Test
    fun largeTitleScaffoldAlignsWithListSectionInLtrAndRtl() {
        var dir by mutableStateOf(LayoutDirection.Ltr)
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    ProvideMochiOverscroll {
                        MochiLargeTitleScaffold(
                            title = "Large Title",
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("scaffold"),
                        ) {
                            MochiListSection(
                                modifier = Modifier.testTag("section"),
                                header = "General",
                            ) {
                                MochiListRow("Item 1")
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val marginPx = with(rule.density) { 16.dp.toPx() }
        val sectionLtr = rule.onNodeWithTag("section").fetchSemanticsNode().boundsInRoot
        val titleNodeLtr = rule.largeTitleNode("Large Title")
        val shiftPx = rule.opticalShiftPx(titleNodeLtr)
        assertEquals(marginPx, sectionLtr.left, 0.5f)
        // 大标题布局左边界（还原 -0.04em 光学偏移后）严格落在 16.dp，与下方分组卡片左外边对齐
        assertEquals(marginPx, titleNodeLtr.boundsInRoot.left + shiftPx, 0.5f)
        assertEquals(sectionLtr.left, titleNodeLtr.boundsInRoot.left + shiftPx, 0.5f)

        rule.runOnIdle { dir = LayoutDirection.Rtl }
        rule.waitForIdle()

        val scaffoldRtl = rule.onNodeWithTag("scaffold").fetchSemanticsNode().boundsInRoot
        val sectionRtl = rule.onNodeWithTag("section").fetchSemanticsNode().boundsInRoot
        val titleNodeRtl = rule.largeTitleNode("Large Title")
        assertEquals(scaffoldRtl.right - marginPx, sectionRtl.right, 0.5f)
        // RTL 下大标题布局右边界落在右外边 - 16.dp，光学偏移方向翻转为 +0.04em
        assertEquals(sectionRtl.right, titleNodeRtl.boundsInRoot.right - shiftPx, 0.5f)
    }

    @Test
    fun lazyLargeTitleScaffoldAlignsWithListSectionInLtrAndRtl() {
        var dir by mutableStateOf(LayoutDirection.Ltr)
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    ProvideMochiOverscroll {
                        MochiLazyLargeTitleScaffold(
                            title = "Lazy Title",
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("scaffold"),
                        ) {
                            item {
                                MochiListSection(
                                    modifier = Modifier.testTag("section"),
                                    header = "General",
                                ) {
                                    MochiListRow("Item 1")
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val marginPx = with(rule.density) { 16.dp.toPx() }
        val sectionLtr = rule.onNodeWithTag("section").fetchSemanticsNode().boundsInRoot
        val titleNodeLtr = rule.largeTitleNode("Lazy Title")
        val shiftPx = rule.opticalShiftPx(titleNodeLtr)
        assertEquals(marginPx, sectionLtr.left, 0.5f)
        assertEquals(marginPx, titleNodeLtr.boundsInRoot.left + shiftPx, 0.5f)
        assertEquals(sectionLtr.left, titleNodeLtr.boundsInRoot.left + shiftPx, 0.5f)

        rule.runOnIdle { dir = LayoutDirection.Rtl }
        rule.waitForIdle()

        val scaffoldRtl = rule.onNodeWithTag("scaffold").fetchSemanticsNode().boundsInRoot
        val sectionRtl = rule.onNodeWithTag("section").fetchSemanticsNode().boundsInRoot
        val titleNodeRtl = rule.largeTitleNode("Lazy Title")
        assertEquals(scaffoldRtl.right - marginPx, sectionRtl.right, 0.5f)
        assertEquals(sectionRtl.right, titleNodeRtl.boundsInRoot.right - shiftPx, 0.5f)
    }

    @Test
    fun mochiOpticalLeadingShiftsLeftInLtrAndRightInRtl() {
        var dir by mutableStateOf(LayoutDirection.Ltr)
        val testStyle = TextStyle(fontSize = 50.sp)
        rule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides dir) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                    ) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                            Text(
                                "Heading",
                                style = testStyle,
                                modifier = Modifier.testTag("plain"),
                            )
                        }
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopStart) {
                            Text(
                                "Heading",
                                style = testStyle,
                                modifier = Modifier
                                    .mochiOpticalLeading(testStyle)
                                    .testTag("optical"),
                            )
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val expectedDx = with(rule.density) { (testStyle.fontSize.toPx() * 0.04f).roundToInt() }
        assertTrue("Expected positive optical leading shift, got $expectedDx", expectedDx > 0)

        val plainLtr = rule.onNodeWithTag("plain").fetchSemanticsNode().boundsInRoot
        val opticalLtr = rule.onNodeWithTag("optical").fetchSemanticsNode().boundsInRoot
        assertEquals(plainLtr.left - expectedDx, opticalLtr.left, 0.5f)

        rule.runOnIdle { dir = LayoutDirection.Rtl }
        rule.waitForIdle()

        val plainRtl = rule.onNodeWithTag("plain").fetchSemanticsNode().boundsInRoot
        val opticalRtl = rule.onNodeWithTag("optical").fetchSemanticsNode().boundsInRoot
        assertEquals(plainRtl.right + expectedDx, opticalRtl.right, 0.5f)
    }

    @Test
    fun shortLargeTitleScaffoldScalesOnPullDownAndRecoversOnRelease() {
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                ProvideMochiOverscroll {
                    MochiLargeTitleScaffold(
                        title = "Settings",
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("scaffold"),
                    ) {
                        MochiListSection {
                            MochiListRow("Row 1")
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val rest = rule.largeTitleNode("Settings").boundsInRoot

        rule.onNodeWithTag("scaffold").performTouchInput {
            down(center)
            repeat(6) { moveBy(Offset(0f, 40f)) }
        }
        rule.waitForIdle()

        val pulled = rule.largeTitleNode("Settings").boundsInRoot
        val scaleW = pulled.width / rest.width
        val scaleH = pulled.height / rest.height
        assertTrue("Expected width scale in (1.03, 1.13], got $scaleW", scaleW > 1.03f && scaleW <= 1.13f)
        assertTrue("Expected height scale in (1.03, 1.13], got $scaleH", scaleH > 1.03f && scaleH <= 1.13f)
        assertEquals("Leading left edge must stay anchored during pull", rest.left, pulled.left, 0.5f)

        rule.onNodeWithTag("scaffold").performTouchInput {
            up()
        }
        rule.waitForIdle()

        val settled = rule.largeTitleNode("Settings").boundsInRoot
        assertEquals(rest.width, settled.width, 0.5f)
        assertEquals(rest.height, settled.height, 0.5f)
        assertEquals(rest.left, settled.left, 0.5f)
        assertEquals(rest.top, settled.top, 0.5f)
    }

    @Test
    fun shortLazyLargeTitleScaffoldScalesOnPullDownAndRecoversOnRelease() {
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                ProvideMochiOverscroll {
                    MochiLazyLargeTitleScaffold(
                        title = "Components",
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("scaffold"),
                    ) {
                        item {
                            MochiListSection {
                                MochiListRow("Row 1")
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val rest = rule.largeTitleNode("Components").boundsInRoot

        rule.onNodeWithTag("scaffold").performTouchInput {
            down(center)
            repeat(6) { moveBy(Offset(0f, 40f)) }
        }
        rule.waitForIdle()

        val pulled = rule.largeTitleNode("Components").boundsInRoot
        val scaleW = pulled.width / rest.width
        val scaleH = pulled.height / rest.height
        assertTrue("Expected width scale in (1.03, 1.13], got $scaleW", scaleW > 1.03f && scaleW <= 1.13f)
        assertTrue("Expected height scale in (1.03, 1.13], got $scaleH", scaleH > 1.03f && scaleH <= 1.13f)
        assertEquals("Leading left edge must stay anchored during pull", rest.left, pulled.left, 0.5f)

        rule.onNodeWithTag("scaffold").performTouchInput {
            up()
        }
        rule.waitForIdle()

        val settled = rule.largeTitleNode("Components").boundsInRoot
        assertEquals(rest.width, settled.width, 0.5f)
        assertEquals(rest.height, settled.height, 0.5f)
        assertEquals(rest.left, settled.left, 0.5f)
        assertEquals(rest.top, settled.top, 0.5f)
    }

    private fun ComposeContentTestRule.largeTitleNode(title: String): SemanticsNode {
        val nodes = onAllNodesWithText(title, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Expected nodes with text '$title'", nodes.isNotEmpty())
        return nodes.maxBy { node ->
            val results = mutableListOf<TextLayoutResult>()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            results.firstOrNull()?.layoutInput?.style?.fontSize?.value ?: 0f
        }
    }

    private fun ComposeContentTestRule.opticalShiftPx(node: SemanticsNode): Float {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        val fontSize = results.single().layoutInput.style.fontSize
        return with(density) { fontSize.toPx() * 0.04f }
    }
}
