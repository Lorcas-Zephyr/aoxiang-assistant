// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import android.view.ViewConfiguration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeWithVelocity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.material3.parts.m3ReduceMotion

/** M3 选择控件的交互与无障碍状态。xhdpi：拇指行程 40px，明显大于触摸阈值（16px），拖动手势可被识别。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "xhdpi")
class M3SelectionTest {
    @get:Rule val rule = createComposeRule()

    // 拖动位移以真实触摸阈值起算：阈值以内的位移会被手势吞掉，测试不假设阈值的具体数值
    private val touchSlopPx: Float
        get() = ViewConfiguration.get(ApplicationProvider.getApplicationContext()).scaledTouchSlop.toFloat()

    private val travelPx: Float
        get() = with(rule.density) { 20.dp.toPx() }

    @Test
    fun switchTogglesThroughCallbackAndDisables() {
        val checked = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    Column {
                        M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                        M3Switch(true, {}, Modifier.testTag("disabled"), enabled = false)
                    }
                }
            }
        }
        rule.onNodeWithTag("switch").assertIsOff().performClick().assertIsOn()
        rule.runOnIdle { assertEquals(true, checked.value) }
        rule.onNodeWithTag("disabled").assertIsNotEnabled().assertIsOn()
    }

    @Test
    fun checkboxAndTriStateShareSemantics() {
        val checked = mutableStateOf(false)
        val state = mutableStateOf(ToggleableState.Indeterminate)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    Column {
                        M3Checkbox(checked.value, { checked.value = it }, Modifier.testTag("box"))
                        M3TriStateCheckbox(state.value, { state.value = ToggleableState.On }, Modifier.testTag("tri"))
                    }
                }
            }
        }
        rule.onNodeWithTag("box").assertIsOff().performClick().assertIsOn()
        rule.runOnIdle { assertEquals(true, checked.value) }
        rule.onNodeWithTag("tri")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate))
            .performClick()
        rule.runOnIdle { assertEquals(ToggleableState.On, state.value) }
    }

    @Test
    fun iconOverloadKeepsSwitchSemantics() {
        val checked = mutableStateOf(true)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Switch(checked.value, { checked.value = it }, Modifier.testTag("iconSwitch")) {
                        Text("勾")
                    }
                }
            }
        }
        rule.onNodeWithTag("iconSwitch").assertIsOn().performClick().assertIsOff()
        rule.runOnIdle { assertEquals(false, checked.value) }
    }

    @Test
    fun rapidReverseDuringMorphSettlesAtFinalState() {
        val checked = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                }
            }
        }
        // 形变中途反向：不抛异常，最终停在新状态
        rule.mainClock.autoAdvance = false
        rule.onNodeWithTag("switch").performClick()
        repeat(5) { rule.mainClock.advanceTimeByFrame() }
        rule.onNodeWithTag("switch").performClick()
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.onNodeWithTag("switch").assertIsOff()
        rule.runOnIdle { assertEquals(false, checked.value) }
    }

    @Test
    fun displayOnlyControlsExposeStateWithoutHandlingClicks() {
        var clicks = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    Column {
                        Text("宿主行")
                        M3Switch(true, null, Modifier.testTag("display"))
                        M3Checkbox(false, null, Modifier.testTag("displayBox"))
                        M3Switch(true, { clicks++ }, Modifier.testTag("active"))
                    }
                }
            }
        }
        // 仅展示的控件带自己的选中语义，点击由外层处理
        rule.onNodeWithTag("display").assertIsOn()
        rule.onNodeWithTag("displayBox").assertIsOff()
        rule.onNodeWithTag("active").performClick()
        rule.runOnIdle { assertEquals(1, clicks) }
    }

    @Test
    fun dragAcrossMidpointToggles() {
        val checked = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                }
            }
        }
        // 慢速拖过中点后停下再松手：按位置结算
        rule.onNodeWithTag("switch").performTouchInput {
            down(center)
            moveBy(Offset(touchSlopPx + travelPx * 0.6f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(true, checked.value) }
        rule.onNodeWithTag("switch").assertIsOn()
    }

    @Test
    fun dragBelowMidpointKeepsState() {
        val checked = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                }
            }
        }
        // 只拖一小段（越过触摸阈值但没过中点）就松手：回到原位，不触发切换
        rule.onNodeWithTag("switch").performTouchInput {
            down(center)
            moveBy(Offset(touchSlopPx + travelPx * 0.3f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(false, checked.value) }
        rule.onNodeWithTag("switch").assertIsOff()
    }

    @Test
    fun dragBackAndForthKeepsState() {
        val checked = mutableStateOf(true)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                }
            }
        }
        // 拖过半程又拖回起点松手：状态不变
        rule.onNodeWithTag("switch").performTouchInput {
            down(center)
            moveBy(Offset(-touchSlopPx - travelPx * 0.5f, 0f))
            advanceEventTime(50)
            moveBy(Offset(touchSlopPx + travelPx * 0.5f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(true, checked.value) }
        rule.onNodeWithTag("switch").assertIsOn()
    }

    @Test
    fun flingDirectionSettlesSwitch() {
        val checked = mutableStateOf(false)
        var callbacks = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Switch(checked.value, {
                        checked.value = it
                        callbacks++
                    }, Modifier.testTag("switch"))
                }
            }
        }
        // 位移没过中点但快速甩动：按甩动方向结算，且一次手势只回调一次
        rule.onNodeWithTag("switch").performTouchInput {
            swipeWithVelocity(center, center + Offset(touchSlopPx + travelPx * 0.3f, 0f), endVelocity = 2000f)
        }
        rule.runOnIdle {
            assertEquals(true, checked.value)
            assertEquals(1, callbacks)
        }
        rule.onNodeWithTag("switch").assertIsOn()
    }

    @Test
    fun flingLeftFromCheckedTurnsOff() {
        val checked = mutableStateOf(true)
        var callbacks = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Switch(checked.value, {
                        checked.value = it
                        callbacks++
                    }, Modifier.testTag("switch"))
                }
            }
        }
        rule.onNodeWithTag("switch").performTouchInput {
            swipeWithVelocity(center, center - Offset(touchSlopPx + travelPx * 0.3f, 0f), endVelocity = 2000f)
        }
        rule.runOnIdle {
            assertEquals(false, checked.value)
            assertEquals(1, callbacks)
        }
        rule.onNodeWithTag("switch").assertIsOff()
    }

    @Test
    fun rtlDragAcrossMidpointToggles() {
        val checked = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                    }
                }
            }
        }
        // RTL 下向左拖过中点：按位置结算到打开
        rule.onNodeWithTag("switch").performTouchInput {
            down(center)
            moveBy(Offset(-touchSlopPx - travelPx * 0.6f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(true, checked.value) }
        rule.onNodeWithTag("switch").assertIsOn()
    }

    @Test
    fun dragUnderReduceMotionTogglesWithoutAnimation() {
        val checked = mutableStateOf(false)
        rule.setContent {
            // 提供在桥外：M3 控件按桥外的减弱值执行，桥内默认的强制减弱不影响它们
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MaterialTheme {
                    MochiMaterialTheme {
                        M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                    }
                }
            }
        }
        // 减弱动态效果：拖动结算仍然回调并直接到位
        rule.onNodeWithTag("switch").performTouchInput {
            down(center)
            moveBy(Offset(touchSlopPx + travelPx * 0.6f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(true, checked.value) }
        rule.onNodeWithTag("switch").assertIsOn()
    }

    @Test
    fun dragWithMotionEnabledTogglesWithAnimation() {
        val checked = mutableStateOf(false)
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MaterialTheme {
                    MochiMaterialTheme {
                        M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                    }
                }
            }
        }
        // 打开动效：拖动过中点松手，弹簧结算到对侧并回调
        rule.onNodeWithTag("switch").performTouchInput {
            down(center)
            moveBy(Offset(touchSlopPx + travelPx * 0.6f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(true, checked.value) }
        rule.onNodeWithTag("switch").assertIsOn()
    }

    @Test
    fun vetoedDragSettlesBackToOriginalSide() {
        var callbacks = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    // 回调故意不写回：模拟否决切换的调用方
                    M3Switch(false, { callbacks++ }, Modifier.testTag("switch"))
                }
            }
        }
        rule.onNodeWithTag("switch").performTouchInput {
            down(center)
            moveBy(Offset(touchSlopPx + travelPx * 0.6f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.waitForIdle()
        // 回调只发生一次，语义停留在原侧（弹回原位后等待下一次操作）
        rule.runOnIdle { assertEquals(1, callbacks) }
        rule.onNodeWithTag("switch").assertIsOff()
    }

    @Test
    fun verticalDragIsHandedToScrollingContainer() {
        val checked = mutableStateOf(false)
        var scrollValue = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    val scrollState = rememberScrollState()
                    scrollValue = scrollState.value
                    Column(Modifier.height(200.dp).verticalScroll(scrollState)) {
                        M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                        Spacer(Modifier.height(600.dp))
                    }
                }
            }
        }
        // 纵向拖动超过阈值：滚动容器接管，开关不切换
        rule.onNodeWithTag("switch").performTouchInput {
            down(center)
            repeat(6) { moveBy(Offset(0f, -touchSlopPx / 2f - 4f)) }
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle {
            assertEquals(false, checked.value)
            assert(scrollValue > 0) { "vertical drag should scroll the container" }
        }
        rule.onNodeWithTag("switch").assertIsOff()
    }

    @Test
    fun enabledSwitchIsFocusableAndClickable() {
        val checked = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                }
            }
        }
        rule.onNodeWithTag("switch").assertIsEnabled()
    }

    @Test
    fun switchTogglesViaRealTouchClick() {
        val checked = mutableStateOf(false)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Switch(checked.value, { checked.value = it }, Modifier.testTag("switch"))
                }
            }
        }
        rule.onNodeWithTag("switch").performTouchInput { click(center) }
        rule.runOnIdle { assertEquals(true, checked.value) }
        rule.onNodeWithTag("switch").assertIsOn()
    }

    @Test
    fun reduceMotionFollowsBridgeOuterValue() {
        val readings = mutableListOf<Boolean>()
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MaterialTheme {
                    MochiMaterialTheme {
                        // 桥内默认强制减弱：M3 控件应读到桥外的 false，而不是强制值 true
                        readings += m3ReduceMotion()
                    }
                }
            }
        }
        rule.runOnIdle { assertEquals(listOf(false), readings) }
    }

    @Test
    fun nestedBridgeKeepsOutermostReduceValue() {
        val readings = mutableListOf<Boolean>()
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MaterialTheme {
                    MochiMaterialTheme {
                        MochiMaterialTheme {
                            // 桥套桥：内层桥沿用外层捕获的桥外值
                            readings += m3ReduceMotion()
                        }
                    }
                }
            }
        }
        rule.runOnIdle { assertEquals(listOf(false), readings) }
    }

    @Test
    fun reduceMotionTruePropagatesFromOuterProvider() {
        val readings = mutableListOf<Boolean>()
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MaterialTheme {
                    MochiMaterialTheme {
                        readings += m3ReduceMotion()
                    }
                }
            }
        }
        rule.runOnIdle { assertEquals(listOf(true), readings) }
    }

    @Test
    fun uncheckedThumbFallsBackWhenOutlineBlendsIntoTrack() {
        var thumb = Color.Unspecified
        rule.setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    outline = Color(0xFFE6E0E9),
                    surfaceContainerHighest = Color(0xFFE6E0E9),
                ),
            ) {
                MochiMaterialTheme {
                    thumb = M3SwitchDefaults.colors().uncheckedThumb
                }
            }
        }
        // outline 与轨道同色（对比 1.0）：守卫回退浅色主题的 onSurfaceVariant
        rule.runOnIdle { assertEquals(Color(0xFF49454F), thumb) }
    }

    @Test
    fun uncheckedIconFallsBackToOnSurfaceWhenThumbContrastIsLow() {
        var icon = Color.Unspecified
        rule.setContent {
            MaterialTheme(colorScheme = lightColorScheme()) {
                MochiMaterialTheme {
                    // 自定义低对比拇指（与浅色轨道同色）：图标回退 onSurface
                    icon = M3SwitchDefaults.colors(uncheckedThumb = Color(0xFFE6E0E9)).uncheckedIcon
                }
            }
        }
        rule.runOnIdle { assertEquals(Color(0xFF1D1B20), icon) }
    }
}
