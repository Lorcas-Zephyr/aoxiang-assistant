// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import android.view.ViewConfiguration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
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

/** M3 滑块的交互与无障碍状态。xhdpi：200dp 宽的轨道为 400px，明显大于触摸阈值。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "xhdpi")
class M3SliderTest {
    @get:Rule val rule = createComposeRule()

    // 拖动位移以真实触摸阈值起算：阈值以内的位移会被手势吞掉，测试不假设阈值的具体数值
    private val touchSlopPx: Float
        get() = ViewConfiguration.get(ApplicationProvider.getApplicationContext()).scaledTouchSlop.toFloat()

    private val trackPx: Float
        get() = with(rule.density) { 200.dp.toPx() }

    private fun progressOf(offsetX: Float): Float = offsetX / trackPx

    @Test
    fun tapOnTrackJumpsToTouchPoint() {
        val value = mutableFloatStateOf(0.2f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("slider"))
                }
            }
        }
        rule.onNodeWithTag("slider").performTouchInput { click(Offset(trackPx * 0.8f, centerY)) }
        rule.runOnIdle { assertEquals(0.8f, value.value, 0.02f) }
    }

    @Test
    fun dragOnTrackFollowsFinger() {
        val value = mutableFloatStateOf(0f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("slider"))
                }
            }
        }
        // 从轨道起拖：手柄直接落到手指当前位置并逐事件跟手
        rule.onNodeWithTag("slider").performTouchInput {
            down(Offset(trackPx * 0.2f, centerY))
            moveBy(Offset(touchSlopPx + trackPx * 0.5f, 0f))
            advanceEventTime(200)
            up()
        }
        val finger = (trackPx * 0.2f + touchSlopPx + trackPx * 0.5f) / trackPx
        rule.runOnIdle { assertEquals(finger, value.value, 0.02f) }
    }

    @Test
    fun dragOnHandleIsRelative() {
        val value = mutableFloatStateOf(0.5f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("slider"))
                }
            }
        }
        // 按在手柄命中窗口内（偏离手柄中心一点）起拖：相对跟手不跳值
        rule.onNodeWithTag("slider").performTouchInput {
            down(Offset(trackPx * 0.5f + 12f, centerY))
            moveBy(Offset(touchSlopPx + trackPx * 0.1f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(0.6f, value.value, 0.02f) }
    }

    @Test
    fun stepsSnapToNearestTick() {
        val value = mutableFloatStateOf(0f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(
                        value.value,
                        { value.value = it },
                        Modifier.width(200.dp).testTag("slider"),
                        steps = 3,
                    )
                }
            }
        }
        // 刻度在 0.25 / 0.5 / 0.75：从轨道 0.5 处起拖到约 0.59 松手，吸附到 0.5
        rule.onNodeWithTag("slider").performTouchInput {
            down(Offset(trackPx * 0.5f, centerY))
            moveBy(Offset(touchSlopPx + 4f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(0.5f, value.value, 0.01f) }
    }

    @Test
    fun dragPastEndClampsToRangeEnd() {
        val value = mutableFloatStateOf(0.5f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("slider"))
                }
            }
        }
        // 拖出右端：值钳制在 1，松手弹回端点
        rule.onNodeWithTag("slider").performTouchInput {
            down(Offset(trackPx * 0.5f, centerY))
            moveBy(Offset(trackPx, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(1f, value.value, 0.001f) }
    }

    @Test
    fun rtlTapJumpsMirrored() {
        val value = mutableFloatStateOf(0f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        M3Slider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("slider"))
                    }
                }
            }
        }
        // RTL 下点按左四分位：进度取镜像值
        rule.onNodeWithTag("slider").performTouchInput { click(Offset(trackPx * 0.25f, centerY)) }
        rule.runOnIdle { assertEquals(0.75f, value.value, 0.02f) }
    }

    @Test
    fun sliderExposesProgressSemanticsAndSetProgressAction() {
        val value = mutableFloatStateOf(0.4f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("slider"))
                }
            }
        }
        rule.onNodeWithTag("slider")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0.4f, 0f..1f, 0)))
            .performSemanticsAction(SemanticsActions.SetProgress) { it(0.8f) }
        rule.runOnIdle { assertEquals(0.8f, value.value, 0.001f) }
    }

    @Test
    fun steppedSetProgressSnapsToTick() {
        val value = mutableFloatStateOf(0.4f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("slider"), steps = 3)
                }
            }
        }
        // 无障碍写入 0.6：与拖动一样落在最近的刻度 0.5 上
        rule.onNodeWithTag("slider").performSemanticsAction(SemanticsActions.SetProgress) { it(0.6f) }
        rule.runOnIdle { assertEquals(0.5f, value.value, 0.001f) }
    }

    @Test
    fun disabledSliderIgnoresTouch() {
        var callbacks = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(0.5f, { callbacks++ }, Modifier.width(200.dp).testTag("slider"), enabled = false)
                }
            }
        }
        rule.onNodeWithTag("slider").assertIsNotEnabled().performTouchInput { click(Offset(trackPx * 0.8f, centerY)) }
        rule.runOnIdle { assertEquals(0, callbacks) }
    }

    @Test
    fun gestureFinishIsReportedOnce() {
        val value = mutableFloatStateOf(0.5f)
        var finishes = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(
                        value.value,
                        { value.value = it },
                        Modifier.width(200.dp).testTag("slider"),
                        onValueChangeFinished = { finishes++ },
                    )
                }
            }
        }
        rule.onNodeWithTag("slider").performTouchInput {
            down(Offset(trackPx * 0.5f, centerY))
            moveBy(Offset(touchSlopPx + trackPx * 0.2f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(1, finishes) }
    }

    @Test
    fun vetoedChangeReportsOnce() {
        var callbacks = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    // 回调故意不写回：模拟否决变更的调用方
                    M3Slider(0.2f, { callbacks++ }, Modifier.width(200.dp).testTag("slider"))
                }
            }
        }
        rule.onNodeWithTag("slider").performTouchInput { click(Offset(trackPx * 0.8f, centerY)) }
        rule.waitForIdle()
        rule.runOnIdle { assertEquals(1, callbacks) }
    }

    @Test
    fun verticalDragIsHandedToScrollingContainer() {
        val value = mutableFloatStateOf(0.5f)
        var scrollValue = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    val scrollState = rememberScrollState()
                    scrollValue = scrollState.value
                    Column(Modifier.height(400.dp).verticalScroll(scrollState)) {
                        M3Slider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("slider"))
                        Spacer(Modifier.height(600.dp))
                    }
                }
            }
        }
        // 纵向拖动超过阈值：滚动容器接管，值不变
        rule.onNodeWithTag("slider").performTouchInput {
            down(center)
            repeat(6) { moveBy(Offset(0f, -touchSlopPx / 2f - 4f)) }
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle {
            assertEquals(0.5f, value.value, 0.001f)
            assert(scrollValue > 0) { "vertical drag should scroll the container" }
        }
    }

    @Test
    fun rangeSliderHandlesCannotCross() {
        val value = mutableStateOf(0.3f..0.7f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3RangeSlider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("range"))
                }
            }
        }
        // 起点手柄拖过终点手柄：被阻挡，停在终点手柄处
        rule.onNodeWithTag("range").performTouchInput {
            down(Offset(trackPx * 0.3f, centerY))
            moveBy(Offset(trackPx * 0.8f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle {
            assertEquals(0.7f, value.value.start, 0.03f)
            assertEquals(0.7f, value.value.endInclusive, 0.001f)
        }
    }

    @Test
    fun rangeSliderTapPicksNearestHandle() {
        val value = mutableStateOf(0.2f..0.8f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3RangeSlider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("range"))
                }
            }
        }
        // 点按靠近终点手柄的位置：终点手柄跳过去，起点手柄不动
        rule.onNodeWithTag("range").performTouchInput { click(Offset(trackPx * 0.65f, centerY)) }
        rule.runOnIdle {
            assertEquals(0.2f, value.value.start, 0.001f)
            assertEquals(0.65f, value.value.endInclusive, 0.02f)
        }
    }

    @Test
    fun rangeSliderStateRoundTrips() {
        val state = M3RangeSliderState(20f, 80f, 0f..100f, 0)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3RangeSlider(state, Modifier.width(200.dp).testTag("range"))
                }
            }
        }
        rule.onNodeWithTag("range").performTouchInput { click(Offset(trackPx * 0.5f, centerY)) }
        // 触点 0.5 距起点（0.2）与终点（0.8）等距，偏向定夺后总有一端跳到 50
        rule.runOnIdle {
            assert(
                state.activeStart == 50f || state.activeEnd == 50f,
            ) { "tap should move one handle to the touch point, got ${state.activeStart}..${state.activeEnd}" }
        }
    }

    @Test
    fun rangeSliderQuantizeStaysWithinBlockingHandle() {
        // 终点手柄停在非刻度值：起点手柄贴靠后不能被量化到它对面
        val value = mutableStateOf(0.2f..0.55f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3RangeSlider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("range"), steps = 4)
                }
            }
        }
        rule.onNodeWithTag("range").performTouchInput {
            down(Offset(trackPx * 0.2f, centerY))
            moveBy(Offset(trackPx * 0.5f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle {
            assertEquals(0.55f, value.value.start, 0.001f)
            assertEquals(0.55f, value.value.endInclusive, 0.001f)
        }
    }

    @Test
    fun rangeSliderToleratesReversedEndpoints() {
        // 端点颠倒或超出区间时不抛异常：按收进区间、排好序后的端点绘制
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3RangeSlider(800f..200f, {}, Modifier.width(200.dp).testTag("range"), valueRange = 0f..1000f)
                }
            }
        }
        rule.onNodeWithTag("range").assertExists()
    }

    @Test
    fun rangeSliderStartBlockedAtEndStaysOrdered() {
        // 终点值 500.041 的进度乘回 1000 会比原值大一个最小刻度：起点手柄贴上去时发射的范围不能颠倒
        val value = mutableStateOf(200f..500.041f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3RangeSlider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("range"), valueRange = 0f..1000f)
                }
            }
        }
        rule.onNodeWithTag("range").performTouchInput {
            down(Offset(trackPx * 0.2f, centerY))
            moveBy(Offset(trackPx * 0.6f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle {
            assert(value.value.start <= value.value.endInclusive) { "range must stay ordered: ${value.value}" }
            // 被挡住的起点手柄恰好贴在终点手柄上
            assertEquals(500.041f, value.value.start, 0f)
            assertEquals(500.041f, value.value.endInclusive, 0f)
        }
    }

    @Test
    fun rangeSliderEndBlockedAtStartStaysOrdered() {
        // 起点值 500.011 的进度乘回 1000 会比原值小一个最小刻度：终点手柄贴上去时同理
        val value = mutableStateOf(500.011f..800f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3RangeSlider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("range"), valueRange = 0f..1000f)
                }
            }
        }
        rule.onNodeWithTag("range").performTouchInput {
            down(Offset(trackPx * 0.8f, centerY))
            moveBy(Offset(-trackPx * 0.6f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle {
            assert(value.value.start <= value.value.endInclusive) { "range must stay ordered: ${value.value}" }
            assertEquals(500.011f, value.value.start, 0f)
            assertEquals(500.011f, value.value.endInclusive, 0f)
        }
    }

    @Test
    fun rtlDragIsMirrored() {
        val value = mutableFloatStateOf(0.5f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        M3Slider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("slider"))
                    }
                }
            }
        }
        // RTL 下向左拖：进度增加
        rule.onNodeWithTag("slider").performTouchInput {
            down(Offset(trackPx * 0.5f, centerY))
            moveBy(Offset(-(touchSlopPx + trackPx * 0.2f), 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle { assertEquals(0.7f, value.value, 0.02f) }
    }

    @Test
    fun rangeSliderCoincidentHandlesPickByDragDirection() {
        val value = mutableStateOf(0.5f..0.5f)
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3RangeSlider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("range"))
                }
            }
        }
        // 两手柄重合：往右拖取终点手柄，起点不动
        rule.onNodeWithTag("range").performTouchInput {
            down(Offset(trackPx * 0.5f, centerY))
            moveBy(Offset(touchSlopPx + trackPx * 0.2f, 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle {
            assertEquals(0.5f, value.value.start, 0.001f)
            assertEquals(0.7f, value.value.endInclusive, 0.02f)
        }
        // 往左拖取起点手柄
        rule.onNodeWithTag("range").performTouchInput {
            down(Offset(trackPx * 0.5f, centerY))
            moveBy(Offset(-(touchSlopPx + trackPx * 0.2f), 0f))
            advanceEventTime(200)
            up()
        }
        rule.runOnIdle {
            assertEquals(0.3f, value.value.start, 0.02f)
            assertEquals(0.7f, value.value.endInclusive, 0.001f)
        }
    }

    @Test
    fun rangeSliderExposesOneAdjustableNodePerHandle() {
        val value = mutableStateOf(0.2f..0.8f)
        var finishes = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3RangeSlider(
                        value.value,
                        { value.value = it },
                        Modifier.width(200.dp).testTag("range"),
                        onValueChangeFinished = { finishes++ },
                    )
                }
            }
        }
        // 两只手柄各报自己的值和可调区间：起点最多到终点，终点最少从起点开始
        val handles = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))
        handles[0].assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0.2f, 0f..0.8f, 0)))
        handles[1].assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(0.8f, 0.2f..1f, 0)))
        // 无障碍写入各自只动自己那只手柄，夹在允许范围内
        handles[0].performSemanticsAction(SemanticsActions.SetProgress) { it(0.5f) }
        handles[1].performSemanticsAction(SemanticsActions.SetProgress) { it(0.1f) }
        rule.runOnIdle {
            assertEquals(0.5f, value.value.start, 0.001f)
            assertEquals(0.5f, value.value.endInclusive, 0.001f)
            assertEquals(2, finishes)
        }
    }

    @Test
    fun tappingTheHandleReportsFinishOnce() {
        var changes = 0
        var finishes = 0
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(
                        0.5f,
                        { changes++ },
                        Modifier.width(200.dp).testTag("slider"),
                        onValueChangeFinished = { finishes++ },
                    )
                }
            }
        }
        // 点在手柄上没有拖动：值不变，也算一次完整手势
        rule.onNodeWithTag("slider").performTouchInput { click(center) }
        rule.runOnIdle {
            assertEquals(0, changes)
            assertEquals(1, finishes)
        }
    }

    @Test
    fun valueOutsideRangeIsClamped() {
        rule.setContent {
            MaterialTheme {
                MochiMaterialTheme {
                    M3Slider(1.5f, {}, Modifier.width(200.dp).testTag("slider"))
                }
            }
        }
        rule.onNodeWithTag("slider")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ProgressBarRangeInfo, ProgressBarRangeInfo(1f, 0f..1f, 0)))
    }

    @Test
    fun stateSurvivesRecreation() {
        val tester = StateRestorationTester(rule)
        lateinit var single: M3SliderState
        lateinit var range: M3RangeSliderState
        tester.setContent {
            single = rememberM3SliderState(value = 20f, valueRange = 0f..100f)
            range = rememberM3RangeSliderState(activeStart = 20f, activeEnd = 80f, valueRange = 0f..100f)
        }
        rule.runOnIdle {
            single.value = 65f
            range.activeStart = 30f
            range.activeEnd = 50f
        }
        tester.emulateSavedInstanceStateRestore()
        rule.runOnIdle {
            assertEquals(65f, single.value, 0f)
            assertEquals(30f, range.activeStart, 0f)
            assertEquals(50f, range.activeEnd, 0f)
        }
    }

    @Test
    fun dragUnderReduceMotionSnapsWithoutAnimation() {
        val value = mutableFloatStateOf(0.2f)
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MaterialTheme {
                    MochiMaterialTheme {
                        M3Slider(value.value, { value.value = it }, Modifier.width(200.dp).testTag("slider"))
                    }
                }
            }
        }
        // 减弱动态效果：点按仍然回调并直接到位
        rule.onNodeWithTag("slider").performTouchInput { click(Offset(trackPx * 0.8f, centerY)) }
        rule.runOnIdle { assertEquals(0.8f, value.value, 0.02f) }
    }
}
