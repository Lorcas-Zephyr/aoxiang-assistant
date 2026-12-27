// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import ui.feice.mochi.effect.content.layerBlurEffect
import ui.feice.mochi.utils.supportsBlur

/** 和 DropdownMorph 里 0.3.0 的阻尼弹簧同一公式（回应条与上下文菜单舞台复用） */
internal fun menuDampedSpring(stiffness: Float, ratio: Float, t: Float): Float {
    if (t <= 0f) return 0f
    val w = sqrt(stiffness)
    if (ratio >= 0.9999f) {
        return 1f - exp(-w * t) * (1f + w * t)
    }
    val wd = w * sqrt(1f - ratio * ratio)
    return 1f - exp(-ratio * w * t) * (cos(wd * t) + ratio * w / wd * sin(wd * t))
}

/** 0.3.0 菜单打开弹簧（同 DropdownMorph.openSpring） */
internal fun menuOpenSpring(t: Float): Float = menuDampedSpring(400f, 0.754f, t)

/** 单槽高斯模糊缓存：按 0.5px 量化复用 */
internal class BlurEffectCache {
    private var lastRadius = -1f
    private var cached: RenderEffect? = null

    fun get(sigma: Float, visibleAlpha: Float = 1f, minSigma: Float = 0.6f): RenderEffect? {
        if (visibleAlpha <= 0.001f || sigma < minSigma || !supportsBlur) return null
        val r = (((sigma - 0.5f) / 0.57735f) * 2f).roundToInt() * 0.5f
        if (r < 0.5f) return null
        val prev = cached
        if (prev != null && r == lastRadius) return prev
        lastRadius = r
        return layerBlurEffect(r, r, TileMode.Decal).also { cached = it }
    }
}
