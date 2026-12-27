// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Properties

internal val supportsWallpaperColors = false
internal val supportsLegacyLiquidGlass = false
internal val supportsForceGlsl = false

@Composable
internal fun rememberDemoSettings(name: String): DemoSettings = remember(name) { DemoSettings(name) }

internal class DemoSettings(
    name: String,
    private val directory: Path = System.getProperty("mochi.demo.settingsDir")?.let { Path.of(it) }
        ?: Path.of(System.getenv("LOCALAPPDATA") ?: System.getProperty("user.home"), "Mochi", "Demo"),
) {
    private val file = directory.resolve("$name.properties")
    private val values = Properties()

    init {
        if (Files.isRegularFile(file)) {
            try {
                Files.newInputStream(file).use { values.load(it) }
            } catch (e: IOException) {
                System.err.println("Cannot read $file: ${e.message}")
            } catch (e: IllegalArgumentException) {
                System.err.println("Invalid settings in $file: ${e.message}")
                values.clear()
            }
        }
    }

    fun contains(key: String): Boolean = values.containsKey(key)
    fun getString(key: String, default: String?): String? = values.getProperty(key) ?: default
    fun getBoolean(key: String, default: Boolean): Boolean = values.getProperty(key)?.toBooleanStrictOrNull() ?: default
    fun getInt(key: String, default: Int): Int = values.getProperty(key)?.toIntOrNull() ?: default
    fun getLong(key: String, default: Long): Long = values.getProperty(key)?.toLongOrNull() ?: default

    fun edit() = Editor()

    inner class Editor {
        fun putString(key: String, value: String) = apply { values.setProperty(key, value) }
        fun putBoolean(key: String, value: Boolean) = putString(key, value.toString())
        fun putInt(key: String, value: Int) = putString(key, value.toString())
        fun putLong(key: String, value: Long) = putString(key, value.toString())
        fun remove(key: String) = apply { values.remove(key) }

        fun apply() {
            try {
                Files.createDirectories(directory)
                val temp = Files.createTempFile(directory, "settings-", ".tmp")
                try {
                    Files.newOutputStream(temp).use { values.store(it, null) }
                    Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
                } finally {
                    Files.deleteIfExists(temp)
                }
            } catch (e: IOException) {
                System.err.println("Cannot save $file: ${e.message}")
            }
        }
    }
}
