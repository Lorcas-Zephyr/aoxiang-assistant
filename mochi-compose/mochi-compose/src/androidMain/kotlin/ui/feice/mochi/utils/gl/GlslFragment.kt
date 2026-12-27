// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils.gl

private val lineComment = Regex("""//[^\r\n]*""")
private val childUniform = Regex("""\buniform\s+shader\s+(\w+)\s*;""")
private val skiaToken = Regex("""\b(?:half[234]?|float[234]|main)\b""")

/**
 * 只转换库内着色器用到的 SkSL 语法。颜色由宿主按 sRGB 传入，纹理第 0 行对应 Compose 顶边。
 * 用显式 LOD 读取离屏图层，玻璃各层在同一张图集内，由共享的 levelS 计算取样位置。
 */
internal fun glslFragment(source: String): String {
    val code = source.replace(lineComment, "").replace("layout(color)", "")
    val child = childUniform.findAll(code).map { it.groupValues[1] }.toList()
    require(child.size <= 1)
    val body = if (child.isEmpty()) {
        code
    } else {
        code.replace(childUniform, "").replace("${child.single()}.eval", "mochiSample")
    }
    return buildString(body.length + 512) {
        appendLine("#version 300 es")
        appendLine("precision highp float;")
        appendLine("precision highp int;")
        appendLine("uniform vec2 mochiOrigin;")
        appendLine("uniform float mochiWindowHeight;")
        appendLine("out vec4 mochiResult;")
        if (child.isNotEmpty()) {
            appendLine("uniform highp sampler2D mochiInput;")
            appendLine("uniform vec2 mochiSize;")
            appendLine("vec4 mochiSample(vec2 p) { return textureLod(mochiInput, p / mochiSize, 0.0); }")
        }
        appendLine(
            body.replace(skiaToken) {
                when (it.value) {
                    "main" -> "mochiMain"
                    "half" -> "float"
                    else -> "vec${it.value.last()}"
                }
            },
        )
        // EGL 窗口的第 0 行在底部，离屏纹理的第 0 行在顶部。
        appendLine("void main() {")
        appendLine("    vec2 p = gl_FragCoord.xy;")
        appendLine("    if (mochiWindowHeight > 0.0) p.y = mochiWindowHeight - p.y;")
        appendLine("    mochiResult = mochiMain(p + mochiOrigin);")
        appendLine("}")
    }
}
