// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.anim.mochiReduceMotion
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.mochiAnimateHeight
import ui.feice.mochi.list.MochiListColors
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.shape.G2PathCache
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.BackHandler
import ui.feice.mochi.utils.MochiString
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.stringResource

/**
 * 文字输入框，用于表单、搜索条件和备注等输入。
 * 在设置列表里输入用 [MochiListTextFieldRow]，在对话框里用 [MochiDialogTextField]，验证码用 [MochiCodeField]，只输入整数用 [MochiIntField]。
 *
 * 需要主动获得焦点时，在 [modifier] 上加 `Modifier.focusRequester`。
 *
 * ```kotlin
 * var email by rememberSaveable { mutableStateOf("") }
 * MochiTextField(
 *     value = email,
 *     onValueChange = { email = it },
 *     placeholder = "邮箱",
 *     error = if (showError) "请输入有效的邮箱地址" else null,
 * )
 * ```
 *
 * @param value 当前文字。
 * @param onValueChange 文字变化时调用。
 * @param placeholder 没有输入时显示的提示。
 * @param singleLine 是否只允许一行。
 * @param maxLines 多行时最多长到几行，再多就在框内滚动。
 * @param secure 是否隐藏输入内容，用于密码。右侧会出现显示密码的按钮。
 * @param error 错误说明，显示在输入框下方。传 `null` 表示没有错误。
 * @param supportingText 输入框下方的说明，有错误时改为显示 [error]。
 * @param maxLength 最多输入多少字，下方会显示字数。传 `null` 时不限制。
 * @param clearButton 正在输入时是否显示清空按钮。
 * @param keyboardOptions 键盘类型和回车键的作用。
 * @param keyboardActions 按下键盘操作键时执行的动作。
 * @param shakeTrigger 这个值变化时，输入框左右晃动一次提醒用户。默认在 [error] 变化时触发。
 * @param shape 输入框形状。
 * @param textStyle 文字样式。
 * @param leading 文字前的内容，例如图标。
 * @param trailing 文字后的内容，例如单位。
 * @param selectAllOnFocus 获得焦点时是否全选，适合改名或地址栏。
 * @param leadingInset [leading] 到左边缘的距离。放按钮等控件时传 [MochiTextFieldDefaults.LeadingControlInset]。
 * @param onRevealChange 用户显示或隐藏密码时调用。
 * @param onFocusChange 获得或失去焦点时调用。
 */
