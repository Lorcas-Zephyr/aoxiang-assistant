// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package org.jetbrains.skiko

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.value
import org.jetbrains.skia.Canvas
import org.jetbrains.skia.PixelGeometry
import platform.windows.DWORDVar
import platform.windows.HKEY_CURRENT_USER
import platform.windows.RRF_RT_REG_DWORD
import platform.windows.RegGetValueW

actual open class SkiaLayer {
    actual var renderApi: GraphicsApi = GraphicsApi.DIRECT3D
    actual val contentScale: Float = 1.0f
    actual var fullscreen: Boolean = false
    actual val component: Any? = null

    actual fun needRender(throttledToVsync: Boolean) = Unit

    @Deprecated(
        message = "Use needRender() instead",
        replaceWith = ReplaceWith("needRender()"),
    )
    actual fun needRedraw() = needRender()

    actual fun attachTo(container: Any) = Unit

    actual fun detach() = Unit

    internal actual fun draw(canvas: Canvas) = Unit

    actual var renderDelegate: SkikoRenderDelegate? = null
    actual val pixelGeometry: PixelGeometry = PixelGeometry.RGB_H
}

@OptIn(ExperimentalForeignApi::class)
actual val currentSystemTheme: SystemTheme
    get() = memScoped {
        val value = alloc<DWORDVar>()
        val size = alloc<DWORDVar>().apply { this.value = sizeOf<DWORDVar>().toUInt() }
        val status = RegGetValueW(
            HKEY_CURRENT_USER,
            "Software\\Microsoft\\Windows\\CurrentVersion\\Themes\\Personalize",
            "AppsUseLightTheme",
            RRF_RT_REG_DWORD.toUInt(),
            null,
            value.ptr.reinterpret(),
            size.ptr,
        )
        if (status == 0) {
            if (value.value == 0u) SystemTheme.DARK else SystemTheme.LIGHT
        } else {
            SystemTheme.UNKNOWN
        }
    }
