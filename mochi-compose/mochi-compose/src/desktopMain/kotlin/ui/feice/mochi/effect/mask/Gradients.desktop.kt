// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.mask

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import org.jetbrains.skia.Color4f
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Gradient
import org.jetbrains.skia.Shader as SkiaShader

internal actual fun Color.gradientStopColor(): Color = convert(ColorSpaces.LinearExtendedSrgb)

private fun Color.linearColor(): Color4f {
    val c = gradientStopColor()
    return Color4f(c.red, c.green, c.blue, c.alpha)
}

internal actual fun smoothLinearGradient(from: Color, to: Color, start: Offset, end: Offset): Brush {
    // 透明端点沿用另一端的 RGB，避免渐隐时混入透明黑。
    val a = from.linearColor()
    val b = to.linearColor()
    val first = if (a.a == 0f && b.a > 0f) b.withA(0f) else a
    val last = if (b.a == 0f && a.a > 0f) a.withA(0f) else b
    val colors = Array(DefaultSmoothWeights.size) { first.makeLerp(last, DefaultSmoothWeights[it]) }
    return linearBrush(colors, DefaultSmoothPositions, start, end)
}

internal actual fun colorManagedGradient(stops: Array<Pair<Float, Color>>, start: Offset, end: Offset): Brush {
    val colors = Array(stops.size) { stops[it].second.linearColor() }
    val positions = FloatArray(stops.size) { stops[it].first }
    return linearBrush(colors, positions, start, end)
}

private fun linearBrush(colors: Array<Color4f>, positions: FloatArray, start: Offset, end: Offset): Brush {
    // 色标的输入空间和相邻色标的插值空间要分别指定，Skia 默认在目标表面的色彩空间插值。
    val gradient = Gradient(
        Gradient.Colors(colors, positions, FilterTileMode.CLAMP, ColorSpace.sRGBLinear),
        Gradient.Interpolation(colorSpace = Gradient.Interpolation.ColorSpace.SRGB_LINEAR),
    )
    fun shader(size: Size): Shader = SkiaShader.makeLinearGradient(
        if (start.x == Float.POSITIVE_INFINITY) size.width else start.x,
        if (start.y == Float.POSITIVE_INFINITY) size.height else start.y,
        if (end.x == Float.POSITIVE_INFINITY) size.width else end.x,
        if (end.y == Float.POSITIVE_INFINITY) size.height else end.y,
        gradient,
    ).asComposeShader()

    if (start.isFinite && end.isFinite) return ShaderBrush(shader(Size.Zero))
    return object : ShaderBrush() {
        override fun createShader(size: Size): Shader = shader(size)
    }
}
