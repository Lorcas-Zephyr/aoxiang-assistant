// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.graphics.Bitmap
import android.opengl.GLES30 as Gl
import android.opengl.GLUtils
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.layer.GraphicsLayer
import java.lang.ref.WeakReference
import java.nio.ByteBuffer
import java.nio.ByteOrder
import ui.feice.mochi.effect.glass.engine.LIQUID_COMBINED_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_DOWN_AGSL

/** 所有元素串行使用一组后台纹理。独立的返回位图可随 Compose 显示列表跨帧保留。 */
internal object GlRenderer {
    private var lifetime: GlLifetime? = null
    private var context: GlContext? = null
    private var resources: Resources? = null
    private var capability: Boolean? = null
    private var retryAfter = 0L
    private val failedPrograms = mutableSetOf<String>()

    @Synchronized
    fun supported(): Boolean = capability ?: runCatching {
        current {
            val major = IntArray(1)
            Gl.glGetIntegerv(Gl.GL_MAJOR_VERSION, major, 0)
            check(major[0] >= 3)
            if (Build.VERSION.SDK_INT >= 29) {
                val extensions = Gl.glGetString(Gl.GL_EXTENSIONS).orEmpty().split(' ')
                check("GL_OES_EGL_image_external" in extensions)
            }
            true
        }
    }.getOrDefault(false).also { capability = it }

    @Synchronized
    fun release() {
        failedPrograms.clear()
        retryAfter = 0L
        try {
            dispose()
        } catch (e: RuntimeException) {
            Log.w("MochiGL", "EGL cleanup failed", e)
        } catch (_: OutOfMemoryError) {
            // 引用在清理前已断开，低内存回调里不再分配日志。
        }
    }

    private fun dispose() {
        val owner = lifetime
        resources = null
        context = null
        lifetime = null
        owner?.close()
    }

    // 同一背景的毛玻璃共用这一帧的模糊结果，裁剪和染色由各自的节点完成。
    @Synchronized
    fun frosted(layer: GraphicsLayer, radius: Float, generation: Int, hardware: Boolean): Bitmap? {
        val cache = resources?.frosted
        if (generation != 0 && cache != null && cache.layer.get() === layer &&
            cache.generation == generation && cache.radius == radius && cache.hardware == hardware && !layer.isReleased
        ) {
            return cache.image
        }
        val image = renderGlBlur(layer, radius, radius, 1f, TileMode.Mirror, hardwareOutput = hardware, allowPixelPack = true)
        if (image != null && generation != 0) {
            resources?.frosted = FrostedFrame(WeakReference(layer), generation, radius, hardware, image)
        }
        return image
    }

    @Synchronized
    fun compile(source: String) {
        current { program(source) }
    }

    @Synchronized
    fun render(
        source: String,
        floats: Map<String, FloatArray>,
        ints: Map<String, Int>,
        width: Int,
        height: Int,
        left: Float,
        top: Float,
        input: Bitmap? = null,
        layer: GraphicsLayer? = null,
        secondFloats: Map<String, FloatArray>? = null,
        generation: Int = 0,
        preBlurRadius: Float = 0f,
        hardwareOutput: Boolean = false,
        allowPixelPack: Boolean = false,
    ): Bitmap? {
        if (!validGlSize(width, height)) return null
        if (layer != null && (layer.isReleased || !validGlSize(layer.size.width, layer.size.height))) return null
        if (input != null && (input.isRecycled || !validGlSize(input.width, input.height))) return null
        if (SystemClock.uptimeMillis() < retryAfter || source in failedPrograms) return null
        return try {
            val hardware = hardwareOutput && Build.VERSION.SDK_INT >= 29
            val key = if (layer == null && input == null && secondFloats == null && width * height <= GlDirectCache.Limit / 4) {
                GlDirectKey(source, width, height, left, top, floats, ints, hardware, allowPixelPack)
            } else {
                null
            }
            if (key != null) resources?.direct?.get(key)?.let { return it }
            val tryPack = hardware && allowPixelPack && width * height <= 512 * 1024 && resources?.pack?.enabled != false
            current(if (hardware && !tryPack) width else 0, height) { window ->
                val program = program(source)
                val texture = when {
                    layer != null && source == LIQUID_COMBINED_AGSL -> pyramid.prepare(layer, generation, floats, ::capture)
                    layer != null -> background(layer, preBlurRadius)
                    input != null -> upload(input)
                    else -> null
                }
                program.use()
                if (secondFloats != null) {
                    intermediate.allocate(width, height)
                    intermediate.target()
                    program.apply(floats, ints)
                    program.draw(texture, left, top)
                }
                val finalInput = if (secondFloats == null) texture else intermediate
                program.apply(secondFloats ?: floats, ints, cacheFloats = source == LIQUID_COMBINED_AGSL)
                val result = if (Build.VERSION.SDK_INT >= 29 && window != null) {
                    window.draw(program, finalInput, left, top)
                } else {
                    output.outputTarget(width, height)
                    program.draw(finalInput, left, top)
                    if (Build.VERSION.SDK_INT >= 29 && tryPack) {
                        pack.tryRead(width, height) ?: current(width, height) { target ->
                            // GPU 尚未完成时不等栅栏，直接交接这一帧的硬件缓冲。
                            checkNotNull(target).blit(output)
                        }
                    } else {
                        read(width, height)
                    }
                }
                if (key != null) direct[key] = result
                result
            }
        } catch (_: OutOfMemoryError) {
            release()
            retryAfter = SystemClock.uptimeMillis() + 1_000
            null
        } catch (e: RuntimeException) {
            if (e is GlShaderException) failedPrograms.add(source)
            Log.w("MochiGL", "Render ${source.hashCode()} ${width}x$height", e)
            null
        }
    }

