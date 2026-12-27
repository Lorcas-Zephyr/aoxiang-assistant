// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nativewin

import androidx.compose.ui.unit.IntOffset

/**
 * 原生窗口的外观与行为选项。默认值就是普通的带边框应用窗口，旧代码不传这个参数时行为不变。
 *
 * 桌宠、浮动菜单、提示气泡这类窗口通常这样开：
 * ```
 * Win32WindowOptions(frameless = true, transparent = true, topmost = true, toolWindow = true)
 * ```
 *
 * @param frameless 不要系统边框和标题栏（`WS_POPUP`），也不能拖边缩放。
 * @param transparent 逐像素透明：内容背后不铺底色，透明处露出桌面，完全透明的像素鼠标会点穿。
 *   透明窗口固定用 CPU 光栅绘制，适合菜单、气泡这类小窗口。需要同时开 [frameless]。
 * @param topmost 总在其他普通窗口之上。
 * @param toolWindow 不在任务栏和 Alt+Tab 里出现。
 * @param noActivate 点击时不抢焦点，前台应用保持激活。
 * @param initiallyVisible 创建后是否立即显示；为 false 时用 [Win32ComposeWindow.show] 再显示。
 * @param hideOnClose 收到关闭请求（标题栏关闭、Alt+F4、[Win32WindowScope.requestClose]）时只隐藏不销毁。
 * @param quitOnDestroy 窗口销毁时结束整个消息循环。多窗口应用里辅助窗口应设为 false。
 * @param initialPositionPx 窗口左上角的屏幕像素坐标；为 null 时居中到所在显示器工作区。
 */
class Win32WindowOptions(
    val frameless: Boolean = false,
    val transparent: Boolean = false,
    val topmost: Boolean = false,
    val toolWindow: Boolean = false,
    val noActivate: Boolean = false,
    val initiallyVisible: Boolean = true,
    val hideOnClose: Boolean = false,
    val quitOnDestroy: Boolean = true,
    val initialPositionPx: IntOffset? = null,
)
