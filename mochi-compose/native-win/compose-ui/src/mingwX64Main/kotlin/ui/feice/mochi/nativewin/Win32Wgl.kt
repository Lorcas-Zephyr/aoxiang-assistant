// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ui.feice.mochi.nativewin

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.cstr
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.reinterpret
import platform.windows.GetProcAddress
import platform.windows.HDC
import platform.windows.HGLRC
import platform.windows.LoadLibraryW

/** Kotlin/Native 自带的 opengl32 绑定不含 wgl 系列，运行时从系统 opengl32.dll 取。 */
private val openGl32 by lazy { LoadLibraryW("opengl32.dll") }

private inline fun <reified T : Function<*>> glProc(name: String): CPointer<CFunction<T>>? =
    openGl32?.let { GetProcAddress(it, name) }?.reinterpret()

private val createContextFn by lazy { glProc<(HDC?) -> HGLRC?>("wglCreateContext") }
private val deleteContextFn by lazy { glProc<(HGLRC?) -> Int>("wglDeleteContext") }
private val makeCurrentFn by lazy { glProc<(HDC?, HGLRC?) -> Int>("wglMakeCurrent") }
private val getProcAddressFn by lazy { glProc<(CPointer<ByteVar>?) -> COpaquePointer?>("wglGetProcAddress") }

internal fun wglCreateContext(hdc: HDC?): HGLRC? = createContextFn?.invoke(hdc)

internal fun wglDeleteContext(context: HGLRC?): Int = deleteContextFn?.invoke(context) ?: 0

internal fun wglMakeCurrent(hdc: HDC?, context: HGLRC?): Int = makeCurrentFn?.invoke(hdc, context) ?: 0

internal fun wglGetProcAddress(name: String): COpaquePointer? = memScoped {
    getProcAddressFn?.invoke(name.cstr.ptr)
}