@Composable
public fun MochiTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 6,
    secure: Boolean = false,
    error: String? = null,
    supportingText: String? = null,
    maxLength: Int? = null,
    clearButton: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    shakeTrigger: Any? = error,
    shape: Shape = MochiTextFieldDefaults.Shape,
    textStyle: TextStyle = MochiTheme.textStyles.body,
    colors: MochiTextFieldColors = MochiTextFieldDefaults.colors(),
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    selectAllOnFocus: Boolean = false,
    leadingInset: Dp = MochiTextFieldDefaults.LeadingIconInset,
    onRevealChange: ((Boolean) -> Unit)? = null,
    onFocusChange: ((Boolean) -> Unit)? = null,
) {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    // 选区自己记着；外部修改 value 时尽量保留/夹紧选区，组合阶段只派生不写 state，避免组合副作用
    var fieldState by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val lastExternal = remember { arrayOf(value) }
    val externalChanged = lastExternal[0] != value
    val current = when {
        fieldState.text == value -> fieldState

        // IME 组合态（如中文拼音未上屏）且外部未主动修改 value 时保留当前组合态文本与选区，避免打断输入法
        !externalChanged && fieldState.composition != null -> fieldState

        externalChanged -> TextFieldValue(
            text = value,
            selection = if (fieldState.text.isEmpty() || value.isEmpty()) {
                TextRange(value.length)
            } else {
                fieldState.selection.clampTo(value.length)
            },
        )

        else -> fieldState.copy(text = value, selection = fieldState.selection.clampTo(value.length))
    }
    SideEffect {
        lastExternal[0] = value
        if (fieldState != current) {
            fieldState = current
        }
    }
    var revealed by remember { mutableStateOf(false) }
    val shake = rememberMochiShake(shakeTrigger)
    val targetContainer = if (error != null) colors.errorContainer else colors.container
    val containerState = animateColorAsState(
        targetContainer,
        MochiMotionTokens.controlReset(),
        label = "fieldContainer",
    )
    val density = LocalDensity.current
    val lineHeight = with(density) { textStyle.lineHeight.takeIf { it.isSpecified }?.toDp() ?: textStyle.fontSize.toDp() * 1.3f }
    // 单行时高度就是 Height（文字在里面居中，不由字体实际行高撑大，中文回退字体的行高比 lineHeight 略大）；
    // 多行时上下留白比单行的居中留白略小一点，保证单行永远落在 Height 里
    val textPad = ((MochiTextFieldDefaults.Height - lineHeight) / 2 - 2.dp).coerceAtLeast(8.dp)
    val hasTrailing = clearButton || secure || trailing != null
    val alpha = if (enabled) 1f else MochiDefaults.DisabledAlpha
    val needsLayer by remember(shake, alpha) { derivedStateOf { shake.value != 0f || alpha < 1f } }
    val resolvedTextStyle = remember(textStyle, colors.content) { textStyle.copy(color = colors.content) }
    val bringer = rememberFieldBringer(focused)

    Column(
        modifier
            .mochiFieldBringer(bringer)
            .then(
                if (needsLayer) {
                    Modifier.graphicsLayer {
                        translationX = shake.value.dp.toPx()
                        this.alpha = alpha
                    }
                } else {
                    Modifier
                },
            ),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .drawWithCache {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    onDrawBehind { drawOutline(outline, containerState.value) }
                }
                .mochiAnimateHeight(shape)
                .heightIn(min = MochiTextFieldDefaults.Height)
                .clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled) { requester.requestFocus() }
                .padding(
                    start = if (leading != null) leadingInset else MochiTextFieldDefaults.HorizontalPadding,
                    end = if (hasTrailing) MochiTextFieldDefaults.TrailingInset else MochiTextFieldDefaults.HorizontalPadding,
                ),
            // 多行时行首图标、按钮都和最后一行对齐（iMessage 的发送键在右下角）
            verticalAlignment = Alignment.Bottom,
        ) {
            if (leading != null) {
                FieldSlot {
                    CompositionLocalProvider(ui.feice.mochi.theme.LocalContentColor provides colors.icon) { leading() }
                }
                Spacer(Modifier.width(10.dp))
            }
            Box(
                Modifier.weight(1f).heightIn(min = MochiTextFieldDefaults.Height).padding(vertical = textPad),
                contentAlignment = Alignment.CenterStart,
            ) {
                FieldPlaceholder(placeholder, current.text.isEmpty(), textStyle, colors.placeholder)
                MochiSelectionColors(colors.cursor) {
                    BasicTextField(
                        value = current,
                        onValueChange = { v ->
                            val composing = v.composition != null
                            // 中文拼音等组合态未上屏前不截断，待上屏确认后再按 maxLength 截断
                            val t = if (maxLength != null && !composing) v.text.take(maxLength) else v.text
                            fieldState = if (t == v.text) v else TextFieldValue(t, v.selection.clampTo(t.length))
                            if (t != value && (!composing || maxLength == null || t.length <= maxLength)) {
                                onValueChange(t)
                            }
                        },
                        enabled = enabled,
                        singleLine = singleLine,
                        maxLines = maxLines,
                        textStyle = resolvedTextStyle,
                        cursorBrush = dialogAwareCaret(if (error != null) colors.error else colors.cursor),
                        visualTransformation = if (secure && !revealed) BulletPasswordTransformation else VisualTransformation.None,
                        keyboardOptions = if (secure && keyboardOptions.keyboardType == KeyboardType.Unspecified) {
                            keyboardOptions.copy(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)
                        } else {
                            keyboardOptions
                        },
                        keyboardActions = keyboardActions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { if (error != null) this.error(error) }
                            .focusRequester(requester)
                            .onFocusChanged {
                                if (selectAllOnFocus && it.isFocused && !focused) {
                                    fieldState = current.copy(selection = TextRange(0, current.text.length))
                                }
                                if (it.isFocused != focused) onFocusChange?.invoke(it.isFocused)
                                focused = it.isFocused
                            },
                    )
                }
            }
            if (clearButton) {
                ClearSlot(
                    focused && current.text.isNotEmpty() && enabled,
                    {
                        fieldState = TextFieldValue("")
                        onValueChange("")
                    },
                    colors.icon,
                    targetContainer,
                    Modifier.size(width = 32.dp, height = MochiTextFieldDefaults.Height),
                )
            }
            if (secure) {
                val visibilityLabel = stringResource(if (revealed) MochiString.HidePassword else MochiString.ShowPassword)
                val slashState = animateFloatAsState(if (revealed) 1f else 0f, MochiMotionTokens.Control, label = "eye")
                FieldSlot(
                    Modifier
                        .width(40.dp)
                        .clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled) {
                            val next = !revealed
                            revealed = next
                            onRevealChange?.invoke(next)
                        }
                        .semantics { contentDescription = visibilityLabel },
                ) { EyeGlyph(colors.icon) { slashState.value } }
            }
            if (trailing != null) {
                FieldSlot { CompositionLocalProvider(ui.feice.mochi.theme.LocalContentColor provides colors.icon) { trailing() } }
            }
        }
        // 说明 / 错误 / 字数：没有的时候整行不占地方，出现时模糊淡入、把下面的东西推开
        val message = error ?: supportingText
        MochiBlurVisibility(message != null || maxLength != null, contentAlignment = Alignment.TopStart) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = MochiTextFieldDefaults.HorizontalPadding, end = MochiTextFieldDefaults.HorizontalPadding, top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MochiBlurText(
                    message.orEmpty(),
                    modifier = Modifier.weight(1f),
                    style = MochiTheme.textStyles.footnote,
                    color = if (error != null) colors.error else colors.supporting,
                )
                if (maxLength != null) {
                    val left = maxLength - value.length
                    MochiCounterText(
                        value.length.toLong(),
                        Modifier.padding(start = 8.dp),
                        style = MochiTheme.textStyles.footnote,
                        color = if (left <= 0) colors.error else colors.supporting,
                        format = { "$it / $maxLength" },
                    )
                }
            }
        }
    }
}

