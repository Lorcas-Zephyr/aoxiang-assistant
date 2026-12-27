// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.parts

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import ui.feice.mochi.effect.glow.MochiGlowState
import ui.feice.mochi.effect.glow.drawGlow
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.effect.shadow.drawMochiShadow
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.theme.MochiShadowLevel
import ui.feice.mochi.theme.MochiShadows
import ui.feice.mochi.theme.lerp

/** 开关 / 滑块的 G2 平滑度（和其他组件一样的连续曲率胶囊） */
internal const val ControlSmoothing = 1f

/** 用 G2 连续曲率画一个胶囊（rect 的短边就是直径） */
internal fun DrawScope.drawG2Capsule(cache: G2PathCache, rect: Rect, color: Color, alpha: Float = 1f) {
    if (rect.width <= 0f || rect.height <= 0f) return
    drawPath(cache.get(rect, minOf(rect.width, rect.height) / 2f, ControlSmoothing), color, alpha = alpha)
}

/** 相同尺寸只生成一次轮廓。平移画布，避免从浮点坐标相减得到的宽度误差使缓存失效。 */
internal fun DrawScope.drawG2Capsule(cache: G2PathCache, topLeft: Offset, size: Size, color: Color, alpha: Float = 1f) {
    if (size.width <= 0f || size.height <= 0f) return
    val path = cache.getLocal(size.width, size.height, size.minDimension / 2f, ControlSmoothing)
    translate(topLeft.x, topLeft.y) { drawPath(path, color, alpha = alpha) }
}

/**
 * 开关 / 滑块的胶囊拇指（iOS 26 的样子，不做玻璃）：白色胶囊 + 宽柔淡投影，按下时投影略散并叠按压高光。
 * @param lift 0..1，按下的程度（投影在 [MochiShadows.contact] 和 [MochiShadows.contactPressed] 之间变）
 * @param glowOrigin 这个 DrawScope 原点在 glow 坐标系里的位置
 */
internal fun DrawScope.drawPillThumb(
    rect: Rect,
    color: Color,
    shadow: Color,
    lift: Float,
    shadows: MochiShadows,
    glow: MochiGlowState?,
    path: G2PathCache,
    glowOrigin: Offset = Offset.Zero,
    dark: Boolean = false,
) {
    val g2 = path.get(rect, minOf(rect.width, rect.height) / 2f, ControlSmoothing)
    if (shadow.alpha > 0f) {
        // 阴影按圆角矩形画（drawMochiShadow 在低版本自动降级为渐淡环，且统一响应 MochiShadows.None），本体按 G2 胶囊画在上面
        drawMochiShadow(
            rect,
            minOf(rect.width, rect.height) / 2f,
            ThumbShadowCacheLocal.getOrSet(::ThumbShadowCache).resolve(shadows, dark, lift, this),
            shadow,
            opaqueInterior = color.alpha >= 1f,
        )
    }
    drawPath(g2, color)
    if (glow != null && lift > 0.01f && glow.intensity > 0.01f) {
        // 不画亮边，只在按住期间叠柔和按压光
        drawGlow(glow, Outline.Generic(g2), glow.center - glowOrigin, intensityScale = lift.coerceIn(0f, 1f), base = color)
    }
}

private class ThumbShadowCache {
    private var lastContact: MochiShadowLevel? = null
    private var lastPressed: MochiShadowLevel? = null
    private var lastDark = false
    private var lastDensity = Float.NaN
    private var restShadow: MochiMetaballShadow? = null
    private var pressedShadow: MochiMetaballShadow? = null

    fun resolve(shadows: MochiShadows, dark: Boolean, lift: Float, density: Density): MochiMetaballShadow {
        val d = density.density
        if (lastContact != shadows.contact || lastPressed != shadows.contactPressed || lastDark != dark || lastDensity != d) {
            lastContact = shadows.contact
            lastPressed = shadows.contactPressed
            lastDark = dark
            lastDensity = d
            restShadow = shadows.contact.resolve(density, dark)
            pressedShadow = shadows.contactPressed.resolve(density, dark)
        }
        if (lift <= 0f) return restShadow!!
        if (lift >= 1f) return pressedShadow!!
        return lerp(shadows.contact, shadows.contactPressed, lift).resolve(density, dark)
    }
}

private inline fun <T : Any> ThreadLocal<T>.getOrSet(factory: () -> T): T = get() ?: factory().also(::set)

private val ThumbShadowCacheLocal = ThreadLocal<ThumbShadowCache>()
