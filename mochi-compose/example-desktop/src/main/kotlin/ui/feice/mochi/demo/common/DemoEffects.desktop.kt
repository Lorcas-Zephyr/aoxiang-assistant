// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun DemoBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    BackHandler(enabled, onBack)
}

internal fun createDemoShader(source: String): DemoShader? = runCatching {
    RuntimeEffect.makeForShader(source).use { DesktopDemoShader(RuntimeShaderBuilder(it)) }
}.getOrNull()

private class DesktopDemoShader(private val builder: RuntimeShaderBuilder) : DemoShader {
    override fun setFloatUniform(name: String, vararg values: Float) {
        builder.uniform(name, values)
    }

    override fun effect(blur: Float): RenderEffect {
        val effect = ImageFilter.makeRuntimeShader(builder, "content", null)
        if (blur <= 0.5f) return effect.asComposeRenderEffect()
        // Android 的模糊参数是半径，Skia 接收标准差。
        val sigma = 0.57735f * blur + 0.5f
        return effect.use { ImageFilter.makeBlur(sigma, sigma, FilterTileMode.DECAL, it).asComposeRenderEffect() }
    }
}
