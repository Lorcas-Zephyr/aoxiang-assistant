// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.VertexMode
import androidx.compose.ui.graphics.Vertices
import androidx.compose.ui.graphics.asComposeShader
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.skiaPaint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.SamplingMode

internal actual class FlyTexture actual constructor(actual val image: ImageBitmap) {
    // 字形已经烘焙完成，网格与退场绘制都可共享这块只读像素。
    private val bitmap = image.asSkiaBitmap().setImmutable()
    private val shader by lazy(LazyThreadSafetyMode.NONE) {
        bitmap.makeShader(sampling = SamplingMode.LINEAR).asComposeShader()
    }
    private val mesh by lazy(LazyThreadSafetyMode.NONE) {
        val count = (FlyMeshCols + 1) * (FlyMeshRows + 1)
        val width = image.width.toFloat()
        val height = image.height.toFloat()
        val uv = List(count) { i ->
            val x = i % (FlyMeshCols + 1)
            val y = i / (FlyMeshCols + 1)
            Offset(width * x / FlyMeshCols, height * y / FlyMeshRows)
        }
        Vertices(VertexMode.Triangles, uv, uv, List(count) { Color.White }, MeshIndices)
    }

    actual fun drawMesh(canvas: Canvas, verts: FloatArray, paint: Paint) {
        val vertices = mesh
        verts.copyInto(vertices.positions)
        paint.shader = shader
        try {
            canvas.drawVertices(vertices, BlendMode.Modulate, paint)
        } finally {
            paint.shader = null
        }
    }
}

private val MeshIndices = buildList {
    for (y in 0 until FlyMeshRows) {
        for (x in 0 until FlyMeshCols) {
            val a = y * (FlyMeshCols + 1) + x
            val b = a + FlyMeshCols + 1
            add(a)
            add(b)
            add(b + 1)
            add(a)
            add(b + 1)
            add(a + 1)
        }
    }
}

internal actual fun blurFlyText(image: ImageBitmap, color: Color, sw: Int, sh: Int, radius: Float): ImageBitmap {
    val sigma = blurSigma(radius)
    val paint = Paint().apply {
        filterQuality = FilterQuality.Low
        colorFilter = ColorFilter.tint(color.copy(alpha = 1f))
    }
    val dst = ImageBitmap(sw, sh)
    val srcSize = IntSize(image.width, image.height)
    val size = IntSize(sw, sh)
    // 在半分辨率目标上一次绘制，字形外按透明采样，避免边缘颜色外扩。
    ImageFilter.makeBlur(sigma, sigma, FilterTileMode.DECAL).use { filter ->
        paint.skiaPaint.imageFilter = filter
        Canvas(dst).drawImageRect(image, IntOffset.Zero, srcSize, IntOffset.Zero, size, paint)
    }
    return dst
}