/**
 * 列表卡片里的输入行，左侧是标签，右侧直接输入，适合联系人、账号这类表单。放在 `MochiListSection` 里使用。
 * 点击后打开选择界面的行用 [MochiListFormRow]，两者可以放在一起对齐。
 *
 * @param value 当前文字。
 * @param onValueChange 文字变化时调用。
 * @param label 左侧的标签，例如「姓名」。
 * @param placeholder 没有输入时显示的提示。
 * @param singleLine 是否只允许一行。
 * @param maxLines 多行时最多长到几行。
 * @param secure 是否隐藏输入内容，用于密码。
 * @param labelWidth 标签宽度。同一张卡片里使用相同的值，输入内容才会对齐。
 * @param keyboardOptions 键盘类型和回车键的作用。
 * @param keyboardActions 按下键盘操作键时执行的动作。
 */
@Composable
public fun MochiListTextFieldRow(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String = "",
    enabled: Boolean = true,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 5,
    secure: Boolean = false,
    labelWidth: Dp = MochiListTextFieldDefaults.LabelWidth,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    colors: MochiListColors = MochiListDefaults.colors(),
) {
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val style = MochiTheme.textStyles.body
    val resolvedStyle = remember(style, colors.content) { style.copy(color = colors.content) }
    val bringer = rememberFieldBringer(focused)
    FormRowShell(
        label,
        labelWidth,
        enabled,
        colors,
        endPadding = 10.dp,
        highlight = false,
        onClick = { requester.requestFocus() },
        modifier = modifier.mochiFieldBringer(bringer),
    ) {
        Box(Modifier.weight(1f).padding(vertical = MochiListDefaults.RowVerticalPadding).padding(end = 12.dp)) {
            FieldPlaceholder(placeholder, value.isEmpty(), style, colors.secondary.copy(alpha = 0.7f))
            MochiSelectionColors(colors.accent) {
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    enabled = enabled,
                    singleLine = singleLine,
                    maxLines = maxLines,
                    textStyle = resolvedStyle,
                    cursorBrush = dialogAwareCaret(colors.accent),
                    visualTransformation = if (secure) BulletPasswordTransformation else VisualTransformation.None,
                    keyboardOptions = if (secure && keyboardOptions.keyboardType == KeyboardType.Unspecified) {
                        keyboardOptions.copy(keyboardType = KeyboardType.Password, autoCorrectEnabled = false)
                    } else {
                        keyboardOptions
                    },
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(requester)
                        .onFocusChanged { focused = it.isFocused },
                )
            }
        }
        ClearSlot(
            focused && value.isNotEmpty() && enabled,
            { onValueChange("") },
            colors.secondary,
            colors.container,
            Modifier.size(width = 32.dp, height = 36.dp),
        )
    }
}

