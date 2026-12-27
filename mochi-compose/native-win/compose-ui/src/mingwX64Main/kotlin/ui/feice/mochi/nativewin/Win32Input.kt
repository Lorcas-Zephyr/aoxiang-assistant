// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:OptIn(
    kotlinx.cinterop.ExperimentalForeignApi::class,
    androidx.compose.ui.InternalComposeUiApi::class,
)

package ui.feice.mochi.nativewin

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.UShortVar
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import platform.windows.GetKeyState
import platform.windows.GetKeyboardState
import platform.windows.LPARAM
import platform.windows.MapVirtualKeyW
import platform.windows.ToUnicode
import platform.windows.WPARAM

private const val VK_SHIFT = 0x10
private const val VK_CONTROL = 0x11
private const val VK_MENU = 0x12
private const val VK_RETURN = 0x0D
private const val VK_CAPITAL = 0x14
private const val VK_NUMLOCK = 0x90
private const val VK_SCROLL = 0x91
private const val VK_LWIN = 0x5B
private const val VK_RWIN = 0x5C
private const val VK_LCONTROL = 0xA2
private const val VK_RCONTROL = 0xA3
private const val VK_LMENU = 0xA4
private const val VK_RMENU = 0xA5
private const val MAPVK_VSC_TO_VK_EX = 3u

private const val MK_LBUTTON = 0x0001
private const val MK_RBUTTON = 0x0002
private const val MK_MBUTTON = 0x0010
private const val MK_XBUTTON1 = 0x0020
private const val MK_XBUTTON2 = 0x0040

private fun isDown(vk: Int): Boolean = (GetKeyState(vk).toInt() and 0x8000) != 0

private fun isToggled(vk: Int): Boolean = (GetKeyState(vk).toInt() and 0x0001) != 0

/** 当前修饰键状态；AltGr 在 Windows 上表现为 RAlt + LCtrl。 */
internal fun currentKeyboardModifiers(): PointerKeyboardModifiers {
    val altGr = isDown(VK_RMENU) && isDown(VK_LCONTROL)
    return PointerKeyboardModifiers(
        isCtrlPressed = isDown(VK_CONTROL) && !altGr,
        isMetaPressed = isDown(VK_LWIN) || isDown(VK_RWIN),
        isAltPressed = isDown(VK_MENU) && !altGr,
        isShiftPressed = isDown(VK_SHIFT),
        isAltGraphPressed = altGr,
        isCapsLockOn = isToggled(VK_CAPITAL),
        isScrollLockOn = isToggled(VK_SCROLL),
        isNumLockOn = isToggled(VK_NUMLOCK),
    )
}

/** 从鼠标消息的 `wParam`（MK_* 位）还原全部按键状态。 */
internal fun pointerButtonsFromWParam(wParam: WPARAM): PointerButtons {
    val flags = wParam.toInt()
    return PointerButtons(
        isPrimaryPressed = (flags and MK_LBUTTON) != 0,
        isSecondaryPressed = (flags and MK_RBUTTON) != 0,
        isTertiaryPressed = (flags and MK_MBUTTON) != 0,
        isBackPressed = (flags and MK_XBUTTON1) != 0,
        isForwardPressed = (flags and MK_XBUTTON2) != 0,
    )
}

internal fun anyButtonDown(wParam: WPARAM): Boolean =
    (wParam.toInt() and (MK_LBUTTON or MK_RBUTTON or MK_MBUTTON or MK_XBUTTON1 or MK_XBUTTON2)) != 0

/**
 * 把 `WM_KEYDOWN/WM_KEYUP/WM_SYS*` 翻译成 Compose [KeyEvent]。
 *
 * - 通用 VK_SHIFT/VK_CONTROL/VK_MENU 按扫描码与扩展位拆成左右键，和 [Key.ShiftLeft] 等对齐；
 * - 扩展位上的回车映射为小键盘回车；
 * - `utf16CodePoint` 用 `ToUnicode`（flag 0x4 不改动死键状态）求出，供快捷键与可打印字符判断。
 */
internal fun translateKeyMessage(wParam: WPARAM, lParam: LPARAM, down: Boolean, typedByChar: Boolean = false): KeyEvent {
    val vk = wParam.toInt() and 0xFF
    val scanCode = ((lParam.toLong() ushr 16) and 0xFF).toUInt()
    val extended = ((lParam.toLong() ushr 24) and 0x1L) != 0L
    val code: Long = when (vk) {
        VK_SHIFT -> MapVirtualKeyW(scanCode, MAPVK_VSC_TO_VK_EX).toLong().takeIf { it != 0L } ?: 0xA0L
        VK_CONTROL -> if (extended) VK_RCONTROL.toLong() else VK_LCONTROL.toLong()
        VK_MENU -> if (extended) VK_RMENU.toLong() else VK_LMENU.toLong()
        VK_RETURN -> if (extended) 0x1000DL else VK_RETURN.toLong()
        else -> vk.toLong()
    }
    val mods = currentKeyboardModifiers()
    val unicode = if (down) unicodeForKey(vk.toUInt(), scanCode) else 0
    // 输入框有焦点时字符由 WM_CHAR 提交，这里不再带字符，否则会输入两次。
    val codePoint = if (typedByChar && unicode >= 0x20) 0 else unicode
    return KeyEvent(
        key = Key(code),
        type = if (down) KeyEventType.KeyDown else KeyEventType.KeyUp,
        codePoint = codePoint,
        isCtrlPressed = mods.isCtrlPressed,
        isMetaPressed = mods.isMetaPressed,
        isAltPressed = mods.isAltPressed,
        isShiftPressed = mods.isShiftPressed,
    )
}

private fun unicodeForKey(vk: UInt, scanCode: UInt): Int = memScoped {
    val state = allocArray<UByteVar>(256)
    if (GetKeyboardState(state) == 0) return 0
    val buffer = allocArray<UShortVar>(4)
    val written = ToUnicode(vk, scanCode, state, buffer, 4, 0x4u)
    if (written == 1) {
        val c = buffer[0].toInt()
        if (c >= 0x20 && c != 0x7F) c else 0
    } else {
        0
    }
}
