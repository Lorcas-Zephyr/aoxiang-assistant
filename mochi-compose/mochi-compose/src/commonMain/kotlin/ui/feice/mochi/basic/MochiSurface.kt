// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import ui.feice.mochi.effect.glow.mochiPressIndication
import ui.feice.mochi.shape.LocalMochiPreviewOnly
import ui.feice.mochi.shape.mochiFocusRing
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiDefaults

/**
 * 带底色和形状的基础容器，用来搭建库里没有的卡片或色块。
 * 排列设置项时用 `MochiListSection`，它已经处理好行高和分隔线。
 *
 * 内容会按 [shape] 裁切，文字默认使用 [contentColor]。需要内边距时加在 [content] 里。
 *
 * @param shape 容器形状。
 * @param color 底色。
 * @param contentColor 内容的默认颜色。
 * @param onClick 点击整块区域时调用。传 `null` 时不可点击，不影响里面的控件。
 */
@Composable
public fun MochiSurface(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MochiSurfaceDefaults.shape(),
    color: Color = MochiSurfaceDefaults.color(),
    contentColor: Color = MochiSurfaceDefaults.contentColor(color),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val surface = modifier
        .then(if (onClick != null && !enabled) Modifier.alpha(MochiDefaults.DisabledAlpha) else Modifier)
        .clip(shape)
        .background(color)
    val previewOnly = LocalMochiPreviewOnly.current
    val target = if (onClick == null) {
        surface
    } else {
        surface
            .mochiFocusRing(shape)
            .clickable(
                interactionSource = null,
                indication = mochiPressIndication(),
                enabled = enabled && !previewOnly,
                role = Role.Button,
                onClick = onClick,
            )
            .sizeIn(minWidth = MochiSurfaceDefaults.MinSize, minHeight = MochiSurfaceDefaults.MinSize)
    }
    CompositionLocalProvider(LocalContentColor provides contentColor) {
        Box(target, content = content)
    }
}

/**
 * 横向分隔线，默认占满宽度。列表卡片已经自带分隔线，不需要再加。
 *
 * @param thickness 粗细。[Dp.Hairline] 表示一个像素。
 * @param color 颜色。
 */
@Composable
public fun MochiHorizontalDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = MochiDividerDefaults.Thickness,
    color: Color = MochiDividerDefaults.color(),
) {
    Spacer(modifier.fillMaxWidth().height(dividerSize(thickness)).background(color))
}

/**
 * 竖向分隔线。所在的行需要有确定的高度，例如给 `Row` 加 `Modifier.height(IntrinsicSize.Min)`。
 *
 * @param thickness 粗细。[Dp.Hairline] 表示一个像素。
 * @param color 颜色。
 */
@Composable
public fun MochiVerticalDivider(
    modifier: Modifier = Modifier,
    thickness: Dp = MochiDividerDefaults.Thickness,
    color: Color = MochiDividerDefaults.color(),
) {
    Spacer(modifier.fillMaxHeight().width(dividerSize(thickness)).background(color))
}

@Composable
private fun dividerSize(thickness: Dp): Dp {
    val pixel = with(LocalDensity.current) { 1.toDp() }
    return if (thickness.value.isFinite()) thickness.coerceAtLeast(pixel) else pixel
}
