// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.capsule.ContinuousRoundedRectangle
import ui.feice.mochi.shape.MochiContinuity
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme

/**
 * 一条消息在同一个人连续发送的几条里排第几，决定气泡的圆角和与上一条的距离。
 * 用 [of] 按前后两条消息得出，不用自己判断。
 */
public enum class MochiMessagePosition {
    /** 单独一条，四个角一样大。 */
    Single,

    /** 几条里的第一条。 */
    First,

    /** 夹在中间的一条。 */
    Middle,

    /** 几条里的最后一条。 */
    Last,
    ;

    public companion object {
        /**
         * 按前后两条消息得出位置。
         *
         * @param joinsPrevious 上一条是否由同一个人发送，并且应当连在一起。没有上一条时传 `false`。
         * @param joinsNext 下一条是否由同一个人发送，并且应当连在一起。没有下一条时传 `false`。
         */
        public fun of(joinsPrevious: Boolean, joinsNext: Boolean): MochiMessagePosition = when {
            joinsPrevious && joinsNext -> Middle
            joinsPrevious -> Last
            joinsNext -> First
            else -> Single
        }
    }
}

/**
 * [MochiMessageBubble] 的颜色。
 *
 * @property container 气泡的底色。
 * @property content 气泡里文字和图标的默认颜色。
 */
@Immutable
public data class MochiMessageBubbleColors(val container: Color, val content: Color)

/** 聊天气泡的尺寸、形状和配色。 */
public object MochiMessageBubbleDefaults {
    /** 气泡的最大宽度。窄屏上还会再收窄，给另一侧留出空白。 */
    public val MaxWidth: Dp = 420.dp

    /** 气泡内容四周的留白。 */
    public val ContentPadding: PaddingValues = PaddingValues(horizontal = MessageTextInset, vertical = 9.dp)

    /**
     * 返回气泡的形状。把它传给 [MochiContextMenu] 的 `shape`，长按浮起时轮廓就与气泡一致。
     *
     * @param outgoing 是否为自己发出的消息。
     * @param position 在连续几条里的位置，与气泡使用同一个值。
     */
    public fun shape(outgoing: Boolean, position: MochiMessagePosition = MochiMessagePosition.Single): Shape {
        val corners = messageCorners(outgoing, position)
        return ContinuousRoundedRectangle(corners.topStart, corners.topEnd, corners.bottomEnd, corners.bottomStart, MochiContinuity)
    }

    /**
     * 返回默认配色。收到的消息与列表卡片同色，适合放在 [MochiDefaults.groupedBackground] 的页面上。
     *
     * @param outgoing 是否为自己发出的消息。
     */
    @Composable
    public fun colors(outgoing: Boolean): MochiMessageBubbleColors {
        val cs = MochiTheme.colorScheme
        // 气泡会被长按菜单抬到模糊背景上，底色必须不透明
        val incoming = MochiDefaults.solidGroupedContainer()
        return remember(cs, incoming, outgoing) {
            when {
                !outgoing -> MochiMessageBubbleColors(incoming, cs.onSurface)

                // 有的外观把 primaryContainer 定为半透明灰，和收到的消息分不清，这时用主色
                cs.primaryContainer.alpha < 1f -> MochiMessageBubbleColors(cs.primary, cs.onPrimary)

                else -> MochiMessageBubbleColors(cs.primaryContainer, cs.onPrimaryContainer)
            }
        }
    }
}

/** 气泡四个角的半径，start / end 随布局方向翻转。 */
@Immutable
internal data class MessageCorners(val topStart: Dp, val topEnd: Dp, val bottomEnd: Dp, val bottomStart: Dp)

/** 只收小靠自己那一侧、与相邻气泡挨着的角，另一侧始终是大圆角。 */
internal fun messageCorners(outgoing: Boolean, position: MochiMessagePosition): MessageCorners {
    val joinsPrevious = position == MochiMessagePosition.Middle || position == MochiMessagePosition.Last
    val joinsNext = position == MochiMessagePosition.Middle || position == MochiMessagePosition.First
    val top = if (joinsPrevious) MessageJoinedCorner else MessageCorner
    val bottom = if (joinsNext) MessageJoinedCorner else MessageCorner
    return if (outgoing) {
        MessageCorners(MessageCorner, top, bottom, MessageCorner)
    } else {
        MessageCorners(top, MessageCorner, MessageCorner, bottom)
    }
}

/** 单行气泡高 40，正好是胶囊；只有一个字时是圆 */
internal val MessageCorner = 20.dp

internal val MessageJoinedCorner = 6.dp

/** 状态文字用同一个值缩进，和气泡里的文字对在一条线上 */
internal val MessageTextInset = 14.dp
