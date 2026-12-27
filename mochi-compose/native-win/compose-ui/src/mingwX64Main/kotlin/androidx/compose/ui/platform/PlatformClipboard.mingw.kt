// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package androidx.compose.ui.platform

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.text.AnnotatedString
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.UShortVar
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKStringFromUtf16
import kotlinx.cinterop.wcstr
import platform.posix.memcpy
import platform.windows.CF_UNICODETEXT
import platform.windows.CloseClipboard
import platform.windows.EmptyClipboard
import platform.windows.GMEM_MOVEABLE
import platform.windows.GetClipboardData
import platform.windows.GlobalAlloc
import platform.windows.GlobalFree
import platform.windows.GlobalLock
import platform.windows.GlobalUnlock
import platform.windows.IsClipboardFormatAvailable
import platform.windows.OpenClipboard
import platform.windows.SetClipboardData

object Win32NativeClipboard {
    fun hasText(): Boolean = IsClipboardFormatAvailable(CF_UNICODETEXT.toUInt()) != 0

    fun getText(): String? {
        if (OpenClipboard(null) == 0) return null
        return try {
            val handle = GetClipboardData(CF_UNICODETEXT.toUInt()) ?: return null
            val ptr = GlobalLock(handle) ?: return null
            try {
                val utf16Ptr: CPointer<UShortVar> = ptr.reinterpret()
                utf16Ptr.toKStringFromUtf16()
            } finally {
                GlobalUnlock(handle)
            }
        } finally {
            CloseClipboard()
        }
    }

    fun setText(text: String?) {
        if (OpenClipboard(null) == 0) return
        try {
            EmptyClipboard()
            if (text == null) return
            memScoped {
                val wide = text.wcstr
                val byteCount = wide.size.toULong()
                val hMem = GlobalAlloc(GMEM_MOVEABLE.toUInt(), byteCount) ?: return
                val dst = GlobalLock(hMem)
                if (dst == null) {
                    GlobalFree(hMem)
                    return
                }
                memcpy(dst, wide.ptr, byteCount)
                GlobalUnlock(hMem)
                if (SetClipboardData(CF_UNICODETEXT.toUInt(), hMem) == null) {
                    GlobalFree(hMem)
                }
            }
        } finally {
            CloseClipboard()
        }
    }
}

actual typealias NativeClipboard = Win32NativeClipboard

@Suppress("DEPRECATION")
private class Win32ClipboardManager : ClipboardManager {
    override fun getText(): AnnotatedString? = Win32NativeClipboard.getText()?.let(::AnnotatedString)

    override fun setText(annotatedString: AnnotatedString) {
        Win32NativeClipboard.setText(annotatedString.text)
    }

    override fun hasText(): Boolean = Win32NativeClipboard.hasText()

    override fun getClip(): ClipEntry? = Win32NativeClipboard.getText()?.let(ClipEntry::withPlainText)

    @Suppress("GetterSetterNames")
    override fun setClip(clipEntry: ClipEntry?) {
        Win32NativeClipboard.setText(clipEntry?.plainText)
    }
}

internal class Win32PlatformClipboard : Clipboard {
    override suspend fun getClipEntry(): ClipEntry? =
        Win32NativeClipboard.getText()?.takeIf { it.isNotEmpty() }?.let(ClipEntry::withPlainText)

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        Win32NativeClipboard.setText(clipEntry?.plainText)
    }

    override val nativeClipboard: NativeClipboard
        get() = Win32NativeClipboard
}

@Suppress("DEPRECATION")
internal actual fun createPlatformClipboardManager(): ClipboardManager = Win32ClipboardManager()

internal actual fun createPlatformClipboard(): Clipboard = Win32PlatformClipboard()

actual class ClipEntry internal constructor() {
    actual val clipMetadata: ClipMetadata
        get() = error("ClipMetadata is not available on Win32 native target")

    internal var plainText: String? = null

    @ExperimentalComposeUiApi
    fun getPlainText(): String? = plainText

    companion object {
        @ExperimentalComposeUiApi
        fun withPlainText(text: String): ClipEntry = ClipEntry().apply {
            plainText = text
        }
    }
}
