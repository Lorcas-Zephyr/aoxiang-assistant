// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeNotNull
import org.junit.Test
import ui.feice.mochi.basic.EDIT_MENU_LENS_AGSL
import ui.feice.mochi.basic.HIGH_FIELD_AGSL
import ui.feice.mochi.basic.menu.DISPLACEMENT_AGSL
import ui.feice.mochi.effect.content.REVEAL_HOLE_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_COMBINED_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_DOWN_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_FACE_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_FINISH_AGSL
import ui.feice.mochi.effect.glass.engine.LIQUID_SOLID_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_BODY_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_FILL_AGSL
import ui.feice.mochi.effect.metaball.MOCHI_SINGLE_PASS_AGSL
import ui.feice.mochi.effect.shadow.DUAL_ROUND_RECT_SHADOW_AGSL
import ui.feice.mochi.effect.shadow.ROUND_RECT_SHADOW_AGSL

class GlslFragmentTest {
    private val sources = mapOf(
        "EDIT_MENU_LENS_AGSL" to EDIT_MENU_LENS_AGSL,
        "HIGH_FIELD_AGSL" to HIGH_FIELD_AGSL,
        "DISPLACEMENT_AGSL" to DISPLACEMENT_AGSL,
        "REVEAL_HOLE_AGSL" to REVEAL_HOLE_AGSL,
        "LIQUID_COMBINED_AGSL" to LIQUID_COMBINED_AGSL,
        "LIQUID_DOWN_AGSL" to LIQUID_DOWN_AGSL,
        "LIQUID_FACE_AGSL" to LIQUID_FACE_AGSL,
        "LIQUID_FINISH_AGSL" to LIQUID_FINISH_AGSL,
        "LIQUID_SOLID_AGSL" to LIQUID_SOLID_AGSL,
        "MOCHI_AGSL" to MOCHI_AGSL,
        "MOCHI_BODY_AGSL" to MOCHI_BODY_AGSL,
        "MOCHI_FILL_AGSL" to MOCHI_FILL_AGSL,
        "MOCHI_SINGLE_PASS_AGSL" to MOCHI_SINGLE_PASS_AGSL,
        "DUAL_ROUND_RECT_SHADOW_AGSL" to DUAL_ROUND_RECT_SHADOW_AGSL,
        "ROUND_RECT_SHADOW_AGSL" to ROUND_RECT_SHADOW_AGSL,
        "GAUSSIAN_BLUR_SOURCE" to GAUSSIAN_BLUR_SOURCE,
    )

    @Test
    fun translatesSharedSourcesAndKeepsPixelCoordinates() {
        for ((name, source) in sources) {
            val fragment = glslFragment(source)
            assertTrue(name, fragment.startsWith("#version 300 es\n"))
            assertTrue(name, "vec2 p = gl_FragCoord.xy;" in fragment)
            assertTrue(name, "if (mochiWindowHeight > 0.0) p.y = mochiWindowHeight - p.y;" in fragment)
            assertTrue(name, "mochiMain(p + mochiOrigin)" in fragment)
            assertFalse(name, ".eval(" in fragment || "layout(color)" in fragment || "uniform shader" in fragment)
            assertEquals(name, "uniform shader " in source, "textureLod(mochiInput, p / mochiSize, 0.0)" in fragment)
            assertTrue(name, fragment.all { it.code < 128 })
        }
    }

    @Test
    fun compileEveryFragmentWithGlslang() {
        val validator = glslangValidator()
        assumeNotNull(validator)
        for ((name, source) in sources) {
            val process = ProcessBuilder(checkNotNull(validator).path, "--stdin", "-S", "frag")
                .redirectErrorStream(true)
                .start()
            process.outputStream.bufferedWriter().use { it.write(glslFragment(source)) }
            val diagnostics = process.inputStream.bufferedReader().use { it.readText() }
            assertEquals("$name\n$diagnostics", 0, process.waitFor())
        }
    }

    @Test
    fun blurPreservesFlatColorsAndDoesNotMixAxes() {
        for (radius in listOf(0f, 0.125f, 1f, 3f, 12f, 20f, 50f)) {
            for (horizontal in listOf(true, false)) {
                val uniforms = blurUniforms(radius, horizontal, saturation = 1f)
                val pairs = uniforms.getValue("uBlurPairs")
                var total = uniforms.getValue("uCenter").single()
                for (i in pairs.indices step 4) {
                    assertEquals(0f, pairs[i + if (horizontal) 1 else 0], 0f)
                    assertTrue(pairs[i + 2] >= 0f)
                    total += 2f * pairs[i + 2]
                }
                assertEquals(1f, total, 1e-6f)
            }
        }
    }
}

// Android 模拟器附有 glslangValidator。没有安装模拟器时，也可用独立的 glslang。
private fun glslangValidator(): File? {
    val executable = if (File.separatorChar == '\\') "glslangValidator.exe" else "glslangValidator"
    val paths = listOfNotNull(System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"))
        .map { File(it, "emulator/lib64/vulkan") } +
        System.getenv("PATH").orEmpty().split(File.pathSeparatorChar).map(::File)
    return paths.map { File(it, executable) }.firstOrNull { it.isFile && it.canExecute() }
}
