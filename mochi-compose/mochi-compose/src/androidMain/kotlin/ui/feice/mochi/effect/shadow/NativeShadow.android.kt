// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.shadow

import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import ui.feice.mochi.effect.metaball.MochiMetaballShadow
import ui.feice.mochi.theme.MochiGraphics

private val shadowLayerPaint = object : ThreadLocal<android.graphics.Paint>() {
    override fun initialValue(): android.graphics.Paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
}

internal actual fun DrawScope.drawSoftShadow(path: Path, shadow: MochiMetaballShadow, color: Color) {
    val b = path.getBounds()
    val native = path.asAndroidPath()
    val paint = shadowLayerPaint.get()!!
    val underColor = color.copy(alpha = 1f / 255f).toArgb()
    drawIntoCanvas { c ->
        val canvas = c.nativeCanvas
        fun layer(offset: Float, sigma: Float, alpha: Float, inset: Float) {
            if (alpha <= 0f) return
            val shrink = inset > 0f && b.width > inset * 2f && b.height > inset * 2f
            if (shrink) {
                canvas.save()
                canvas.scale((b.width - inset * 2f) / b.width, (b.height - inset * 2f) / b.height, b.center.x, b.center.y)
            }
            // setShadowLayer 的半径按 Skia 的换算 sigma = r · 0.57735 + 0.5 反推
            val radius = max(0.5f, (sigma - 0.5f) / 0.57735f)
            // 形状本身用几乎透明的颜色画（阴影色不是不透明的，所以阴影按阴影色自己的透明度画，不受它影响）
            paint.color = underColor
            paint.setShadowLayer(radius, 0f, offset, color.copy(alpha = color.alpha * alpha).toArgb())
            canvas.drawPath(native, paint)
            if (shrink) canvas.restore()
        }
        layer(shadow.ambientOffset, shadow.ambientSigma, shadow.ambientAlpha, shadow.ambientInset)
        layer(shadow.keyOffset, shadow.keySigma, shadow.keyAlpha, 0f)
    }
}

internal actual fun DrawScope.drawSoftRoundShadow(rect: Rect, r: Float, s: Float, dy: Float, color: Color) {
    val radius = max(0.5f, (s - 0.5f) / 0.57735f)
    val paint = shadowLayerPaint.get()!!
    paint.color = color.copy(alpha = 1f / 255f).toArgb()
    paint.setShadowLayer(radius, 0f, dy, color.toArgb())
    drawIntoCanvas { it.nativeCanvas.drawRoundRect(rect.left, rect.top, rect.right, rect.bottom, r, r, paint) }
}
