// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:compositionlocal-allowlist") // LocalMochiIconDraw：图标出场进度，和 LocalMochiIconProvider 一样是主题级

package ui.feice.mochi.theme

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.font.FontWeight

/** Resolve stable semantic keys; null preserves the caller's original icon. */
public fun interface MochiIconProvider {
    /**
     * 按名称返回图标，没有时返回 `null`，组件会改用默认图标。
     *
     * @param key 图标名称。
     * @param filled 是否需要实心版本。
     */
    @Composable
    public fun resolve(key: String, filled: Boolean): ImageVector?
}

/** Current optional provider. mochi-compose itself ships no additional icon or font assets. */
public val LocalMochiIconProvider: androidx.compose.runtime.ProvidableCompositionLocal<MochiIconProvider?> =
    staticCompositionLocalOf { null }

/**
 * 把库里组件使用的图标换成应用自己的一套，不影响大小和点击。
 *
 * @param provider 图标来源。传 `null` 时使用默认图标。
 * @param content 使用这套图标的界面。
 */
@Composable
public fun ProvideMochiIcons(provider: MochiIconProvider?, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalMochiIconProvider provides provider, content = content)
}

/**
 * 显示主题提供的图标，主要用于制作组件。应用里直接用 `mochi-icons` 模块的 `MochiLucideIcon`。
 *
 * @param key 图标名称。
 * @param tint 图标颜色。
 * @param filled 是否使用实心版本。
 * @param contentDescription 读屏念出的名称。
 * @param fallback 主题没有这个图标时显示的内容。
 */
@Composable
public fun MochiIcon(
    key: String,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
    filled: Boolean = false,
    contentDescription: String? = null,
    fallback: @Composable (Modifier) -> Unit,
) {
    val vector = LocalMochiIconProvider.current?.resolve(key, filled)
    if (vector == null) {
        // No wrapper in the default path: existing Mochi measurement stays byte-for-byte equivalent.
        fallback(modifier)
    } else {
        Box(modifier, contentAlignment = Alignment.Center) {
            Image(
                painter = rememberVectorPainter(vector),
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize(),
                colorFilter = if (tint != Color.Unspecified) ColorFilter.tint(tint) else null,
            )
        }
    }
}

/** 图标线条的粗细，应与旁边文字的字重一致。列表行会自动设置。 */
public val LocalMochiSymbolWeight: androidx.compose.runtime.ProvidableCompositionLocal<FontWeight> =
    staticCompositionLocalOf { FontWeight.Normal }

/**
 * 图标的描绘进度（0 还没画 … 1 画完），在组合里读。带图标的对话框等在图标出现时提供它：
 * 图标库（mochi-icons 的 MochiLucideIcon / MochiIonicon）按它把描边一笔一笔画出来、最后填上实心部分，所有带图标的对话框是同一种出场。
 * null（默认）= 直接画完整的图标。自己画的图标也可以读它做同样的出场
 */
public val LocalMochiIconDraw: androidx.compose.runtime.ProvidableCompositionLocal<(() -> Float)?> =
    staticCompositionLocalOf { null }
