// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.icons

import android.content.Context
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight

/** 兼容 Ionicons 名称的图标入口，新代码使用 [MochiLucide]。 */
public actual object MochiIonicons {
    /** 内置图标数据的版本。 */
    public actual const val Version: String = LucideVersion

    /** 全部图标，按名字排序（会读资源，第一次调用放到后台线程） */
    public fun catalog(context: Context): List<MochiIconInfo> = IconStore.index(context.iconAssets())

    /** 有没有叫这个名字的图标（支持 Lucide 名、旧 Ionicons 基础名及 `-outline` / `-sharp` 全名） */
    public fun exists(context: Context, name: String): Boolean = IconStore.exists(context.iconAssets(), name, legacy = true)

    /**
     * 按名称取得图标，不存在时返回 `null`。在界面里直接用 [MochiIonicon] 更方便。
     *
     * @param context 用来读取图标文件。
     * @param name 图标名称，例如 `"heart"`。
     * @param style 描边、实心还是直角。
     * @param weight 线条粗细，通常与旁边文字的字重相同。
     * @param optical 是否调整大小和位置，让不同图标看起来一样大。跟在文字后的箭头、对勾等小符号传 `false`。
     */
    public fun vector(
        context: Context,
        name: String,
        style: MochiIconStyle = MochiIconStyle.Outline,
        weight: FontWeight = FontWeight.Normal,
        optical: Boolean = true,
    ): ImageVector? = IconStore.vector(context.iconAssets(), name, style, weight.weight, optical, legacy = true)

    /** 按名字、英文标签和中文关键词搜索。 */
    public actual fun search(catalog: List<MochiIconInfo>, query: String): List<MochiIconInfo> = searchIcons(catalog, query)

    /** 在后台预热矢量表与搜索索引。 */
    public suspend fun preload(context: Context) {
        preloadIcons(context.iconAssets())
    }
}
