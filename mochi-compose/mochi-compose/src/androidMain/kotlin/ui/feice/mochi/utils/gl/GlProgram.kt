// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

import android.opengl.GLES30 as Gl

private const val Vertex = """#version 300 es
void main() {
    vec2 xy = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
    gl_Position = vec4(xy * 2.0 - 1.0, 0.0, 1.0);
}
"""

internal class GlShaderException(message: String) : IllegalStateException(message)

private fun shader(type: Int, source: String): Int {
    val shader = Gl.glCreateShader(type)
    check(shader != 0)
    Gl.glShaderSource(shader, source)
    Gl.glCompileShader(shader)
    val status = IntArray(1)
    Gl.glGetShaderiv(shader, Gl.GL_COMPILE_STATUS, status, 0)
    if (status[0] == 0) {
        val message = Gl.glGetShaderInfoLog(shader)
        Gl.glDeleteShader(shader)
        throw GlShaderException("GLSL compile: $message")
    }
    return shader
}

private fun link(fragment: String, vertex: String): Int {
    val id = Gl.glCreateProgram()
    check(id != 0)
    try {
        for ((type, source) in listOf(Gl.GL_VERTEX_SHADER to vertex, Gl.GL_FRAGMENT_SHADER to fragment)) {
            val shader = shader(type, source)
            Gl.glAttachShader(id, shader)
            Gl.glDeleteShader(shader)
        }
        Gl.glLinkProgram(id)
        val status = IntArray(1)
        Gl.glGetProgramiv(id, Gl.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) throw GlShaderException("GLSL link: ${Gl.glGetProgramInfoLog(id)}")
        return id
    } catch (e: Throwable) {
        Gl.glDeleteProgram(id)
        throw e
    }
}

/** 同一程序里既有 float[12] 也有 vec4[12]，按链接后的类型和有效长度上传。 */
internal class GlProgram(fragment: String, vertex: String = Vertex) {
    private val id = link(fragment, vertex)
    private val uniforms = HashMap<String, Uniform>()

    private class Uniform(val location: Int, val type: Int, val count: Int) {
        var previous: FloatArray? = null
    }

    init {
        val total = IntArray(1)
        Gl.glGetProgramiv(id, Gl.GL_ACTIVE_UNIFORMS, total, 0)
        val count = IntArray(1)
        val type = IntArray(1)
        repeat(total[0]) { i ->
            val key = Gl.glGetActiveUniform(id, i, count, 0, type, 0)
            val location = Gl.glGetUniformLocation(id, key)
            uniforms[key.removeSuffix("[0]")] = Uniform(location, type[0], count[0])
        }
    }

    fun use() {
        Gl.glUseProgram(id)
    }

    fun location(name: String): Int = uniforms[name]?.location ?: -1

    fun attribute(name: String): Int = Gl.glGetAttribLocation(id, name)

    fun apply(floats: Map<String, FloatArray>, ints: Map<String, Int>, cacheFloats: Boolean = false) {
        for ((name, value) in ints) Gl.glUniform1i(location(name), value)
        for ((name, v) in floats) {
            val u = uniforms[name] ?: continue
            // 玻璃配方大多逐帧不变。调用方会原地改写数组，只保留已上传值的副本。
            if (cacheFloats) {
                val previous = u.previous
                if (previous != null && previous.contentEquals(v)) continue
                u.previous = if (previous != null && previous.size == v.size) v.copyInto(previous) else v.copyOf()
            } else {
                u.previous = null
            }
            when (u.type) {
                Gl.GL_FLOAT -> Gl.glUniform1fv(u.location, minOf(u.count, v.size), v, 0)
                Gl.GL_FLOAT_VEC2 -> Gl.glUniform2fv(u.location, minOf(u.count, v.size / 2), v, 0)
                Gl.GL_FLOAT_VEC3 -> Gl.glUniform3fv(u.location, minOf(u.count, v.size / 3), v, 0)
                Gl.GL_FLOAT_VEC4 -> Gl.glUniform4fv(u.location, minOf(u.count, v.size / 4), v, 0)
                else -> error("Unexpected GLSL uniform $name: ${u.type}")
            }
        }
    }
}
