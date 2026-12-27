// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.windows.CreateDirectoryW
import ui.feice.mochi.nativecompat.environmentVariable
import ui.feice.mochi.nativewin.nativeAppDirectory
import ui.feice.mochi.nativewin.readNativeFile
import ui.feice.mochi.nativewin.writeNativeFile

internal val supportsWallpaperColors = false
internal val supportsLegacyLiquidGlass = false
internal val supportsForceGlsl = false

@Composable
internal fun rememberDemoSettings(name: String): DemoSettings = remember(name) { DemoSettings(name) }

/** 每行一项 `键=值`，存在 `%LOCALAPPDATA%\\Mochi\\Native`，与 JVM 版分开。 */
internal class DemoSettings(name: String) {
    private val directory = environmentVariable("MOCHI_DEMO_SETTINGS_DIR")
        ?: ((environmentVariable("LOCALAPPDATA") ?: nativeAppDirectory) + "\\Mochi\\Native")
    private val file = "$directory\\$name.properties"
    private val values = HashMap<String, String>()

    init {
        readNativeFile(file)?.decodeToString()?.lineSequence()?.forEach { line ->
            val split = line.indexOf('=')
            if (split > 0) values[line.substring(0, split)] = line.substring(split + 1).replace("\\n", "\n")
        }
    }

    fun contains(key: String): Boolean = key in values
    fun getString(key: String, default: String?): String? = values[key] ?: default
    fun getBoolean(key: String, default: Boolean): Boolean = values[key]?.toBooleanStrictOrNull() ?: default
    fun getInt(key: String, default: Int): Int = values[key]?.toIntOrNull() ?: default
    fun getLong(key: String, default: Long): Long = values[key]?.toLongOrNull() ?: default

    fun edit() = Editor()

    inner class Editor {
        fun putString(key: String, value: String) = apply { values[key] = value }
        fun putBoolean(key: String, value: Boolean) = putString(key, value.toString())
        fun putInt(key: String, value: Int) = putString(key, value.toString())
        fun putLong(key: String, value: Long) = putString(key, value.toString())
        fun remove(key: String) = apply { values.remove(key) }

        fun apply() {
            // 逐级建目录，已存在时系统返回失败，可以忽略。
            directory.indices.filter { directory[it] == '\\' && it > 2 }.forEach { CreateDirectoryW(directory.substring(0, it), null) }
            CreateDirectoryW(directory, null)
            val text = values.entries.sortedBy { it.key }.joinToString("\n") { "${it.key}=${it.value.replace("\n", "\\n")}" }
            writeNativeFile(file, text.encodeToByteArray())
        }
    }
}
