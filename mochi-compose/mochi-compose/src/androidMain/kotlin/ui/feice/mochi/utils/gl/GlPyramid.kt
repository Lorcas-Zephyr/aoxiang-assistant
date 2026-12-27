// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.opengl.GLES30 as Gl
import androidx.compose.ui.graphics.layer.GraphicsLayer
import java.lang.ref.WeakReference
import kotlin.math.floor

/** 与 LiquidShaders.levelS 一致，第一行是背景，第二行横排其余层，中间留 2px。 */
internal class GlPyramid(private val down: GlProgram) {
    private val atlas = GlTexture()
    private val half = GlTexture()
    private var owner: WeakReference<GraphicsLayer>? = null
    private var version = 0
    private var validX = 0f
    private var validY = 0f
    private var levels = -1

    fun prepare(
        layer: GraphicsLayer,
        generation: Int,
        values: Map<String, FloatArray>,
        capture: (GraphicsLayer, GlTexture) -> Unit,
    ): GlTexture {
        val (bw, bh) = values.getValue("uBackSize")
        val w = bw.toInt()
        val h = bh.toInt()
        val (vx, vy) = values.getValue("uValid")
        val lod = values.getValue("uMaxLod")[0].toInt()
        require(w == layer.size.width && h == layer.size.height) { "Glass layer ${layer.size} vs ${w}x$h" }
        val aw = maxOf(w, w - (w shr lod) + 2 * (lod - 1))
        val ah = if (lod > 0) h + 2 + (h shr 1) else h
        if (
            generation != 0 && generation == version && layer === owner?.get() &&
            lod == levels && vx == validX && vy == validY && aw == atlas.width && ah == atlas.height
        ) {
            return atlas
        }
        version = 0
        atlas.allocate(aw, ah)
        capture(layer, atlas)
        if (lod > 0) {
            half.allocate(w shr 1, h shr 1)
            down.use()
            var x = 0
            var prevX = 0
            var prevY = 0
            val y = h + 2
            for (i in 1..lod) {
                val lw = w shr i
                val lh = h shr i
                half.halve(atlas, prevX, prevY, lw, lh)
                atlas.target(x, y, lw, lh)
                val dx = if (i == 1) maxOf(0.5f, floor((vx + 0.5f) * 0.5f) - 0.5f) else lw - 0.5f
                val dy = if (i == 1) maxOf(0.5f, floor((vy + 0.5f) * 0.5f) - 0.5f) else lh - 0.5f
                Gl.glUniform2f(down.location("uValid"), dx, dy)
                down.draw(half, -x.toFloat(), -y.toFloat())
                prevX = x
                prevY = y
                x += lw + 2
            }
        }
        owner = WeakReference(layer)
        version = generation
        validX = vx
        validY = vy
        levels = lod
        return atlas
    }
}
