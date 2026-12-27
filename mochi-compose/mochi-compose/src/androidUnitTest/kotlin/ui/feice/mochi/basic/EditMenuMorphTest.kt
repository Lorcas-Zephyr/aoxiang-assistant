// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.math.min
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.effect.elastic.MochiFollowSpring
import ui.feice.mochi.effect.elastic.rubberBandPull

class EditMenuMorphTest {
    private val density = 3f
    private val restCapsuleRect = Rect(120f, 300f, 960f, 438f) // 280dp x 46dp at 3x density

    @Test
    fun circularCapsuleRadiusAndExactEndpointsAcrossOpenAndClose() {
        for (upward in listOf(true, false)) {
            for (arrowH in listOf(0f, 19.5f)) {
                for (pivotX in listOf(restCapsuleRect.center.x, restCapsuleRect.left + 90f, restCapsuleRect.right - 90f)) {
                    val expectedSeed = editMenuSeedRect(restCapsuleRect, upward, pivotX, arrowH, density)
                    assertEquals(expectedSeed.width, expectedSeed.height, 1e-4f)

                    // 1) Open 0..1 (+ spring overshoot 1.03)
                    val startFrame = morphEditMenuOpen(
                        spatialProgress = 0f,
                        effectsProgress = 0f,
                        restCapsuleRect = restCapsuleRect,
                        upward = upward,
                        pivotX = pivotX,
                        arrowHeightPx = arrowH,
                        density = density,
                    )
                    assertRectEquals(expectedSeed, startFrame.platter, 1e-3f)
                    assertTrue(startFrame.focalScale > 1.1f)
                    assertTrue(startFrame.blurDp > 4f)
                    assertTrue(startFrame.lensStrength > 0.9f)

                    for (step in 0..103) {
                        val t = step / 100f
                        val eff = t.coerceIn(0f, 1f)
                        val frame = morphEditMenuOpen(
                            spatialProgress = t,
                            effectsProgress = eff,
                            restCapsuleRect = restCapsuleRect,
                            upward = upward,
                            pivotX = pivotX,
                            arrowHeightPx = arrowH,
                            density = density,
                        )
                        val expectedR = min(frame.platter.width, frame.platter.height) * 0.5f
                        assertEquals("Open radius must be exact circular cap at t=$t", expectedR, frame.radius, 1e-4f)
                    }

                    // Height blooms faster than width so droplet plumps up before stretching horizontally
                    val early = morphEditMenuOpen(0.30f, 0.30f, restCapsuleRect, upward, pivotX, arrowH, density)
                    val wFrac = (early.platter.width - expectedSeed.width) / (restCapsuleRect.width - expectedSeed.width)
                    val hFrac = (early.platter.height - expectedSeed.height) / (restCapsuleRect.height - expectedSeed.height)
                    assertTrue("Expected height bloom ($hFrac) > width bloom ($wFrac)", hFrac > wFrac)

                    val settledOpen = morphEditMenuOpen(1f, 1f, restCapsuleRect, upward, pivotX, arrowH, density)
                    assertRectEquals(restCapsuleRect, settledOpen.platter, 1e-3f)
                    assertEquals(1f, settledOpen.alpha, 1e-4f)
                    assertEquals(1f, settledOpen.reveal, 1e-4f)
                    assertEquals(0f, settledOpen.blurDp, 1e-4f)
                    assertEquals(0f, settledOpen.lensStrength, 1e-4f)
                    assertEquals(1f, settledOpen.focalScale, 1e-4f)

                    // 2) Close 1..0
                    val closeStart = morphEditMenuClose(1f, 1f, restCapsuleRect, upward, pivotX, arrowH, density)
                    assertRectEquals(restCapsuleRect, closeStart.platter, 1e-3f)

                    for (step in 100 downTo 0) {
                        val t = step / 100f
                        val frame = morphEditMenuClose(
                            spatialProgress = t,
                            effectsProgress = t,
                            restCapsuleRect = restCapsuleRect,
                            upward = upward,
                            pivotX = pivotX,
                            arrowHeightPx = arrowH,
                            density = density,
                        )
                        val expectedR = min(frame.platter.width, frame.platter.height) * 0.5f
                        assertEquals("Close radius must be exact circular cap at t=$t", expectedR, frame.radius, 1e-4f)
                        assertTrue(
                            "Close must not puff vertically above rest height at t=$t",
                            frame.platter.height <= restCapsuleRect.height + 1e-3f,
                        )
                    }

                    val expectedEndSeed = editMenuSeedRect(restCapsuleRect, upward, pivotX, arrowH, density, scale = 0.85f)
                    val closeEnd = morphEditMenuClose(0f, 0f, restCapsuleRect, upward, pivotX, arrowH, density)
                    assertRectEquals(expectedEndSeed, closeEnd.platter, 1e-3f)
                    assertEquals(0f, closeEnd.alpha, 1e-4f)
                    assertEquals(0f, closeEnd.reveal, 1e-4f)
                }
            }
        }
    }

