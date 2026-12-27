// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.glass.engine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.utils.drawFilteredLayer
import ui.feice.mochi.utils.glBlurEffect

internal fun faceColorMatrix(m: Matrix34): FloatArray = floatArrayOf(
    m[0], m[1], m[2], 0f, m[3] * 255f,
    m[4], m[5], m[6], 0f, m[7] * 255f,
    m[8], m[9], m[10], 0f, m[11] * 255f,
    0f, 0f, 0f, 1f, 0f,
)

/** 背景按低分辨率模糊，裁剪、染色和边线保留窗口分辨率。 */
internal class LegacyFrosted {
    private val path = Path()
    private val piece = Path()
    private var face: Matrix34? = null
    private var filter: ColorFilter? = null

    fun draw(
        scope: DrawScope,
        frame: LiquidFrame,
        recipe: LiquidRecipe,
        source: GraphicsLayer? = null,
        originX: Float = 0f,
        originY: Float = 0f,
        scale: Float = 1f,
        glRadius: Float = 0f,
        underTint: Color = Color.Unspecified,
        solid: Color = Color.Unspecified,
        blurred: ImageBitmap? = null,
    ) = with(scope) {
        path.rewind()
        repeat(frame.shapeCount) { i ->
            val s = frame.shapes[i]
            val rect = Rect(
                (s.cx - s.hw) * density,
                (s.cy - s.hh) * density,
                (s.cx + s.hw) * density,
                (s.cy + s.hh) * density,
            )
            piece.rewind()
            piece.addG2RoundRect(rect, s.r * density, 1f)
            if (i == 0 || !path.op(path, piece, PathOperation.Union)) path.addPath(piece)
        }
        val alpha = frame.alpha.coerceIn(0f, 1f)
        if (source != null || blurred != null) {
            if (face !== recipe.face) {
                face = recipe.face
                filter = ColorFilter.colorMatrix(ColorMatrix(faceColorMatrix(recipe.face)))
            }
            source?.colorFilter = filter
            source?.alpha = alpha
            clipPath(path) {
                translate(originX * density, originY * density) {
                    scale(1f / scale, 1f / scale, Offset.Zero) {
                        if (blurred != null) {
                            drawImage(blurred, alpha = alpha, colorFilter = filter)
                        } else if (source != null) {
                            if (glRadius > 0f) {
                                drawFilteredLayer(source, glBlurEffect(glRadius, glRadius, TileMode.Mirror))
                            } else {
                                drawLayer(source)
                            }
                        }
                    }
                }
            }
        } else {
            val fill = if (solid != Color.Unspecified) {
                solid
            } else if (frame.dark) {
                Color.Black
            } else {
                Color.White
            }
            drawPath(path, fill, alpha = alpha * 0.88f)
        }
        if (underTint != Color.Unspecified) drawPath(path, underTint, alpha = alpha)
        frame.tint?.let { drawPath(path, it, alpha = alpha) }
        if (frame.pressOn) drawPath(path, Color.White, alpha = alpha * frame.pressG.coerceIn(0f, 0.22f))
        drawPath(path, Color.White, alpha = alpha * (0.6f - 0.38f * recipe.darkAmount), style = Stroke(0.5f * density))
    }
}
