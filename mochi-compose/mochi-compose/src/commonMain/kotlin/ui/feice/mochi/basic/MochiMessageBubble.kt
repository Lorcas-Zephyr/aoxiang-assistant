// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiRoomAxis
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.shape.rememberMochiAnimatedCornerShape
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.LocalTextStyle
import ui.feice.mochi.theme.MochiTheme

/**
 * 聊天页里的一条消息。占满一行，把里面的 [MochiMessageBubble] 放到左边或右边，限制它的宽度，并留出与上一条的距离。
 * 同一个人连续发送的几条靠得近，换人时距离变大，所以列表里不用再设置间距。
 *
 * 读屏把气泡和状态念成一条，但不会说明是谁发的。需要时在 [modifier] 上设置完整的 `contentDescription`，
 * 例如“林知夏：明天见，已读”，读屏会改念这段文字。
 *
 * ```kotlin
 * MochiMessageRow(outgoing = true, status = "已读") {
 *     MochiMessageBubble("明天见", outgoing = true)
 * }
 * ```
 *
 * @param outgoing 是否为自己发出的消息。发出的靠行尾，收到的靠行首，从右到左的语言会自动对调。
 * @param position 在连续几条里的位置，决定与上一条的距离。
 * @param status 气泡下方的小字，例如发送状态或时间。传 `null` 时不显示也不占位置，变化时有过渡动画。
 * @param statusColor 小字的颜色，发送失败时可以换成主题的 `error`。
 * @param maxWidth 气泡的最大宽度。
 * @param content 放一个 [MochiMessageBubble]，需要长按菜单时用 [MochiContextMenu] 包住它。
 */
@Composable
public fun MochiMessageRow(
    outgoing: Boolean,
    modifier: Modifier = Modifier,
    position: MochiMessagePosition = MochiMessagePosition.Single,
    status: String? = null,
    statusColor: Color = MochiTheme.colorScheme.onSurfaceVariant,
    maxWidth: Dp = MochiMessageBubbleDefaults.MaxWidth,
    content: @Composable () -> Unit,
) {
    val joinsPrevious = position == MochiMessagePosition.Middle || position == MochiMessagePosition.Last
    val side = if (outgoing) Alignment.End else Alignment.Start
    Column(
        modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {}
            .padding(top = if (joinsPrevious) JoinedSpacing else SenderSpacing),
        horizontalAlignment = side,
    ) {
        Column(Modifier.limitWidth(maxWidth), horizontalAlignment = side) {
            content()
            MessageStatus(status, statusColor, outgoing)
        }
    }
}

/**
 * 文字消息的气泡，宽度贴合文字，换行后也不会在一侧留下大块空白。放在 [MochiMessageRow] 里使用。
 * 要显示图片、引用或带格式的文字时，用带 `content` 的重载。
 *
 * @param text 消息文字。
 * @param outgoing 是否为自己发出的消息，决定配色和哪一侧的角变小。
 * @param position 在连续几条里的位置。后面又来一条时，圆角会平滑变化。
 */
@Composable
public fun MochiMessageBubble(
    text: String,
    outgoing: Boolean,
    modifier: Modifier = Modifier,
    position: MochiMessagePosition = MochiMessagePosition.Single,
    colors: MochiMessageBubbleColors = MochiMessageBubbleDefaults.colors(outgoing),
) {
    MochiMessageBubble(outgoing, modifier, position, colors) {
        val lines = remember { MessageLines() }
        MochiMeasuredText(text, Modifier.fitLines(lines), onTextLayout = { lines.result = it })
    }
}

/**
 * 可以放任意内容的消息气泡，例如图片、引用或文件。只有文字时用接收 `text` 的重载。
 *
 * 内容会按气泡的圆角裁切。文字默认使用主题的 `body` 样式和 [colors] 里的内容颜色。
 *
 * @param outgoing 是否为自己发出的消息，决定配色和哪一侧的角变小。
 * @param position 在连续几条里的位置。后面又来一条时，圆角会平滑变化。
 * @param contentPadding 内容四周的留白。图片需要铺满气泡时传 `PaddingValues(0.dp)`。
 */
@Composable
public fun MochiMessageBubble(
    outgoing: Boolean,
    modifier: Modifier = Modifier,
    position: MochiMessagePosition = MochiMessagePosition.Single,
    colors: MochiMessageBubbleColors = MochiMessageBubbleDefaults.colors(outgoing),
    contentPadding: PaddingValues = MochiMessageBubbleDefaults.ContentPadding,
    content: @Composable () -> Unit,
) {
    val corners = messageCorners(outgoing, position)
    val shape = rememberMochiAnimatedCornerShape(
        topLeft = corners.topStart,
        topRight = corners.topEnd,
        bottomRight = corners.bottomEnd,
        bottomLeft = corners.bottomStart,
    )
    CompositionLocalProvider(
        LocalContentColor provides colors.content,
        LocalTextStyle provides MochiTheme.textStyles.body,
    ) {
        Box(
            modifier
                .defaultMinSize(MessageCorner * 2, MessageCorner * 2)
                // 底色按形状画，边缘平滑；裁切只管里面的内容
                .background(colors.container, shape)
                .clip(shape)
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) { content() }
    }
}

@Composable
private fun MessageStatus(status: String?, color: Color, outgoing: Boolean) {
    // 收起途中仍显示最后一次的文字
    val last = remember { LastStatus() }
    val shown = status ?: last.text
    SideEffect { last.text = shown }
    MochiRoomVisibility(visible = status != null, axis = MochiRoomAxis.Vertical) {
        MochiBlurText(
            shown,
            Modifier.padding(start = MessageTextInset, top = StatusGap, end = MessageTextInset, bottom = StatusBottomGap),
            color = color,
            style = MochiTheme.textStyles.footnote,
            contentAlignment = if (outgoing) Alignment.CenterEnd else Alignment.CenterStart,
        )
    }
}

private class LastStatus {
    var text: String = ""
}

/** 宽度不超过 [maxWidth]，窄屏上再按比例收窄，让人一眼看出消息靠哪一侧。 */
private fun Modifier.limitWidth(maxWidth: Dp): Modifier = layout { measurable, constraints ->
    val share = if (constraints.hasBoundedWidth) (constraints.maxWidth * WidthShare).roundToInt() else Constraints.Infinity
    val limit = maxWidth.roundToPx().coerceIn(0, share)
    val placeable = measurable.measure(constraints.copy(minWidth = 0, maxWidth = limit))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

private class MessageLines {
    var result: TextLayoutResult? = null
}

/** 文字换行后默认占满可用宽度，这里收到最长一行的宽度。收窄后每行仍然放得下，断行不变。 */
private fun Modifier.fitLines(lines: MessageLines): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val text = lines.result?.takeIf { it.lineCount > 1 && it.size.width == placeable.width }
    if (text == null) {
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    } else {
        val left = floor((0 until text.lineCount).minOf { text.getLineLeft(it) }).toInt().coerceIn(0, placeable.width)
        val right = ceil((0 until text.lineCount).maxOf { text.getLineRight(it) }).toInt().coerceIn(left, placeable.width)
        layout(constraints.constrainWidth(right - left), placeable.height) { placeable.place(-left, 0) }
    }
}

/** 同一个人连续几条之间 */
private val JoinedSpacing = 3.dp

/** 换人时 */
private val SenderSpacing = 12.dp

private val StatusGap = 4.dp

/** 状态下面再接同一个人的消息时，仍然更靠近它所属的气泡 */
private val StatusBottomGap = 3.dp

private const val WidthShare = 0.8f