    @Test
    fun midFlightOpenToCloseAndCloseToOpenPreservePositionContinuity() {
        val pivotX = restCapsuleRect.left + 210f
        val arrowH = 19.5f

        for (interruptS in listOf(0.14f, 0.42f, 0.71f, 0.93f, 1.024f)) {
            val driver = EditMenuMorphDriver()
            val bufBefore = EditMenuFrameBuffer()
            val bufAfter = EditMenuFrameBuffer()
            val interruptE = interruptS.coerceIn(0f, 1f)

            // Start fresh open and advance to interruptS
            driver.beginOpen(fresh = true, currentSpatial = 0f, currentEffects = 0f)
            driver.evaluateInto(bufBefore, interruptS, interruptE, restCapsuleRect, true, pivotX, arrowH, density)
            val snapBeforeClose = bufBefore.toSnapshot()

            // Reverse mid-flight: Open -> Close
            driver.beginClose(currentSpatial = interruptS, currentEffects = interruptE)
            driver.evaluateInto(bufAfter, interruptS, interruptE, restCapsuleRect, true, pivotX, arrowH, density)
            val snapAfterClose = bufAfter.toSnapshot()

            assertMaxEdgeJumpLessThan(snapBeforeClose.platter, snapAfterClose.platter, 0.5f)
            assertEquals(snapBeforeClose.alpha, snapAfterClose.alpha, 1e-3f)
            assertEquals(snapBeforeClose.reveal, snapAfterClose.reveal, 1e-3f)
            assertEquals(
                min(snapAfterClose.platter.width, snapAfterClose.platter.height) * 0.5f,
                snapAfterClose.radius,
                1e-4f,
            )

            // Continue closing partway, then reverse again: Close -> Open
            val reopenS = (interruptS * 0.48f).coerceIn(0.05f, 0.95f)
            val reopenE = (interruptE * 0.35f).coerceIn(0.02f, 0.95f)
            driver.evaluateInto(bufBefore, reopenS, reopenE, restCapsuleRect, true, pivotX, arrowH, density)
            val snapBeforeReopen = bufBefore.toSnapshot()

            driver.beginOpen(fresh = false, currentSpatial = reopenS, currentEffects = reopenE)
            driver.evaluateInto(bufAfter, reopenS, reopenE, restCapsuleRect, true, pivotX, arrowH, density)
            val snapAfterReopen = bufAfter.toSnapshot()

            assertMaxEdgeJumpLessThan(snapBeforeReopen.platter, snapAfterReopen.platter, 0.5f)
            assertEquals(snapBeforeReopen.alpha, snapAfterReopen.alpha, 1e-3f)
            assertEquals(snapBeforeReopen.reveal, snapAfterReopen.reveal, 1e-3f)

            // Finish reopening to 1f -> must land on exact restCapsuleRect
            driver.evaluateInto(bufAfter, 1f, 1f, restCapsuleRect, true, pivotX, arrowH, density)
            assertRectEquals(restCapsuleRect, bufAfter.toSnapshot().platter, 1e-3f)
        }
    }

    @Test
    fun outOfBoundsPointerDragAppliesRubberBandStretchAndReturnsToRest() {
        val maxPullPx = 26f * density
        val dragRightAndUp = Offset(restCapsuleRect.right + 150f, restCapsuleRect.top - 110f)
        val rawPullAway = rubberBandPull(dragRightAndUp, restCapsuleRect, maxPullPx)
        val adjustedPullAway = editMenuResistPull(rawPullAway, upward = true)
        assertTrue(adjustedPullAway.x > 0f)
        assertTrue(adjustedPullAway.y < 0f)

        val stretchedAway = morphEditMenuOpen(
            spatialProgress = 1f,
            effectsProgress = 1f,
            restCapsuleRect = restCapsuleRect,
            upward = true,
            density = density,
            pull = adjustedPullAway,
        )
        assertTrue(stretchedAway.platter.right > restCapsuleRect.right + 10f)
        assertTrue(stretchedAway.platter.top < restCapsuleRect.top - 5f)
        assertEquals(
            min(stretchedAway.platter.width, stretchedAway.platter.height) * 0.5f,
            stretchedAway.radius,
            1e-4f,
        )

        // Pulling toward the anchor (+Y when upward = true) resists by 0.45x
        val dragTowardAnchor = Offset(restCapsuleRect.center.x, restCapsuleRect.bottom + 110f)
        val rawToward = rubberBandPull(dragTowardAnchor, restCapsuleRect, maxPullPx)
        val resistedToward = editMenuResistPull(rawToward, upward = true)
        assertEquals(rawToward.y * 0.45f, resistedToward.y, 1e-4f)
        assertTrue(abs(resistedToward.y) < abs(adjustedPullAway.y))

        // Releasing pointer springs pull back to zero and restores exact restCapsuleRect
        val follow = MochiFollowSpring(response = 0.36f, dampingRatio = 0.7f)
        follow.snapTo(adjustedPullAway)
        repeat(120) {
            follow.step(Offset.Zero, 1f / 60f)
        }
        val settledPull = if (follow.value.getDistance() < 0.3f) Offset.Zero else follow.value
        assertEquals(Offset.Zero, settledPull)

        val releasedFrame = morphEditMenuOpen(
            spatialProgress = 1f,
            effectsProgress = 1f,
            restCapsuleRect = restCapsuleRect,
            upward = true,
            density = density,
            pull = settledPull,
        )
        assertRectEquals(restCapsuleRect, releasedFrame.platter, 1e-4f)
    }

    private fun assertRectEquals(expected: Rect, actual: Rect, delta: Float) {
        assertEquals(expected.left, actual.left, delta)
        assertEquals(expected.top, actual.top, delta)
        assertEquals(expected.right, actual.right, delta)
        assertEquals(expected.bottom, actual.bottom, delta)
    }

    private fun assertMaxEdgeJumpLessThan(a: Rect, b: Rect, maxJumpPx: Float) {
        val maxDiff = maxOf(
            abs(a.left - b.left),
            abs(a.top - b.top),
            abs(a.right - b.right),
            abs(a.bottom - b.bottom),
        )
        assertTrue("Expected edge jump < ${maxJumpPx}px, but was ${maxDiff}px ($a -> $b)", maxDiff < maxJumpPx)
    }
}
