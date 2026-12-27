// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiBarGroup
import ui.feice.mochi.basic.MochiBarGroupItem
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.GlassFill
import ui.feice.mochi.effect.glass.GlassSource
import ui.feice.mochi.effect.glass.blobExposure
import ui.feice.mochi.effect.glass.blobPairFuse
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SharedBarTransitionTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun overlappingAndContainedBlobsDoNotBulgeWithSmoothMin() {
        val circle = Rect(300f, 16f, 344f, 60f)
        val group = Rect(248f, 16f, 344f, 60f)

        assertEquals(0f, blobExposure(circle, circle), 0.001f)
        assertEquals(0f, blobPairFuse(circle, circle, maxFuse = 20f, reach = 20f), 0.001f)
        assertEquals(0f, blobExposure(group, circle), 0.001f)
        assertEquals(0f, blobPairFuse(group, circle, maxFuse = 20f, reach = 20f), 0.001f)

        val slightPeek = Rect(292f, 16f, 336f, 60f)
        val slightFuse = blobPairFuse(circle, slightPeek, maxFuse = 20f, reach = 20f)
        assertTrue("Expected subtle fuse on slight overlap, got $slightFuse", slightFuse in 0.1f..5f)

        val touching = Rect(256f, 16f, 300f, 60f)
        assertEquals(20f, blobPairFuse(circle, touching, maxFuse = 20f, reach = 20f), 0.001f)

        val separated = Rect(230f, 16f, 274f, 60f)
        assertEquals(0f, blobPairFuse(circle, separated, maxFuse = 20f, reach = 20f), 0.001f)
    }

    @Test
    fun morphStepPreservesEndpointIdentityAndSymmetricLinearMotion() {
        val mid = 200f
        val single = listOf(shape(Rect(340f, 16f, 384f, 60f), leading = false))
        val pair = listOf(
            target(Rect(268f, 16f, 312f, 60f)),
            target(Rect(320f, 16f, 384f, 60f)),
        )

        // m = 0 keeps exact input shapes without spawning stacked duplicates.
        val atZero = morphStep(single, pair, m = 0f, mid = mid)
        assertEquals(1, atZero.shapes.size)
        assertEquals(single[0].baseRect, atZero.shapes[0].baseRect)

        // Splitting at m = 0.5 produces two separated live shapes that never move backwards.
        val midStep = morphStep(single, pair, m = 0.5f, mid = mid)
        assertEquals(2, midStep.shapes.size)
        val firstLeft = midStep.shapes[0].baseRect.left
        assertTrue(firstLeft in 320f..340f)
        val splitLeft = midStep.shapes[1].baseRect.left
        assertTrue(splitLeft in 268f..340f)

        // Merging 2 -> 1 drops the absorbed ghost at m = 1.
        val pairShapes = pair.map { shape(it.rect, leading = false) }
        val singleTarget = listOf(target(Rect(288f, 16f, 384f, 60f)))
        val mergingMid = morphStep(pairShapes, singleTarget, m = 0.5f, mid = mid)
        assertEquals(2, mergingMid.shapes.size)
        assertEquals(1, mergingMid.shapes.count { !it.absorbing })
        assertEquals(1, mergingMid.shapes.count { it.absorbing })

        val mergedEnd = morphStep(pairShapes, singleTarget, m = 1f, mid = mid)
        assertEquals(1, mergedEnd.shapes.size)
        assertEquals(singleTarget[0].rect, mergedEnd.shapes[0].baseRect)
        assertFalse(mergedEnd.shapes[0].absorbing)
    }

    @Test
    fun chainedTransitionsNeverCompoundSwellAndStayContinuousWhenIntermediateFinishes() {
        val mid = 200f
        val bar0 = listOf(
            shape(Rect(16f, 16f, 60f, 60f), leading = true),
            shape(Rect(288f, 16f, 384f, 60f), leading = false),
        )
        val bar1 = listOf(
            target(Rect(16f, 16f, 60f, 60f)),
            target(Rect(340f, 16f, 384f, 60f)),
        )
        val bar2 = listOf(
            target(Rect(16f, 16f, 60f, 60f)),
            target(Rect(268f, 16f, 312f, 60f)),
            target(Rect(320f, 16f, 384f, 60f)),
        )
        val bar3 = listOf(
            target(Rect(16f, 16f, 60f, 60f)),
            target(Rect(288f, 16f, 384f, 60f)),
        )

        val step1 = morphStep(bar0, bar1, m = 0.5f, mid = mid)
        val step2 = morphStep(step1.shapes, bar2, m = 0.5f, mid = mid)
        val step3 = morphStep(step2.shapes, bar3, m = 0.5f, mid = mid)
        val finalShapes = step3.shapes.map { it.withFinalSwell() }

        val maxAllowedHeight = 44f * (1f + SwellY) + 0.01f
        for (s in finalShapes) {
            assertTrue("Height ${s.rect.height} exceeded bounded swell $maxAllowedHeight", s.rect.height <= maxAllowedHeight)
        }
        // Unchanged back button stays exact 44f without swelling.
        val back = finalShapes.first { it.leading }
        assertEquals(44f, back.rect.height, 0.001f)

        // Continuity when bar2 finishes merging into bar3 while bar3 starts morphing to bar2:
        val beforeFinish1 = morphStep(bar2.map { shape(it.rect, it.rect.center.x < mid) }, bar3, m = 0.998f, mid = mid)
        val beforeFinish2 = morphStep(beforeFinish1.shapes, bar2, m = 0.4f, mid = mid)
        val afterFinish = morphStep(bar3.map { shape(it.rect, it.rect.center.x < mid) }, bar2, m = 0.4f, mid = mid)
        assertEquals(afterFinish.shapes.size, beforeFinish2.shapes.size)
        for (i in afterFinish.shapes.indices) {
            assertEquals(afterFinish.shapes[i].baseRect.left, beforeFinish2.shapes[i].baseRect.left, 0.5f)
            assertEquals(afterFinish.shapes[i].baseRect.right, beforeFinish2.shapes[i].baseRect.right, 0.5f)
        }
    }

    @Test
    fun morphSwellRampsSmoothlyWithoutBinaryThresholdJump() {
        val base = Rect(340f, 16f, 384f, 60f)
        val tinyShift = Rect(338.5f, 16f, 382.5f, 60f)
        val swell = shapeChange(base, tinyShift)
        assertTrue("Tiny 1.5px delta should not trigger full swell, got $swell", swell < 0.05f)
        assertEquals(0f, shapeChange(base, base), 0.001f)
        assertEquals(1f, shapeChange(base, Rect(288f, 16f, 384f, 60f)), 0.001f)
    }

    @Test
    fun glassSlotAssignmentKeepsLeadingAndTrailingSlotsStableAcrossFadeAndSplit() {
        val dummyBackdrop = object : Backdrop {
            override val isCoordinatesDependent: Boolean = false

            override fun DrawScope.drawBackdrop(
                density: Density,
                coordinates: LayoutCoordinates?,
                layerBlock: (GraphicsLayerScope.() -> Unit)?,
            ) = Unit
        }
        val source = GlassSource(dummyBackdrop, dummyBackdrop)
        val fill = GlassFill(MochiGlass(), source)
        val leading = MorphShape(
            baseRect = Rect(16f, 16f, 60f, 60f),
            rect = Rect(16f, 16f, 60f, 60f),
            corner = -1f,
            color = Color.White,
            alpha = 1f,
            leading = true,
            glass = fill,
            shadow = 0f,
        )
        val trailingA = MorphShape(
            baseRect = Rect(268f, 16f, 312f, 60f),
            rect = Rect(268f, 16f, 312f, 60f),
            corner = -1f,
            color = Color.White,
            alpha = 0.6f,
            leading = false,
            glass = fill,
            shadow = 0.2f,
        )
        val trailingB = MorphShape(
            baseRect = Rect(320f, 16f, 384f, 60f),
            rect = Rect(320f, 16f, 384f, 60f),
            corner = -1f,
            color = Color.White,
            alpha = 0.6f,
            leading = false,
            glass = fill,
            shadow = 0.2f,
        )

        val midFadeSlots = assignGlassSlots(SharedBarFrame(listOf(leading, trailingA, trailingB), emptyList(), 0.8f), fill)
        assertNotNull(midFadeSlots[0])
        assertNotNull(midFadeSlots[1])
        assertNull(midFadeSlots[2])
        assertEquals(1, midFadeSlots[0]!!.blobs.size)
        assertEquals(2, midFadeSlots[1]!!.blobs.size)
        assertEquals(0f, midFadeSlots[0]!!.shadow, 0.001f)
        assertEquals(0.2f, midFadeSlots[1]!!.shadow, 0.001f)

        // When trailing shapes disappear, leading stays in slot 0.
        val leadingOnly = assignGlassSlots(SharedBarFrame(listOf(leading), emptyList(), 0.5f), fill)
        assertNotNull(leadingOnly[0])
        assertNull(leadingOnly[1])
    }

    @Test
    fun navHostSharedBarStaysContinuousAcrossRapidPushesAndPopToRoot() {
        lateinit var nav: MochiNavigator
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false, materials = mochiGlassMaterials()) {
                nav = rememberMochiNavigator("root")
                Box(Modifier.size(360.dp, 640.dp)) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        Box(Modifier.fillMaxSize()) {
                            MochiTitleBar(
                                title = route,
                                navigationIcon = {
                                    if (route != "root") MochiBackButton()
                                },
                                actions = {
                                    when (route) {
                                        "bar/0" -> MochiBarGroup(navId = "trailing") {
                                            MochiBarGroupItem(onClick = {}, navId = "a", contentKey = "a") { Text("A") }
                                            MochiBarGroupItem(onClick = {}, navId = "b", contentKey = "b") { Text("B") }
                                        }

                                        "bar/1" -> MochiBarIconButton(onClick = {}, navId = "trailing", contentKey = "b") { Text("B") }

                                        "bar/2" -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            MochiBarIconButton(onClick = {}, navId = "add", contentKey = "add") { Text("+") }
                                            MochiBarButton("编辑", onClick = {}, navId = "edit")
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        fun pumpLayoutFrames() {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }

        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            nav.push("bar/0")
        }
        pumpLayoutFrames()
        rule.runOnIdle {
            assertTrue(nav.hasSlideTransition)
            val entry0 = nav.entries.last()
            assertNotNull("Newly pushed page contentCoords should be attached", entry0.contentCoords)
            runBlocking { entry0.progress.snapTo(0.5f) }
            val frame = sharedBarFrame(nav, 360f * rule.density.density, 12f * rule.density.density)
            assertNotNull(frame)
            assertTrue(frame!!.shapes.any { it.leading })
            assertTrue(frame.shapes.any { !it.leading })
        }

        // Rapid chain push bar/1 and bar/2 while bar/0 is mid-transition.
        rule.runOnIdle {
            nav.push("bar/1")
            nav.push("bar/2")
        }
        pumpLayoutFrames()
        rule.runOnIdle {
            val e1 = nav.entries[2]
            val e2 = nav.entries[3]
            runBlocking {
                e1.progress.snapTo(0.5f)
                e2.progress.snapTo(0.5f)
            }
            val frame = sharedBarFrame(nav, 360f * rule.density.density, 12f * rule.density.density)
            assertNotNull(frame)
            val maxH = 44f * rule.density.density * (1f + SwellY) + 1f
            frame!!.shapes.forEach { s ->
                assertTrue("Chained bar shape height ${s.rect.height} exceeded $maxH", s.rect.height <= maxH)
            }
        }

        // Settle to bar/2 (so root is uncomposed), then popTo(0) and verify recovery.
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.mainClock.autoAdvance = false
        rule.runOnIdle {
            assertTrue(nav.popTo(0))
            // Before restored root is laid out, in-page buttons must not be hidden by isBarCarried.
            val topBars = nav.barsOf(nav.entries.last())
            assertTrue(topBars.isNotEmpty())
            assertTrue(topBars.none { nav.isBarCarried(it) })
        }
        pumpLayoutFrames()
        rule.runOnIdle {
            val root = nav.entries.first()
            assertNotNull("Restored root page must attach contentCoords on popTo(0)", root.contentCoords)
            val frame = sharedBarFrame(nav, 360f * rule.density.density, 12f * rule.density.density)
            assertNotNull("Shared bar frame must not drop on popTo(0)", frame)
            assertTrue(nav.barsOf(nav.entries.last()).any { nav.isBarCarried(it) })
        }
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        rule.runOnIdle {
            assertEquals(listOf("root"), nav.backStack)
            assertFalse(nav.hasSlideTransition)
        }
    }

    @Test
    fun narrowingPillAndCircleFuseThenSeparateAndRebound() {
        val inner = Rect(266f, 16f, 310f, 60f)
        val outer = Rect(320f, 16f, 386f, 60f)
        val single = Rect(342f, 16f, 386f, 60f)
        val pair = listOf(shape(outer, false), shape(inner, false))
        val target = listOf(target(single))
        for (back in listOf(false, true)) {
            val motion = SharedBarMotion(if (back) 1f else 0f)
            val goal = if (back) 0f else 1f
            motion.retarget(goal)
            var widest = 0f
            var firstEdge = inner.left
            var connected = false
            var detached = false
            var minHeight = outer.height
            var maxHeight = outer.height
            repeat(60) {
                motion.advance(1f / 60)
                val pose = checkNotNull(motion.pose)
                val shapes = morphStep(pair, target, pose.visibility, 200f, back, pose).shapes.map { it.withFinalSwell() }
                val host = shapes.first()
                maxHeight = maxOf(maxHeight, host.rect.height)
                minHeight = minOf(minHeight, host.rect.height)
                if (shapes.size == 2) {
                    val child = shapes.last()
                    val gap = host.rect.left - child.rect.right
                    val bridge = sharedBarShapePairFuse(host, child, host.rect, child.rect, fuseEnvelope(pose.visibility), 1f)
                    widest = maxOf(widest, gap)
                    firstEdge = minOf(firstEdge, child.rect.left)
                    if (bridge > 0f && gap < bridge / 2f) {
                        assertFalse("Reattached after release", detached)
                        connected = true
                    } else if (back && connected && gap > 0f) {
                        detached = true
                    }
                }
                if (it == 59) {
                    assertEquals(if (back) outer else single, host.rect)
                    if (back) assertEquals(inner, shapes.last().rect) else assertEquals(1, shapes.size)
                }
            }
            assertTrue(motion.atRest(goal))
            assertTrue(connected)
            assertTrue(maxHeight in 49f..(44f * (1f + SwellY) + 0.01f))
            assertTrue(minHeight in 42f..43.9f)
            if (back) {
                assertTrue(detached)
                assertTrue("Expected overshoot, left=$firstEdge", firstEdge in 257f..265f)
                assertTrue("Expected gap rebound, gap=$widest", widest > 11f)
            }
        }
    }

    @Test
    fun rapidAlternatingPushesStayContinuousWithoutTextTwitchOrEndingGlassDrop() {
        lateinit var nav: MochiNavigator
        rule.setContent {
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false, materials = mochiGlassMaterials()) {
                nav = rememberMochiNavigator("folder/0")
                Box(Modifier.size(390.dp, 640.dp)) {
                    MochiNavHost(nav, Modifier.fillMaxSize()) { route ->
                        val depth = route.removePrefix("folder/").toIntOrNull() ?: 0
                        val singleMore = depth % 2 == 1
                        Box(Modifier.fillMaxSize()) {
                            MochiTitleBar(
                                title = route,
                                navigationIcon = {
                                    if (depth > 0) MochiBackButton()
                                },
                                actions = {
                                    if (singleMore) {
                                        MochiBarIconButton(onClick = {}, navId = "trailing", contentKey = "more") { Text("⋯") }
                                    } else {
                                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                            MochiBarIconButton(onClick = {}, navId = "folder.add", contentKey = "folder-add") { Text("+") }
                                            MochiBarButton("编辑", onClick = {}, navId = "edit")
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        fun pumpTwoFrames() {
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
            rule.mainClock.advanceTimeByFrame()
            rule.waitForIdle()
        }

        rule.mainClock.autoAdvance = false
        val widthPx = 390f * rule.density.density
        val blurPx = 15f * rule.density.density

        // Push folder/1 (2 -> 1), advance 128ms, push folder/2 (1 -> 2), advance 128ms, push folder/3 (2 -> 1)
        var prevRightEdge = Float.NaN
        var maxRightJumpDp = 0f

        for (stepIdx in 1..4) {
            rule.runOnIdle { nav.push("folder/$stepIdx") }
            repeat(8) {
                rule.mainClock.advanceTimeByFrame()
                rule.waitForIdle()
                rule.runOnIdle {
                    val frame = sharedBarFrame(nav, widthPx, blurPx) ?: return@runOnIdle
                    val trailing = frame.shapes.filter { !it.leading }
                    if (trailing.isNotEmpty()) {
                        val maxR = trailing.maxOf { it.rect.right }
                        if (!prevRightEdge.isNaN()) {
                            val jumpDp = kotlin.math.abs(maxR - prevRightEdge) / rule.density.density
                            maxRightJumpDp = maxOf(maxRightJumpDp, jumpDp)
                        }
                        prevRightEdge = maxR
                    }
                    // Any newly appearing incoming item (alpha in 0.05..0.55) that is not a carried back button must carry blur > 0.
                    for (c in frame.contents) {
                        if (c.handle.id != BackBarItemId && !c.exiting && c.alpha in 0.08f..0.50f) {
                            assertTrue(
                                "Content '${c.handle.id}' flashed at alpha=${c.alpha} without blur (${c.blur})",
                                c.blur > blurPx * 0.15f,
                            )
                        }
                    }
                }
            }
        }

        assertTrue("Rapid consecutive pushes caused right-edge twitch of ${maxRightJumpDp}dp", maxRightJumpDp < 6.5f)

        // Let all animations finish and verify suppression is cleared and final page's glass buttons remain attached and visible.
        rule.mainClock.autoAdvance = true
        rule.waitForIdle()
        pumpTwoFrames()
        rule.runOnIdle {
            assertFalse(nav.hasSlideTransition)
            assertFalse(nav.isTransitioning)
            assertEquals(0, ui.feice.mochi.effect.glass.GlassDrawSuppression.depth)
            val topEntry = nav.entries.last()
            val topCoords = topEntry.contentCoords
            assertNotNull(topCoords)
            val topShapeHandles = nav.barsOf(topEntry).filterIsInstance<BarShapeHandle>()
            assertEquals("Expected 3 resting top-bar buttons (back + folder.add + edit) on folder/4", 3, topShapeHandles.size)
            assertTrue(topShapeHandles.none { nav.isBarCarried(it) })
            assertTrue(
                topShapeHandles.all {
                    val r = it.restRect(topCoords!!)
                    r != null && r.width > 1f && r.height > 1f
                },
            )

            // Verify GlassDrawSuppression wakeup contract directly so suppressed child glass layers always redraw on handoff end.
            var signalReads = 0
            var woken = 0
            val wakeups = LinkedHashSet<() -> Unit>()
            ui.feice.mochi.effect.glass.GlassDrawSuppression.withSignal({
                signalReads++
                true
            }, wakeups) {
                assertEquals(1, ui.feice.mochi.effect.glass.GlassDrawSuppression.depth)
                ui.feice.mochi.effect.glass.GlassDrawSuppression.observe { woken++ }
            }
            assertEquals(0, ui.feice.mochi.effect.glass.GlassDrawSuppression.depth)
            assertEquals(1, signalReads)
            assertEquals(1, wakeups.size)
            wakeups.forEach { it() }
            assertEquals(1, woken)
        }
    }

    private fun shape(rect: Rect, leading: Boolean) = MorphShape(
        baseRect = rect,
        rect = rect,
        corner = -1f,
        color = Color.White,
        alpha = 1f,
        leading = leading,
        shadow = 0f,
    )

    private fun target(rect: Rect) = MorphTarget(rect = rect, cornerRadius = -1f, color = Color.White, shadow = 0f)
}