/**
 * 表单里点击后选择内容的行，例如生日或地区。布局与 [MochiListTextFieldRow] 对齐。
 *
 * @param label 左侧的标签。
 * @param value 当前选中的内容。传 `null` 时显示 [placeholder]。
 * @param onClick 点击整行时调用，在这里打开选择界面。
 * @param placeholder 还没有选择时显示的提示。
 * @param labelWidth 标签宽度，应与同一张卡片里的其他行相同。
 */
@Composable
public fun MochiListFormRow(
    label: String,
    value: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    enabled: Boolean = true,
    labelWidth: Dp = MochiListTextFieldDefaults.LabelWidth,
    colors: MochiListColors = MochiListDefaults.colors(),
) {
    FormRowShell(
        label,
        labelWidth,
        enabled,
        colors,
        endPadding = MochiListDefaults.TextRowPadding,
        highlight = true,
        onClick = onClick,
        modifier = modifier,
    ) {
        MochiBlurText(
            value ?: placeholder,
            modifier = Modifier.weight(1f).padding(vertical = MochiListDefaults.RowVerticalPadding),
            style = MochiTheme.textStyles.body,
            color = if (value != null) colors.content else colors.secondary.copy(alpha = 0.7f),
            maxLines = 1,
        )
    }
}

/**
 * 可以原地修改的文字，例如点击文件名直接改名。平时看起来是普通文字，编辑时位置和字号保持不变。
 * 一直处于可输入状态的表单用 [MochiTextField]。
 *
 * 按键盘上的完成键或点击别处会保存，按返回键放弃修改。首尾空白会自动去掉。
 *
 * @param value 当前文字。
 * @param onValueChange 只在保存时调用，参数是修改后的文字。
 * @param editing 是否正在编辑，由调用方保存。
 * @param onEditingChange 开始或结束编辑时调用，把新值写回 [editing]。
 * @param style 文字样式。
 * @param color 文字颜色。
 * @param maxLines 最多显示几行。
 * @param editOnTap 点击文字是否开始编辑。
 * @param allowEmpty 是否允许保存空白内容。为 `false` 时恢复原来的文字。
 * @param highlight 编辑时文字背景的颜色。
 * @param cursor 光标颜色。
 */
@Composable
public fun MochiInlineTextField(
    value: String,
    onValueChange: (String) -> Unit,
    editing: Boolean,
    onEditingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    style: TextStyle = MochiTheme.textStyles.body,
    color: Color = MochiTheme.colorScheme.onSurface,
    maxLines: Int = 1,
    editOnTap: Boolean = true,
    allowEmpty: Boolean = false,
    highlight: Color = MochiTheme.colorScheme.primary.copy(alpha = 0.12f),
    cursor: Color = MochiTheme.colorScheme.primary,
) {
    var draft by remember { mutableStateOf(TextFieldValue(value)) }
    val requester = remember { FocusRequester() }
    val focus = LocalFocusManager.current
    val holder = remember { booleanArrayOf(false) }
    val currentValue by rememberUpdatedState(value)
    val pState = animateFloatAsState(if (editing) 1f else 0f, MochiMotionTokens.Control, label = "inlineEdit")
    val bgCache = remember { G2PathCache() }
    // 底色只包住文字本身（输入框可能比文字宽）
    var inkLeft by remember { mutableFloatStateOf(0f) }
    var inkRight by remember { mutableFloatStateOf(0f) }

    fun finish(commit: Boolean) {
        if (!holder[0] && !editing) return
        holder[0] = false
        val t = draft.text.trim()
        val accept = commit && (t.isNotEmpty() || allowEmpty)
        if (accept && t != currentValue) onValueChange(t)
        draft = TextFieldValue(if (accept) t else currentValue)
        onEditingChange(false)
        focus.clearFocus()
    }

    LaunchedEffect(editing) {
        if (editing) {
            draft = TextFieldValue(currentValue, TextRange(0, currentValue.length))
            withFrameNanos { }
            requester.requestFocus()
        }
    }
    LaunchedEffect(value) { if (!editing) draft = TextFieldValue(value) }
    BackHandler(enabled = editing) { finish(false) }

    val resolvedStyle = remember(style, color) { style.copy(color = color) }
    MochiSelectionColors(cursor) {
        BasicTextField(
            value = draft,
            onValueChange = { draft = it },
            enabled = editing,
            singleLine = maxLines == 1,
            maxLines = maxLines,
            textStyle = resolvedStyle,
            cursorBrush = dialogAwareCaret(cursor),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { finish(true) }),
            onTextLayout = { t ->
                if (t.lineCount > 0) {
                    inkLeft = (0 until t.lineCount).minOf { t.getLineLeft(it) }
                    inkRight = (0 until t.lineCount).maxOf { t.getLineRight(it) }
                }
            },
            modifier = modifier
                .drawBehind {
                    val p = pState.value
                    if (p > 0.005f) {
                        // 底色画在文字外面：往外扩，不改变布局，文字一点不动
                        val padX = lerp(2.dp.toPx(), 8.dp.toPx(), p)
                        val padY = lerp(0f, 4.dp.toPx(), p)
                        // 空的时候也留一小块，看得出是可以输入的
                        val right = maxOf(inkRight, inkLeft + 24.dp.toPx()).coerceAtMost(size.width)
                        val rect = Rect(inkLeft - padX, -padY, right + padX, size.height + padY)
                        drawPath(bgCache.get(rect, 10.dp.toPx(), 1f), highlight, alpha = p.coerceIn(0f, 1f))
                    }
                }
                .focusRequester(requester)
                .onFocusChanged {
                    if (it.isFocused) {
                        holder[0] = true
                    } else if (holder[0]) {
                        finish(true)
                    }
                }
                .then(
                    if (!editing && editOnTap) {
                        Modifier.clickable(remember { MutableInteractionSource() }, indication = null) {
                            onEditingChange(true)
                        }
                    } else {
                        Modifier
                    },
                ),
        )
    }
}

