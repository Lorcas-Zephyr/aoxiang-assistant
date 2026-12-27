// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.shadow

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.scale
import androidx.compose.ui.graphics.skiaPaint
import androidx.compose.ui.graphics.withSave
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import ui.feice.mochi.effect.metaball.MochiMetaballShadow

private class ShadowPaint {
    private val paint = Paint().apply { isAntiAlias = true }
    private var lastSigma = Float.NaN

    fun prepare(color: Color, alpha: Float, sigma: Float): Paint {
        val blur = sigma.coerceAtLeast(0.5f)
        if (blur != lastSigma) {
            // SkPaint 持有滤镜引用，替换滤镜时由 Skia 释放旧引用。
            MaskFilter.makeBlur(FilterBlurMode.NORMAL, blur).use { paint.skiaPaint.maskFilter = it }
            lastSigma = blur
        }
        paint.color = color.copy(alpha = (color.alpha * alpha).coerceIn(0f, 1f))
        return paint
    }
}

// 环境影和接触影的半径通常不同，分开复用以免每次绘制都重建两个滤镜。
private val shadowPaints = ThreadLocal.withInitial { arrayOf(ShadowPaint(), ShadowPaint()) }

internal actual fun DrawScope.drawSoftShadow(path: Path, shadow: MochiMetaballShadow, color: Color) {
    val bounds = path.getBounds()
    val paints = shadowPaints.get()
    drawIntoCanvas { canvas ->
        fun layer(paint: ShadowPaint, offset: Float, sigma: Float, alpha: Float, inset: Float) {
            if (alpha <= 0f) return
            canvas.withSave {
                if (inset > 0f && bounds.width > inset * 2f && bounds.height > inset * 2f) {
                    canvas.scale(
                        (bounds.width - inset * 2f) / bounds.width,
                        (bounds.height - inset * 2f) / bounds.height,
                        bounds.center.x,
                        bounds.center.y,
                    )
                }
                canvas.translate(0f, offset)
                canvas.drawPath(path, paint.prepare(color, alpha, sigma))
            }
        }
        layer(paints[0], shadow.ambientOffset, shadow.ambientSigma, shadow.ambientAlpha, shadow.ambientInset)
        layer(paints[1], shadow.keyOffset, shadow.keySigma, shadow.keyAlpha, 0f)
    }
}

internal actual fun DrawScope.drawSoftRoundShadow(rect: Rect, r: Float, s: Float, dy: Float, color: Color) {
    val paint = shadowPaints.get()[0].prepare(color, 1f, s)
    drawIntoCanvas { canvas ->
        canvas.drawRoundRect(rect.left, rect.top + dy, rect.right, rect.bottom + dy, r, r, paint)
    }
}
