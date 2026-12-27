// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.about

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MochiPileTest {
    private val frame = 1f / 60f

    private fun settled() = MochiPile(7, top = 76f).apply {
        resize(358f, 372f)
        run(8f)
    }

    private fun MochiPile.run(seconds: Float) = repeat((seconds / frame).toInt()) { step(frame) }

    private fun MochiPile.drag(ball: MochiBall, x: Float, y: Float) {
        grab(ball, ball.x, ball.y)
        repeat(30) {
            moveTo(ball, ball.fingerX + (x - ball.fingerX) * 0.3f, ball.fingerY + (y - ball.fingerY) * 0.3f)
            step(frame)
        }
    }

    @Test
    fun pileSettlesInsideTheStageAndStopsRequestingFrames() {
        val pile = settled()
        assertFalse("静止后应停下", pile.awake)
        for (ball in pile.balls) {
            assertTrue("越界 ${ball.index}: ${ball.x},${ball.y}", ball.x in 10f..348f && ball.y in 76f..362f)
            assertTrue(ball.shape.all { it.isFinite() })
        }
    }

    @Test
    fun threeOnTheStickMakeASkewerAndPullingTakesOneOff() {
        val pile = settled()
        var full = 0
        pile.onSkewer = { if (it) full++ }
        repeat(3) {
            val ball = pile.balls.filter { !it.skewered }.minBy { it.y }
            pile.drag(ball, pile.stickX, 112f)
            pile.release(ball)
            pile.run(2f)
        }
        assertEquals(3, pile.skewer.size)
        assertEquals(1, full)
        pile.run(8f)
        assertFalse("串满后也应停下", pile.awake)
        val ys = pile.skewer.map { it.y }
        assertEquals("先串的在下面", ys.sortedDescending(), ys)

        pile.drag(pile.skewer.last(), 80f, 120f)
        assertEquals(2, pile.skewer.size)
    }

    @Test
    fun holdingStillIntroducesOnce() {
        val pile = settled()
        var count = 0
        pile.onIntroduce = { count++ }
        val ball = pile.balls.minBy { it.y }
        pile.grab(ball, ball.x, ball.y)
        pile.run(0.3f)
        assertEquals(0, count)
        pile.run(1f)
        assertEquals(1, count)
        assertTrue(ball.swell > 0.9f)
    }

    @Test
    fun hardThrowsNeverLeaveTheStage() {
        val pile = settled()
        for (round in 0 until 12) {
            val ball = pile.balls[round % 7]
            pile.grab(ball, ball.x, ball.y)
            pile.moveTo(ball, if (round % 2 == 0) 5000f else -5000f, if (round % 3 == 0) 5000f else -5000f)
            pile.run(0.1f)
            pile.release(ball)
            pile.run(0.5f)
        }
        pile.run(10f)
        assertFalse(pile.awake)
        for (ball in pile.balls) assertTrue("${ball.x},${ball.y}", ball.x in 10f..348f && ball.y in 76f..362f)
    }

    /** 相邻两颗的轮廓都不越过对方，也不越过容器边距，猛甩时每一帧都成立 */
    @Test
    fun outlinesNeverOverlapOrTouchTheContainerEdge() {
        val pile = settled()
        repeat(280) { frameIndex ->
            val ball = pile.balls[frameIndex / 40]
            if (frameIndex % 40 == 0) pile.grab(ball, ball.x, ball.y)
            if (frameIndex % 40 < 30) pile.moveTo(ball, 180f + 260f * sin(frameIndex * 0.35f), 250f + 200f * cos(frameIndex * 0.5f))
            if (frameIndex % 40 == 30) pile.release(ball)
            pile.step(frame)
            for (a in pile.balls) {
                for (i in a.shape.indices) {
                    val angle = 2f * PI.toFloat() * i / a.shape.size
                    val x = a.x + a.shape[i] * cos(angle)
                    val y = a.y + a.shape[i] * sin(angle)
                    assertTrue("第 $frameIndex 帧越过边距：$x,$y", x in 9.9f..348.1f && y in 75.9f..362.1f)
                    for (b in pile.balls) {
                        if (b !== a) {
                            val d = hypot(x - b.x, y - b.y)
                            val toward = ((atan2(y - b.y, x - b.x) / (2f * PI.toFloat()) + 1f) * b.shape.size).roundToInt() % b.shape.size
                            assertTrue("第 $frameIndex 帧 ${a.index} 盖住 ${b.index}：$d < ${b.shape[toward]}", d > b.shape[toward] - 1.5f)
                        }
                    }
                }
            }
        }
    }

    private fun MochiPile.tiltTo(x: Float, y: Float) = repeat(40) { tilt(x, y) }

    @Test
    fun tiltingRollsThePileAndItStillComesToRest() {
        val pile = settled()
        for ((x, y) in listOf(-1f to 0f, 1f to 0f, 0f to -1f, 0.7f to -0.7f, -0.7f to 0.7f, 0.7f to 0.7f, 0.95f to 0.3f, 0f to 1f)) {
            pile.tiltTo(x, y)
            assertTrue(pile.awake)
            pile.run(12f)
            assertFalse("重力 $x,$y 下没有停住", pile.awake)
            val towards = pile.balls.sumOf { (it.x - 179f) * x.toDouble() + (it.y - 219f) * y } / 7
            assertTrue("重力 $x,$y 下应往那边滚：$towards", towards > 20)
        }
    }

    @Test
    fun handTremorAndLyingFlatDoNotKeepItAwake() {
        val pile = settled()
        repeat(300) {
            pile.tilt(0.03f * sin(it * 1.7f), 1f + 0.03f * cos(it * 2.3f))
            pile.step(frame)
        }
        assertFalse(pile.awake)
        pile.tiltTo(0.02f, 0.03f)
        pile.run(6f)
        assertFalse(pile.awake)
        for (ball in pile.balls) assertTrue(ball.y > 200f)
    }

    @Test
    fun turningUpsideDownEmptiesTheStick() {
        val pile = settled()
        val ball = pile.balls.minBy { it.y }
        pile.drag(ball, pile.stickX, 112f)
        pile.release(ball)
        pile.run(3f)
        assertEquals(1, pile.skewer.size)
        pile.tiltTo(0f, -1f)
        pile.run(3f)
        assertEquals(0, pile.skewer.size)
    }
}
