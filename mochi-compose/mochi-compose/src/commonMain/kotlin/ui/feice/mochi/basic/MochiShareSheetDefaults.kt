// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.mask.mochiScrollFadeMask
import ui.feice.mochi.effect.overscroll.mochiContainedScroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.list.MochiListColors
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 分享面板顶部显示的内容信息。 */
@Immutable
public class MochiSharePreview(
    /** 内容名称，只显示一行。 */
    public val title: String,
    /** 补充信息，例如文件大小或网址。 */
    public val subtitle: String? = null,
    /** 选项按钮的文字。传 `null` 时不显示按钮。 */
    public val optionsLabel: String? = null,
    /** 点击选项按钮时执行的操作。 */
    public val onOptionsClick: (() -> Unit)? = null,
    /** 左侧的缩略图。传 `null` 时不留位置。 */
    public val thumbnail: (@Composable () -> Unit)? = null,
)

/** [MochiShareSheet] 第一排的一个联系人。 */
@Immutable
public class MochiShareContact(
    /** 联系人的标识，不能重复。 */
    public val id: String,
    /** 联系人名称。 */
    public val name: String,
    /** 名称下方的文字，例如通过哪个应用联系。 */
    public val channelLabel: String? = null,
    /** 联系人头像。 */
    public val avatar: @Composable () -> Unit,
    /** 头像右下角的小图标，通常是应用图标。 */
    public val badge: (@Composable () -> Unit)? = null,
    /** 选中联系人时执行的操作。 */
    public val onClick: () -> Unit,
)

/** [MochiShareSheet] 第二排的一个分享目标，例如邮件或备忘录。 */
@Immutable
public class MochiShareTarget(
    /** 分享目标的标识，不能重复。 */
    public val id: String,
    /** 分享目标的名称。 */
    public val label: String,
    /** 分享目标的图标。 */
    public val icon: @Composable () -> Unit,
    /** 选中分享目标时执行的操作。 */
    public val onClick: () -> Unit,
)

/** [MochiShareSheet] 下方的一项操作，例如复制或添加书签。 */
@Immutable
public class MochiShareAction(
    /** 操作的标识，不能重复。保存顺序时用它识别。 */
    public val id: String,
    /** 操作名称。 */
    public val label: String,
    /** 操作的补充说明。 */
    public val subtitle: String? = null,
    /** 是否使用警示色，用于删除等操作。 */
    public val destructive: Boolean = false,
    /** 是否已收藏。收藏的操作显示在最上面。 */
    public val pinned: Boolean = false,
    /** 分组编号。编号相同的操作显示在同一张卡片里。 */
    public val group: Int = 0,
    /** 图标。参数是当前文字颜色，把它用作图标颜色。 */
    public val icon: (@Composable (tint: Color) -> Unit)? = null,
    /** 选中这项操作时执行。 */
    public val onClick: () -> Unit,
) {
    /** 复制这项操作，只替换传入的几项，例如改变 [pinned]。 */
    public fun copy(
        id: String = this.id,
        label: String = this.label,
        subtitle: String? = this.subtitle,
        destructive: Boolean = this.destructive,
        pinned: Boolean = this.pinned,
        group: Int = this.group,
        icon: (@Composable (tint: Color) -> Unit)? = this.icon,
        onClick: () -> Unit = this.onClick,
    ): MochiShareAction = MochiShareAction(id, label, subtitle, destructive, pinned, group, icon, onClick)
}

/** [MochiShareSheet] 的颜色。 */
@Immutable
public data class MochiShareSheetColors(
    /** 面板底色。 */
    public val sheetBackground: Color,
    /** 标题的颜色。 */
    public val title: Color,
    /** 补充文字的颜色。 */
    public val subtitle: Color,
    /** 选项按钮等可点击文字的颜色。 */
    public val accent: Color,
    /** 危险操作的颜色。 */
    public val destructive: Color,
    /** 缩略图的底色。 */
    public val thumbnailContainer: Color,
    /** 分享目标图标的底色。 */
    public val targetContainer: Color,
    /** 分隔线的颜色。 */
    public val divider: Color,
)

/** [MochiShareSheet] 的默认尺寸与主题配色令牌。 */
public object MochiShareSheetDefaults {
    /** 顶部内容预览缩略图边长 */
    public val PreviewThumbnailSize: Dp = 48.dp

    /** 顶部内容预览缩略图连续圆角半径 */
    public val PreviewThumbnailCorner: Dp = 12.dp

    /** 近期联系人单项槽位宽度 */
    public val ContactCellWidth: Dp = 74.dp

    /** 近期联系人圆形头像直径 */
    public val ContactAvatarSize: Dp = 56.dp

    /** 近期联系人右下角渠道角标直径 */
    public val ContactBadgeSize: Dp = 20.dp

    /** 应用分享目标单项槽位宽度 */
    public val TargetCellWidth: Dp = 72.dp

    /** 应用分享目标方块图标边长 */
    public val TargetIconSize: Dp = 54.dp

    /** 分享目标图标的圆角半径。 */
    public val TargetIconCorner: Dp = 54.dp * 0.2237f

    /** 操作行尾部符号图标尺寸 */
    public val ActionIconSize: Dp = 22.dp

