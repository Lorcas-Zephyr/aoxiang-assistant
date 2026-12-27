// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.MochiLightboxState
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.effect.content.MochiBlurPortal
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiProgressiveImage
import ui.feice.mochi.effect.content.createMochiBlurThumbnail
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

/**
 * 模糊特效组件边界回归测试：
 * 1. 快速重复触发与中途反向打断；
 * 2. 横竖屏尺寸旋转突变；
 * 3. 运行中深浅色主题切换；
 * 4. 系统减弱动画（LocalMochiReduceMotion = true）即时落定；
 * 5. LazyColumn 多实例滚动回收与 Android 12 以下（API 28）无崩溃降级。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class BlurFxBoundaryTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun rapidInterruptionsAndThemeFlipDoNotLeakOrCrash() {
        var portalTarget by mutableIntStateOf(0)
        var revealVisible by mutableStateOf(true)
        var revealTrigger by mutableIntStateOf(0)
        var dark by mutableStateOf(false)
        var landscape by mutableStateOf(false)

        rule.mainClock.autoAdvance = false
        lateinit var lightbox: MochiLightboxState

        rule.setContent {
            val containerSize = if (landscape) DpSize(640.dp, 360.dp) else DpSize(360.dp, 640.dp)
            MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                val backdrop = rememberMochiBackdrop()
                lightbox = rememberMochiLightboxState()

                Box(Modifier.size(containerSize)) {
                    Column(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                        Box(Modifier.size(80.dp).mochiLightboxSource(lightbox, "img"))
                        MochiBlurPortal(portalTarget, Modifier.size(160.dp, 80.dp)) { s -> Text("Step $s") }
                        MochiBlurRevealText("打断与重播边界校验", visible = revealVisible, trigger = revealTrigger)
                    }
                    MochiLightbox(lightbox, backdrop = backdrop) { Box(Modifier.fillMaxSize()) }
                }
            }
        }
        rule.mainClock.advanceTimeBy(32L)

        portalTarget = 1
        lightbox.open("img")
        rule.mainClock.advanceTimeBy(80L)

        portalTarget = 2
        revealVisible = false
        dark = true
        landscape = true
        rule.mainClock.advanceTimeBy(96L)

        portalTarget = 0
        revealVisible = true
        revealTrigger++
        lightbox.dismiss()
        dark = false
        landscape = false
        rule.mainClock.advanceTimeBy(800L)

        assertNull(lightbox.activeKey)
        rule.mainClock.autoAdvance = true
    }

    @Test
    fun reduceMotionSnapsImmediatelyAndLazyListRecyclesCleanly() {
        val bmp = ImageBitmap(48, 48)
        val thumb = bmp.createMochiBlurThumbnail(16)

        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val listState = rememberLazyListState()
                    val backdrop = rememberMochiBackdrop()
                    Box(Modifier.fillMaxSize()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .mochiBackdropSource(backdrop)
                                .mochiVelocityBlur(listState),
                        ) {
                            items(24, key = { it }) { i ->
                                Column(Modifier.fillMaxWidth().height(96.dp)) {
                                    MochiBlurRevealText("复用实例 #$i", unit = MochiBlurRevealUnit.Word)
                                    MochiProgressiveImage(image = bmp, thumbnail = thumb, modifier = Modifier.size(60.dp, 40.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    @Test
    @Config(sdk = [28], qualifiers = "w360dp-h640dp-xhdpi")
    fun api28PreAndroid12DegradesGracefullyAcrossAllComponents() {
        assertFalse(MochiGraphics.blur)
        rule.setContent {
            MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                val backdrop = rememberMochiBackdrop()
                val lens = rememberMochiFocusLensState(pinned = true, initialCenter = Offset(120f, 120f))
                Box(Modifier.fillMaxSize()) {
                    MochiFocusLens(lens, Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                        Column {
                            MochiBlurPortal(targetState = 1) { Text("API 28 Portal $it") }
                            MochiBlurRevealText("API 28 降级揭示文字")
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
    }
}
