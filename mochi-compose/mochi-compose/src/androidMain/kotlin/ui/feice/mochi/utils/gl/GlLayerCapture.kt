// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import android.graphics.BlendMode
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color
import android.graphics.HardwareRenderer
import android.graphics.RenderNode
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext.GL_TEXTURE_EXTERNAL_OES
import android.opengl.GLES30 as Gl
import android.view.Surface
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.nio.ByteBuffer
import java.nio.ByteOrder

private fun GraphicsLayer.replay(canvas: AndroidCanvas) {
    val bounds = Size(size.width.toFloat(), size.height.toFloat())
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(canvas), bounds) { drawLayer(this@replay) }
}

internal fun GraphicsLayer.softwareCopy(): Bitmap {
    val bitmap = Bitmap.createBitmap(size.width, size.height, Bitmap.Config.ARGB_8888)
    try {
        replay(AndroidCanvas(bitmap))
        return bitmap
    } catch (e: Throwable) {
        bitmap.recycle()
        throw e
    }
}

// 有些 ES 3 驱动只允许在 ESSL 1.00 中读外部纹理。只给复制通道用这组程序。
private const val CopyVertex = """
attribute vec2 position;
void main() {
    gl_Position = vec4(position, 0., 1.);
}
"""

private const val CopyFragment = """
#extension GL_OES_EGL_image_external : require
precision highp float;
uniform samplerExternalOES frame;
uniform vec2 inverseSize;
uniform mat4 transform;
void main() {
    vec2 uv = gl_FragCoord.xy * inverseSize;
    uv.y = 1.0 - uv.y;
    gl_FragColor = texture2D(frame, (transform * vec4(uv, 0., 1.)).xy);
}
"""

/**
 * 一个生产者服务所有背景。将当前图层重放到缓冲区左上角，较小的图层复用已分配的 Surface。
 * 复制时把 Android 的第一行写到 GL 的第 0 行，后续所有着色器都用左上角为原点。
 */
@RequiresApi(29)
internal class GlLayerCapture(lifetime: GlLifetime) {
    private val copy = GlProgram(CopyFragment, CopyVertex)
    private val position = copy.attribute("position")
    private val vertices = IntArray(1).also {
        val data = ByteBuffer.allocateDirect(24).order(ByteOrder.nativeOrder()).asFloatBuffer()
        data.put(floatArrayOf(-1f, -1f, 3f, -1f, -1f, 3f)).rewind()
        Gl.glGenBuffers(1, it, 0)
        Gl.glBindBuffer(Gl.GL_ARRAY_BUFFER, it[0])
        Gl.glBufferData(Gl.GL_ARRAY_BUFFER, 24, data, Gl.GL_STATIC_DRAW)
    }[0]
    private val name = createTexture(GL_TEXTURE_EXTERNAL_OES)
    private val texture = SurfaceTexture(name).also { lifetime.onClose(it::release) }
    private val surface = Surface(texture).also { lifetime.onClose(it::release) }
    private val node = RenderNode("Mochi backdrop").also { lifetime.onClose(it::discardDisplayList) }
    private val renderer = HardwareRenderer().also {
        lifetime.onClose(it::destroy)
        it.isOpaque = false
        it.setContentRoot(node)
    }
    private val transform = FloatArray(16)
    private var width = 0
    private var height = 0

    private fun submit(): Int = renderer.createRenderRequest()
        .setVsyncTime(System.nanoTime())
        .setWaitForPresent(true)
        .syncAndDraw()

    fun copy(layer: GraphicsLayer, target: GlTexture) {
        val w = layer.size.width
        val h = layer.size.height
        if (w > width || h > height) {
            if (width > 0) renderer.setSurface(null)
            // 横竖屏切换时避免把两个长边拼成一张大方图。
            val expanded = maxOf(width, w).toLong() * maxOf(height, h)
            val resize = expanded > 2 * maxOf(width.toLong() * height, w.toLong() * h)
            width = if (resize) w else maxOf(width, w)
            height = if (resize) h else maxOf(height, h)
            texture.setDefaultBufferSize(width, height)
            renderer.setSurface(surface)
            node.setPosition(0, 0, width, height)
        }
        val canvas = node.beginRecording()
        try {
            canvas.drawColor(Color.TRANSPARENT, BlendMode.CLEAR)
            layer.replay(canvas)
        } finally {
            node.endRecording()
        }
        // 同一帧多块玻璃共用生产者，上一块提交后可能暂时没有可写缓冲。
        // 丢帧时重提交当前显示列表，不能拿上一次的纹理交给下一块。
        var result = submit()
        if (result and HardwareRenderer.SYNC_FRAME_DROPPED != 0) result = submit()
        if (result and HardwareRenderer.SYNC_FRAME_DROPPED != 0) {
            renderer.setSurface(null)
            renderer.setSurface(surface)
            result = submit()
        }
        check(result == HardwareRenderer.SYNC_OK || result == HardwareRenderer.SYNC_REDRAW_REQUESTED) {
            "HardwareRenderer.syncAndDraw: $result"
        }
        texture.updateTexImage()
        // 上一次取样对应的页面可能已退出，不让常驻的采集器持有其子图层。
        node.discardDisplayList()
        texture.getTransformMatrix(transform)
        target.target(w = w, h = h)
        Gl.glBindTexture(GL_TEXTURE_EXTERNAL_OES, name)
        copy.use()
        Gl.glUniform1i(copy.location("frame"), 0)
        Gl.glUniform2f(copy.location("inverseSize"), 1f / width, 1f / height)
        Gl.glUniformMatrix4fv(copy.location("transform"), 1, false, transform, 0)
        Gl.glBindBuffer(Gl.GL_ARRAY_BUFFER, vertices)
        Gl.glEnableVertexAttribArray(position)
        Gl.glVertexAttribPointer(position, 2, Gl.GL_FLOAT, false, 0, 0)
        Gl.glDrawArrays(Gl.GL_TRIANGLES, 0, 3)
        Gl.glDisableVertexAttribArray(position)
        Gl.glBindTexture(GL_TEXTURE_EXTERNAL_OES, 0)
    }
}
