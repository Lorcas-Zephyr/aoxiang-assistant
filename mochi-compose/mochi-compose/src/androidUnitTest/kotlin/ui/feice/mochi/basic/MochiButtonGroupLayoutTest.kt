// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.basic.parts.MochiGlyphs
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class MochiButtonGroupLayoutTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun threeColumnGroupIn320dpCardKeepsAllButtonsSingleLineAt48dp() {
        val sizes = arrayOfNulls<IntSize>(3)
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.width(320.dp)) {
                    MochiButtonGroup(Modifier.fillMaxWidth()) {
                        MochiButton(
                            onClick = {},
                            modifier = Modifier
                                .weight(1f)
                                .testTag("prev")
                                .onSizeChanged { sizes[0] = it },
                            style = MochiButtonStyle.Tonal,
                        ) { Text("上一个") }
                        MochiButton(
                            onClick = {},
                            modifier = Modifier
                                .weight(1f)
                                .testTag("random")
                                .onSizeChanged { sizes[1] = it },
                            style = MochiButtonStyle.Tonal,
                        ) { Text("随机变形") }
                        MochiButton(
                            onClick = {},
                            modifier = Modifier
                                .weight(1f)
                                .testTag("next")
                                .onSizeChanged { sizes[2] = it },
                            style = MochiButtonStyle.Tonal,
                        ) { Text("下一个") }
                    }
                }
            }
        }
        rule.waitForIdle()

        val expectedHeightPx = with(rule.density) { MochiButtonDefaults.Height.roundToPx() }
        assertEquals(expectedHeightPx, sizes[0]?.height)
        assertEquals(expectedHeightPx, sizes[1]?.height)
        assertEquals(expectedHeightPx, sizes[2]?.height)

        val prevLayout = rule.textLayoutOf("上一个")
        val randomLayout = rule.textLayoutOf("随机变形")
        val nextLayout = rule.textLayoutOf("下一个")
        assertEquals(1, prevLayout.lineCount)
        assertEquals(1, randomLayout.lineCount)
        assertEquals(1, nextLayout.lineCount)
        assertFalse(randomLayout.isLineEllipsized(0))
        // 弹性水平内边距让步后，4 字文案以原字号完整单行放下，无需触发缩字
        assertEquals(prevLayout.layoutInput.style.fontSize, randomLayout.layoutInput.style.fontSize)
    }

    @Test
    fun narrow260dpGroupWithLongLabelsStaysSingleLineAndEqualHeight() {
        val sizes = arrayOfNulls<IntSize>(3)
        val veryLongLabel = "这是一段超长按钮文字用于验证单行缩字后省略截断"
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.width(260.dp)) {
                    MochiButtonGroup(Modifier.fillMaxWidth()) {
                        MochiButton(
                            onClick = {},
                            modifier = Modifier
                                .weight(1f)
                                .testTag("b0")
                                .onSizeChanged { sizes[0] = it },
                            style = MochiButtonStyle.Tonal,
                        ) { Text("上一个") }
                        MochiButton(
                            onClick = {},
                            modifier = Modifier
                                .weight(1f)
                                .testTag("b1")
                                .onSizeChanged { sizes[1] = it },
                            style = MochiButtonStyle.Tonal,
                        ) { Text("随机切换多边形") }
                        MochiButton(
                            onClick = {},
                            modifier = Modifier
                                .weight(1f)
                                .testTag("b2")
                                .onSizeChanged { sizes[2] = it },
                            style = MochiButtonStyle.Tonal,
                        ) { Text(veryLongLabel) }
                    }
                }
            }
        }
        rule.waitForIdle()

        val expectedHeightPx = with(rule.density) { MochiButtonDefaults.Height.roundToPx() }
        assertEquals(expectedHeightPx, sizes[0]?.height)
        assertEquals(expectedHeightPx, sizes[1]?.height)
        assertEquals(expectedHeightPx, sizes[2]?.height)

        val r0 = rule.onNodeWithTag("b0").fetchSemanticsNode().boundsInRoot
        val r1 = rule.onNodeWithTag("b1").fetchSemanticsNode().boundsInRoot
        val r2 = rule.onNodeWithTag("b2").fetchSemanticsNode().boundsInRoot
        assertEquals(r0.top, r1.top, 0.5f)
        assertEquals(r1.top, r2.top, 0.5f)
        assertEquals(r0.bottom, r1.bottom, 0.5f)
        assertEquals(r1.bottom, r2.bottom, 0.5f)

        val mediumLayout = rule.textLayoutOf("随机切换多边形")
        val longLayout = rule.textLayoutOf(veryLongLabel)
        assertEquals(1, mediumLayout.lineCount)
        assertEquals(1, longLayout.lineCount)
        assertTrue(longLayout.isLineEllipsized(0))
    }

    @Test
    fun explicitTwoLineButtonEqualizesSiblingButtonsWhilePreservingIconButtonSize() {
        var multiSize = IntSize.Zero
        var singleSize = IntSize.Zero
        var iconSize = IntSize.Zero
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.width(320.dp)) {
                    MochiButtonGroup(Modifier.fillMaxWidth()) {
                        MochiButton(
                            onClick = {},
                            modifier = Modifier
                                .weight(1f)
                                .testTag("multi")
                                .onSizeChanged { multiSize = it },
                            style = MochiButtonStyle.Tonal,
                        ) { Text("第一行\n第二行") }
                        MochiButton(
                            onClick = {},
                            modifier = Modifier
                                .weight(1f)
                                .testTag("single")
                                .onSizeChanged { singleSize = it },
                            style = MochiButtonStyle.Filled,
                        ) { Text("确定") }
                        MochiIconButton(
                            onClick = {},
                            modifier = Modifier
                                .testTag("icon")
                                .onSizeChanged { iconSize = it },
                        ) { Box(Modifier.size(20.dp)) }
                    }
                }
            }
        }
        rule.waitForIdle()

        val defaultHeightPx = with(rule.density) { MochiButtonDefaults.Height.roundToPx() }
        val iconExpectedPx = with(rule.density) { MochiButtonDefaults.IconSize.roundToPx() }
        assertEquals(2, rule.textLayoutOf("第一行\n第二行").lineCount)
        assertTrue("Expected two-line button taller than default 48dp", multiSize.height > defaultHeightPx)
        assertEquals(multiSize.height, singleSize.height)
        assertEquals(iconExpectedPx, iconSize.width)
        assertEquals(iconExpectedPx, iconSize.height)

        val multiBounds = rule.onNodeWithTag("multi").fetchSemanticsNode().boundsInRoot
        val iconBounds = rule.onNodeWithTag("icon").fetchSemanticsNode().boundsInRoot
        assertEquals(multiBounds.center.y, iconBounds.center.y, 1f)
    }

    @Test
    fun standaloneButtonPreservesFull48dpHorizontalPaddingAndCustomPaddingIsRespected() {
        var standaloneSize = IntSize.Zero
        var bareTextSize = IntSize.Zero
        var customPadSize = IntSize.Zero
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Column {
                    Row {
                        MochiButton(
                            onClick = {},
                            modifier = Modifier.onSizeChanged { standaloneSize = it },
                        ) { Text("按钮") }
                        Text("按钮", modifier = Modifier.onSizeChanged { bareTextSize = it })
                    }
                    Box(Modifier.width(90.dp)) {
                        MochiButton(
                            onClick = {},
                            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onSizeChanged { customPadSize = it },
                        ) { Text("自定义边距测试") }
                    }
                }
            }
        }
        rule.waitForIdle()

        val expectedHorizontalPadPx = with(rule.density) { 24.dp.roundToPx() * 2 }
        val expectedHeightPx = with(rule.density) { MochiButtonDefaults.Height.roundToPx() }
        assertEquals(expectedHorizontalPadPx, standaloneSize.width - bareTextSize.width)
        assertEquals(expectedHeightPx, standaloneSize.height)
        assertEquals(with(rule.density) { 90.dp.roundToPx() }, customPadSize.width)
        assertEquals(1, rule.textLayoutOf("自定义边距测试").lineCount)
    }

    @Test
    fun unweightedThreeButtonGroupIn328dpAndLargeFontScaleStaysSingleRow() {
        val defaultSizes = arrayOfNulls<IntSize>(3)
        val scaledSizes = arrayOfNulls<IntSize>(3)
        var refScaledSingleLine = IntSize.Zero
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Column {
                    // 默认字号下 328dp（360dp 屏幕减去两侧 16dp 边距）无权重三列长中文按钮组：保持 48dp 单行高度且末列不被挤为 0
                    Box(Modifier.width(328.dp)) {
                        MochiButtonGroup(Modifier.fillMaxWidth()) {
                            MochiButton(
                                onClick = {},
                                modifier = Modifier
                                    .testTag("def0")
                                    .onSizeChanged { defaultSizes[0] = it },
                                style = MochiButtonStyle.Tonal,
                            ) { Text("加入追剧收藏清单") }
                            MochiButton(
                                onClick = {},
                                modifier = Modifier
                                    .testTag("def1")
                                    .onSizeChanged { defaultSizes[1] = it },
                                style = MochiButtonStyle.Tonal,
                            ) { Text("立即离线缓存") }
                            MochiButton(
                                onClick = {},
                                modifier = Modifier
                                    .testTag("def2")
                                    .onSizeChanged { defaultSizes[2] = it },
                                style = MochiButtonStyle.Tonal,
                            ) { Text("分享好友") }
                        }
                    }

                    // fontScale = 1.35f 下无权重三列长中文按钮组：整组同排单行，三颗按钮均有正宽度
                    val baseDensity = LocalDensity.current
                    CompositionLocalProvider(
                        LocalDensity provides Density(density = baseDensity.density, fontScale = 1.35f),
                    ) {
                        MochiButton(
                            onClick = {},
                            modifier = Modifier.onSizeChanged { refScaledSingleLine = it },
                        ) { Text("基准") }

                        Box(Modifier.width(328.dp)) {
                            MochiButtonGroup(Modifier.fillMaxWidth()) {
                                MochiButton(
                                    onClick = {},
                                    modifier = Modifier
                                        .testTag("sc0")
                                        .onSizeChanged { scaledSizes[0] = it },
                                    style = MochiButtonStyle.Tonal,
                                ) { Text("加入我的追剧清单") }
                                MochiButton(
                                    onClick = {},
                                    modifier = Modifier
                                        .testTag("sc1")
                                        .onSizeChanged { scaledSizes[1] = it },
                                    style = MochiButtonStyle.Tonal,
                                ) { Text("高速离线缓存") }
                                MochiButton(
                                    onClick = {},
                                    modifier = Modifier
                                        .testTag("sc2")
                                        .onSizeChanged { scaledSizes[2] = it },
                                    style = MochiButtonStyle.Tonal,
                                ) { Text("分享") }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val expected48Px = with(rule.density) { MochiButtonDefaults.Height.roundToPx() }
        val maxSingleLineDriftPx = with(rule.density) { 4.dp.roundToPx() }
        for (i in 0..2) {
            assertEquals(expected48Px, defaultSizes[i]?.height)
            assertTrue("Default button $i should have positive width", (defaultSizes[i]?.width ?: 0) > 0)
            assertTrue(
                "Scaled button $i height (${scaledSizes[i]?.height}) must stay single-line near ${refScaledSingleLine.height}",
                kotlin.math.abs((scaledSizes[i]?.height ?: 0) - refScaledSingleLine.height) <= maxSingleLineDriftPx,
            )
            assertTrue("Scaled button $i should have positive width", (scaledSizes[i]?.width ?: 0) > 0)
        }
        assertEquals(1, rule.textLayoutOf("加入追剧收藏清单").lineCount)
        assertEquals(1, rule.textLayoutOf("立即离线缓存").lineCount)
        assertEquals(1, rule.textLayoutOf("分享好友").lineCount)

        assertEquals(1, rule.textLayoutOf("加入我的追剧清单").lineCount)
        assertEquals(1, rule.textLayoutOf("高速离线缓存").lineCount)
        assertEquals(1, rule.textLayoutOf("分享").lineCount)
        assertFalse(rule.textLayoutOf("分享").isLineEllipsized(0))

        val s0 = rule.onNodeWithTag("sc0").fetchSemanticsNode().boundsInRoot
        val s1 = rule.onNodeWithTag("sc1").fetchSemanticsNode().boundsInRoot
        val s2 = rule.onNodeWithTag("sc2").fetchSemanticsNode().boundsInRoot
        val verticalTolerancePx = maxSingleLineDriftPx.toFloat()
        assertEquals(s0.top, s1.top, verticalTolerancePx)
        assertEquals(s1.top, s2.top, verticalTolerancePx)
        assertEquals(s0.bottom, s1.bottom, verticalTolerancePx)
        assertEquals(s1.bottom, s2.bottom, verticalTolerancePx)
        assertTrue(s0.right <= s1.left + 0.5f)
        assertTrue(s1.right <= s2.left + 0.5f)
    }

    @Test
    fun narrow150dpButtonWithLongLabelAndTrailingChevronPreservesIconWidth() {
        var buttonSize = IntSize.Zero
        var chevronSize = IntSize.Zero
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Box(Modifier.width(150.dp)) {
                    MochiButton(
                        onClick = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { buttonSize = it },
                    ) {
                        Text("查看全部剧集与花絮")
                        MochiGlyphs.Chevron(
                            tint = LocalContentColor.current,
                            modifier = Modifier.onSizeChanged { chevronSize = it },
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        val expectedHeightPx = with(rule.density) { MochiButtonDefaults.Height.roundToPx() }
        val expectedChevronPx = with(rule.density) { 14.dp.roundToPx() }
        assertEquals(expectedHeightPx, buttonSize.height)
        assertEquals(1, rule.textLayoutOf("查看全部剧集与花絮").lineCount)
        assertTrue("Expected trailing chevron width > 0", chevronSize.width > 0)
        assertEquals(expectedChevronPx, chevronSize.width)
    }

    @Test
    fun explicitMaxLinesOneInNarrowButtonShrinksFontAndEllipsizesWithoutEarlySpaceWrap() {
        val longExplicitOneLine = "这是一段超长按钮文字用于验证显式单行缩字后省略截断表现"
        val unshrunkControl = "这是一段超长按钮文字用于对照不缩字时首字宽度与可见字数"
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Column(Modifier.width(110.dp)) {
                    MochiButton(
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(longExplicitOneLine, maxLines = 1)
                    }
                    // 对照组放在 MochiButton 外部以保持原始 16sp 不缩字
                    Box(Modifier.width(86.dp)) {
                        Text(unshrunkControl, maxLines = 1)
                    }
                    MochiButton(
                        onClick = {},
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Watch 4K Ultra HD", maxLines = 1)
                    }
                }
            }
        }
        rule.waitForIdle()

        val cjkLayout = rule.textLayoutOf(longExplicitOneLine)
        val unshrunkLayout = rule.textLayoutOf(unshrunkControl)
        assertEquals(1, cjkLayout.lineCount)
        // Compose 1.8 GetTextLayoutResult semantics copies original node TextStyle into layoutInput,
        // so verify actual MultiParagraph glyph shrink via rendered glyph bounding box (< 0.88x of unshrunk)!
        val shrunkGlyphW = cjkLayout.getBoundingBox(0).width
        val unshrunkGlyphW = unshrunkLayout.getBoundingBox(0).width
        assertTrue(
            "Expected glyph width to shrink below 0.88x ($shrunkGlyphW vs $unshrunkGlyphW)",
            shrunkGlyphW < unshrunkGlyphW * 0.88f,
        )
        assertTrue("Expected clean ellipsis instead of half-glyph clip", cjkLayout.isLineEllipsized(0))

        val spacedLayout = rule.textLayoutOf("Watch 4K Ultra HD")
        assertEquals(1, spacedLayout.lineCount)
        assertTrue(
            "Expected spaced text not to wrap at first space onto hidden line 2",
            spacedLayout.getLineEnd(0, visibleEnd = true) > "Watch ".length,
        )
    }

    @Test
    fun narrow120dpHoldDropdownBarAndRemovableChipStaySingleLineAndPreserveIcons() {
        var holdSize = IntSize.Zero
        var holdIconSize = IntSize.Zero
        var dropdownSize = IntSize.Zero
        var dropdownIconSize = IntSize.Zero
        var barSize = IntSize.Zero
        var chipSize = IntSize.Zero

        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                Column(Modifier.width(120.dp)) {
                    MochiHoldButton(
                        onConfirm = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { holdSize = it },
                    ) {
                        Text("长按彻底清空观看历史")
                        MochiGlyphs.Chevron(
                            tint = LocalContentColor.current,
                            modifier = Modifier.onSizeChanged { holdIconSize = it },
                        )
                    }
                    MochiDropdown(
                        expanded = false,
                        onExpandedChange = {},
                        items = persistentListOf(MochiItem("超清 4K HDR 杜比视界")),
                        onItemClick = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { dropdownSize = it },
                    ) {
                        Text("超清 4K HDR 杜比视界")
                        Spacer(Modifier.width(6.dp))
                        MochiGlyphs.UpDown(
                            tint = LocalContentColor.current,
                            size = 13.dp,
                            modifier = Modifier.onSizeChanged { dropdownIconSize = it },
                        )
                    }
                    MochiBarButton(
                        text = "批量管理全部剧集",
                        onClick = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { barSize = it },
                    )
                    MochiRemovableChip(
                        label = "科幻悬疑高分剧集推荐",
                        onRemove = {},
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { chipSize = it },
                    )
                }
            }
        }
        rule.waitForIdle()

        assertEquals(with(rule.density) { MochiHoldButtonDefaults.Height.roundToPx() }, holdSize.height)
        assertEquals(1, rule.textLayoutOf("长按彻底清空观看历史").lineCount)
        assertTrue("HoldButton trailing icon must not be crushed", holdIconSize.width > 0)

        assertEquals(with(rule.density) { MochiDropdownDefaults.ButtonMinHeight.roundToPx() }, dropdownSize.height)
        assertEquals(1, rule.textLayoutOf("超清 4K HDR 杜比视界").lineCount)
        assertTrue("Dropdown UpDown icon must not be crushed", dropdownIconSize.width > 0)

        assertEquals(with(rule.density) { MochiButtonDefaults.BarItemSize.roundToPx() }, barSize.height)
        assertEquals(1, rule.textLayoutOf("批量管理全部剧集").lineCount)

        assertEquals(with(rule.density) { MochiChipDefaults.Height.roundToPx() }, chipSize.height)
        val chipTextLayout = rule.textLayoutOf("科幻悬疑高分剧集推荐")
        assertEquals(1, chipTextLayout.lineCount)
        // 120dp 减去左右内边距 (14+10)dp、间距 6dp 与 9dp 关闭符号，文本宽度上限不侵占关闭图标空间
        val maxChipTextWidthPx = with(rule.density) { (120.dp - 14.dp - 10.dp - 6.dp - 9.dp).roundToPx() }
        assertTrue(
            "RemovableChip text width (${chipTextLayout.size.width}) must leave room for Close glyph (<= $maxChipTextWidthPx)",
            chipTextLayout.size.width <= maxChipTextWidthPx + 1,
        )
    }

    private fun ComposeContentTestRule.textLayoutOf(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        val node = onNodeWithText(text, useUnmergedTree = true).fetchSemanticsNode()
        val invoked = node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        assertEquals(true, invoked)
        assertEquals(1, results.size)
        return results.single()
    }
}
