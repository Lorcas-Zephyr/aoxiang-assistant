// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.list

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDialogDefaults
import ui.feice.mochi.basic.MochiTextField
import ui.feice.mochi.basic.MochiTextFieldDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.stringResource

/**
 * 点一下弹出输入框来改值的列表行，适合设备名称、端口号这类偶尔才改一次的设置。放在 [MochiListSection] 里使用。
 *
 * 行尾显示当前值，太长时省略。只有按「完成」或键盘上的完成键才会调用 [onConfirm]，取消、点外面和返回都会放弃这次输入。
 * 一直在行里直接输入的表单用 [ui.feice.mochi.basic.MochiListTextFieldRow]，从几个选项里选用 [MochiListPickerRow]。
 *
 * 输入过程中的文字由组件自己保存，旋转屏幕后仍在，[value] 在弹窗打开时变化也不会覆盖它。
 * 数字也用文字传递：设置数字键盘，用 [inputFilter] 去掉多余字符，用 [validate] 检查范围，在 [onConfirm] 里转换。
 *
 * ```kotlin
 * MochiListInputRow(
 *     title = "端口",
 *     value = port.toString(),
 *     onConfirm = { port = it.toInt() },
 *     keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
 *     inputFilter = { it.filter(Char::isDigit) },
 *     validate = { if (it.toIntOrNull() in 1..65535) null else "请输入 1 到 65535" },
 * )
 * ```
 *
 * @param title 行的标题，也是弹窗的标题。
 * @param value 当前值，打开弹窗时填进输入框并全选。
 * @param onConfirm 确认后调用，参数是新的文字。在这里更新 [value]。
 * @param valueText 行尾显示的文字，默认就是 [value]。需要带单位或在没有值时显示「未设置」时传入。
 * @param placeholder 输入框为空时显示的提示。
 * @param keyboardOptions 键盘类型和大小写等设置。回车键固定为「完成」，这里设置的 `imeAction` 不起作用。
 * @param inputFilter 每次输入后先经过它，返回要保留的文字。
 * @param validate 检查输入，返回错误说明，没有问题时返回 `null`。有错误时显示在输入框下方，并且不能确认。
 * @param leading 行首图标。
 * @param leadingStyle 行首图标的样式。
 */
@Composable
public fun MochiListInputRow(
    title: String,
    value: String,
    onConfirm: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueText: String = value,
    placeholder: String = "",
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    inputFilter: (String) -> String = { it },
    validate: (String) -> String? = { null },
    leading: (@Composable () -> Unit)? = null,
    leadingStyle: MochiListLeadingStyle = MochiListLeadingStyle.Symbol,
    colors: MochiListColors = MochiListDefaults.colors(),
) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var draft by rememberSaveable { mutableStateOf("") }
    // 第几次打开。0 表示还没打开过，这时不校验空草稿
    var session by rememberSaveable { mutableIntStateOf(0) }
    var rejections by remember { mutableIntStateOf(0) }
    val confirm: () -> Unit = {
        if (editing) {
            if (validate(draft) == null) {
                editing = false
                onConfirm(draft)
            } else {
                rejections++
            }
        }
    }

    MochiListRow(
        title = title,
        modifier = modifier,
        onClick = {
            draft = value
            session++
            editing = true
        },
        value = valueText.ifEmpty { null },
        leading = leading,
        enabled = enabled,
        colors = colors,
        leadingStyle = leadingStyle,
    )

    val error = if (session == 0) null else validate(draft)
    MochiDialog(
        visible = editing,
        onDismissRequest = { editing = false },
        title = title,
        actions = persistentListOf(
            MochiDialogAction(stringResource(MochiString.Cancel), MochiDialogActionRole.Cancel),
            MochiDialogAction(
                stringResource(MochiString.Done),
                MochiDialogActionRole.Primary,
                enabled = error == null,
                onClick = confirm,
            ),
        ),
        dismissOnOutsideTap = true,
    ) {
        // 收起途中又点开时换一个新的输入框，重新聚焦、全选并弹出键盘
        key(session) {
            DraftField(
                draft = draft,
                onDraftChange = { draft = inputFilter(it) },
                onDone = confirm,
                placeholder = placeholder,
                error = error,
                shakeTrigger = rejections.takeIf { it > 0 },
                keyboardOptions = keyboardOptions,
            )
        }
    }
}

@Composable
private fun DraftField(
    draft: String,
    onDraftChange: (String) -> Unit,
    onDone: () -> Unit,
    placeholder: String,
    error: String?,
    shakeTrigger: Any?,
    keyboardOptions: KeyboardOptions,
    modifier: Modifier = Modifier,
) {
    val requester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(requester) {
        withFrameNanos { }
        requester.requestFocus()
        withFrameNanos { }
        // 桌面端和外接键盘时，焦点会先停在输入框外层的点击区域，再往里进一层才能打字
        if (!focused) focusManager.moveFocus(FocusDirection.Enter)
    }
    // 对话框正文的左右边距是 24dp，按钮离卡片边更近：输入框两边各伸出一点，和按钮一样宽
    val outset = 24.dp - MochiDialogDefaults.ButtonInset
    MochiTextField(
        value = draft,
        onValueChange = onDraftChange,
        modifier = modifier
            .padding(top = 8.dp)
            .layout { measurable, constraints ->
                val extra = outset.roundToPx() * 2
                val width = constraints.maxWidth + extra
                val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
                layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
            }
            .focusRequester(requester),
        placeholder = placeholder,
        error = error,
        keyboardOptions = keyboardOptions.copy(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        // 边打字边报错时不晃，按完成却通不过时才晃
        shakeTrigger = shakeTrigger,
        colors = MochiTextFieldDefaults.colors(
            container = MochiTheme.colorScheme.run { if (isDark) surfaceContainerHighest else surfaceContainerHigh },
        ),
        selectAllOnFocus = true,
        onFocusChange = { focused = it },
    )
}
