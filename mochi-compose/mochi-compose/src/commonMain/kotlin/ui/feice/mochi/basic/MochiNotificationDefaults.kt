// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiTheme

/** 正在显示的一条应用内通知。用 [MochiNotificationState.show] 创建，不需要自己构造。 */
@Immutable
public class MochiNotificationData internal constructor(
    /** 标题。 */
    public val title: String,
    /** 标题下方的副标题。 */
    public val subtitle: String?,
    /** 正文。 */
    public val message: String?,
    /** 右上角的时间文字，由调用方格式化。 */
    public val time: String?,
    /** 左侧图标，通常是应用图标或头像。 */
    public val icon: (@Composable () -> Unit)?,
    /** 多久后自动收起，单位为毫秒。 */
    public val durationMillis: Long,
    /** 点击通知时执行的操作。 */
    public val onClick: (() -> Unit)?,
    internal val id: Long,
)

/** 顶部横幅通知状态控制器，通过 [show] 触发，由 [MochiNotificationHost] 渲染。 */
@Stable
public class MochiNotificationState internal constructor() {
    internal var current: MochiNotificationData? by mutableStateOf(null)
    private var seq = 0L

    /** 当前是否有通知请求显示。 */
    public val isVisible: Boolean
        get() = current != null

    /**
     * 显示一条通知。已经有通知时会直接替换它。
     *
     * @param title 标题。
     * @param subtitle 标题下方的副标题。
     * @param message 正文，最多显示两行。
     * @param time 右上角的时间文字，由调用方格式化。
     * @param icon 左侧图标，通常是应用图标或头像。
     * @param durationMillis 多久后自动收起，单位为毫秒。按住时暂停计时。
     * @param onClick 点击通知时执行的操作，随后通知会收起。传 `null` 时点击只收起通知。
     */
    public fun show(
        title: String,
        subtitle: String? = null,
        message: String? = null,
        time: String? = null,
        icon: (@Composable () -> Unit)? = null,
        durationMillis: Long = 2800L,
        onClick: (() -> Unit)? = null,
    ) {
        current = MochiNotificationData(
            title = title,
            subtitle = subtitle,
            message = message,
            time = time,
            icon = icon,
            durationMillis = durationMillis,
            onClick = onClick,
            id = ++seq,
        )
    }

    /** 收起当前显示的横幅通知。 */
    public fun dismiss() {
        current = null
    }
}

/** 创建并记住应用内通知的状态，传给 [MochiNotificationHost]。 */
@Composable
public fun rememberMochiNotificationState(): MochiNotificationState = remember { MochiNotificationState() }

/**
 * 顶部横幅通知纯色模式配色；主题启用液态玻璃且使用默认配色时自动切换为玻璃前景令牌。
 *
 * @param container 纯色模式下的卡片背景色
 * @param title 主标题与副标题颜色
 * @param message 正文说明颜色
 * @param time 右上角时间戳颜色
 * @param glow 纯色模式下按压时的指尖高光颜色
 */
@Immutable
public data class MochiNotificationColors(val container: Color, val title: Color, val message: Color, val time: Color, val glow: Color)

/** 顶部横幅通知默认几何尺寸与配色。 */
public object MochiNotificationDefaults {
    /** 通知的最大宽度。 */
    public val MaxWidth: Dp = 400.dp

    /** 横幅距屏幕左右边缘留白 */
    public val HorizontalMargin: Dp = 12.dp

    /** 横幅稳态距状态栏下沿留白 */
    public val TopMargin: Dp = 8.dp

    /** 通知的圆角半径。 */
    public val CornerRadius: Dp = 24.dp

    /** 左侧应用图标标准边长 */
    public val IconSize: Dp = 38.dp

    /** 创建应用内通知的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        container: Color = MochiTheme.colorScheme.run { if (isDark) surfaceContainerHigh else surfaceContainerLowest },
        title: Color = MochiTheme.colorScheme.onSurface,
        message: Color = MochiTheme.colorScheme.onSurface.copy(alpha = 0.88f),
        time: Color = MochiTheme.colorScheme.onSurfaceVariant,
        glow: Color = MochiTheme.colorScheme.run { if (isDark) Color.White.copy(alpha = 0.18f) else onSurface.copy(alpha = 0.08f) },
    ): MochiNotificationColors = remember(container, title, message, time, glow) {
        MochiNotificationColors(
            container = container,
            title = title,
            message = message,
            time = time,
            glow = glow,
        )
    }
}
