// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollDispatcher
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import java.lang.reflect.Proxy
import java.util.IdentityHashMap
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.effect.glass.engine.LIQUID_COMBINED_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_FACE_AGSL
import ui.feice.mochi.effect.glass.engine.LiquidUniformBuffers
import ui.feice.mochi.effect.glass.engine.WindowLumaCopy
import ui.feice.mochi.effect.glass.engine.liquidRecipe
import ui.feice.mochi.effect.mask.mochiScrollEdgeBlurSource
import ui.feice.mochi.navigation.CarriedBackdrop
import ui.feice.mochi.navigation.GlassSlotScratch
import ui.feice.mochi.navigation.HideHandle
import ui.feice.mochi.navigation.MochiNavigator
import ui.feice.mochi.navigation.MorphShape
import ui.feice.mochi.navigation.MorphTarget
import ui.feice.mochi.navigation.NavCoverBackdrop
import ui.feice.mochi.navigation.SharedBarFrame
import ui.feice.mochi.navigation.fillGlassSlots
import ui.feice.mochi.navigation.morphStep
import ui.feice.mochi.theme.MochiGlass
import ui.feice.mochi.theme.MochiGlassStyle

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class LiquidGlassTransitionTest {
    @get:Rule val rule = createComposeRule()

    private val eps = 1e-4f
    private val coordsWindowPos = IdentityHashMap<LayoutCoordinates, Offset>()

    @Test
    fun continuousLiquidRecipeMatchesBooleanEndpointsAcrossStyles() {
        for (style in MochiGlassStyle.entries) {
            for (h in listOf(44f, 120f)) {
                for (thick in listOf(0.5f, 1f)) {
                    val lightRef = liquidRecipe(style, dark = false, h = h, thick = thick)
                    val darkRef = liquidRecipe(style, dark = true, h = h, thick = thick)
                    val atZero = liquidRecipe(style, darkAmount = 0f, h = h, thick = thick)
                    val atOne = liquidRecipe(style, darkAmount = 1f, h = h, thick = thick)

                    assertEquals(lightRef, atZero)
                    assertEquals(lightRef.hashCode(), atZero.hashCode())
                    assertEquals(0.5f, atZero.tintGrow, eps)

                    assertEquals(darkRef, atOne)
                    assertEquals(darkRef.hashCode(), atOne.hashCode())
                    assertEquals(0f, atOne.tintGrow, eps)
                }
            }
        }
    }

    @Test
    fun continuousLiquidRecipeAndTintMatrixInterpolateSmoothlyAndMonotonically() {
        val steps = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        val light = liquidRecipe(MochiGlassStyle.Regular, dark = false, h = 120f)
        val dark = liquidRecipe(MochiGlassStyle.Regular, dark = true, h = 120f)
        val uniforms = LiquidUniformBuffers()
        val tint = Color(0xFF0A84FF)
        val lightTint = uniforms.tintMatrix(tint, false).copyOf()
        val darkTint = uniforms.tintMatrix(tint, true).copyOf()

        val recipes = steps.map { d -> liquidRecipe(MochiGlassStyle.Regular, darkAmount = d, h = 120f) }

        for (idx in steps.indices) {
            val d = steps[idx]
            val r = recipes[idx]
            assertEquals("face[3]@$d", lerp(light.face[3], dark.face[3], d), r.face[3], eps)
            assertEquals("bfDarken@$d", lerp(light.bfDarken, dark.bfDarken, d), r.bfDarken, eps)
            assertEquals("bfLighten@$d", lerp(light.bfLighten, dark.bfLighten, d), r.bfLighten, eps)
            assertEquals("lumaComp@$d", lerp(light.lumaComp, dark.lumaComp, d), r.lumaComp, eps)
            assertEquals("kfSpread@$d", lerp(light.kfSpread, dark.kfSpread, d), r.kfSpread, eps)
            assertEquals("tintGrow@$d", 0.5f * (1f - d), r.tintGrow, eps)
            assertEquals("bleedOpacity@$d", lerp(light.bleedOpacity, dark.bleedOpacity, d), r.bleedOpacity, eps)
            assertEquals("shadowOpacity@$d", lerp(light.shadowOpacity, dark.shadowOpacity, d), r.shadowOpacity, eps)
            assertEquals("clampLimit@$d", lerp(light.clampLimit, dark.clampLimit, d), r.clampLimit, eps)

            val tm = uniforms.tintMatrix(tint, r)
            for (k in 0 until 12) {
                assertEquals("tint[$k]@$d", lerp(lightTint[k], darkTint[k], d), tm[k], eps)
            }
        }

        for (i in 0 until recipes.size - 1) {
            val cur = recipes[i]
            val next = recipes[i + 1]
            assertNotEquals(cur, next)
            assertTrue(next.face[3] < cur.face[3])
            assertTrue(next.bfDarken > cur.bfDarken)
            assertTrue(next.bfLighten < cur.bfLighten)
            assertTrue(next.lumaComp > cur.lumaComp)
            assertTrue(next.kfSpread > cur.kfSpread)
            assertTrue(next.tintGrow < cur.tintGrow)
        }
    }

    @Test
    fun sharedBarMorphAndGlassSlotsInterpolateDarkAmountContinuously() {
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
        val mid = 180f

        val cur = listOf(
            MorphShape(
                baseRect = Rect(16f, 16f, 60f, 60f),
                rect = Rect(16f, 16f, 60f, 60f),
                corner = -1f,
                color = Color.White,
                alpha = 1f,
                leading = true,
                glass = fill,
                shadow = 0f,
                darkAmount = 1f,
            ),
            MorphShape(
                baseRect = Rect(260f, 16f, 344f, 60f),
                rect = Rect(260f, 16f, 344f, 60f),
                corner = -1f,
                color = Color.White,
                alpha = 1f,
                leading = false,
                glass = fill,
                shadow = 0.5f,
                darkAmount = 1f,
            ),
        )
        val target = listOf(
            MorphTarget(
                rect = Rect(16f, 16f, 60f, 60f),
                cornerRadius = -1f,
                color = Color.White,
                glass = fill,
                shadow = 0f,
                darkAmount = 0f,
            ),
            MorphTarget(
                rect = Rect(300f, 16f, 344f, 60f),
                cornerRadius = -1f,
                color = Color.White,
                glass = fill,
                shadow = 1f,
                darkAmount = 0f,
            ),
        )

        val slotScratch = GlassSlotScratch()
        val expected = listOf(1f, 0.75f, 0.5f, 0.25f, 0f)
        val progresses = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
        for (idx in progresses.indices) {
            val m = progresses[idx]
            val want = expected[idx]
            val step = morphStep(cur, target, m = m, mid = mid)
            val swelledShapes = step.shapes.map { it.withFinalSwell() }
            assertEquals(2, swelledShapes.size)
            for (shape in swelledShapes) {
                assertEquals("shape.darkAmount@$m", want, shape.darkAmount, eps)
            }

            val frame = SharedBarFrame(swelledShapes, emptyList(), envelope = 0.5f)
            val slots = fillGlassSlots(frame, fill, slotScratch)
            assertNotNull(slots[0])
            assertNotNull(slots[1])
            assertEquals("slot0.darkAmount@$m", want, slots[0]!!.darkAmount, eps)
            assertEquals("slot1.darkAmount@$m", want, slots[1]!!.darkAmount, eps)
        }

        // Divergent darkAmount shapes on the same side split into separate slots instead of snapping together.
        val divergentA = MorphShape(
            baseRect = Rect(248f, 16f, 292f, 60f),
            rect = Rect(248f, 16f, 292f, 60f),
            corner = -1f,
            color = Color.White,
            alpha = 1f,
            leading = false,
            glass = fill,
            darkAmount = 0f,
        )
        val divergentB = MorphShape(
            baseRect = Rect(300f, 16f, 344f, 60f),
            rect = Rect(300f, 16f, 344f, 60f),
            corner = -1f,
            color = Color.White,
            alpha = 1f,
            leading = false,
            glass = fill,
            darkAmount = 1f,
        )
        val divergentSlots = fillGlassSlots(SharedBarFrame(listOf(divergentA, divergentB), emptyList(), 0.5f), fill, slotScratch)
        assertNull(divergentSlots[0])
        assertNotNull(divergentSlots[1])
        assertNotNull(divergentSlots[2])
        assertEquals(1f, divergentSlots[1]!!.darkAmount, eps)
        assertEquals(0f, divergentSlots[2]!!.darkAmount, eps)
    }

    @Test
    fun glassMotionAndWindowLumaCopyPairCountsAndAdvanceEpochCleanly() {
        val motionA = GlassMotion()
        val motionB = GlassMotion()
        val initialEpoch = WindowLumaCopy.motionEpoch
        assertFalse(WindowLumaCopy.motionActive)

        var refreshed = 0
        val onRefresh: () -> Unit = { refreshed += 1 }

        // Extra end() when idle is a safe no-op.
        motionA.end()
        assertFalse(motionA.active)
        assertFalse(WindowLumaCopy.motionActive)
        assertEquals(initialEpoch, WindowLumaCopy.motionEpoch)

        // First active host flips WindowLumaCopy.motionActive = true and advances epoch by 1.
        motionA.begin()
        motionA.markLowered(onRefresh)
        assertTrue(motionA.active)
        assertTrue(WindowLumaCopy.motionActive)
        assertEquals(initialEpoch + 1L, WindowLumaCopy.motionEpoch)

        // Nested begin() on same host and overlapping second host keep motionActive = true without extra epoch churn.
        motionA.begin()
        motionB.begin()
        assertTrue(WindowLumaCopy.motionActive)
        assertEquals(initialEpoch + 1L, WindowLumaCopy.motionEpoch)

        motionA.end()
        assertTrue(motionA.active)
        assertEquals(0, refreshed)
        assertTrue(WindowLumaCopy.motionActive)

        // motionA finishes and refreshes its lowered glass, while motionB keeps global WindowLumaCopy motion active.
        motionA.end()
        assertFalse(motionA.active)
        assertEquals(1, refreshed)
        assertTrue(WindowLumaCopy.motionActive)
        assertEquals(initialEpoch + 1L, WindowLumaCopy.motionEpoch)

        // Final active host ending flips motionActive = false and advances epoch again.
        motionB.end()
        assertFalse(motionB.active)
        assertFalse(WindowLumaCopy.motionActive)
        assertEquals(initialEpoch + 2L, WindowLumaCopy.motionEpoch)
    }

    private fun View.recordFrame() {
        viewTreeObserver.dispatchOnPreDraw()
        val root = RenderNode("glass-test")
        val canvas = root.beginRecording(width, height)
        try {
            draw(canvas)
        } finally {
            root.endRecording()
            root.discardDisplayList()
        }
    }

    @Test
    @Config(sdk = [31])
    fun systemBlurResamplesWhenOnlyTheSourceLayerMoves() {
        lateinit var host: View
        val sourceX = mutableFloatStateOf(0f)
        val glassY = mutableFloatStateOf(0f)
        lateinit var source: MochiLayerBackdrop
        lateinit var dst: LayoutCoordinates
        val samples = mutableListOf<Offset>()
        rule.setContent {
            host = LocalView.current
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                val backdrop = rememberMochiBackdrop(Color.White)
                source = backdrop.layer as MochiLayerBackdrop
                Box(Modifier.size(240.dp)) {
                    Box(Modifier.size(240.dp).graphicsLayer { translationX = sourceX.floatValue }.mochiBackdropSource(backdrop))
                    Box(
                        Modifier
                            .size(48.dp)
                            .graphicsLayer { translationY = glassY.floatValue }
                            .onGloballyPositioned { dst = it }
                            .mochiBackdropBlur(source, 10.dp) {
                                samples += source.sampleOffset(dst)
                            },
                    )
                }
            }
        }
        rule.runOnIdle {
            host.recordFrame()
            assertEquals(Offset.Zero, samples.last())
            sourceX.floatValue = -32f
        }
        rule.runOnIdle {
            host.recordFrame()
            assertEquals(Offset(32f, 0f), samples.last())
            glassY.floatValue = 24f
        }
        rule.runOnIdle {
            host.recordFrame()
            assertEquals(Offset(32f, 24f), samples.last())
        }
    }

    @Test
    @Config(sdk = [31])
    fun scrollRefreshesTheEdgeCaptureWithoutResizingIt() {
        lateinit var host: View
        val dispatcher = NestedScrollDispatcher()
        val connection = object : NestedScrollConnection {}
        lateinit var source: MochiLayerBackdrop
        rule.setContent {
            host = LocalView.current
            val backdrop = rememberMochiBackdrop(Color.White)
            source = backdrop.layer as MochiLayerBackdrop
            Box(Modifier.size(180.dp).mochiScrollEdgeBlurSource(40.dp, backdrop = backdrop)) {
                Box(Modifier.size(80.dp).nestedScroll(connection, dispatcher))
            }
        }
        val before = rule.runOnIdle {
            host.recordFrame()
            val generation = source.sourceGeneration
            assertTrue(generation > 0)
            dispatcher.dispatchPostScroll(Offset(0f, -16f), Offset.Zero, NestedScrollSource.UserInput)
            generation
        }
        rule.runOnIdle {
            host.recordFrame()
            assertTrue(source.sourceGeneration > before)
        }
    }

    @Test
    fun layerBackdropCaptureOffsetYInvalidatesMotionKeyAndSharedPyramid() {
        lateinit var graphicsContext: GraphicsContext
        lateinit var rawLayer: GraphicsLayer
        rule.setContent {
            graphicsContext = LocalGraphicsContext.current
            rawLayer = rememberGraphicsLayer()
        }
        rule.runOnIdle {
            val density = Density(2f)
            val srcCoords = testCoords(pos = Offset(0f, 0f), size = IntSize(360, 800))
            val barCoords = testCoords(pos = Offset(0f, 700f), size = IntSize(360, 100))
            val backdrop = MochiLayerBackdrop { Color.White }.apply {
                layerCoordinates = srcCoords
            }
            val underTinted = UnderTintBackdrop(backdrop) { Color(0x33FFFFFF) }

            backdrop.publishSource(
                rawLayer = rawLayer,
                topBand = null,
                bandBottom = 0,
                el = 0f,
                et = 0f,
                invSx = 1f,
                invSy = 1f,
                density = density,
                layoutDirection = LayoutDirection.Ltr,
                srcW = 360f,
                srcH = 200f,
                offsetY = 600f,
            )

            val buf0 = MotionKeyBuffer()
            val list0 = mutableListOf<Any>()
            val tintBuf0 = MotionKeyBuffer()
            assertTrue(backdrop.collectMotionKey(barCoords, buf0))
            assertTrue(backdrop.motionKey(barCoords, list0))
            assertTrue(underTinted.collectMotionKey(barCoords, tintBuf0))
            assertEquals(listOf(Offset(0f, 100f)), list0)

            var invalidated = 0
            val consumer = SharedPyramidConsumer { invalidated++ }
            val pyr = backdrop.sharedPyramid()
            assertTrue(
                pyr.acquire(
                    consumer = consumer,
                    density = density,
                    layoutDirection = LayoutDirection.Ltr,
                    context = graphicsContext,
                    srcW = 360f,
                    srcH = 200f,
                    roiLeftPx = 0f,
                    roiTopPx = 80f,
                    roiRightPx = 360f,
                    roiBottomPx = 200f,
                    scale = 0.5f,
                    reqLod = 2,
                    largeGlass = false,
                    frozen = false,
                ),
            )

            val popup = object : GraphicsContext by graphicsContext {}
            assertFalse(
                pyr.acquire(
                    consumer = SharedPyramidConsumer { error("Foreign window was registered") },
                    density = density,
                    layoutDirection = LayoutDirection.Ltr,
                    context = popup,
                    srcW = 360f,
                    srcH = 200f,
                    roiLeftPx = 0f,
                    roiTopPx = 80f,
                    roiRightPx = 360f,
                    roiBottomPx = 200f,
                    scale = 0.5f,
                    reqLod = 2,
                    largeGlass = false,
                    frozen = false,
                ),
            )
            val epochBefore = pyr.layoutEpoch
            val before = pyr.originInGlass(backdrop.sampleOffset(barCoords), density.density)
            // 同一张图集内等尺寸平移时，源像素可复用，玻璃下的图集原点必须反向移动。
            coordsWindowPos[barCoords] = Offset(12.5f, 692f)
            val moved = MotionKeyBuffer()
            assertTrue(backdrop.collectMotionKey(barCoords, moved))
            assertFalse(buf0.matches(moved))
            assertEquals(before + Offset(-6.25f, 4f), pyr.originInGlass(backdrop.sampleOffset(barCoords), density.density))
            coordsWindowPos[barCoords] = Offset(0f, 700f)

            // Shifting captureOffsetY with identical (srcW, srcH) must invalidate both motionKey and SharedBackdropPyramid.
            backdrop.publishSource(
                rawLayer = rawLayer,
                topBand = null,
                bandBottom = 0,
                el = 0f,
                et = 0f,
                invSx = 1f,
                invSy = 1f,
                density = density,
                layoutDirection = LayoutDirection.Ltr,
                srcW = 360f,
                srcH = 200f,
                offsetY = 560f,
            )
            assertEquals(1, invalidated)

            val buf1 = MotionKeyBuffer()
            val list1 = mutableListOf<Any>()
            val tintBuf1 = MotionKeyBuffer()
            assertTrue(backdrop.collectMotionKey(barCoords, buf1))
            assertTrue(backdrop.motionKey(barCoords, list1))
            assertTrue(underTinted.collectMotionKey(barCoords, tintBuf1))
            assertFalse(buf0.matches(buf1))
            assertFalse(tintBuf0.matches(tintBuf1))
            assertNotEquals(list0, list1)
            assertEquals(listOf(Offset(0f, 140f)), list1)

            assertTrue(
                pyr.acquire(
                    consumer = consumer,
                    density = density,
                    layoutDirection = LayoutDirection.Ltr,
                    context = graphicsContext,
                    srcW = 360f,
                    srcH = 200f,
                    roiLeftPx = 0f,
                    roiTopPx = 120f,
                    roiRightPx = 360f,
                    roiBottomPx = 200f,
                    scale = 0.5f,
                    reqLod = 2,
                    largeGlass = false,
                    frozen = false,
                ),
            )
            assertTrue(pyr.layoutEpoch > epochBefore)
            pyr.release(graphicsContext)
        }
    }

    @Test
    fun carriedBackdropClampsSubHalfPixelShiftAndRestoresSharedBackdrop() = runBlocking {
        val nav = MochiNavigator("home", restored = null, nextId = 0)
        val home = nav.entries.single()
        val srcCoords = testCoords(pos = Offset(0f, 0f), size = IntSize(360, 800))
        val barRootCoords = testCoords(pos = Offset(0f, 700f), size = IntSize(360, 100))
        val glassCoords = testCoords(pos = Offset(16f, 710f), size = IntSize(328, 64), parent = barRootCoords)
        nav.registerHidden(
            HideHandle().apply {
                entry = home
                coords = barRootCoords
                height = 160f
                below = 40f
            },
        )
        val layerBackdrop = MochiLayerBackdrop { Color.White }.apply {
            layerCoordinates = srcCoords
        }
        val carried = CarriedBackdrop(layerBackdrop, nav, home)

        assertSame(layerBackdrop, carried.resolveSharedBackdrop(glassCoords))
        val restBuf = MotionKeyBuffer()
        val restList = mutableListOf<Any>()
        assertTrue(carried.collectMotionKey(glassCoords, restBuf))
        assertTrue(carried.motionKey(glassCoords, restList))

        nav.push("detail", from = "card-1")
        val top = nav.entries.last()

        // Visible shifts (>= 0.5px) disable shared pyramid and report changing motion keys on every step.
        top.progress.snapTo(0.20f)
        val shiftA = nav.carriedShift(home, glassCoords)
        assertTrue("Expected shift >= 0.5f, got $shiftA", shiftA >= 0.5f)
        assertNull(carried.resolveSharedBackdrop(glassCoords))
        val bufA = MotionKeyBuffer()
        val listA = mutableListOf<Any>()
        assertTrue(carried.collectMotionKey(glassCoords, bufA))
        assertTrue(carried.motionKey(glassCoords, listA))
        assertFalse(restBuf.matches(bufA))
        assertNotEquals(restList, listA)

        top.progress.snapTo(0.15f)
        val shiftB = nav.carriedShift(home, glassCoords)
        assertTrue("Expected shift >= 0.5f, got $shiftB", shiftB >= 0.5f)
        assertNull(carried.resolveSharedBackdrop(glassCoords))
        val bufB = MotionKeyBuffer()
        val listB = mutableListOf<Any>()
        assertTrue(carried.collectMotionKey(glassCoords, bufB))
        assertTrue(carried.motionKey(glassCoords, listB))
        assertFalse(bufA.matches(bufB))
        assertNotEquals(listA, listB)

        // Sub-half-pixel spring tail (0 < dy < 0.5) clamps to 0f and immediately rejoins SharedBackdropPyramid.
        top.progress.snapTo(0.015f)
        val subPixelShift = nav.carriedShift(home, glassCoords)
        assertTrue("Expected non-zero sub-half-pixel shift, got $subPixelShift", subPixelShift > 0f && subPixelShift < 0.5f)
        assertSame(layerBackdrop, carried.resolveSharedBackdrop(glassCoords))
        val tailBuf = MotionKeyBuffer()
        val tailList = mutableListOf<Any>()
        assertTrue(carried.collectMotionKey(glassCoords, tailBuf))
        assertTrue(carried.motionKey(glassCoords, tailList))
        assertTrue(restBuf.matches(tailBuf))
        assertEquals(restList, tailList)
    }

    @Test
    fun navCoverBackdropReportsActiveOnlyWithLiveCoverLayerAndRestoresIdleCleanly() {
        lateinit var coverLayer: GraphicsLayer
        rule.setContent {
            coverLayer = rememberGraphicsLayer()
        }
        rule.runOnIdle {
            runBlocking {
                val nav = MochiNavigator("home", restored = null, nextId = 0)
                val home = nav.entries.single()
                val srcCoords = testCoords(pos = Offset(0f, 0f), size = IntSize(360, 800))
                val glassCoords = testCoords(pos = Offset(16f, 710f), size = IntSize(328, 64))
                val layerBackdrop = MochiLayerBackdrop { Color.White }.apply {
                    layerCoordinates = srcCoords
                }
                val carried = CarriedBackdrop(layerBackdrop, nav, home)
                val cover = NavCoverBackdrop(nav, home)
                val combined = MochiCombinedBackdrop(listOf(carried, cover))

                assertTrue(cover.isBackdropIdle(glassCoords))
                assertTrue(cover.motionKey(glassCoords, mutableListOf()))
                assertSame(layerBackdrop, combined.resolveSharedBackdrop(glassCoords))

                nav.push("detail", from = "card-1")
                val top = nav.entries.last()
                top.progress.snapTo(0.25f)

                // Without a recorded coverLayer, NavCoverBackdrop draws nothing and must remain idle / static-keyed.
                assertTrue(top.inTransition)
                assertTrue(nav.coverOf(home) > 0f)
                assertTrue(cover.isBackdropIdle(glassCoords))
                assertTrue(cover.motionKey(glassCoords, mutableListOf()))
                assertTrue(combined.collectMotionKey(glassCoords, MotionKeyBuffer()))
                assertSame(layerBackdrop, combined.resolveSharedBackdrop(glassCoords))

                // Once coverLayer is present during an active source transition, both idle and motionKey become false.
                top.coverLayer = coverLayer
                assertFalse(cover.isBackdropIdle(glassCoords))
                assertFalse(cover.motionKey(glassCoords, mutableListOf()))
                assertFalse(combined.collectMotionKey(glassCoords, MotionKeyBuffer()))
                assertNull(combined.resolveSharedBackdrop(glassCoords))

                // Dropping coverOf <= 0f while closing is still active immediately restores idle and motionKey = true.
                top.closing = true
                top.progress.snapTo(0f)
                assertTrue(top.inTransition)
                assertEquals(0f, nav.coverOf(home), eps)
                assertTrue(cover.isBackdropIdle(glassCoords))
                assertTrue(cover.motionKey(glassCoords, mutableListOf()))
                assertTrue(combined.collectMotionKey(glassCoords, MotionKeyBuffer()))
                assertSame(layerBackdrop, combined.resolveSharedBackdrop(glassCoords))

                // Settling the transition at full cover also restores idle and motionKey = true.
                top.closing = false
                top.progress.snapTo(1f)
                top.move.snapTo(1f)
                assertFalse(top.inTransition)
                assertTrue(cover.isBackdropIdle(glassCoords))
                assertTrue(cover.motionKey(glassCoords, mutableListOf()))
            }
        }
    }

    @Test
    fun layerBackdropInverseTransformAlignsNonUniformScaledConsumerWithoutPivotDrift() {
        val bgColor = Color(0xFF102030)
        val centerTargetColor = Color(0xFF00FF00)
        val topLeftTargetColor = Color(0xFFFF0000)
        val rotatedTargetColor = Color(0xFF0088FF)
        val stripTargetColor = Color(0xFFFFCC00)
        val scaleBlock: GraphicsLayerScope.() -> Unit = {
            scaleX = 1.25f
            scaleY = 0.78f
            translationX = 24f
        }
        val rotatedBlock: GraphicsLayerScope.() -> Unit = {
            scaleX = 1.25f
            scaleY = 0.78f
            rotationZ = 30f
            translationX = 24f
            translationY = -12f
        }

        lateinit var graphicsContext: GraphicsContext
        lateinit var mochiBackdrop: MochiBackdrop
        lateinit var kyantBackdrop: LayerBackdrop
        lateinit var scaledDstCoords: LayoutCoordinates
        lateinit var rotatedDstCoords: LayoutCoordinates
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(1f)) {
                graphicsContext = LocalGraphicsContext.current
                mochiBackdrop = rememberMochiBackdrop(bgColor)
                kyantBackdrop = rememberLayerBackdrop()
                Box(Modifier.size(300.dp, 240.dp)) {
                    Box(
                        Modifier
                            .size(300.dp, 240.dp)
                            .mochiBackdropSource(mochiBackdrop)
                            .layerBackdrop(kyantBackdrop),
                    )
                    Box(
                        Modifier
                            .offset(80.dp, 60.dp)
                            .size(80.dp, 60.dp)
                            .graphicsLayer(scaleBlock)
                            .onGloballyPositioned { scaledDstCoords = it },
                    )
                    Box(
                        Modifier
                            .offset(80.dp, 60.dp)
                            .size(80.dp, 60.dp)
                            .graphicsLayer(rotatedBlock)
                            .onGloballyPositioned { rotatedDstCoords = it },
                    )
                }
            }
        }
        rule.runOnIdle {
            runBlocking {
                val density = Density(1f)
                val layerBackdrop = mochiBackdrop.layer as MochiLayerBackdrop
                val srcCoords = layerBackdrop.layerCoordinates!!

                // 确认消费者 LayoutCoordinates 已包含外层 graphicsLayer 的平移与中心轴缩放映射
                val topLeftInSrc = srcCoords.localPositionOf(scaledDstCoords, Offset.Zero)
                val centerInSrc = srcCoords.localPositionOf(scaledDstCoords, Offset(40f, 30f))
                assertEquals(94f, topLeftInSrc.x, 1e-2f)
                assertEquals(66.6f, topLeftInSrc.y, 1e-2f)
                assertEquals(144f, centerInSrc.x, 1e-2f)
                assertEquals(90f, centerInSrc.y, 1e-2f)

                val srcLayer = graphicsContext.createGraphicsLayer()
                val mochiOut = graphicsContext.createGraphicsLayer()
                val kyantOut = graphicsContext.createGraphicsLayer()
                try {
                    val recordPattern: DrawScope.() -> Unit = {
                        drawRect(bgColor)
                        // 非均匀缩放消费者的真实屏幕中心 (144, 90) 与左上角 (94, 66.6)
                        drawRect(centerTargetColor, topLeft = Offset(141f, 88f), size = Size(6f, 4f))
                        drawRect(topLeftTargetColor, topLeft = Offset(94f, 66f), size = Size(8f, 6f))
                        // 带旋转消费者的真实屏幕中心 (144, 78) 与左上角偏心点
                        val rotOffCenterInSrc = srcCoords.localPositionOf(rotatedDstCoords, Offset(12f, 10f))
                        drawRect(rotatedTargetColor, topLeft = Offset(140f, 74f), size = Size(8f, 8f))
                        drawRect(topLeftTargetColor, topLeft = rotOffCenterInSrc - Offset(3f, 3f), size = Size(6f, 6f))
                    }
                    srcLayer.record(density, LayoutDirection.Ltr, IntSize(300, 240), recordPattern)
                    kyantBackdrop.graphicsLayer.record(density, LayoutDirection.Ltr, IntSize(300, 240), recordPattern)
                    layerBackdrop.publishSource(
                        rawLayer = srcLayer,
                        topBand = null,
                        bandBottom = 0,
                        el = 0f,
                        et = 0f,
                        invSx = 1f,
                        invSy = 1f,
                        density = density,
                        layoutDirection = LayoutDirection.Ltr,
                        srcW = 300f,
                        srcH = 240f,
                    )

                    // 1) 非均匀缩放 + 平移：中心与左上角均零中心轴漂移，且与 Kyant LayerBackdrop 逐点一致
                    mochiOut.record(density, LayoutDirection.Ltr, IntSize(80, 60)) {
                        with(layerBackdrop) { drawBackdrop(density, scaledDstCoords, scaleBlock) }
                    }
                    kyantOut.record(density, LayoutDirection.Ltr, IntSize(80, 60)) {
                        with(kyantBackdrop) { drawBackdrop(density, scaledDstCoords, scaleBlock) }
                    }
                    val mochiScaled = mochiOut.toImageBitmap().toPixelMap()
                    val kyantScaled = kyantOut.toImageBitmap().toPixelMap()
                    assertEquals(centerTargetColor.toArgb(), mochiScaled[40, 30].toArgb())
                    assertEquals(topLeftTargetColor.toArgb(), mochiScaled[1, 1].toArgb())
                    assertEquals(bgColor.toArgb(), mochiScaled[24, 30].toArgb())
                    assertEquals(kyantScaled[40, 30].toArgb(), mochiScaled[40, 30].toArgb())
                    assertEquals(kyantScaled[1, 1].toArgb(), mochiScaled[1, 1].toArgb())

                    // 2) 非均匀缩放 + 旋转 + 平移：中心点与偏心点均精确对齐 RenderNode 真实屏幕坐标
                    mochiOut.record(density, LayoutDirection.Ltr, IntSize(80, 60)) {
                        with(layerBackdrop) { drawBackdrop(density, rotatedDstCoords, rotatedBlock) }
                    }
                    val mochiRotated = mochiOut.toImageBitmap().toPixelMap()
                    assertEquals(rotatedTargetColor.toArgb(), mochiRotated[40, 30].toArgb())
                    assertEquals(topLeftTargetColor.toArgb(), mochiRotated[12, 10].toArgb())
                    assertEquals(bgColor.toArgb(), mochiRotated[65, 45].toArgb())

                    // 3) 底部条带捕获偏移 captureOffsetY：屏幕中心 (144, 90) 对应条带内 (144, 40)
                    srcLayer.record(density, LayoutDirection.Ltr, IntSize(300, 190)) {
                        drawRect(bgColor)
                        drawRect(stripTargetColor, topLeft = Offset(141f, 38f), size = Size(6f, 4f))
                    }
                    layerBackdrop.publishSource(
                        rawLayer = srcLayer,
                        topBand = null,
                        bandBottom = 0,
                        el = 0f,
                        et = 0f,
                        invSx = 1f,
                        invSy = 1f,
                        density = density,
                        layoutDirection = LayoutDirection.Ltr,
                        srcW = 300f,
                        srcH = 190f,
                        offsetY = 50f,
                    )
                    mochiOut.record(density, LayoutDirection.Ltr, IntSize(80, 60)) {
                        with(layerBackdrop) { drawBackdrop(density, scaledDstCoords, scaleBlock) }
                    }
                    val mochiStrip = mochiOut.toImageBitmap().toPixelMap()
                    assertEquals(stripTargetColor.toArgb(), mochiStrip[40, 30].toArgb())
                } finally {
                    layerBackdrop.clearSourceLayer(srcLayer, graphicsContext)
                    graphicsContext.releaseGraphicsLayer(kyantOut)
                    graphicsContext.releaseGraphicsLayer(mochiOut)
                    graphicsContext.releaseGraphicsLayer(srcLayer)
                }
            }
        }
    }

    private fun testCoords(pos: Offset, size: IntSize, parent: LayoutCoordinates? = null): LayoutCoordinates {
        val proxy = Proxy.newProxyInstance(
            LayoutCoordinates::class.java.classLoader,
            arrayOf(LayoutCoordinates::class.java),
        ) { self, method, args ->
            when (method.name.substringBefore('-')) {
                "isAttached" -> true

                "getParentCoordinates" -> parent

                "getSize" -> if (method.returnType == Long::class.javaPrimitiveType) size.packedValue else size

                "localPositionOf" -> {
                    val other = args!![0] as LayoutCoordinates
                    val rel = if (args.size >= 2 && args[1] != null) {
                        when (val a1 = args[1]) {
                            is Long -> Offset(a1)
                            is Offset -> a1
                            else -> Offset.Zero
                        }
                    } else {
                        Offset.Zero
                    }
                    val otherPos = coordsWindowPos[other] ?: Offset.Zero
                    val res = otherPos + rel - pos
                    if (method.returnType == Long::class.javaPrimitiveType) res.packedValue else res
                }

                "localToWindow" -> {
                    val local = when (val a0 = args?.getOrNull(0)) {
                        is Long -> Offset(a0)
                        is Offset -> a0
                        else -> Offset.Zero
                    }
                    val res = pos + local
                    if (method.returnType == Long::class.javaPrimitiveType) res.packedValue else res
                }

                "equals" -> self === args?.getOrNull(0)

                "hashCode" -> System.identityHashCode(self)

                "toString" -> "TestCoords($pos, $size)"

                else -> error("Unexpected LayoutCoordinates method: ${method.name}")
            }
        } as LayoutCoordinates
        coordsWindowPos[proxy] = pos
        return proxy
    }

    @Test
    fun lowBlurRefractionCentersBackdropFilterAndBleedOnLensCoordinate() {
        val src = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        for (y in 0 until 64) {
            for (x in 0 until 64) {
                src.setPixel(x, y, if (x in 10 until 54) android.graphics.Color.BLUE else android.graphics.Color.RED)
            }
        }
        val enableHwInSw = Canvas::class.java.getMethod(
            "setHwFeaturesInSwModeEnabled",
            Boolean::class.javaPrimitiveType,
        )
        val el = FloatArray(48).also {
            it[0] = 32f
            it[1] = 32f
            it[2] = 32f
            it[3] = 32f
        }
        val elR = FloatArray(48)

        for ((name, agsl) in listOf("face" to LIQUID_FACE_AGSL, "combined" to LIQUID_COMBINED_AGSL)) {
            for ((darken, lighten) in listOf(0.8999f to 0f, 0f to 0.8999f)) {
                val shader = RuntimeShader(agsl)
                shader.setInputShader("content", BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP))
                shader.setFloatUniform("uCount", 1f)
                shader.setFloatUniform("uEl", el)
                shader.setFloatUniform("uElR", elR)
                shader.setFloatUniform("uFace0", 1f, 0f, 0f, 0f)
                shader.setFloatUniform("uFace1", 0f, 1f, 0f, 0f)
                shader.setFloatUniform("uFace2", 0f, 0f, 1f, 0f)
                shader.setFloatUniform("uLumaComp", 0f)
                shader.setFloatUniform("uLane0", 0f, 0f)
                shader.setFloatUniform("uValid", 63.5f, 63.5f)
                shader.setFloatUniform("uBackSize", 64f, 64f)
                shader.setFloatUniform("uBackOrigin", 0f, 0f)
                shader.setFloatUniform("uBackScale", 1f)
                shader.setFloatUniform("uMaxLod", 0f)
                shader.setFloatUniform("uCap", 0f, 0f, 64f, 64f)
                shader.setFloatUniform("uCapOn", 0f)
                shader.setFloatUniform("uUnderTint", 0f, 0f, 0f, 0f)
                shader.setFloatUniform("uInnerAmt", -32f)
                shader.setFloatUniform("uInnerInvH", 1f / 32f)
                shader.setFloatUniform("uOuterAmt", 0f)
                shader.setFloatUniform("uOuterInvH", 1f)
                shader.setFloatUniform("uRefrOpacity", 0f)
                shader.setFloatUniform("uBlurRadius", 0f)
                shader.setFloatUniform("uBlurAlpha", 1f, 0f, 0f, 0f)
                shader.setFloatUniform("uBlurDist", 0f, 1f, 2f, 3f)
                shader.setFloatUniform("uBleedAmt", 22f)
                shader.setFloatUniform("uBleedInvH", 1f / 22f)
                shader.setFloatUniform("uBleedLod", 0f, 0f, 1f, 0.5f)
                shader.setFloatUniform("uBleedOpacity", 0.8f)
                shader.setFloatUniform("uBleedDarken", -1f, 1f)
                shader.setFloatUniform("uBleed0", 1f, 0f, 0f, 0f)
                shader.setFloatUniform("uBleed1", 0f, 1f, 0f, 0f)
                shader.setFloatUniform("uBleed2", 0f, 0f, 1f, 0f)
                shader.setFloatUniform("uBF", 0.04f, darken, lighten, 0.5f)
                shader.setFloatUniform("uBFLod", 0f, 0f, 1f, 0.5f)
                shader.setFloatUniform("uBFEnabled", 1f)
                if (name == "face") {
                    shader.setFloatUniform("uFaceRes", 1f)
                    shader.setFloatUniform("uFaceOrigin", 0f, 0f)
                    shader.setFloatUniform("uFaceW", 64f)
                    shader.setFloatUniform("uFaceH", 64f)
                } else {
                    shader.setFloatUniform("uDensity", 1f)
                    shader.setFloatUniform("uFinishOrigin", 0f, 0f)
                    shader.setFloatUniform("uFinishW", 64f)
                    shader.setFloatUniform("uFinishH", 64f)
                    shader.setFloatUniform("uShInvR", 0.1f)
                    shader.setFloatUniform("uShOpacity", 0f)
                    shader.setFloatUniform("uRingOpacity", 0f)
                    shader.setFloatUniform("uKFSpread", 0.5f)
                    shader.setFloatUniform("uKFAmount", 1f)
                    shader.setFloatUniform("uKFBias", 0f)
                    shader.setFloatUniform("uFaceMatOn", 1f)
                    shader.setFloatUniform("uClampLimit", 0f)
                    shader.setFloatUniform("uHL", 0f)
                    shader.setFloatUniform("uPrS", 1f)
                    shader.setFloatUniform("uPrIdx", -1f)
                    shader.setFloatUniform("uFade", 1f)
                }
                val out = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(out)
                enableHwInSw.invoke(canvas, true)
                canvas.drawPaint(Paint().apply { this.shader = shader })
                for (x in listOf(2, 32, 61)) {
                    val px = out.getPixel(x, 32)
                    assertEquals("$name darken=$darken x=$x red", 0, android.graphics.Color.red(px))
                    assertEquals("$name darken=$darken x=$x blue", 255, android.graphics.Color.blue(px))
                }
            }
        }
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}
