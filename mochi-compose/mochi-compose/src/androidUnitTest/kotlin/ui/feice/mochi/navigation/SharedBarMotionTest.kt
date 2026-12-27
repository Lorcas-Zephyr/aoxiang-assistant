// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w394dp-h640dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SharedBarMotionTest {
    @get:Rule val rule = createComposeRule()

    // 录屏按 3 px / pt 折算。内侧 66pt 文字、间距 12pt、外侧 44pt 圆钮。
    private val edit = Rect(255f, 0f, 321f, 44f)
    private val folder = Rect(333f, 0f, 377f, 44f)
    private val select = Rect(311f, 0f, 377f, 44f)

    private fun Rect.source() = MorphShape(this, this, -1f, Color.White, 1f, center.x < 197f)
    private fun Rect.target() = MorphTarget(this, -1f, Color.White)
    private fun Rect.mirror() = Rect(394f - right, top, 394f - left, bottom)

    private fun frame(single: Rect, pose: SharedBarPose, returning: Boolean = false): List<MorphShape> =
        morphStep(listOf(folder.source(), edit.source()), listOf(single.target()), pose.visibility, 197f, returning, pose)
            .shapes.map { it.withFinalSwell() }

    private fun trajectory(back: Boolean, hz: Int = 60): List<SharedBarPose> {
        val motion = SharedBarMotion(if (back) 1f else 0f)
        motion.retarget(if (back) 0f else 1f)
        return List(hz) {
            motion.advance(1f / hz)
            checkNotNull(motion.pose)
        }
    }

    private fun fuse(pair: List<MorphShape>, p: Float) =
        sharedBarShapePairFuse(pair.first(), pair.last(), pair.first().rect, pair.last().rect, fuseEnvelope(p), 1f)

    @Test
    fun expandingCapsuleCollectsTheLabelBeforeAnUnchangedCircle() {
        val poses = trajectory(false)
        val toText = poses.map { frame(select, it) }
        val toIcon = poses.map { frame(folder, it) }
        assertTrue(toText.indexOfFirst { it.size == 1 } < toIcon.indexOfFirst { it.size == 1 })
        val peak = toIcon.maxBy { it.first().rect.height }
        assertTrue(peak.first().rect.height in 50f..54f)
        assertTrue(peak.last().rect.height < 44f)
        assertTrue(toIcon.minOf { it.first().rect.height } < 43.9f)
        var connected = false
        for ((i, pair) in toIcon.withIndex()) {
            if (pair.size == 1) continue
            val exposed = (pair.first().rect.left - pair.last().rect.left).coerceAtLeast(0f)
            val bridge = fuse(pair, poses[i].visibility)
            assertTrue(bridge in 0f..(exposed + 0.01f))
            if (bridge > 0f) connected = true
        }
        assertTrue(connected)
        assertEquals(folder, toIcon.last().single().rect)
        assertEquals(select, toText.last().single().rect)
    }

    @Test
    fun splitFromCircleKeepsItsBridgeLongerAndReboundsToTheExactRestGap() {
        val poses = trajectory(true)
        fun release(single: Rect): Int {
            val frames = poses.map { frame(single, it, returning = true) }
            val end = frames.last()
            assertEquals(12f, end.first().rect.left - end.last().rect.right, 0.01f)
            assertEquals(44f, end.first().rect.height, 0.01f)
            val left = frames.minOf { it.last().rect.left }
            assertTrue("Expected rebound at $left", left in 245f..254f)
            return frames.indices.last { i ->
                val pair = frames[i]
                pair.size == 2 && pair.first().rect.left - pair.last().rect.right < fuse(pair, poses[i].visibility) / 2f
            }
        }
        assertTrue(release(folder) > release(select))
    }

    @Test
    fun retargetPreservesInertiaAndDragReleaseUsesFingerVelocity() = runBlocking {
        val motion = SharedBarMotion(0f)
        motion.retarget(1f)
        motion.advance(0.08f)
        val before = checkNotNull(motion.pose)
        motion.retarget(0f)
        motion.advance(0.004f)
        val after = checkNotNull(motion.pose)
        assertTrue(after.outer > before.outer)
        assertTrue(after.inner > before.inner)
        motion.takeOver(after.visibility)
        motion.dragTo(after.visibility)
        assertEquals(after.outer, checkNotNull(motion.pose).outer, 0.0001f)
        suspend fun release(v: Float): Float {
            motion.snapTo(1f)
            motion.takeOver(1f)
            motion.dragTo(0.55f)
            assertEquals(0.55f, checkNotNull(motion.pose).outer, 0.0001f)
            motion.retarget(0f, v)
            motion.advance(0.04f)
            return checkNotNull(motion.pose).outer
        }
        assertTrue(release(-2f) < release(0f) - 0.02f)
        withContext(object : MotionDurationScale {
            override val scaleFactor = 0f
        }) {
            motion.animateTo(1f, 16_666_667L)
        }
        assertTrue(motion.atRest(1f))
    }

    @Test
    fun reboundMatchesAcrossRefreshRates() {
        val reference = trajectory(true)
        for (hz in listOf(90, 120)) {
            val samples = trajectory(true, hz)
            for (i in 1..30) {
                val a = reference[i * 2 - 1]
                val b = samples[i * hz / 30 - 1]
                assertEquals(a.outer, b.outer, 0.005f)
                assertEquals(a.inner, b.inner, 0.005f)
                assertEquals(a.pull, b.pull, 0.005f)
            }
        }
    }

    @Test
    fun reversingPageOrderOrMirroringTheToolbarPreservesEachTrajectory() {
        for (single in listOf(select, folder)) {
            for (returning in listOf(true, false)) {
                for (p in trajectory(returning)) {
                    val expected = frame(single, p, returning)
                    val actual = morphStep(
                        listOf(single.mirror().source()),
                        listOf(edit.mirror().target(), folder.mirror().target()),
                        1f - p.visibility,
                        197f,
                        !returning,
                        SharedBarPose(1f - p.visibility, 1f - p.outer, 1f - p.inner, -p.pull),
                    ).shapes
                    assertEquals(expected.size, actual.size)
                    expected.forEachIndexed { index, shape ->
                        val r = actual[index].withFinalSwell().rect.mirror()
                        assertEquals(shape.rect.left, r.left, 0.001f)
                        assertEquals(shape.rect.right, r.right, 0.001f)
                        assertEquals(shape.rect.height, r.height, 0.001f)
                    }
                }
            }
        }
    }

    @Test
    fun interruptionNearAnEndpointDoesNotSwitchToTheOtherTrajectory() = runBlocking {
        val page = MochiNavEntry(1, "notes", null, opened = false)
        page.progress.snapTo(0.94f)
        page.closing = true
        assertFalse(page.morphReverse)
        page.closing = false
        page.progress.snapTo(1f)
        page.beginBarMotion(returning = true)
        assertTrue(page.morphReverse)
        page.closing = true
        page.progress.snapTo(0.05f)
        page.closing = false
        assertTrue(page.morphReverse)
        page.progress.snapTo(0f)
        page.beginBarMotion(returning = false)
        assertFalse(page.morphReverse)
    }

    @Test
    fun emptySideFadesContentsWithTheirSurfacesAndDoesNotShrinkTheBackButton() {
        val nav = setUpBar()
        rule.runOnIdle { nav.push("empty") }
        repeat(2) {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }
        val density = rule.density.density
        val scratch = SharedBarScratch()
        fun sample(p: Float): SharedBarFrame {
            runBlocking {
                nav.entries.last().progress.snapTo(p)
                nav.entries.last().barMotion.snapTo(p)
            }
            return checkNotNull(sharedBarFrame(nav, 394f * density, 15f * density, scratch))
        }
        rule.runOnIdle {
            for (p in listOf(0.2f, 0.5f, 0.70f, 0.5f, 0.2f)) {
                val f = sample(p)
                assertEquals(3, f.shapes.size)
                assertEquals(3, f.contents.size)
                for (c in f.contents) {
                    val shape = f.shapes[c.shape]
                    assertTrue(shape.unpaired)
                    assertEquals(shape.alpha, c.alpha, 0.025f)
                    assertTrue(shape.rect.height / density in 43.9f..48f)
                    assertEquals(shape.baseRect.center.x, shape.rect.center.x, 0.01f)
                    assertTrue(c.blur > 0f)
                }
            }
            val late = sample(0.80f)
            assertEquals(BackBarItemId, late.contents.single().handle.id)
            assertTrue(late.shapes.single().leading)
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
    }

    private lateinit var dispatcher: OnBackPressedDispatcher

    @Test
    fun predictiveSwipeCancelSettlesBackIntoOneButton() {
        val nav = setUpBar()
        rule.mainClock.autoAdvance = true
        rule.runOnIdle { nav.push("select") }
        rule.waitForIdle()
        val page = nav.entries.last()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            val start = BackEventCompat(0f, 300f, 0f, BackEventCompat.EDGE_LEFT)
            dispatcher.dispatchOnBackStarted(start)
            dispatcher.dispatchOnBackProgressed(start)
        }
        rule.mainClock.advanceTimeByFrame()
        rule.runOnIdle {
            dispatcher.dispatchOnBackProgressed(BackEventCompat(197f * rule.density.density, 300f, 0.5f, BackEventCompat.EDGE_LEFT))
        }
        rule.mainClock.advanceTimeBy(96)
        rule.runOnIdle {
            assertTrue(page.backActive && page.morphReverse)
            val held = checkNotNull(page.barMotion.pose)
            assertTrue(held.outer in 0.1f..0.9f)
            assertEquals(slideProgress(page), held.outer, 0.001f)
            dispatcher.dispatchOnBackCancelled()
        }
        var bounced = false
        repeat(24) {
            rule.mainClock.advanceTimeByFrame()
            rule.runOnIdle {
                val pose = checkNotNull(page.barMotion.pose)
                if (pose.outer > 1f) bounced = true
                assertTrue(pose.visibility in 0f..1f)
                assertTrue(page.morphReverse)
            }
        }
        assertTrue(bounced)
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals("select", nav.current)
            assertTrue(page.barMotion.atRest(1f))
            assertFalse(nav.isTransitioning)
        }
    }

    private fun setUpBar(): MochiNavigator {
        lateinit var nav: MochiNavigator
        rule.setContent {
            MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                nav = rememberMochiNavigator("root")
                MochiNavHost(nav) { route ->
                    MochiTitleBar(
                        title = "",
                        modifier = Modifier.padding(top = 8.dp),
                        navigationIcon = { if (route != "root") MochiBackButton() },
                        actions = {
                            if (route == "select") {
                                MochiBarButton("Pick", onClick = {}, navId = "select")
                            } else if (route == "icon") {
                                MochiBarIconButton(onClick = {}, navId = "info", contentKey = "info") { Text("i") }
                            } else if (route == "root") {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    MochiBarButton("Edit", onClick = {}, navId = "edit")
                                    MochiBarIconButton(onClick = {}, navId = "folder", contentKey = "add") { Text("+") }
                                }
                            }
                        },
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        return nav
    }

    @Test
    @OptIn(ExperimentalRoborazziApi::class)
    fun mergeAndSplitKeepLabelsAnchoredWhileTheSurfaceSettles() {
        val nav = setUpBar()
        val density = rule.density.density
        val record = System.getProperty("roborazzi.test.record") == "true"
        for (route in listOf("select", "icon", "empty")) {
            for (back in listOf(false, true)) {
                rule.mainClock.autoAdvance = false
                rule.runOnIdle { if (back) nav.pop() else nav.push(route) }
                var seen = false
                var bounced = false
                repeat(40) { i ->
                    rule.mainClock.advanceTimeByFrame()
                    rule.waitForIdle()
                    rule.runOnIdle {
                        val f = sharedBarFrame(nav, 394f * density, 15f * density) ?: return@runOnIdle
                        val pageProgress = slideBarProgress(nav.entries.last())
                        nav.entries.last().barMotion.pose?.let { if (it.outer !in 0f..1f) bounced = true }
                        if (pageProgress in 0.12f..0.88f) {
                            seen = true
                            assertTrue(f.contents.any { it.alpha > 0.05f })
                            if (route != "empty") {
                                assertTrue(f.contents.any { it.handle.id != BackBarItemId && it.alpha > 0.05f })
                            }
                            f.contents.filter { it.alpha > 0.05f }.forEach { item ->
                                assertTrue(f.shapes[item.shape].rect.contains(item.center))
                            }
                        }
                    }
                    if (record) {
                        val direction = if (back) "back" else "push"
                        captureScreenRoboImage("build/outputs/shared-bar/$route-$direction-%02d.png".format(i))
                    }
                }
                assertTrue("Missing spring rebound for $route, back=$back", bounced)
                assertTrue("Missing intermediate frames for $route, back=$back", seen)
                rule.mainClock.autoAdvance = true
                rule.waitForIdle()
            }
        }
    }
}
