// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * 桌面端不支持网页预览，不显示任何内容，也不会访问网络。参数与 Android 版相同，方便共用代码。
 *
 * @param url 网址。
 * @param title 标题。
 * @param html 要显示的 HTML。
 * @param baseUrl 解析 HTML 里相对地址时使用的网址。
 * @param width 卡片宽度。
 * @param viewportHeight 网页部分的高度。
 * @param leadingIcon 标题前的图标。
 */
@Composable
public fun MochiWebPreviewCard(
    url: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    html: String? = null,
    baseUrl: String? = null,
    width: Dp = MochiWebPreviewDefaults.Width,
    viewportHeight: Dp = MochiWebPreviewDefaults.ViewportHeight,
    colors: MochiWebPreviewColors = MochiWebPreviewDefaults.colors(),
    leadingIcon: (@Composable () -> Unit)? = null,
): Unit = Unit

/** 桌面端不支持内置浏览器，保留它是为了与 Android 共用代码。 */
public class MochiBrowserState(public val sheetState: MochiSheetState, initialUrl: String? = null) {
    /** 桌面端没有浏览器面板，始终返回 false。 */
    public val isVisible: Boolean get() = false

    /** 桌面端忽略 [url]，不会调用外部浏览器。 */
    public fun open(url: String): Unit = Unit

    /** 桌面端调用此方法不会改变面板状态。 */
    public fun dismiss(): Unit = Unit
}

/**
 * 创建浏览器状态。桌面端不支持内置浏览器，不会加载网页。
 *
 * @param initialUrl 初始网址。
 * @param detents 面板可以停留的高度。
 * @param initialDetent 打开时的高度。
 */
@Composable
public fun rememberMochiBrowserState(
    initialUrl: String? = null,
    detents: ImmutableList<MochiSheetDetent> = persistentListOf(MochiSheetDetent.Large),
    initialDetent: MochiSheetDetent = detents.firstOrNull() ?: MochiSheetDetent.Large,
): MochiBrowserState = remember { MochiBrowserState(MochiSheetState(detents, initialDetent), initialUrl) }

/**
 * 桌面端不支持内置浏览器，不显示任何内容。打开网页可以使用系统浏览器。
 *
 * @param state 浏览器状态。
 * @param onDismiss 面板关闭后调用。
 */
@Composable
public fun MochiBrowserSheet(state: MochiBrowserState, modifier: Modifier = Modifier, onDismiss: () -> Unit = {}): Unit = Unit

/**
 * 桌面端不支持内置浏览器，链接仍按系统默认方式打开。
 *
 * @param state 浏览器状态。
 * @param content 界面内容。
 */
@Composable
public fun ProvideMochiBrowserUriHandler(state: MochiBrowserState, content: @Composable () -> Unit) {
    content()
}
