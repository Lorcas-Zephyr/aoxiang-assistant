// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi

import android.graphics.Bitmap
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RecordingCanvas
import android.graphics.RenderNode
import android.media.ImageReader

internal fun renderHardwareBitmap(w: Int, h: Int, record: (RecordingCanvas) -> Unit): Bitmap {
    ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2).use { reader ->
        val renderer = HardwareRenderer()
        try {
            renderer.setSurface(reader.surface)
            val node = RenderNode("edge-blur-test").apply { setPosition(0, 0, w, h) }
            val rc = node.beginRecording(w, h)
            try {
                record(rc)
            } finally {
                node.endRecording()
            }
            renderer.setContentRoot(node)
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            reader.acquireNextImage().use { image ->
                checkNotNull(image) { "HardwareRenderer produced no image" }
                val plane = image.planes[0]
                val rowPadding = plane.rowStride - plane.pixelStride * w
                val padded = Bitmap.createBitmap(w + rowPadding / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
                padded.copyPixelsFromBuffer(plane.buffer)
                return if (padded.width == w) padded else Bitmap.createBitmap(padded, 0, 0, w, h)
            }
        } finally {
            renderer.destroy()
        }
    }
}
