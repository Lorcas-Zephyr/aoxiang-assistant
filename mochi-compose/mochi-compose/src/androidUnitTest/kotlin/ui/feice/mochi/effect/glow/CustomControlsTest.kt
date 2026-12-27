// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glow

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.theme.MochiControlColors
import ui.feice.mochi.theme.MochiControlDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class CustomControlsTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun pressedColorUsesSelectedBaseAndDisabledWinsInBothThemes() {
        val light = lightColorScheme()
        val dark = darkColorScheme()
        var scheme by mutableStateOf(light)
        lateinit var colors: MochiControlColors
        rule.setContent {
            MochiTheme(colors = scheme, systemBarAppearance = false) {
                colors = MochiControlDefaults.colors()
            }
        }
        for (theme in listOf(light, dark)) {
            rule.runOnIdle { scheme = theme }
            rule.runOnIdle {
                assertEquals(theme.onSurface, colors.contentColor())
                assertEquals(theme.onPrimaryContainer, colors.contentColor(selected = true))
                assertEquals(theme.primaryContainer, colors.containerColor(selected = true))
                assertEquals(colors.pressedOverlay.compositeOver(colors.container), colors.containerColor(pressed = true))
                assertEquals(
                    colors.pressedOverlay.compositeOver(theme.primaryContainer),
                    colors.containerColor(selected = true, pressed = true),
                )
                assertEquals(colors.disabledContainer, colors.containerColor(enabled = false, selected = true, pressed = true))
                assertEquals(colors.disabledContent, colors.contentColor(enabled = false, selected = true))
            }
        }
    }

    @Test
    fun indicationClipsToShapeAndTracksOverlappingPressesFocusAndHover() {
        lateinit var view: View
        var origin = Offset.Zero
        val source = MutableInteractionSource()
        rule.setContent {
            view = LocalView.current
            CompositionLocalProvider(LocalDensity provides Density(1f), LocalMochiReduceMotion provides true) {
                Box(
                    Modifier
                        .size(80.dp, 40.dp)
                        .background(Color.Black)
                        .indication(source, mochiPressIndication(MochiCapsule, Color.Red, Color.Transparent))
                        .onGloballyPositioned { origin = it.positionInRoot() },
                )
            }
        }
        fun send(interaction: Interaction) {
            rule.runOnIdle { assertTrue(source.tryEmit(interaction)) }
            rule.waitForIdle()
        }
        fun checkCenter(expected: Color) {
            rule.runOnIdle {
                val pixels = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                try {
                    view.draw(Canvas(pixels))
                    val x = origin.x.roundToInt()
                    val y = origin.y.roundToInt()
                    assertEquals(Color.Black.toArgb(), pixels.getPixel(x, y))
                    assertEquals(expected.toArgb(), pixels.getPixel(x + 40, y + 20))
                } finally {
                    pixels.recycle()
                }
            }
        }
        val first = PressInteraction.Press(Offset(10f, 20f))
        val second = PressInteraction.Press(Offset.Unspecified)
        checkCenter(Color.Black)
        send(first)
        checkCenter(Color.Red)
        send(second)
        send(PressInteraction.Release(first))
        checkCenter(Color.Red)
        send(PressInteraction.Cancel(second))
        checkCenter(Color.Black)
        val focus = FocusInteraction.Focus()
        val hover = HoverInteraction.Enter()
        send(focus)
        send(hover)
        send(HoverInteraction.Exit(hover))
        checkCenter(Color.Red)
        send(FocusInteraction.Unfocus(focus))
        checkCenter(Color.Black)
    }
}
