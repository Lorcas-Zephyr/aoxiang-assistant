// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.resources

import ui.feice.mochi.nativewin.nativeResourceBytes

/** 与 Compose 资源插件生成的入口同形，从程序旁的 `resources` 目录读取同一批文件。 */
internal object Res {
    suspend fun readBytes(path: String): ByteArray = nativeResourceBytes(path)
}
