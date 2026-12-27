// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
)

package ui.feice.mochi.nativewin

import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.text.input.CommitTextCommand
import androidx.compose.ui.text.input.SetComposingTextCommand
import kotlin.math.roundToInt
import kotlinx.cinterop.UShortVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.windows.CANDIDATEFORM
import platform.windows.COMPOSITIONFORM
import platform.windows.HIMC
import platform.windows.HWND
import platform.windows.ImmAssociateContextEx
import platform.windows.ImmGetCompositionStringW
import platform.windows.ImmGetContext
import platform.windows.ImmReleaseContext
import platform.windows.ImmSetCandidateWindow
import platform.windows.ImmSetCompositionWindow
import platform.windows.LPARAM

private const val IACE_DEFAULT = 0x10u
private const val GCS_COMPSTR = 0x8
private const val GCS_RESULTSTR = 0x800
private const val CFS_POINT = 0x2u
private const val CFS_EXCLUDE = 0x80u

/**
 * 输入框与 Windows 输入法（IMM32）之间的桥。
 *
 * - 没有输入框获得焦点时把窗口与输入法断开，快捷键不会被输入法截走；
 * - 组字内容画在输入框里，系统只负责候选框，位置跟随光标；
 * - 普通字符走 `WM_CHAR`，死键、表情面板与屏幕键盘因此都能输入。
 */
internal class Win32TextInput(private val hwnd: () -> HWND?) {
    private var session: PlatformTextInputMethodRequest? = null
    private var composing = false
    private var highSurrogate = 0.toChar()

    val isActive: Boolean get() = session != null

    suspend fun run(request: PlatformTextInputMethodRequest): Nothing = suspendCancellableCoroutine { continuation ->
        session = request
        composing = false
        setImeEnabled(true)
        continuation.invokeOnCancellation {
            // 焦点直接换到另一个输入框时，新会话可能已经接手。
            if (session === request) {
                session = null
                composing = false
                setImeEnabled(false)
            }
        }
    }

    fun setImeEnabled(enabled: Boolean) {
        hwnd()?.let { ImmAssociateContextEx(it, null, if (enabled) IACE_DEFAULT else 0u) }
    }

    /** 处理一个 `WM_CHAR` 的 UTF-16 单元；控制字符由按键事件负责。 */
    fun onChar(unit: Char) {
        val request = session ?: return
        if (unit.isHighSurrogate()) {
            highSurrogate = unit
            return
        }
        val text = if (unit.isLowSurrogate()) "$highSurrogate$unit" else unit.toString()
        if (unit.code < 0x20 || unit.code in 0x7F..0x9F) return
        request.onEditCommand(listOf(CommitTextCommand(text, 1)))
    }

    fun onStartComposition() = withImeContext { moveCandidateWindow(it) }

    fun onComposition(lParam: LPARAM) = withImeContext { context ->
        val request = session ?: return@withImeContext
        val flags = lParam.toInt()
        if (flags and GCS_RESULTSTR != 0) {
            request.onEditCommand(listOf(CommitTextCommand(readString(context, GCS_RESULTSTR), 1)))
            composing = false
        }
        if (flags and GCS_COMPSTR != 0) {
            val text = readString(context, GCS_COMPSTR)
            if (text.isNotEmpty() || composing) request.onEditCommand(listOf(SetComposingTextCommand(text, 1)))
            composing = text.isNotEmpty()
        }
        moveCandidateWindow(context)
    }

    fun onEndComposition() {
        // 按 Esc 取消时只会收到结束消息，把残留的组字内容清掉。
        if (composing) session?.onEditCommand?.invoke(listOf(SetComposingTextCommand("", 1)))
        composing = false
    }

    private fun moveCandidateWindow(context: HIMC) {
        val caret = session?.focusedRectInRoot?.invoke() ?: return
        memScoped {
            val composition = alloc<COMPOSITIONFORM>().apply {
                dwStyle = CFS_POINT
                ptCurrentPos.x = caret.left.roundToInt()
                ptCurrentPos.y = caret.top.roundToInt()
            }
            ImmSetCompositionWindow(context, composition.ptr)
            val candidate = alloc<CANDIDATEFORM>().apply {
                dwIndex = 0u
                dwStyle = CFS_EXCLUDE
                ptCurrentPos.x = caret.left.roundToInt()
                ptCurrentPos.y = caret.bottom.roundToInt()
                rcArea.left = caret.left.roundToInt()
                rcArea.top = caret.top.roundToInt()
                rcArea.right = caret.right.roundToInt()
                rcArea.bottom = caret.bottom.roundToInt()
            }
            ImmSetCandidateWindow(context, candidate.ptr)
        }
    }

    private fun readString(context: HIMC, kind: Int): String = memScoped {
        val bytes = ImmGetCompositionStringW(context, kind.toUInt(), null, 0u)
        if (bytes <= 0) return ""
        val units = bytes / 2
        val buffer = allocArray<UShortVar>(units)
        ImmGetCompositionStringW(context, kind.toUInt(), buffer, bytes.toUInt())
        CharArray(units) { buffer[it].toInt().toChar() }.concatToString()
    }

    private inline fun withImeContext(block: (HIMC) -> Unit) {
        val window = hwnd() ?: return
        val context = ImmGetContext(window) ?: return
        try {
            block(context)
        } finally {
            ImmReleaseContext(window, context)
        }
    }
}
