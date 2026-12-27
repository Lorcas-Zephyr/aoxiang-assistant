// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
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
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h915dp-xxhdpi")
class MochiRadialMenuTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun outerRimAndInnerRingBothRequireFullDwellMillisWithProgressFeedback() {
        assertEquals(420L, MochiRadialMenuDefaults.DwellMillis)
        lateinit var radialState: MochiRadialMenuState
        var selectedId: String? = null
        val items = persistentListOf(
            MochiRadialItem(
                "g-top",
                "画面",
                children = persistentListOf(
                    MochiRadialItem("c-top", "60 FPS"),
                    MochiRadialItem("c-right", "120 FPS"),
                ),
            ),
            MochiRadialItem("leaf-right", "键盘"),
            MochiRadialItem(
                "g-bottom",
                "鼠标",
                children = persistentListOf(
                    MochiRadialItem("m-1", "右键"),
                ),
            ),
            MochiRadialItem("leaf-left", "断开"),
        )

        try {
            rule.mainClock.autoAdvance = false
            rule.setContent {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                        radialState = rememberMochiRadialMenuState()
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Box(
                                Modifier
                                    .size(48.dp)
                                    .testTag("radialAnchor")
                                    .mochiRadialMenuAnchor(radialState),
                            )
                        }
                        MochiRadialMenu(
                            state = radialState,
                            items = items,
                            onSelect = { selectedId = it.id },
                        )
                    }
                }
            }
            rule.mainClock.advanceTimeBy(32L)
            rule.waitForIdle()

            val outerUp = Offset(0f, -with(rule.density) { 165.dp.toPx() })
            val outerRight = Offset(with(rule.density) { 165.dp.toPx() }, 0f)
            val innerDown = Offset(0f, with(rule.density) { 84.dp.toPx() })

            // 1) 直接滑过外圈（165dp > Radius 132dp）：不应立即进入二级，且应开启组项停留进度反馈
            rule.onNodeWithTag("radialAnchor").performTouchInput {
                down(center)
                advanceEventTime(16L)
                moveBy(outerUp)
            }
            rule.mainClock.advanceTimeBy(180L)
            rule.waitForIdle()

            assertEquals(0, radialState.highlighted)
            assertTrue("Sliding past outer rim before 420ms must stay at root level", radialState.path.isEmpty())
            assertTrue(radialState.dwellActive)
            assertTrue(
                "Expected visible dwell progress between 0 and 1, got ${radialState.dwellProgress}",
                radialState.dwellProgress in 0.2f..0.85f,
            )

            // 2) 未满 DwellMillis 滑向右侧普通单项：取消停留进度且不误进二级
            rule.onNodeWithTag("radialAnchor").performTouchInput {
                advanceEventTime(180L)
                moveTo(center + outerRight)
            }
            rule.mainClock.advanceTimeBy(32L)
            rule.waitForIdle()
            assertEquals(1, radialState.highlighted)
            assertFalse(radialState.dwellActive)
            assertEquals(0f, radialState.dwellProgress, 0.001f)
            assertTrue(radialState.path.isEmpty())

            // 3) 滑回上方组外圈并停留满 DwellMillis：自动进入二级
            rule.onNodeWithTag("radialAnchor").performTouchInput {
                advanceEventTime(32L)
                moveTo(center + outerUp)
            }
            rule.mainClock.advanceTimeBy(200L)
            rule.waitForIdle()
            assertTrue("200ms < 420ms must still wait before drilling", radialState.path.isEmpty())

            rule.mainClock.advanceTimeBy(260L)
            rule.waitForIdle()
            assertEquals(listOf(0), radialState.path.toList())
            assertFalse(radialState.dwellActive)

            // 4) 在二级滑回中心圆停留满 DwellMillis 返回一级，再在内圈组项上停留满 DwellMillis 同样进二级
            rule.onNodeWithTag("radialAnchor").performTouchInput {
                advanceEventTime(460L)
                moveTo(center)
            }
            rule.mainClock.advanceTimeBy(MochiRadialMenuDefaults.DwellMillis + 48L)
            rule.waitForIdle()
            assertTrue("Dwelling in hub should return to root level", radialState.path.isEmpty())

            rule.onNodeWithTag("radialAnchor").performTouchInput {
                advanceEventTime(MochiRadialMenuDefaults.DwellMillis + 48L)
                moveTo(center + innerDown)
            }
            rule.mainClock.advanceTimeBy(200L)
            rule.waitForIdle()
            assertTrue("Inner ring before 420ms must stay at root level", radialState.path.isEmpty())
            assertTrue(radialState.dwellProgress > 0.2f)

            rule.mainClock.advanceTimeBy(260L)
            rule.waitForIdle()
            assertEquals(listOf(2), radialState.path.toList())

            // 二级中一笔滑选子项松手生效
            rule.onNodeWithTag("radialAnchor").performTouchInput {
                advanceEventTime(460L)
                moveTo(center + outerUp)
                advanceEventTime(32L)
                up()
            }
            rule.mainClock.advanceTimeBy(48L)
            rule.waitForIdle()
            assertEquals("m-1", selectedId)
            assertFalse(radialState.isOpen)
        } finally {
            rule.mainClock.autoAdvance = true
        }
    }
}