/**
 * 对话框里的输入框，例如新建文件夹时输入名称。放在 [MochiDialog] 的 `content` 里，宽度会与按钮对齐。
 *
 * @param value 当前文字。
 * @param onValueChange 文字变化时调用。
 * @param placeholder 没有输入时显示的提示。
 * @param secure 是否隐藏输入内容，用于密码。
 * @param autoFocus 对话框打开后是否自动弹出键盘。
 * @param error 错误说明，显示在输入框下方。
 * @param keyboardOptions 键盘类型和回车键的作用。
 * @param keyboardActions 按下键盘操作键时执行的动作。
 */
@Composable
public fun MochiDialogTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    secure: Boolean = false,
    autoFocus: Boolean = true,
    error: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    colors: MochiTextFieldColors = MochiTextFieldDefaults.colors(
        container = MochiTheme.colorScheme.run { if (isDark) surfaceContainerHighest else surfaceContainerHigh },
    ),
) {
    val requester = remember { FocusRequester() }
    if (autoFocus) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            requester.requestFocus()
        }
    }
    // 对话框内容的左右边距是 24dp，按钮离卡片边 14dp：输入框两边各伸出 10dp，和按钮一样宽
    val outset = 24.dp - MochiDialogDefaults.ButtonInset
    MochiTextField(
        value,
        onValueChange,
        modifier
            .padding(top = 8.dp)
            .layout { measurable, constraints ->
                val o = outset.roundToPx()
                val p = measurable.measure(
                    constraints.copy(
                        minWidth = (constraints.minWidth + o * 2).coerceAtMost(constraints.maxWidth + o * 2),
                        maxWidth = constraints.maxWidth + o * 2,
                    ),
                )
                layout((p.width - o * 2).coerceAtLeast(0), p.height) { p.place(-o, 0) }
            }
            .focusRequester(requester),
        placeholder = placeholder,
        secure = secure,
        error = error,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        colors = colors,
    )
}

/**
 * 验证码输入框，每一位数字占一格。支持粘贴和系统自动填充短信验证码。
 *
 * @param value 已经输入的数字。
 * @param onValueChange 输入变化时调用。
 * @param length 验证码位数。
 * @param error 是否显示为错误状态。
 * @param shakeTrigger 这个值变化时，整排格子左右晃动一次。
 * @param onComplete 输满 [length] 位时调用，可以在这里自动提交。
 */