    /** 创建分享面板的配色。没有传入的颜色取自当前主题。 */
    @Composable
    public fun colors(
        sheetBackground: Color = MochiDefaults.sheetBackground(),
        title: Color = MochiTheme.colorScheme.onSurface,
        subtitle: Color = MochiTheme.colorScheme.onSurfaceVariant,
        accent: Color = MochiTheme.colorScheme.primary,
        destructive: Color = MochiTheme.colorScheme.error,
        thumbnailContainer: Color = MochiDefaults.fill(),
        targetContainer: Color = if (MochiTheme.colorScheme.isDark) {
            MochiTheme.colorScheme.surfaceContainerHigh
        } else {
            MochiTheme.colorScheme.surfaceContainerLowest
        },
        divider: Color = MochiTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
    ): MochiShareSheetColors = remember(
        sheetBackground,
        title,
        subtitle,
        accent,
        destructive,
        thumbnailContainer,
        targetContainer,
        divider,
    ) {
        MochiShareSheetColors(
            sheetBackground = sheetBackground,
            title = title,
            subtitle = subtitle,
            accent = accent,
            destructive = destructive,
            thumbnailContainer = thumbnailContainer,
            targetContainer = targetContainer,
            divider = divider,
        )
    }
}

@Composable
internal fun ShareTargetsStrip(
    targets: ImmutableList<MochiShareTarget>,
    colors: MochiShareSheetColors,
    onSelect: (MochiShareTarget) -> Unit,
) {
    val rowState = rememberLazyListState()
    val overscroll = rememberMochiOverscrollEffect()
    val targetShape = remember { MochiRoundedRectangle(MochiShareSheetDefaults.TargetIconCorner) }
    val labelStyle = MochiTheme.textStyles.bodySmall.copy(textAlign = TextAlign.Center)

    LazyRow(
        state = rowState,
        overscrollEffect = overscroll,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(horizontal = 2.dp, vertical = 4.dp),
        modifier = Modifier
            .fillMaxWidth()
            .mochiScrollFadeMask(rowState, extent = 16.dp, vertical = false)
            .mochiContainedScroll(overscroll),
    ) {
        items(targets, key = { it.id }) { target ->
            Column(
                modifier = Modifier
                    .width(MochiShareSheetDefaults.TargetCellWidth)
                    .mochiPressDeform()
                    .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) { onSelect(target) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(MochiShareSheetDefaults.TargetIconSize)
                        .background(colors.targetContainer, targetShape)
                        .clip(targetShape),
                    contentAlignment = Alignment.Center,
                ) { target.icon() }
                Spacer(Modifier.height(6.dp))
                Text(
                    target.label,
                    style = labelStyle,
                    color = colors.title,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun ShareActionRow(action: MochiShareAction, colors: MochiShareSheetColors, listColors: MochiListColors, onSelect: () -> Unit) {
    val iconSlot = action.icon
    MochiListRow(
        title = action.label,
        subtitle = action.subtitle,
        destructive = action.destructive,
        colors = listColors,
        onClick = onSelect,
        trailing = iconSlot?.let { slot ->
            {
                val tint = if (action.destructive) colors.destructive else colors.title
                Box(Modifier.size(MochiShareSheetDefaults.ActionIconSize), contentAlignment = Alignment.Center) { slot(tint) }
            }
        },
    )
}

@Composable
internal fun ShareEditCircleGlyph(plus: Boolean, containerColor: Color, iconColor: Color, description: String, onClick: () -> Unit) {
    val iconColorState = rememberUpdatedState(iconColor)
    Box(
        Modifier
            .size(28.dp)
            .mochiPressDeform()
            .semantics {
                role = Role.Button
                contentDescription = description
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Spacer(
            Modifier
                .size(22.dp)
                .background(containerColor, CircleShape)
                .drawWithCache {
                    val stroke = 2.dp.toPx()
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val half = size.width * 0.24f
                    onDrawBehind {
                        val c = iconColorState.value
                        drawLine(c, Offset(cx - half, cy), Offset(cx + half, cy), stroke, StrokeCap.Round)
                        if (plus) {
                            drawLine(c, Offset(cx, cy - half), Offset(cx, cy + half), stroke, StrokeCap.Round)
                        }
                    }
                },
        )
    }
}

@Composable
internal fun ShareDragHandleGlyph(color: Color) {
    val colorState = rememberUpdatedState(color)
    Spacer(
        Modifier
            .size(width = 18.dp, height = 14.dp)
            .drawWithCache {
                val stroke = 1.8.dp.toPx()
                val x0 = stroke / 2f
                val x1 = size.width - stroke / 2f
                val yTop = size.height * 0.2f
                val yMid = size.height * 0.5f
                val yBot = size.height * 0.8f
                onDrawBehind {
                    val c = colorState.value
                    drawLine(c, Offset(x0, yTop), Offset(x1, yTop), stroke, StrokeCap.Round)
                    drawLine(c, Offset(x0, yMid), Offset(x1, yMid), stroke, StrokeCap.Round)
                    drawLine(c, Offset(x0, yBot), Offset(x1, yBot), stroke, StrokeCap.Round)
                }
            },
    )
}
