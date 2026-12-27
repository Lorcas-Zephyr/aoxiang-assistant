// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import ui.feice.mochi.utils.MochiRuntimeShader

/**
 * 将低分辨率 `GraphicsLayer`（`<= 48×48`）同步光栅化为非预乘 ARGB 像素数组。
 * Android 上遇到硬件位图无法在软件画布回放时返回 `false`，由调用方异步调用 `GraphicsLayer.toImageBitmap()` 回填。
 */
internal expect class PlatformPaletteSampler() {
    fun sampleInto(scope: DrawScope, layer: GraphicsLayer, sampleW: Int, sampleH: Int, outPixels: IntArray): Boolean

    fun release()
}

/**
 * 将 `<= 16×16` 不透明高斯预平滑调色板数组绑定到 [MochiRuntimeShader] 的 `uPalette` 子着色器，
 * 或生成供无着色器回退路径高质量插值放大使用的 [ImageBitmap]。
 */
internal expect class PlatformPaletteTexture() {
    fun bind(shader: MochiRuntimeShader, pixels: IntArray, width: Int, height: Int): Boolean
    fun obtainImageBitmap(pixels: IntArray, width: Int, height: Int, generation: Int): ImageBitmap?
    fun release()
}

/**
 * 零逐帧对象分配的圆形粒子批量绘制（用于无着色器回退路径）。
 * [coords] 按 `[x0, y0, x1, y1, ...]` 存放前 [pairCount] 颗粒子的像素坐标。
 */
internal expect fun DrawScope.drawRawPointsBatch(coords: FloatArray, pairCount: Int, diameterPx: Float, argbColor: Int)

/**
 * 判断当前宿主是否处于前台活跃态（Android 生命周期 `STARTED` 及以上；桌面端窗口有焦点）。
 * 退入后台或窗口失焦时暂停点云粒子连续帧循环，保持静止帧以实现后台零 CPU/GPU 消耗。
 */
internal expect fun CompositionLocalConsumerModifierNode.isPrivacyHostActive(): Boolean

/**
 * 页面级后台自动打码观察器与系统最近任务缩略图保护控制器。
 *
 * 在 Android 上监听宿主 `Lifecycle` 的 `ON_PAUSE` / `ON_STOP` / `ON_RESUME`，并按 [MochiRecentsPolicy] 引用计数管理
 * API 33+ `Activity.setRecentsScreenshotEnabled(false)` 或低版本 `WindowManager.LayoutParams.FLAG_SECURE`；
 * 在桌面端监听窗口焦点（`WindowInfo.isWindowFocused`）。
 */
internal expect class PlatformBackgroundPrivacyObserver(onBackgroundChanged: (Boolean) -> Unit) {
    fun update(node: CompositionLocalConsumerModifierNode, enabled: Boolean, recentsPolicy: MochiRecentsPolicy)

    fun detach()
}
