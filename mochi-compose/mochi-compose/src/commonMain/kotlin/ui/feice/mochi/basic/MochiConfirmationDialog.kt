// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import ui.feice.mochi.anim.MochiMotion
import ui.feice.mochi.theme.MochiTheme

/** [MochiConfirmationDialogBox] 的默认尺寸。 */
public object MochiConfirmationDialogDefaults {
    /** 从按钮弹出时的宽度 */
    public val PopoverWidth: Dp = 270.dp
}

/**
 * 让用户从几个操作里选一个再继续，例如「删除这张照片」或「从所有设备删除」。点击对话框外等同于取消。
 *
 * 能确定是哪个按钮触发时，用 [MochiConfirmationDialogBox] 从按钮处弹出，更容易看出关联。
 * 只提示一件事、或需要放自定义内容时用 [MochiDialog]。要分清选了操作还是点外面取消时，也用 [MochiDialog] 带 `onDismiss` 参数的重载。
 *
 * @param visible 是否显示。
 * @param onDismissRequest 需要关闭时调用，由调用方把 [visible] 改为 `false`。选中操作后也会调用。
 * @param actions 可选的操作，取消会自动排到最后。选中时先执行操作自己的 `onClick`。
 * @param title 标题。
 * @param message 补充说明，写清楚操作的后果。
 */
@Composable
public fun MochiConfirmationDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    actions: ImmutableList<MochiDialogAction>,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    colors: MochiDialogColors = MochiDialogDefaults.colors(),
) {
    // 只有说明没有标题时，说明当标题显示（对话框总要有一行醒目的字）
    MochiDialog(
        visible = visible,
        onDismissRequest = onDismissRequest,
        title = title ?: message.orEmpty(),
        actions = actions,
        modifier = modifier,
        message = if (title != null) message else null,
        dismissOnOutsideTap = true,
        colors = colors,
    )
}

/**
 * 点击后从自身弹出确认选项的按钮，适合删除、清空等需要再确认一步的操作。没有对应按钮时用 [MochiConfirmationDialog]。
 *
 * [actions] 里的取消项不会显示，点击外面即可取消。
 *
 * @param expanded 确认选项是否打开。
 * @param onExpandedChange 需要打开或关闭时调用，把新值写回 [expanded]。
 * @param actions 可选的操作。选中时执行操作自己的 `onClick`，然后关闭。
 * @param title 显示在选项上方的标题。
 * @param message 标题下方的补充说明。
 * @param behavior 打开方式、对齐方式和震动。
 * @param physics 弹出和拖动时的变形程度。
 * @param motion 打开和关闭的动画。
 * @param buttonPadding 按钮内容到边缘的距离。
 * @param buttonMinHeight 按钮最小高度。
 * @param buttonContent 按钮里的内容。
 */
@Composable
public fun MochiConfirmationDialogBox(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    actions: ImmutableList<MochiDialogAction>,
    modifier: Modifier = Modifier,
    title: String? = null,
    message: String? = null,
    enabled: Boolean = true,
    colors: MochiDropdownColors = MochiDropdownDefaults.dropdownColors(),
    behavior: MochiDropdownBehavior = MochiDropdownDefaults.behavior(align = MochiAlign.Center),
    physics: MochiDropdownPhysics = MochiDropdownDefaults.physics(),
    motion: MochiMotion = MochiTheme.motionScheme.menu,
    buttonPadding: PaddingValues = MochiDropdownDefaults.ButtonPadding,
    buttonMinHeight: Dp = MochiDropdownDefaults.ButtonMinHeight,
    buttonContent: @Composable RowScope.() -> Unit,
) {
    val main = remember(actions) { actions.filter { it.role != MochiDialogActionRole.Cancel } }
    val items = remember(main) {
        main.map {
            MochiItem(
                it.label,
                destructive = it.role == MochiDialogActionRole.Destructive,
            ).also { item -> item.itemEnabled = it.enabled }
        }.toImmutableList()
    }
    val header = remember(title, message) { listOfNotNull(title, message).joinToString("\n").ifEmpty { null } }
    val onClickItem = remember(main) {
        { i: Int -> main.getOrNull(i)?.takeIf { it.enabled }?.onClick?.invoke() ?: Unit }
    }
    DropdownCore(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
        items = items,
        onItemClick = onClickItem,
        modifier = modifier,
        enabled = enabled,
        selectedIndex = -1,
        colors = colors,
        behavior = behavior,
        physics = physics,
        motion = motion,
        menuWidth = MochiConfirmationDialogDefaults.PopoverWidth,
        buttonPadding = buttonPadding,
        buttonMinWidth = 0.dp,
        buttonMinHeight = buttonMinHeight,
        onClick = null,
        header = header,
        buttonContent = buttonContent,
    )
}
