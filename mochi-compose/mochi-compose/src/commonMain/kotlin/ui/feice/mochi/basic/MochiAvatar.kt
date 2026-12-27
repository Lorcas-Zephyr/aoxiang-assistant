// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/** 头像的默认尺寸和颜色。 */
public object MochiAvatarDefaults {
    /** 头像的默认直径。 */
    public val Size: Dp = 40.dp

    /** 头像组里相邻头像重叠的比例 */
    public const val Overlap: Float = 0.3f

    /** 带外框的头像中，头像到外框边缘的距离。 */
    public val FrameInset: Dp = 3.dp

    /** 没有照片时文字头像的灰色渐变底色。 */
    public val Gradient: Brush = Brush.verticalGradient(listOf(Color(0xFFA5ABB6), Color(0xFF858A94)))
}

/**
 * 圆形头像，[content] 会被裁成圆形，通常放一张图片。
 * 没有照片、只显示姓名首字时，用带 `initials` 参数的重载。需要点击时用 [MochiAvatarButton]。
 *
 * @param size 头像直径。
 */
@Composable
public fun MochiAvatar(modifier: Modifier = Modifier, size: Dp = MochiAvatarDefaults.Size, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.size(size).clip(CircleShape), contentAlignment = Alignment.Center, content = content)
}

/**
 * 可以点击的头像，带一圈外框，常放在顶栏右侧作为账户入口。
 *
 * @param onClick 点击时调用。
 * @param size 外框的直径，默认与顶栏按钮相同。
 * @param inset 头像到外框边缘的距离。
 * @param content 头像内容，会被裁成圆形。
 */
@Composable
public fun MochiAvatarButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = MochiButtonDefaults.BarItemSize,
    inset: Dp = MochiAvatarDefaults.FrameInset,
    colors: MochiButtonColors = MochiButtonDefaults.barColors(),
    content: @Composable BoxScope.() -> Unit,
) {
    MochiIconButton(onClick, modifier, enabled, colors = colors, size = size) {
        MochiAvatar(size = size - inset * 2, content = content)
    }
}

/**
 * 带一圈外框但不能点击的头像，用于列表行首或资料卡。需要点击时用 [MochiAvatarButton]。
 *
 * @param size 外框的直径。
 * @param inset 头像到外框边缘的距离。
 * @param frameColor 外框的颜色。
 * @param content 头像内容，会被裁成圆形。
 */
@Composable
public fun MochiFramedAvatar(
    modifier: Modifier = Modifier,
    size: Dp = MochiAvatarDefaults.Size,
    inset: Dp = MochiAvatarDefaults.FrameInset,
    frameColor: Color = MochiDefaults.fill(),
    content: @Composable BoxScope.() -> Unit,
) {
    Box(modifier.size(size).background(frameColor, CircleShape), contentAlignment = Alignment.Center) {
        MochiAvatar(size = size - inset * 2, content = content)
    }
}

/**
 * 用文字代替照片的头像，例如联系人没有设置头像时。
 *
 * @param initials 显示的文字，一般取姓名的一两个字。
 * @param size 头像直径，文字大小随之变化。
 * @param background 底色。
 * @param contentColor 文字颜色。
 */
@Composable
public fun MochiAvatar(
    initials: String,
    modifier: Modifier = Modifier,
    size: Dp = MochiAvatarDefaults.Size,
    background: Brush = MochiAvatarDefaults.Gradient,
    contentColor: Color = Color.White,
) {
    val bodyStyle = MochiTheme.textStyles.body
    val initialsStyle = remember(bodyStyle, size) {
        bodyStyle.copy(fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.SemiBold)
    }
    MochiAvatar(modifier, size) {
        Box(Modifier.matchParentSize().background(background))
        Text(
            initials,
            style = initialsStyle,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/**
 * 把几个文字头像叠成一排，用来表示参与的人，例如群聊或协作文档的成员。
 *
 * @param initials 每个头像显示的文字，按从左到右的顺序。
 * @param size 单个头像的直径。
 * @param max 最多显示几个。超出时最后一个位置显示「+N」。
 * @param borderColor 头像之间的分隔颜色，应与所在背景的颜色相同。
 */
@Composable
public fun MochiAvatarGroup(
    initials: ImmutableList<String>,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    max: Int = 4,
    borderColor: Color = MochiDefaults.solidGroupedContainer(),
) {
    val shown = if (initials.size > max) initials.take(max - 1) else initials
    val extra = initials.size - shown.size
    val ring = 2.dp
    val footnoteStyle = MochiTheme.textStyles.footnote
    val extraStyle = remember(footnoteStyle) { footnoteStyle.copy(fontWeight = FontWeight.SemiBold) }
    Layout(
        content = {
            shown.forEach { MochiAvatar(it, Modifier.border(ring, borderColor, CircleShape), size = size) }
            if (extra > 0) {
                Box(
                    Modifier
                        .size(size)
                        .background(MochiDefaults.solidFill(), CircleShape)
                        .border(ring, borderColor, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "+$extra",
                        style = extraStyle,
                        color = MochiTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val ps = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val px = size.roundToPx()
        val step = (px * (1f - MochiAvatarDefaults.Overlap)).roundToInt()
        val w = if (ps.isEmpty()) 0 else step * (ps.size - 1) + px
        val rtl = layoutDirection == LayoutDirection.Rtl
        layout(w, px) {
            // 前面的压在后面的上面：倒着放，zIndex 由放置顺序决定
            for (i in ps.indices.reversed()) {
                val x = if (rtl) w - px - i * step else i * step
                ps[i].place(x, 0)
            }
        }
    }
}
