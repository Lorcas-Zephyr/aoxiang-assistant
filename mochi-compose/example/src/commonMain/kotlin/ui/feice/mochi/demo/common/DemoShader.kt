// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import androidx.compose.ui.graphics.RenderEffect

/** 引导笔迹和关于页飘带都以当前图层为 content，先打光再模糊。 */
internal interface DemoShader {
    fun setFloatUniform(name: String, vararg values: Float)

    fun effect(blur: Float = 0f): RenderEffect
}
