// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ui.feice.mochi.nativewin

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.toKStringFromUtf16
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.wcstr
import platform.posix.SEEK_END
import platform.posix.SEEK_SET
import platform.posix._wfopen
import platform.posix.fclose
import platform.posix.fread
import platform.posix.fseek
import platform.posix.ftell
import platform.posix.fwrite
import platform.windows.GetModuleFileNameW
import platform.windows.WCHARVar

private const val MaxPathChars = 1024

/** 可执行文件所在目录。 */
public val nativeAppDirectory: String by lazy {
    memScoped {
        val buffer = allocArray<WCHARVar>(MaxPathChars)
        GetModuleFileNameW(null, buffer, MaxPathChars.toUInt())
        buffer.toKStringFromUtf16().substringBeforeLast('\\')
    }
}

/** 读取随程序放在 `resources` 目录里的文件。 */
public fun nativeResourceBytes(path: String): ByteArray =
    checkNotNull(readNativeFile("$nativeAppDirectory\\resources\\${path.replace('/', '\\')}")) { "Missing resource: $path" }

/** 整个读入；文件不存在时返回 null。 */
public fun readNativeFile(path: String): ByteArray? {
    val file = _wfopen(path.wcstr, "rb".wcstr) ?: return null
    try {
        fseek(file, 0, SEEK_END)
        val bytes = ByteArray(ftell(file))
        fseek(file, 0, SEEK_SET)
        if (bytes.isEmpty()) return bytes
        val count = bytes.usePinned { fread(it.addressOf(0), 1u, bytes.size.convert(), file) }
        return if (count.toInt() == bytes.size) bytes else null
    } finally {
        fclose(file)
    }
}

public fun writeNativeFile(path: String, bytes: ByteArray): Boolean {
    val file = _wfopen(path.wcstr, "wb".wcstr) ?: return false
    val written = if (bytes.isEmpty()) 0 else bytes.usePinned { fwrite(it.addressOf(0), 1u, bytes.size.convert(), file) }.toInt()
    return fclose(file) == 0 && written == bytes.size
}
