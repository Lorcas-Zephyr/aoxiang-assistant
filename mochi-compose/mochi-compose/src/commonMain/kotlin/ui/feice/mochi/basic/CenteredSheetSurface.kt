// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs

/** 居中面板只在居中位置和关闭位置间吸附。正文滚动和直接拖动使用相同的松手速度投影。 */
internal fun centeredReleaseTarget(position: Float, velocity: Float, center: Float, bottom: Float): Float {
    val projected = position + velocity * 0.22f
    return if (abs(projected - center) <= abs(projected - bottom)) center else bottom
}

/** 平板面板只平移，不使用手机抽屉的屏幕圆角、底边填充和换档插值。 */
@Composable
internal fun Modifier.centeredSheetSurface(state: MochiSheetState, color: Color, radius: Float): Modifier {
    val clipCache = remember { SheetSurfaceClipCache() }
    return this
        .graphicsLayer {
            val scale = 1f - 0.1f * state.back.value
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin.Center
        }
        .modalSurfaceShadow(radius, color, Color.Black) { state.presence }
        .graphicsLayer {
            // 固定尺寸不需要运动期间的量化，拖动和停稳使用同一条轮廓。
            shape = clipCache.get(0f, 0f, size.width, size.height, radius, radius, radius, radius, fast = false)
            clip = true
            shadowElevation = 0f
        }
}
