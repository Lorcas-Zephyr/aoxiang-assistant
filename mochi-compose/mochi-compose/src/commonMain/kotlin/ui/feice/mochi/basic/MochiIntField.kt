// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType

/**
 * 输入整数的单行输入框，适合端口号、预算这类范围较大的数。范围很小时用 [MochiStepper] 更方便。
 *
 * 编辑过程中可以暂时清空或超出范围，此时不会调用 [onValueChange]。按完成或失去焦点后，未被接受的输入会恢复成 [value]。
 *
 * @param value 当前值。
 * @param onValueChange 输入了范围内的新值时调用。
 * @param valueRange 允许的范围，包含两端。允许负数时会显示带负号的键盘。
 * @param placeholder 清空时显示的提示。
 * @param rangeError 超出范围时的提示。传 `null` 时显示上下限。
 * @param supportingText 输入框下方的说明。
 * @param selectAllOnFocus 获得焦点时是否全选，方便直接改成新的数。
 * @param leading 文字前的内容，例如图标。
 * @param trailing 文字后的内容，例如单位。
 */
@Composable
public fun MochiIntField(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: IntRange = MochiIntFieldDefaults.ValueRange,
    placeholder: String = "",
    rangeError: String? = null,
    supportingText: String? = null,
    selectAllOnFocus: Boolean = true,
    colors: MochiTextFieldColors = MochiTextFieldDefaults.colors(),
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    require(!valueRange.isEmpty()) { "valueRange must contain at least one integer" }
    val focus = LocalFocusManager.current
    var draft by remember(value, valueRange, enabled) { mutableStateOf<String?>(null) }
    val text = draft ?: value.toString()
    val incomplete = text.isEmpty() || text == "-"
    val invalid = !incomplete && text.toIntOrNull()?.let { it in valueRange } != true
    MochiTextField(
        value = text,
        onValueChange = { input ->
            val digits = if (valueRange.first < 0) input.removePrefix("-") else input
            if (digits.all { it in '0'..'9' }) {
                val number = input.toIntOrNull()
                if (number != null && number in valueRange && number != value) {
                    draft = null
                    onValueChange(number)
                } else {
                    draft = input
                }
            }
        },
        modifier = modifier,
        placeholder = placeholder,
        enabled = enabled,
        error = if (invalid) rangeError ?: "${valueRange.first} – ${valueRange.last}" else null,
        supportingText = supportingText,
        keyboardOptions = KeyboardOptions(
            keyboardType = if (valueRange.first < 0) KeyboardType.Ascii else KeyboardType.Number,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        selectAllOnFocus = selectAllOnFocus,
        colors = colors,
        leading = leading,
        trailing = trailing,
        onFocusChange = { if (!it) draft = null },
    )
}
