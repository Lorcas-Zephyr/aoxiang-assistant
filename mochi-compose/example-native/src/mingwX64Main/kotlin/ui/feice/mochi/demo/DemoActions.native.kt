// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.Win32NativeClipboard
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Image
import platform.windows.SW_SHOWNORMAL
import platform.windows.ShellExecuteW
import ui.feice.mochi.basic.MochiBrowserState
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucide
import ui.feice.mochi.nativecompat.environmentVariable
import ui.feice.mochi.nativecompat.monotonicNanos
import ui.feice.mochi.nativecompat.use
import ui.feice.mochi.nativewin.writeNativeFile

internal fun elapsedMillis() = monotonicNanos() / 1_000_000L

@Composable
internal fun rememberDemoActions() = DemoActions

internal object DemoActions {
    val version = DemoVersionName

    @Composable
    fun avatar() = remember {
        val bytes = runBlocking { demoPhotoBytes(R.drawable.avatar_feice) }
        Image.makeFromEncoded(bytes).use { BitmapPainter(it.toComposeImageBitmap()) }
    }

    fun catalog() = MochiLucide.catalog()

    fun vector(name: String, style: MochiIconStyle, weight: FontWeight = FontWeight.Normal) = MochiLucide.vector(name, style, weight)

    fun copy(text: String): Boolean = runCatching { Win32NativeClipboard.setText(text) }.isSuccess

    fun share(url: String, title: String): Boolean = false

    fun openArticle(browser: MochiBrowserState, url: String, title: String, html: String): Boolean {
        // 链接指向演示用的虚构文章，只打开随应用提供的本地正文。
        val path = "${environmentVariable("TEMP") ?: return false}\\mochi-article.html"
        if (!writeNativeFile(path, html.encodeToByteArray())) return false
        return ShellExecuteW(null, "open", path, null, null, SW_SHOWNORMAL) != null
    }
}

internal const val SupportsWebPreview = false