@Composable
public fun MochiCodeField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    length: Int = 6,
    enabled: Boolean = true,
    error: Boolean = false,
    shakeTrigger: Any? = null,
    onComplete: (String) -> Unit = {},
    colors: MochiTextFieldColors = MochiTextFieldDefaults.colors(),
) {
    var focused by remember { mutableStateOf(false) }
    val haptics = ui.feice.mochi.utils.rememberMochiHaptics()
    val shake = rememberMochiShake(shakeTrigger)
    val needsShakeLayer by remember(shake) { derivedStateOf { shake.value != 0f } }
    val bringer = rememberFieldBringer(focused)
    val currentOnComplete by rememberUpdatedState(onComplete)
    val cellShape = remember { MochiRoundedRectangle(14.dp) }
    val dialogCaret = LocalMochiDialogCaretVisible.current
    val bodyStyle = MochiTheme.textStyles.body
    val digitStyle = remember(bodyStyle) {
        bodyStyle.copy(
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            fontFeatureSettings = "tnum",
        )
    }
    BasicTextField(
        value = TextFieldValue(value, TextRange(value.length)),
        onValueChange = { v ->
            val d = v.text.filter(Char::isDigit).take(length)
            if (d != value) {
                val completedNow = d.length == length && value.length < length
                onValueChange(d)
                if (completedNow) haptics.confirm()
                if (d.length == length) currentOnComplete(d)
            }
        },
        enabled = enabled,
        singleLine = true,
        textStyle = TextStyle(color = Color.Transparent),
        cursorBrush = SolidColor(Color.Unspecified),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
        modifier = modifier
            .fillMaxWidth()
            .mochiFieldBringer(bringer)
            .then(if (needsShakeLayer) Modifier.graphicsLayer { translationX = shake.value.dp.toPx() } else Modifier)
            .onFocusChanged { focused = it.isFocused },
        decorationBox = { inner ->
            Box {
                // 真正的输入框藏在格子下面：只负责接键盘和焦点
                Box(Modifier.matchParentSize().alpha(0f)) { inner() }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in 0 until length) {
                        val active = focused && enabled && (i == value.length || (value.length == length && i == length - 1))
                        val ringState = animateFloatAsState(
                            if (active) 1f else 0f,
                            MochiMotionTokens.lineFade,
                            label = "cellRing",
                        )
                        val borderCache = remember { G2PathCache() }
                        val fill = if (error) colors.errorContainer else colors.container
                        val borderColor = if (error) colors.error else colors.cursor
                        Box(
                            Modifier
                                .weight(1f)
                                .widthIn(max = 56.dp)
                                .heightIn(min = 56.dp)
                                .background(fill, cellShape)
                                .drawWithContent {
                                    drawContent()
                                    val rAlpha = (borderColor.alpha * ringState.value).coerceIn(0f, 1f)
                                    if (rAlpha > 0.005f) {
                                        val w = 2.dp.toPx()
                                        val rect = Rect(w / 2f, w / 2f, size.width - w / 2f, size.height - w / 2f)
                                        val path = borderCache.get(rect, (14.dp.toPx() - w / 2f).coerceAtLeast(0f), 1f)
                                        drawPath(path, borderColor.copy(alpha = 1f), alpha = rAlpha, style = Stroke(w))
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            MochiBlurCrossfade(
                                value.getOrNull(i),
                                transition = ui.feice.mochi.effect.content.MochiBlurTransitions.Appear,
                            ) { c ->
                                if (c != null) {
                                    Text(
                                        c.toString(),
                                        style = digitStyle,
                                        color = if (error) colors.error else colors.content,
                                    )
                                }
                            }
                            if (active && i == value.length) {
                                CodeCaret(colors.cursor) { dialogCaret?.value != false }
                            }
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun CodeCaret(color: Color, isCaretVisible: () -> Boolean) {
    val reduce = mochiReduceMotion()
    val caret = if (reduce) {
        null
    } else {
        val blink = rememberInfiniteTransition(label = "caret")
        blink.animateFloat(
            1f,
            0f,
            infiniteRepeatable(
                keyframes {
                    durationMillis = 1000
                    1f at 0
                    1f at 450
                    0f at 550
                    0f at 950
                },
                RepeatMode.Restart,
            ),
            label = "caretAlpha",
        )
    }
    Box(
        Modifier
            .size(width = 2.dp, height = 26.dp)
            .graphicsLayer { this.alpha = if (isCaretVisible()) (caret?.value ?: 1f) else 0f }
            .background(color, CircleShape),
    )
}

private val BulletPasswordTransformation = PasswordVisualTransformation('•')
