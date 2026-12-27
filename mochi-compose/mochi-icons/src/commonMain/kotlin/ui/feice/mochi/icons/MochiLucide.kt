// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalMochiIconProvider
import ui.feice.mochi.theme.MochiIconProvider

/**
 * 内置的 [Lucide](https://lucide.dev) 图标集，共 2,170 个图标，使用 ISC 许可。
 * 在界面里显示图标用 [MochiLucideIcon]，这里用来查找图标和读取目录。
 */
public expect object MochiLucide {
    /** 内置图标数据的版本。 */
    public val Version: String

    /** 可直接传给 [ui.feice.mochi.theme.ProvideMochiIcons] 的内置图标提供者。 */
    public val Provider: MochiIconProvider

    /** 按名字、英文标签、中文关键词搜索（排序规则同 [MochiIonicons.search]）。 */
    public fun search(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo>
}

internal const val LucideVersion = "1.86.0"

// 提供者直接访问内置资源，避免主题安装自身时递归解析。
internal val lucideProvider: MochiIconProvider = MochiIconProvider { key, filled ->
    val style = if (filled) MochiIconStyle.Filled else MochiIconStyle.Outline
    rememberBuiltInIcon(key, style, optical = false, legacy = false)
}

/** [MochiLucideIcon] 的默认值 */
public object MochiLucideDefaults {
    /** 图标的默认边长，适合与正文放在一起。 */
    public val Size: Dp = 22.dp
}

/**
 * 按名称取得图标，线条粗细跟随旁边的文字。主题提供了同名图标时，优先使用主题的图标。
 * 只需要显示图标时用 [MochiLucideIcon]。
 *
 * @param name 图标名称，例如 `"heart"`。
 * @param style 描边、实心还是直角。
 * @param optical 是否调整大小和位置，让不同图标看起来一样大。
 */
@Composable
public fun rememberMochiLucideIcon(
    name: String,
    style: MochiIconStyle = LocalMochiIconStyle.current,
    optical: Boolean = true,
): ImageVector? {
    val provider = LocalMochiIconProvider.current
    if (provider != null && provider !== MochiLucide.Provider) {
        provider.resolve(name, style == MochiIconStyle.Filled)?.let { return it }
    }
    return rememberBuiltInIcon(name, style, optical, legacy = false)
}

/**
 * 按名称显示图标，应用里的图标都推荐使用它。可用的名称见 [lucide.dev](https://lucide.dev/icons)。
 *
 * ```kotlin
 * MochiIconButton(onClick = ::share) { MochiLucideIcon("share", contentDescription = "分享") }
 * ```
 *
 * @param name 图标名称，例如 `"heart"`。名称不存在时不显示。
 * @param style 描边、实心还是直角。
 * @param tint 图标颜色。
 * @param size 图标边长。
 * @param contentDescription 读屏念出的名称。旁边已经有文字时传 `null`。
 * @param optical 是否调整大小和位置，让不同图标看起来一样大。跟在文字后的箭头、对勾等小符号传 `false`。
 */
@Composable
public fun MochiLucideIcon(
    name: String,
    modifier: Modifier = Modifier,
    style: MochiIconStyle = LocalMochiIconStyle.current,
    tint: Color = LocalContentColor.current,
    size: Dp = MochiLucideDefaults.Size,
    contentDescription: String? = null,
    optical: Boolean = true,
) {
    val vector = rememberMochiLucideIcon(name, style, optical)
    if (vector == null) {
        check(!isIconDebuggable()) { "没有叫 \"$name\" 的图标，名字见 MochiLucide.catalog()" }
        return
    }
    RenderMochiVectorIcon(vector, tint, size, contentDescription, modifier)
}
