// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.picker

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiSheetDetent
import ui.feice.mochi.basic.MochiSheetState
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "zh-w390dp-h844dp-xhdpi")
class MochiColorPickerInteractionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun pickerSheetSwitchesSpectrumModelsAndRgbHsbSliders() {
        var picked by mutableStateOf(Color(0xFF0A84FF))
        lateinit var sheetState: MochiSheetState

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    sheetState = rememberMochiSheetState(
                        detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
                        initial = MochiSheetDetent.Large,
                    )
                    Box(Modifier.fillMaxSize())
                    MochiColorPickerSheet(
                        state = sheetState,
                        color = picked,
                        onColorChange = { picked = it },
                    )
                }
            }
        }
        rule.runOnIdle { sheetState.show() }
        rule.waitForIdle()

        // 顶部分段标签必须为「网格 / 色谱 / 滑块」
        rule.onNodeWithText("网格").assertExists()
        rule.onNodeWithText("色谱").assertExists()
        rule.onNodeWithText("滑块").assertExists()

        // 切入「色谱」：验证 HSB / HSL / HCT / Lab / LCH 五个模型标签齐全
        rule.onNodeWithText("色谱").performTouchInput { click() }
        rule.waitForIdle()
        for (label in listOf("HSB", "HSL", "HCT", "Lab", "LCH")) {
            rule.onNodeWithText(label).assertExists()
        }
        rule.onNodeWithText("HSL").performTouchInput { click() }
        rule.waitForIdle()
        rule.onNodeWithText("HCT").performTouchInput { click(Offset(centerX, bottom + 120f)) }
        rule.waitForIdle()
        assertNotEquals(Color(0xFF0A84FF).toArgb(), picked.toArgb())

        // 切入「滑块」：验证 RGB 与 HSB 二级切换
        rule.onNodeWithText("滑块").performTouchInput { click() }
        rule.waitForIdle()
        rule.onNodeWithText("RGB").assertExists()
        rule.onNodeWithText("HSB").assertExists()
        rule.onNodeWithText("红").assertExists()
        rule.onNodeWithText("绿").assertExists()
        rule.onNodeWithText("蓝").assertExists()

        rule.onNodeWithText("HSB").performTouchInput { click() }
        rule.waitForIdle()
        rule.onNodeWithText("色相").assertExists()
        rule.onNodeWithText("饱和度").assertExists()
        rule.onNodeWithText("明度").assertExists()
    }

    @Test
    fun channelSliderTrackTapJumpsDirectlyWithoutDrag() {
        var picked by mutableStateOf(Color(0f, 0f, 0f, 1f))
        lateinit var sheetState: MochiSheetState

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    sheetState = rememberMochiSheetState(
                        detents = listOf(MochiSheetDetent.Large),
                        initial = MochiSheetDetent.Large,
                    )
                    Box(Modifier.fillMaxSize())
                    MochiColorPickerSheet(
                        state = sheetState,
                        color = picked,
                        onColorChange = { picked = it },
                        supportsAlpha = false,
                    )
                }
            }
        }
        rule.runOnIdle { sheetState.show() }
        rule.waitForIdle()

        rule.onNodeWithText("滑块").performTouchInput { click() }
        rule.waitForIdle()

        val sliders = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        sliders[0].performTouchInput {
            click(Offset(width * 0.82f, centerY))
        }
        rule.waitForIdle()
        assertTrue("轻点空白轨道应直接跳达高值区间，实际 red=${picked.red}", picked.red > 0.65f)
    }

    @Test
    fun hexInputAndInitialColorRevertWorkCleanly() {
        val initial = Color(0xFF0A84FF)
        var picked by mutableStateOf(initial)
        lateinit var sheetState: MochiSheetState

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    sheetState = rememberMochiSheetState(
                        detents = listOf(MochiSheetDetent.Large),
                        initial = MochiSheetDetent.Large,
                    )
                    Box(Modifier.fillMaxSize())
                    MochiColorPickerSheet(
                        state = sheetState,
                        color = picked,
                        onColorChange = { picked = it },
                    )
                }
            }
        }
        rule.runOnIdle { sheetState.show() }
        rule.waitForIdle()

        // 初始未改色时不暴露「还原初始颜色」按钮
        assertEquals(0, rule.onAllNodesWithContentDescription("还原初始颜色").fetchSemanticsNodes().size)

        // 1. 输入带 # 的小写 6 位十六进制：实时大写清洗并立即生效
        val hexNode = rule.onNodeWithTag("mochiColorHexInput")
        hexNode.performTextReplacement("#ff3b30")
        rule.waitForIdle()
        assertEquals(0xFFFF3B30.toInt(), picked.toArgb())

        // 2. 输入 3 位简写并在软键盘回车提交：展开为 RRGGBB
        hexNode.performTextReplacement("0f8")
        rule.waitForIdle()
        // 半成品未回车前不应覆盖已生效色值
        assertEquals(0xFFFF3B30.toInt(), picked.toArgb())
        hexNode.performImeAction()
        rule.waitForIdle()
        assertEquals(0xFF00FF88.toInt(), picked.toArgb())

        // 3. 输入非法长度后回车失焦：保持有效颜色并回退格式化文本
        hexNode.performTextReplacement("12")
        rule.waitForIdle()
        hexNode.performImeAction()
        rule.waitForIdle()
        assertEquals(0xFF00FF88.toInt(), picked.toArgb())
        val revertedText = hexNode.fetchSemanticsNode().config[SemanticsProperties.EditableText].text
        assertEquals("00FF88", revertedText)

        // 4. 点按双半预览块左半「还原初始颜色」一键恢复打开面板时的初始色
        rule.onNodeWithContentDescription("还原初始颜色").performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(initial.toArgb(), picked.toArgb())
        assertEquals(0, rule.onAllNodesWithContentDescription("还原初始颜色").fetchSemanticsNodes().size)

        rule.onNodeWithContentDescription("关闭").performTouchInput { click() }
        rule.waitForIdle()
    }

    @Test
    fun colorWellDeduplicatesRecentsByArgb() {
        var color by mutableStateOf(Color(0xFF0A84FF))

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize()) {
                        MochiColorWell(
                            color = color,
                            onColorChange = { color = it },
                            title = "强调色",
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        // 第一次打开并关闭，记入 1 条最近使用
        rule.onNodeWithContentDescription("强调色").performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(0, rule.onAllNodesWithContentDescription("最近使用颜色").fetchSemanticsNodes().size)
        rule.onNodeWithContentDescription("关闭").performTouchInput { click() }
        rule.waitForIdle()

        // 第二次保持同 ARGB 颜色打开再关闭，去重后仍只保留 1 条
        rule.onNodeWithContentDescription("强调色").performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(1, rule.onAllNodesWithContentDescription("最近使用颜色").fetchSemanticsNodes().size)
        rule.onNodeWithContentDescription("关闭").performTouchInput { click() }
        rule.waitForIdle()

        rule.onNodeWithContentDescription("强调色").performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(1, rule.onAllNodesWithContentDescription("最近使用颜色").fetchSemanticsNodes().size)
    }

    @Test
    fun seedPaletteDoesNotOverwriteSelectedPresetWhenCustomSheetClosesUnmodified() {
        val firstPreset = MochiSeedPaletteDefaults.Seeds[0]
        var selected: Color? by mutableStateOf(firstPreset)

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize()) {
                        MochiSeedPalette(
                            selected = selected,
                            onSelect = { selected = it },
                            modifier = Modifier.width(340.dp),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()

        // 1. 首次点开自定义面板未修改直接关闭：保持预设色不变
        rule.onNodeWithContentDescription("自定义颜色").performTouchInput { click() }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("关闭").performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(firstPreset.toArgb(), selected?.toArgb())

        // 2. 点开自定义面板修改为自定义色后关闭：提交新自定义色
        rule.onNodeWithContentDescription("自定义颜色").performTouchInput { click() }
        rule.waitForIdle()
        val hexNode = rule.onNodeWithTag("mochiColorHexInput")
        hexNode.performTouchInput { click() }
        rule.waitForIdle()
        hexNode.performTextReplacement("E91E63")
        rule.waitForIdle()
        rule.onNodeWithContentDescription("关闭").performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(0xFFE91E63.toInt(), selected?.toArgb())

        // 3. 切回第 0 个预设种子色
        val swatches = rule.onAllNodesWithContentDescription("主题色")
        swatches[0].performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(firstPreset.toArgb(), selected?.toArgb())

        // 4. 再次点开末尾自定义色块（此时已有旧草稿 E91E63），但未做任何修改直接关闭：绝不能把预设色覆盖回旧草稿色
        val totalSwatches = swatches.fetchSemanticsNodes().size
        swatches[totalSwatches - 1].performTouchInput { click() }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("关闭").performTouchInput { click() }
        rule.waitForIdle()
        assertEquals("未修改关闭面板时不得把已选预设色覆盖回旧草稿色", firstPreset.toArgb(), selected?.toArgb())
    }

    @Test
    @Config(sdk = [35], qualifiers = "zh-w900dp-h360dp-land-xhdpi")
    fun colorPickerSheetReachesHexAndPresetsInShortLandscapeWindow() {
        var color by mutableStateOf(Color(0xFF0A84FF))
        val presetA = Color(0xFFFF9500)
        val presetB = Color(0xFFAF52DE)
        lateinit var sheetState: MochiSheetState

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    sheetState = rememberMochiSheetState(
                        detents = listOf(MochiSheetDetent.Medium, MochiSheetDetent.Large),
                        initial = MochiSheetDetent.Large,
                    )
                    Box(Modifier.fillMaxSize()) {
                        MochiColorWell(
                            state = sheetState,
                            color = color,
                            onColorChange = { color = it },
                            title = "强调色",
                            presets = listOf(presetA, presetB),
                        )
                    }
                }
            }
        }
        rule.runOnIdle { sheetState.show() }
        rule.waitForIdle()

        rule.onNodeWithText("网格").assertExists()
        val hexNode = rule.onNodeWithTag("mochiColorHexInput")
        hexNode.performScrollTo()
        rule.waitForIdle()
        hexNode.performTextReplacement("0x8034C759")
        rule.waitForIdle()
        assertEquals(0x8034C759.toInt(), color.toArgb())

        val swatches = rule.onAllNodesWithContentDescription("最近使用颜色")
        assertEquals(2, swatches.fetchSemanticsNodes().size)
        swatches[0].performScrollTo().performTouchInput { click() }
        rule.waitForIdle()
        assertEquals(presetA.toArgb(), color.toArgb())
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-w390dp-h844dp-xhdpi")
    fun englishLocaleLocalizesHueRevertAndHexDescriptions() {
        var picked by mutableStateOf(Color(0xFF0A84FF))
        lateinit var sheetState: MochiSheetState

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    sheetState = rememberMochiSheetState(
                        detents = listOf(MochiSheetDetent.Large),
                        initial = MochiSheetDetent.Large,
                    )
                    Box(Modifier.fillMaxSize())
                    MochiColorPickerSheet(
                        state = sheetState,
                        color = picked,
                        onColorChange = { picked = it },
                    )
                }
            }
        }
        rule.runOnIdle { sheetState.show() }
        rule.waitForIdle()

        rule.onNodeWithText("Spectrum").performTouchInput { click() }
        rule.waitForIdle()
        rule.onNodeWithText("Hue").assertExists()

        rule.onNodeWithText("Sliders").performTouchInput { click() }
        rule.waitForIdle()
        rule.onNodeWithText("HSB").performTouchInput { click() }
        rule.waitForIdle()
        rule.onNodeWithText("Hue").assertExists()
        rule.onNodeWithText("Saturation").assertExists()
        rule.onNodeWithText("Lightness").assertExists()

        val hexNode = rule.onNodeWithContentDescription("Hex color value")
        hexNode.performTextReplacement("#FF3B30")
        rule.waitForIdle()
        rule.onNodeWithContentDescription("Revert to initial color").assertExists()
    }
}
