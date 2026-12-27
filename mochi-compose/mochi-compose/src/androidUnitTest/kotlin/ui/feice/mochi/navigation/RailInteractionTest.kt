// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.TabBarLink
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w920dp-h860dp-land-mdpi")
class RailInteractionTest {
    @get:Rule val rule = createComposeRule()

    private fun frames(count: Int) {
        repeat(count) {
            Snapshot.sendApplyNotifications()
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
    }

    private val tabs = persistentListOf(
        MochiTabItem("One") {},
        MochiTabItem("Two") {},
        MochiTabItem("Three") {},
        MochiTabItem("Four") {},
    )

    @Test
    fun slidingFromAnotherCellCommitsOnceAtFractionalDensity() {
        var page by mutableIntStateOf(0)
        val commits = mutableListOf<Int>()
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                CompositionLocalProvider(LocalDensity provides Density(2.625f)) {
                    MochiNavigationRail(tabs, page, {
                        page = it
                        commits.add(it)
                    }, Modifier.height(300.dp).testTag("rail"))
                }
            }
        }
        rule.onNodeWithTag("rail").performTouchInput {
            swipe(Offset(centerX, centerY - 84f), Offset(centerX, centerY + 252f), 320)
        }
        rule.onNodeWithText("Four").assertIsSelected()
        rule.runOnIdle { assertEquals(listOf(3), commits) }
    }

    @Test
    fun disabledAndUnselectedRailDoNotPickFirstItem() {
        var page by mutableIntStateOf(-1)
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiNavigationRail(tabs, page, { page = it }, Modifier.height(310.dp).testTag("rail"), enabled = false)
            }
        }
        rule.onNodeWithTag("rail").performTouchInput {
            swipe(Offset(centerX, centerY - 90f), Offset(centerX, centerY + 90f), 220)
        }
        rule.runOnIdle { assertEquals(-1, page) }
    }

    @Test
    fun resizeReversesBeforeSettlingAndRebuildKeepsTheSelectedPage() {
        var wide by mutableStateOf(false)
        val restore = StateRestorationTester(rule)
        restore.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiTabScaffold(tabs, adaptiveNavigation = wide, modifier = Modifier.size(800.dp, 420.dp)) {
                    Box(Modifier.fillMaxSize().testTag("page$it"))
                }
            }
        }
        fun bodyWidth() = rule.onNodeWithTag("page0").fetchSemanticsNode().size.width
        val initial = bodyWidth()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { wide = true }
        frames(6)
        val middle = bodyWidth()
        assertTrue("initial=$initial middle=$middle", middle in (initial - 87) until initial)
        rule.runOnIdle { wide = false }
        frames(1)
        assertTrue(bodyWidth() < initial)
        rule.runOnIdle { wide = true }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        assertEquals(initial - 88, bodyWidth())
        rule.onNodeWithText("Three").performClick()
        rule.onNodeWithTag("page2").assertIsDisplayed()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { wide = false }
        frames(5)
        restore.emulateSavedInstanceStateRestore()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithTag("page2").assertIsDisplayed()
        rule.runOnIdle { wide = true }
        rule.onNodeWithText("Three").assertIsSelected()
    }

    @Test
    fun dragCanInterruptThePreviousSelectionAndReleaseTheWarmupLayer() {
        var target by mutableIntStateOf(0)
        val link = TabBarLink(0)
        val pages = listOf(0, 1, 2)
        val commits = mutableListOf<Int>()
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiTabPageTransition(
                    targetState = target,
                    pages = pages,
                    onPageChange = {
                        target = it
                        commits.add(it)
                    },
                    background = Color.Black,
                    modifier = Modifier.size(400.dp, 300.dp).testTag("host"),
                    link = link,
                    linkIndex = { it },
                ) { page ->
                    Box(Modifier.fillMaxSize().testTag("page$page"))
                }
            }
        }
        rule.mainClock.autoAdvance = false
        rule.runOnIdle { target = 1 }
        frames(6)
        rule.onNodeWithTag("page1").assertExists()
        rule.onNodeWithTag("host").performTouchInput {
            swipe(Offset(width * 0.92f, centerY), Offset(width * 0.08f, centerY), 210)
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf(2), commits)
            assertEquals(2, link.started)
            assertEquals(-1, link.pending)
            assertTrue(link.swipe.isNaN())
        }
        rule.onNodeWithTag("page2").assertIsDisplayed()
        rule.onNodeWithTag("page1").assertIsNotDisplayed()
        rule.onNodeWithTag("page0").assertIsNotDisplayed()
    }

    @Test
    fun shrinkingTheTabListNeverCallsContentWithAStaleIndex() {
        var items by mutableStateOf(tabs)
        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiTabScaffold(items, Modifier.size(800.dp, 400.dp)) { index ->
                    Box(Modifier.fillMaxSize().testTag(items[index].label))
                }
            }
        }
        rule.onNodeWithText("Four").performClick()
        rule.onNodeWithTag("Four").assertIsDisplayed()
        rule.runOnIdle { items = persistentListOf(tabs.first()) }
        rule.onNodeWithTag("One").assertIsDisplayed()
        rule.runOnIdle { items = persistentListOf() }
        rule.waitForIdle()
    }

    @Test
    fun railSupportsAllConfigurableModesRapidClicksAndMidFlightInterruption() {
        var selected by mutableIntStateOf(0)
        var style by mutableStateOf(MochiNavigationRailDefaults.Style)
        var indicator by mutableStateOf(MochiNavigationRailDefaults.Indicator)
        var solidSelected by mutableStateOf(MochiNavigationRailDefaults.SolidSelected)
        var behavior by mutableStateOf(MochiTabBarDefaults.behavior())

        rule.setContent {
            MochiTheme(systemBarAppearance = false) {
                MochiNavigationRail(
                    items = tabs,
                    selectedIndex = selected,
                    onSelect = { selected = it },
                    modifier = Modifier.height(360.dp).testTag("railModes"),
                    behavior = behavior,
                    style = style,
                    indicator = indicator,
                    solidSelected = solidSelected,
                    dividersAfter = setOf(1),
                )
            }
        }

        // 跨多项点击并在飞行中途打断改点另一项
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Four").performClick()
        frames(4)
        assertEquals(3, selected)
        rule.onNodeWithText("Two").performClick()
        frames(3)
        assertEquals(1, selected)
        rule.onNodeWithText("Three").performClick()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithText("Three").assertIsSelected()
        assertEquals(2, selected)

        // 依次切换 Floating、Pill、非实心、仅选中文字与仅图标，验证状态与无障碍语义全程连贯
        rule.runOnIdle {
            style = MochiNavigationRailStyle.Floating
            indicator = MochiNavigationRailIndicator.Pill
            solidSelected = false
            behavior = MochiTabBarDefaults.behavior(selectedLabelOnly = true)
        }
        rule.waitForIdle()
        rule.onNodeWithText("Three").assertIsSelected()

        rule.runOnIdle {
            behavior = MochiTabBarDefaults.iconOnlyBehavior()
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("One")
            .assertContentDescriptionEquals("One")
            .performClick()
            .assertIsSelected()
        assertEquals(0, selected)
    }

    @Test
    fun androidHeldPressGlowIsolatesToPressedItemWithoutLightingEntireRail() {
        val prevLevel = MochiGraphics.level
        MochiGraphics.level = MochiGraphicsLevel.Mid
        try {
            runAndroidHeldPressGlowTest()
        } finally {
            MochiGraphics.level = prevLevel
        }
    }

    private fun runAndroidHeldPressGlowTest() {
        var hostView: View? = null
        var bg = Color.Black
        val darkTabs = persistentListOf(
            MochiTabItem("主页") { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) },
            MochiTabItem("发现") { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) },
            MochiTabItem("资料库") { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) },
            MochiTabItem("收藏") { tint -> Box(Modifier.size(20.dp).background(tint, CircleShape)) },
        )
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                    hostView = LocalView.current
                    bg = MochiDefaults.groupedBackground()
                    Row(Modifier.size(220.dp, 460.dp).background(bg)) {
                        MochiNavigationRail(
                            items = darkTabs,
                            selectedIndex = 0,
                            onSelect = {},
                            modifier = Modifier.fillMaxHeight().testTag("androidGlowRail"),
                            preset = MochiNavigationRailDefaults.PillPreset,
                        )
                        Box(Modifier.weight(1f).fillMaxHeight())
                    }
                }
            }
        }
        rule.waitForIdle()
        val view = checkNotNull(hostView)
        val restBmp = captureViewBitmap(view, bg)
        val restPixels = restBmp.asImageBitmap().toPixelMap()
        // 验证静止帧真正光栅化出了首项实心胶囊（绝非全黑空缓冲）
        val topPillSample = restPixels[52, 56]
        assertTrue(
            "Expected visible selected pill at item 0 on Android, got $topPillSample vs bg=$bg",
            topPillSample.red > bg.red + 0.05f || topPillSample.green > bg.green + 0.05f || topPillSample.blue > bg.blue + 0.05f,
        )

        rule.mainClock.autoAdvance = false
        // 1. 按住侧栏下方空白区 (@2x: x=88px, y=760px)：不得整条发光，也不得拽走第 0 项胶囊
        rule.onNodeWithTag("androidGlowRail").performTouchInput {
            down(Offset(88f, 760f))
        }
        frames(14)
        val emptyHeldBmp = captureViewBitmap(view, bg)
        val emptyHeldPixels = emptyHeldBmp.asImageBitmap().toPixelMap()
        assertEquals("Empty lower rail press must not light up lower strip on Android", restPixels[88, 760], emptyHeldPixels[88, 760])
        assertEquals("Empty lower rail press must not move top capsule on Android", restPixels[52, 56], emptyHeldPixels[52, 56])
        rule.onNodeWithTag("androidGlowRail").performTouchInput { up() }
        frames(10)

        // 2. 按住第 1 项「发现」(@2x: x=88px, y=176px)：仅被按项胶囊亮起跟手，下半空白条带与未按项保持零高光泄漏
        rule.onNodeWithTag("androidGlowRail").performTouchInput {
            down(Offset(88f, 176f))
        }
        frames(16)
        val heldBmp = captureViewBitmap(view, bg)
        val heldPixels: PixelMap = heldBmp.asImageBitmap().toPixelMap()
        val heldItem1Sample = heldPixels[52, 176]
        assertTrue(
            "Expected pressed item 1 capsule & glow visible on Android, got $heldItem1Sample vs bg=$bg",
            heldItem1Sample.red > bg.red + 0.05f || heldItem1Sample.green > bg.green + 0.05f || heldItem1Sample.blue > bg.blue + 0.05f,
        )
        assertEquals("Held item 1 must never leak glow to lower rail strip on Android", restPixels[88, 760], heldPixels[88, 760])
        assertEquals("Held item 1 must never leak glow to item 3 on Android", restPixels[40, 420], heldPixels[40, 420])

        val outDir = File("../artifacts/rail15")
        if (outDir.parentFile?.exists() == true) {
            outDir.mkdirs()
            val sheet = stitchAndroidPressComparison(restBmp, heldBmp, emptyHeldBmp)
            FileOutputStream(File(outDir, "step7-press-held-android.jpg")).use { fos ->
                sheet.compress(Bitmap.CompressFormat.JPEG, 92, fos)
            }
        }
        rule.onNodeWithTag("androidGlowRail").performTouchInput { up() }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    private fun captureViewBitmap(hostView: View, bgColor: Color): Bitmap {
        var out: Bitmap? = null
        rule.runOnIdle {
            val w = max(hostView.width, 1)
            val h = max(hostView.height, 1)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.drawColor(bgColor.toArgb())
            hostView.draw(canvas)
            out = bmp
        }
        return checkNotNull(out)
    }

    private fun stitchAndroidPressComparison(rest: Bitmap, heldItem1: Bitmap, heldEmpty: Bitmap): Bitmap {
        val cropW = minOf(260, rest.width)
        val cropH = minOf(880, rest.height)
        val pad = 24
        val gap = 20
        val headerH = 64
        val totalW = pad * 2 + cropW * 3 + gap * 2
        val totalH = pad * 2 + headerH + cropH
        val sheet = Bitmap.createBitmap(totalW, totalH, Bitmap.Config.ARGB_8888)
        val c = Canvas(sheet)
        c.drawColor(0xFF15181B.toInt())
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE6ECF2.toInt()
            textSize = 22f
            isFakeBoldText = true
        }
        val borderPaint = Paint().apply {
            color = 0xFF424B54.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val panels = listOf(
            "Android 静止基准" to rest,
            "按住「发现」(单条跟手)" to heldItem1,
            "按住空白区 (零发光)" to heldEmpty,
        )
        panels.forEachIndexed { idx, (label, bmp) ->
            val x = pad + idx * (cropW + gap)
            val y = pad + headerH
            c.drawText(label, x.toFloat() + 4f, (pad + 38).toFloat(), titlePaint)
            val sub = Bitmap.createBitmap(bmp, 0, 0, cropW, cropH)
            c.drawBitmap(sub, x.toFloat(), y.toFloat(), null)
            c.drawRect(x - 1f, y - 1f, (x + cropW + 1).toFloat(), (y + cropH + 1).toFloat(), borderPaint)
        }
        return sheet
    }
}
