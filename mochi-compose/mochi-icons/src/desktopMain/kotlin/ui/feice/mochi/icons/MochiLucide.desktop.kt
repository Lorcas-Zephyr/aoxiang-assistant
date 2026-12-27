// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import ui.feice.mochi.theme.MochiIconProvider

/** 内置 Lucide 矢量图标集。 */
public actual object MochiLucide {
    /** 内置图标数据的版本。 */
    public actual const val Version: String = LucideVersion

    /** 可安装到 Mochi 主题的图标提供者。 */
    public actual val Provider: MochiIconProvider = lucideProvider

    /** 全部主图标，按名字排序（首次调用会读取资源，建议放到后台线程） */
    public fun catalog(): List<MochiIconInfo> = IconStore.index(DesktopIconAssets)

    /** 是否有这个名称的图标，别名也算。 */
    public fun exists(name: String): Boolean = IconStore.exists(DesktopIconAssets, name, legacy = false)

    /** 把别名转换成图标的正式名称。没有对应图标时返回 `null`。 */
    public fun resolveName(name: String): String? = IconStore.resolveName(DesktopIconAssets, name, legacy = false)

    /**
     * 按名称取得图标，不存在时返回 `null`。在界面里直接用 [MochiLucideIcon] 更方便。
     *
     * @param name 图标名称，例如 `"heart"`。
     * @param style 描边、实心还是直角。
     * @param weight 线条粗细，通常与旁边文字的字重相同。
     * @param optical 是否调整大小和位置，让不同图标看起来一样大。跟在文字后的箭头、对勾等小符号传 `false`。
     */
    public fun vector(
        name: String,
        style: MochiIconStyle = MochiIconStyle.Outline,
        weight: FontWeight = FontWeight.Normal,
        optical: Boolean = true,
    ): ImageVector? = IconStore.vector(DesktopIconAssets, name, style, weight.weight, optical, legacy = false)

    /** 按名字、英文标签和中文关键词搜索。 */
    public actual fun search(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo> = searchIcons(catalog, query)

    /** 在后台预热矢量表与搜索索引。 */
    public suspend fun preload() {
        preloadIcons(DesktopIconAssets)
    }
}
