// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.platform

import kotlinx.browser.window
import kotlinx.coroutines.async
import kotlinx.coroutines.await
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.khronos.webgl.ArrayBuffer
import org.khronos.webgl.Int8Array
import org.khronos.webgl.toByteArray
import org.w3c.fetch.Response

/** 网页里存放 Mochi 图标与字体的文件夹。 */
public const val MochiResourceFolder: String = "mochi-resources"

private val loaded = HashMap<String, ByteArray>()

/**
 * 下载 [MochiResourceFolder] 里的文件并留在内存里。图标和字体在绘制时立即要用，显示界面前先调用一次。
 *
 * @param paths 相对 [MochiResourceFolder] 的路径。
 */
public suspend fun preloadWebResources(paths: List<String>): Unit = coroutineScope {
    paths.map { path -> async { loadWebResource(path) } }.awaitAll()
}

/** 读取一个文件，没有下载过时先下载。找不到时抛出异常。 */
public suspend fun loadWebResource(path: String): ByteArray = loaded[path] ?: run {
    val response = window.fetch("$MochiResourceFolder/$path").await<Response>()
    check(response.ok) { "Missing resource: $path" }
    Int8Array(response.arrayBuffer().await<ArrayBuffer>()).toByteArray().also { loaded[path] = it }
}

/** 读取已经下载好的文件。 */
public fun readBundledResource(path: String): ByteArray =
    checkNotNull(loaded[path]) { "Resource is not loaded yet: $path. Call preloadWebResources first." }
