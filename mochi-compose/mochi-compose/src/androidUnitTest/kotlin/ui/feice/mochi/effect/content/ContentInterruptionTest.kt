// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorizedFiniteAnimationSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.shape.MochiExpressiveShapes
import ui.feice.mochi.shape.rememberMochiMorphShape

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h720dp-port-mdpi")
class ContentInterruptionTest {
    @get:Rule val rule = createComposeRule()

    private fun advance(ms: Long) {
        // 手动时钟不会推进 Android 主线程。先提交外部状态，再逐帧完成重组、测量和图层更新。
        rule.runOnIdle { Snapshot.sendApplyNotifications() }
        if (ms >= 1000L) {
            rule.mainClock.advanceTimeBy(ms)
            rule.waitForIdle()
        } else {
            repeat((ms / 16L).toInt()) {
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
            }
        }
    }

    @Test
    fun firstReplacementKeepsTheOutgoingCompositionAndReversalCarriesVelocity() {
        val mounts = IntArray(2)
        val live = mutableSetOf<Int>()
        val spring = RecordingSpring()
        val replacement = MochiBlurTransition(enter = spring, exit = spring)
        var target by mutableIntStateOf(0)
        var width = 0
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                Box {
                    MochiBlurCrossfade(target, Modifier.onSizeChanged { width = it.width }, replacement) { item ->
                        DisposableEffect(item) {
                            mounts[item]++
                            live += item
                            onDispose { live -= item }
                        }
                        Box(Modifier.size(if (item == 0) 40.dp else 160.dp))
                    }
                }
            }
        }
        advance(32L)
        target = 1
        advance(96L)
        assertTrue("width=$width", width in 41..159)
        assertEquals(setOf(0, 1), live)
        assertEquals(1, mounts[0])
        spring.starts.clear()
        target = 0
        advance(48L)
        assertTrue(spring.starts.any { it.goal == 1f && it.velocity < 0f })
        assertTrue(spring.starts.any { it.goal == 0f && it.velocity > 0f })
        repeat(6) {
            target = 1 - target
            advance(48L)
            assertTrue(width >= 40)
        }
        advance(1200L)
        assertEquals(1, mounts[0])
        assertEquals(setOf(0), live)
        assertEquals(40, width)
    }

    /** 退场内容移除的那一帧可能先测量、后重组。记录每一次测量的大小，不能有一帧塌回去。 */
    @Test
    fun removingTheOutgoingContentNeverCollapsesTheSizeForAFrame() {
        val heights = mutableListOf<Int>()
        val widths = mutableListOf<Int>()
        var visible by mutableStateOf(false)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                Column {
                    MochiBlurVisibility(visible, Modifier.onSizeChanged { heights += it.height }) {
                        Box(Modifier.size(40.dp, 200.dp))
                    }
                    MochiBlurCrossfade(visible, Modifier.onSizeChanged { widths += it.width }) { wide ->
                        Box(Modifier.size(if (wide) 160.dp else 40.dp, 20.dp))
                    }
                }
            }
        }
        advance(32L)
        visible = true
        advance(992L)
        advance(992L)
        assertEquals(200, heights.last())
        assertEquals(160, widths.last())
        assertTrue("heights=$heights", heights.zipWithNext().all { (a, b) -> b >= a })
        assertTrue("widths=$widths", widths.zipWithNext().all { (a, b) -> b >= a })
    }

    @Test
    fun switchingOffMotionRetiresEveryInterruptedLayerWithoutASecondTargetChange() {
        var target by mutableIntStateOf(0)
        var reduce by mutableStateOf(false)
        val fade = mutableSetOf<Int>()
        val portal = mutableSetOf<Int>()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
                Column {
                    MochiBlurCrossfade(target, transition = MochiBlurTransitions.Depth) { item ->
                        DisposableEffect(item) {
                            fade += item
                            onDispose { fade -= item }
                        }
                    }
                    MochiBlurPortal(target, containerColor = Color.Transparent) { item ->
                        DisposableEffect(item) {
                            portal += item
                            onDispose { portal -= item }
                        }
                    }
                }
            }
        }
        advance(32L)
        repeat(3) {
            target++
            advance(48L)
        }
        assertTrue(fade.size > 1 && portal.size > 1)
        reduce = true
        advance(48L)
        assertEquals(setOf(3), portal)
        assertEquals(setOf(3), fade)
    }

    @Test
    fun cancellationOfSwipeDuringThreeWayTransitionDoesNotCommitOrKeepAStaleLayer() {
        var target by mutableIntStateOf(0)
        var commits = 0
        val live = mutableSetOf<Int>()
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiBlurPortal(
                    targetState = target,
                    modifier = Modifier.size(260.dp, 96.dp).testTag("portal"),
                    containerColor = Color.Transparent,
                    previousState = 1,
                    swipeBackEnabled = true,
                    onSwipeBack = {
                        commits++
                        target = 1
                    },
                ) { item ->
                    DisposableEffect(item) {
                        live += item
                        onDispose { live -= item }
                    }
                    Box(Modifier.size(32.dp))
                }
            }
        }
        advance(32L)
        target = 1
        advance(80L)
        target = 2
        advance(80L)
        assertEquals(setOf(0, 1, 2), live)
        rule.onNodeWithTag("portal").performTouchInput {
            down(Offset(4f, 36f))
            moveTo(Offset(50f, 36f), 20L)
            moveTo(Offset(210f, 36f), 50L)
            cancel()
        }
        advance(1200L)
        assertEquals(0, commits)
        assertEquals(setOf(2), live)
        rule.onNodeWithTag("portal").performTouchInput {
            down(Offset(4f, 36f))
            moveTo(Offset(50f, 36f), 20L)
            moveTo(Offset(210f, 36f), 50L)
            up()
        }
        advance(1200L)
        assertEquals(1, commits)
        assertEquals(setOf(1), live)
    }

    @Test
    fun recreatingDuringReplacementRestoresTheLatestSelectionWithoutOutgoingLayers() {
        // 手动时钟下，保存、卸载与恢复之间要各自完成重组。自动跑到空闲会提前结束正在测的动画。
        val restorationRule = object : ComposeContentTestRule by rule {
            override fun <T> runOnIdle(action: () -> T): T {
                val result = rule.runOnIdle(action)
                advance(32L)
                return result
            }
        }
        val restoration = StateRestorationTester(restorationRule)
        lateinit var selected: MutableIntState
        lateinit var composition: Any
        val live = mutableSetOf<Int>()
        rule.mainClock.autoAdvance = false
        restoration.setContent {
            composition = remember { Any() }
            selected = rememberSaveable { mutableIntStateOf(0) }
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiBlurCrossfade(selected.intValue) { item ->
                    DisposableEffect(item) {
                        live += item
                        onDispose { live -= item }
                    }
                }
            }
        }
        advance(32L)
        selected.intValue = 1
        advance(80L)
        assertEquals(setOf(0, 1), live)
        val previous = composition
        restoration.emulateSavedInstanceStateRestore()
        advance(32L)
        assertNotSame(previous, composition)
        assertEquals(1, selected.intValue)
        assertEquals(setOf(1), live)
        selected.intValue = 2
        advance(1200L)
        assertEquals(setOf(2), live)
    }

    @Test
    fun morphReversesOnTheSamePathAndProjectsMomentumToAThirdIcon() {
        val spring = RecordingSpring()
        val icons = listOf(iconAt(2f), iconAt(12f), iconAt(18f))
        var selected by mutableIntStateOf(0)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiMorphIcon(icons[selected], tint = Color.Red, spec = spring, blur = 0.dp)
            }
        }
        advance(32L)
        selected = 1
        advance(96L)
        selected = 0
        advance(48L)
        assertTrue(spring.starts.any { it.goal == 0f && it.velocity > 0f && it.start in 0.01f..0.99f })
        selected = 1
        advance(96L)
        spring.starts.clear()
        selected = 2
        advance(48L)
        assertTrue(spring.starts.any { it.goal == 1f && it.velocity > 0f })
        advance(1200L)
    }

    @Test
    fun polygonRetainsVelocityOnReversalAndSettlesWhenMotionIsDisabled() {
        val spring = RecordingSpring()
        var target by mutableStateOf(MochiExpressiveShapes.Circle)
        var reduce by mutableStateOf(false)
        lateinit var displayed: Shape
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduce) {
                displayed = rememberMochiMorphShape(target, spring)
                Box(Modifier.size(48.dp))
            }
        }
        advance(48L)
        target = MochiExpressiveShapes.Heart
        advance(96L)
        target = MochiExpressiveShapes.Circle
        advance(48L)
        assertTrue(spring.starts.any { it.goal == 0f && it.start > 0f && it.velocity > 0f })
        target = MochiExpressiveShapes.Square
        advance(48L)
        reduce = true
        advance(48L)
        assertEquals(target, displayed)
    }

    private fun iconAt(x: Float): ImageVector = ImageVector.Builder("line$x", 24.dp, 24.dp, 24f, 24f).apply {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f) {
            moveTo(x, 3f)
            lineTo(x, 21f)
        }
    }.build()

    private data class Start(val start: Float, val goal: Float, val velocity: Float)

    private class RecordingSpring : FiniteAnimationSpec<Float> {
        val starts = mutableListOf<Start>()

        override fun <V : AnimationVector> vectorize(converter: TwoWayConverter<Float, V>): VectorizedFiniteAnimationSpec<V> {
            val delegate = MochiMotionTokens.Page.vectorize(converter)
            return object : VectorizedFiniteAnimationSpec<V> by delegate {
                override fun getDurationNanos(initialValue: V, targetValue: V, initialVelocity: V): Long {
                    val from = converter.convertFromVector
                    starts += Start(from(initialValue), from(targetValue), from(initialVelocity))
                    return delegate.getDurationNanos(initialValue, targetValue, initialVelocity)
                }
            }
        }
    }
}
