// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.material3

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Density
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertTrue
import ui.feice.mochi.anim.LocalMochiReduceMotion

/** 标记还没画完就换到另一种选中状态，停下后要和直接处于该状态时一样完整。 */
class M3CheckboxInterruptionTest {
    @Test
    fun switchingToCheckedWhileTheDashIsDrawingStillEndsWithAFullCheckmark() =
        assertSettlesLikeFresh(ToggleableState.Indeterminate, ToggleableState.On)

    @Test
    fun switchingToIndeterminateWhileTheCheckmarkIsDrawingStillEndsWithAFullDash() =
        assertSettlesLikeFresh(ToggleableState.On, ToggleableState.Indeterminate)

    private fun assertSettlesLikeFresh(first: ToggleableState, second: ToggleableState) {
        val fresh = settledPixels(second)
        val interrupted = settledPixels(ToggleableState.Off, first, second)
        val different = fresh.indices.count { i ->
            listOf(0, 8, 16).any { shift -> abs((fresh[i] shr shift and 0xFF) - (interrupted[i] shr shift and 0xFF)) > 8 }
        }
        assertTrue(different == 0, "$first -> $second leaves $different pixels different from a fresh $second")
    }

    /** 每隔两帧换到下一个状态，等动画全部停下后取画面。 */
    @OptIn(ExperimentalComposeUiApi::class)
    private fun settledPixels(vararg states: ToggleableState): IntArray {
        val state = mutableStateOf(states.first())
        val scene = ImageComposeScene(width = 176, height = 176, density = Density(4f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MaterialTheme {
                    MochiMaterialTheme {
                        Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                            M3TriStateCheckbox(state.value, onClick = null)
                        }
                    }
                }
            }
        }
        var frame = 0L
        fun frames(count: Int) = repeat(count) { scene.render(frame++ * FrameNanos).close() }
        try {
            frames(10)
            states.drop(1).forEach {
                state.value = it
                frames(3)
            }
            frames(180)
            val image = scene.render(frame * FrameNanos)
            return try {
                image.toComposeImageBitmap().toPixelMap().buffer
            } finally {
                image.close()
            }
        } finally {
            scene.close()
        }
    }

    private companion object {
        const val FrameNanos = 16_666_667L
    }
}