    private fun <T> current(windowWidth: Int = 0, windowHeight: Int = 0, block: Resources.(GlWindow?) -> T): T {
        try {
            val owner = lifetime ?: GlLifetime().also { lifetime = it }
            val egl = context ?: GlContext(owner).also { context = it }
            val active = resources ?: Resources(owner).also { resources = it }
            if (Build.VERSION.SDK_INT >= 29 && windowWidth > 0) {
                val windows = active.windows ?: GlWindows(egl, owner).also { active.windows = it }
                val window = windows.target(windowWidth, windowHeight)
                return egl.current(window.surface) { active.block(window) }
            }
            return egl.current { active.block(null) }
        } catch (failure: Throwable) {
            try {
                dispose()
            } catch (cleanup: Throwable) {
                failure.addSuppressed(cleanup)
            }
            throw failure
        }
    }
}

internal fun validGlSize(width: Int, height: Int): Boolean =
    width in 1..16384 && height in 1..16384 && width.toLong() * height <= 16L * 1024 * 1024

private class FrostedFrame(
    val layer: WeakReference<GraphicsLayer>,
    val generation: Int,
    val radius: Float,
    val hardware: Boolean,
    val image: Bitmap,
)

private class Resources(private val lifetime: GlLifetime) {
    var frosted: FrostedFrame? = null
    var windows: GlWindows? = null
    private val programs = HashMap<String, GlProgram>()
    private var hardware: GlLayerCapture? = null
    private var pixels: ByteBuffer? = null
    private var imageId = 0
    private val image by lazy { GlTexture() }
    val direct = GlDirectCache()
    val pack = GlPixelPack()
    private val background by lazy { GlTexture() }
    val output by lazy { GlTexture() }
    val intermediate by lazy { GlTexture() }
    val pyramid by lazy { GlPyramid(program(LIQUID_DOWN_AGSL)) }

    fun program(source: String): GlProgram = programs.getOrPut(source) { GlProgram(glslFragment(source)) }

    fun background(layer: GraphicsLayer, preBlurRadius: Float): GlTexture {
        val width = layer.size.width
        val height = layer.size.height
        background.allocate(width, height)
        capture(layer, background)
        if (preBlurRadius > 0f) {
            // 毛玻璃的两遍镜像模糊和收尾着色器直接交接纹理。
            val blur = program(GAUSSIAN_BLUR_SOURCE)
            blur.use()
            intermediate.allocate(width, height)
            intermediate.target()
            val mirror = mapOf("uEdge" to 2)
            blur.apply(blurUniforms(preBlurRadius, horizontal = true, saturation = 1f), mirror)
            blur.draw(background, 0f, 0f)
            background.target()
            blur.apply(blurUniforms(preBlurRadius, horizontal = false, saturation = 1f), mirror)
            blur.draw(intermediate, 0f, 0f)
        }
        return background
    }

    fun capture(layer: GraphicsLayer, target: GlTexture) {
        if (Build.VERSION.SDK_INT >= 29) {
            val surface = hardware ?: GlLayerCapture(lifetime).also { hardware = it }
            surface.copy(layer, target)
        } else {
            val copy = layer.softwareCopy()
            try {
                target.bind()
                GLUtils.texSubImage2D(Gl.GL_TEXTURE_2D, 0, 0, 0, copy)
            } finally {
                copy.recycle()
            }
        }
    }

    fun upload(input: Bitmap): GlTexture {
        // 揭幕截图固定，遮罩动画每帧只更新半径。
        val id = input.generationId
        if (imageId != id || image.width != input.width || image.height != input.height) {
            image.upload(input)
            imageId = id
        }
        return image
    }

    fun read(w: Int, h: Int): Bitmap {
        val bytes = w * h * 4
        val buffer = pixels?.takeIf { it.capacity() >= bytes }
            ?: ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()).also { pixels = it }
        buffer.clear()
        Gl.glReadPixels(0, 0, w, h, Gl.GL_RGBA, Gl.GL_UNSIGNED_BYTE, buffer)
        checkGl()
        buffer.rewind()
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(buffer) }
    }
}

internal fun checkGl() {
    val error = Gl.glGetError()
    if (error == Gl.GL_OUT_OF_MEMORY) throw OutOfMemoryError("GLES")
    check(error == Gl.GL_NO_ERROR) { "GLES error 0x${error.toString(16)}" }
}
