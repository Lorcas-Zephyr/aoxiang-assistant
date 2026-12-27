// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.text.font.FontWeight
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.jetbrains.skia.Image
import ui.feice.mochi.basic.MochiBrowserState
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.icons.MochiLucide

internal fun elapsedMillis() = System.nanoTime() / 1_000_000L

@Composable
internal fun rememberDemoActions() = DemoActions

internal object DemoActions {
    val version = javaClass.`package`.implementationVersion ?: System.getProperty("mochi.version", "?")

    @Composable
    fun avatar() = remember {
        val bytes = runBlocking { demoPhotoBytes(R.drawable.avatar_feice) }
        Image.makeFromEncoded(bytes).use { BitmapPainter(it.toComposeImageBitmap()) }
    }

    fun catalog() = MochiLucide.catalog()

    fun vector(name: String, style: MochiIconStyle, weight: FontWeight = FontWeight.Normal) = MochiLucide.vector(name, style, weight)

    fun copy(text: String): Boolean = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null)
    }.isSuccess

    fun share(url: String, title: String): Boolean = false

    fun openArticle(browser: MochiBrowserState, url: String, title: String, html: String): Boolean {
        // 链接指向演示用的虚构文章，只打开随应用提供的本地正文。
        return runCatching {
            val file = Files.createTempFile("mochi-", ".html").toFile()
            file.deleteOnExit()
            file.writeText(html)
            Desktop.getDesktop().browse(file.toURI())
        }.isSuccess
    }
}

internal const val SupportsWebPreview = false
