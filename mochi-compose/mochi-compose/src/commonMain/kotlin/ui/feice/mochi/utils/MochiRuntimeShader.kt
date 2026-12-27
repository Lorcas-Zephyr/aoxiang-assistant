// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer

internal expect fun Modifier.systemGestureExclusion(): Modifier

internal expect fun DrawScope.canDrawRuntimeShader(): Boolean

internal expect class MochiRuntimeShader(source: String) {
    val shader: Shader
    fun glShader(scope: DrawScope, left: Float, top: Float, right: Float, bottom: Float): Shader?
    fun setFloatUniform(name: String, v0: Float)
    fun setFloatUniform(name: String, v0: Float, v1: Float)
    fun setFloatUniform(name: String, v0: Float, v1: Float, v2: Float)
    fun setFloatUniform(name: String, v0: Float, v1: Float, v2: Float, v3: Float)
    fun setFloatUniform(name: String, vararg values: Float)
    fun setIntUniform(name: String, value: Int)
    fun setColorUniform(name: String, color: Int)

    /** 绑定 `uniform shader` 子着色器（如低分辨率调色板），只在 [shader] 路径生效，GL 降级路径不支持。 */
    fun setInputShader(name: String, input: Shader)
    fun renderEffect(child: String): RenderEffect
}

internal class RuntimeBrush(private val program: MochiRuntimeShader) {
    private var current: Shader? = null
    private var cached: ShaderBrush? = null

    fun forBounds(scope: DrawScope, rect: Rect): ShaderBrush? = forBounds(scope, rect.left, rect.top, rect.right, rect.bottom)

    fun forBounds(scope: DrawScope, l: Float, t: Float, r: Float, b: Float): ShaderBrush? = when {
        usesDirectGl -> program.glShader(scope, l, t, r, b)?.let { ShaderBrush(it) }
        scope.canDrawRuntimeShader() -> brush
        else -> null
    }

    val brush: ShaderBrush
        get() {
            val next = program.shader
            if (next !== current) {
                cached = ShaderBrush(next)
                current = next
            }
            return checkNotNull(cached)
        }
}

/**
 * 模糊后再调饱和度。[mirror] = true 时边界外按镜像取样：紧贴屏幕边的滚动内容用它，
 * 否则最外一行像素会被无限拉长，滚动时每换一行整条就跟着变色。
 */
internal expect fun saturatedBlur(radiusX: Float, radiusY: Float, saturation: Float, mirror: Boolean = false): RenderEffect

internal expect fun chainRenderEffect(outer: RenderEffect, inner: RenderEffect): RenderEffect

internal expect val legacyFrostedGlass: Boolean
internal expect val glFrostedBlur: Boolean
internal expect val usesGlsl: Boolean
internal expect val usesDirectGl: Boolean
internal expect val needsGlBlur: Boolean
internal expect val bakesOffscreenSnapshots: Boolean
internal expect fun glBlurEffect(radiusX: Float, radiusY: Float, tileMode: TileMode, saturation: Float = 1f): RenderEffect
internal expect fun DrawScope.snapshotBlurSource(layer: GraphicsLayer, radius: Float = 0f, generation: Int = 0): ImageBitmap?

internal expect fun DrawScope.drawFilteredLayer(layer: GraphicsLayer, effect: RenderEffect?)
internal expect fun DrawScope.drawGlGlass(
    layer: GraphicsLayer,
    shader: MochiRuntimeShader,
    width: Int,
    height: Int,
    generation: Int,
    blurRadius: Float = 0f,
): Boolean

/**
 * 桌面端离屏烘焙缓冲：Skiko 的 [GraphicsLayer] 仅记录指令列表而无持久纹理缓存，
 * 含运行时着色器的玻璃图层（如底栏玻璃）被按压透镜局部裁剪回放时，会被局部裁剪框截断输入金字塔并重复执行着色器。
 * 桌面端通过定界瓦片着色器将其在完整 `[0, 0, width, height]` 范围烘焙并双端共享 GPU 缓存纹理；Android 已由 HWUI Offscreen 原生缓存。
 */
internal expect class PlatformBackdropRaster() {
    fun record(scope: DrawScope, layer: GraphicsLayer, width: Int, height: Int): Boolean
    fun draw(scope: DrawScope, width: Float, height: Float): Boolean
    fun release()
}

/**
 * 桌面端共享模糊金字塔单遍烘焙器：消除 Skiko 无纹理缓存时 `atlasLayer` 回放 `l0..lN` 产生的 $O(N^2)$ 级联重算，
 * 在单个复用离屏表面上完成 1 次 `l0` 光栅化与 $N$ 次逐级半分辨率高斯降采样；Android 由 HWUI Offscreen 原生烘焙，返回 false。
 */
internal expect class PlatformPyramidBaker() {
    fun bake(
        density: androidx.compose.ui.unit.Density,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        l0: GraphicsLayer,
        bw: Int,
        bh: Int,
        validW: Float,
        validH: Float,
        maxLod: Int,
        atlasW: Int,
        atlasH: Int,
    ): Boolean

    fun draw(scope: DrawScope): Boolean

    fun drawCropped(scope: DrawScope, fullW: Int, fullH: Int, bw: Int, bh: Int, maxLod: Int, cropX0: Int, cropY0: Int): Boolean

    fun release()
}
