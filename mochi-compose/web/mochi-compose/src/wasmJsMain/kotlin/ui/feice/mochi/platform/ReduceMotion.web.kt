// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode

/** 系统的「减少动态效果」设置，由浏览器转告，切换后立即更新。 */
private object SystemReduceMotion {
    private val enabled = mutableStateOf(prefersReducedMotion())
    val value: Boolean get() = enabled.value

    init {
        onReducedMotionChange { enabled.value = prefersReducedMotion() }
    }
}

private fun prefersReducedMotion(): Boolean = js("window.matchMedia('(prefers-reduced-motion: reduce)').matches")

private fun onReducedMotionChange(callback: () -> Unit) {
    js("window.matchMedia('(prefers-reduced-motion: reduce)').addEventListener('change', () => callback())")
}

@Composable
internal actual fun systemMotionDisabled(): Boolean = SystemReduceMotion.value

internal actual fun CompositionLocalConsumerModifierNode.isNodeMotionDisabled(): Boolean = SystemReduceMotion.value
