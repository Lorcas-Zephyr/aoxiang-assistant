// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import ui.feice.mochi.anim.MochiMotionTokens
import ui.feice.mochi.basic.parts.MochiGlyphs
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurTransition
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.mochiAnimateHeight
import ui.feice.mochi.effect.elastic.mochiPressDeform
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.LocalMochiGlassDark
import ui.feice.mochi.effect.glass.MochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassContent
import ui.feice.mochi.effect.glass.mochiGlassOverflow
import ui.feice.mochi.navigation.mochiNavOccluder
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiConcentric
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.emphasized
import ui.feice.mochi.utils.BackHandler

private enum class ComposerTrailingMode { Send, Secondary, DisabledSend }

/**
 * 聊天页底部的消息输入栏，左侧是附件按钮，中间是会随内容变高的输入框，右侧是发送按钮。
 * 普通表单里的输入用 [MochiTextField]。
 *
 * 输入内容和附件面板的开关状态都由调用方保存。附件面板和软键盘不会同时出现，打开一个会收起另一个。
 *
 * ```kotlin
 * var draft by rememberSaveable { mutableStateOf("") }
 * MochiComposerBar(
 *     value = draft,
 *     onValueChange = { draft = it },
 *     onSend = { send(draft); draft = "" },
 * )
 * ```
 *
 * @param value 输入框里的文字。
 * @param onValueChange 文字变化时调用。
 * @param onSend 点击发送按钮，或按下键盘上的发送键时调用。发送后由调用方清空 [value]。
 * @param placeholder 没有输入时显示的提示。
 * @param maxLines 输入框最多长到几行，再多就在框内滚动。
 * @param canSend 是否可以发送。默认要求有文字；允许只发附件时，由调用方决定。
 * @param trayExpanded 附件面板是否打开。
 * @param onTrayExpandedChange 需要打开或关闭附件面板时调用。传入后左侧会显示「+」按钮。
 * @param backdrop 玻璃外观使用的背景内容，通常由外层页面自动提供。
 * @param replyBanner 输入框顶部的引用内容，可以用 [MochiComposerReplyBanner]。
 * @param attachmentsRow 输入框里待发送附件的预览。
 * @param leadingButton 自定义左侧按钮，代替默认的「+」。
 * @param secondaryAction 没有内容可发送时显示在右侧的按钮，例如语音输入。传 `null` 时显示不可用的发送按钮。
 * @param attachmentTray 附件面板的内容，在输入栏下方展开。
 */
@Composable
public fun MochiComposerBar(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String = "发消息…",
    maxLines: Int = 6,
    canSend: Boolean = value.isNotBlank(),
    trayExpanded: Boolean = false,
    onTrayExpandedChange: ((Boolean) -> Unit)? = null,
    backdrop: MochiBackdrop? = LocalMochiBackdrop.current,
    colors: MochiComposerBarColors = MochiComposerBarDefaults.colors(),
    replyBanner: (@Composable () -> Unit)? = null,
    attachmentsRow: (@Composable () -> Unit)? = null,
    leadingButton: (@Composable () -> Unit)? = null,
    secondaryAction: (@Composable () -> Unit)? = null,
    attachmentTray: (@Composable () -> Unit)? = null,
) {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    var focused by remember { mutableStateOf(false) }

    BackHandler(enabled = trayExpanded && onTrayExpandedChange != null) {
        onTrayExpandedChange?.invoke(false)
    }

    var fieldState by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val lastExternal = remember { arrayOf(value) }
    val externalChanged = lastExternal[0] != value
    val currentField = when {
        fieldState.text == value -> fieldState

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
        if (fieldState != currentField) fieldState = currentField
    }

    var lastReplyBanner by remember { mutableStateOf(replyBanner) }
    if (replyBanner != null) lastReplyBanner = replyBanner

    var lastAttachmentsRow by remember { mutableStateOf(attachmentsRow) }
    if (attachmentsRow != null) lastAttachmentsRow = attachmentsRow

    val materials = MochiTheme.materials
    val controlGlass = materials.controlGlass
    val platterGlass = materials.controlGlass ?: materials.bar
    val alpha = if (enabled) 1f else MochiDefaults.DisabledAlpha
    val platterCorner = MochiComposerBarDefaults.PlatterCornerRadius
    val bannerCorner = MochiConcentric.inner(platterCorner, MochiComposerBarDefaults.BannerInset)
    val bannerShape = remember(bannerCorner) { MochiRoundedRectangle(bannerCorner) }
    val platterShape = remember(platterCorner) { MochiRoundedRectangle(platterCorner) }
    val trayShape = remember { MochiRoundedRectangle(24.dp) }
    val bringer = rememberFieldBringer(focused)
    val density = LocalDensity.current
    val bodyStyle = MochiTheme.textStyles.body
    val lineHeight = with(density) {
        bodyStyle.lineHeight.takeIf { it.isSpecified }?.toDp() ?: bodyStyle.fontSize.toDp() * 1.3f
    }
    val textVerticalPad = ((MochiComposerBarDefaults.PlatterMinHeight - lineHeight) / 2).coerceAtLeast(8.dp)

    val trailingMode = when {
        canSend -> ComposerTrailingMode.Send
        secondaryAction != null -> ComposerTrailingMode.Secondary
        else -> ComposerTrailingMode.DisabledSend
    }
    val glassOverflow = mochiGlassOverflow()
    val trailingTransition = remember(glassOverflow) {
        MochiBlurTransition(blur = 6.dp, scale = 0.72f, enter = MochiMotionTokens.Pop, overflow = glassOverflow)
    }

    Column(
        modifier
            .fillMaxWidth()
            .mochiNavOccluder()
            .mochiFieldBringer(bringer)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .then(if (alpha < 1f) Modifier.graphicsLayer { this.alpha = alpha } else Modifier)
            .padding(
                horizontal = MochiComposerBarDefaults.HorizontalPadding,
                vertical = MochiComposerBarDefaults.VerticalPadding,
            ),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(MochiComposerBarDefaults.ItemSpacing),
        ) {
            if (leadingButton != null) {
                Box(Modifier.padding(bottom = 2.dp)) { leadingButton() }
            } else if (onTrayExpandedChange != null) {
                ComposerExpandButton(
                    expanded = trayExpanded,
                    enabled = enabled,
                    glass = controlGlass,
                    backdrop = backdrop,
                    colors = colors,
                    modifier = Modifier.padding(bottom = 2.dp),
                    onClick = {
                        val next = !trayExpanded
                        if (next) {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                        onTrayExpandedChange(next)
                    },
                )
            }

            ComposerPlatterSurface(
                glass = platterGlass,
                backdrop = backdrop,
                colors = colors,
                shape = platterShape,
                modifier = Modifier.weight(1f),
            ) { useGlass ->
                val glassDark = LocalMochiGlassDark.current
                val defaultOnSurface = MochiTheme.colorScheme.onSurface
                val resolvedTextColor = if (useGlass && colors.text == defaultOnSurface) {
                    MochiGlassContent.label(glassDark)
                } else {
                    colors.text
                }
                val resolvedPlaceholderColor = if (useGlass && colors.text == defaultOnSurface) {
                    MochiGlassContent.secondary(glassDark)
                } else {
                    colors.placeholder
                }
                val resolvedDividerColor = if (useGlass) MochiGlassContent.separator(glassDark) else colors.divider
                val resolvedTextStyle = remember(bodyStyle, resolvedTextColor) { bodyStyle.copy(color = resolvedTextColor) }

                Column(Modifier.fillMaxWidth().mochiAnimateHeight(platterShape)) {
                    MochiBlurVisibility(visible = replyBanner != null, contentAlignment = Alignment.TopStart) {
                        Column(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = MochiComposerBarDefaults.BannerInset,
                                        end = MochiComposerBarDefaults.BannerInset,
                                        top = MochiComposerBarDefaults.BannerInset,
                                        bottom = 4.dp,
                                    )
                                    .background(colors.bannerContainer, bannerShape)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                            ) { lastReplyBanner?.invoke() }
                            Spacer(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(0.5.dp).background(resolvedDividerColor))
                        }
                    }

                    MochiBlurVisibility(visible = attachmentsRow != null, contentAlignment = Alignment.TopStart) {
                        Box(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 2.dp)) {
                            lastAttachmentsRow?.invoke()
                        }
                    }

                    ComposerTextToolbar(Modifier.fillMaxWidth()) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = MochiComposerBarDefaults.PlatterMinHeight)
                                .clickable(remember { MutableInteractionSource() }, indication = null, enabled = enabled) {
                                    focusRequester.requestFocus()
                                }
                                .padding(horizontal = 14.dp, vertical = textVerticalPad),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            FieldPlaceholder(
                                text = placeholder,
                                visible = currentField.text.isEmpty(),
                                style = bodyStyle,
                                color = resolvedPlaceholderColor,
                            )
                            MochiSelectionColors(colors.cursor) {
                                BasicTextField(
                                    value = currentField,
                                    onValueChange = { next ->
                                        fieldState = next
                                        if (next.text != value) onValueChange(next.text)
                                    },
                                    enabled = enabled,
                                    singleLine = maxLines == 1,
                                    maxLines = maxLines.coerceAtLeast(1),
                                    textStyle = resolvedTextStyle,
                                    cursorBrush = dialogAwareCaret(colors.cursor),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            if (enabled && canSend) {
                                                onSend()
                                            }
                                        },
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester)
                                        .onFocusChanged { state ->
                                            if (state.isFocused && !focused && trayExpanded) {
                                                onTrayExpandedChange?.invoke(false)
                                            }
                                            focused = state.isFocused
                                        },
                                )
                            }
                        }
                    }
                }
            }

            MochiBlurCrossfade(
                targetState = trailingMode,
                modifier = Modifier.padding(bottom = 2.dp).size(MochiComposerBarDefaults.ButtonSize),
                transition = trailingTransition,
                contentAlignment = Alignment.Center,
            ) { mode ->
                when (mode) {
                    ComposerTrailingMode.Send -> {
                        ComposerSendButton(
                            active = true,
                            enabled = enabled,
                            container = colors.sendContainer,
                            content = colors.sendContent,
                            glowColor = colors.glow,
                            onClick = onSend,
                        )
                    }

                    ComposerTrailingMode.Secondary -> {
                        Box(Modifier.size(MochiComposerBarDefaults.ButtonSize), contentAlignment = Alignment.Center) {
                            secondaryAction?.invoke()
                        }
                    }

                    ComposerTrailingMode.DisabledSend -> {
                        ComposerSendButton(
                            active = false,
                            enabled = false,
                            container = colors.disabledSendContainer,
                            content = colors.disabledSendContent,
                            glowColor = colors.glow,
                            onClick = {},
                            modifier = Modifier.graphicsLayer { this.alpha = 0.38f },
                        )
                    }
                }
            }
        }

        if (attachmentTray != null) {
            Box(Modifier.fillMaxWidth().mochiAnimateHeight(trayShape)) {
                MochiBlurVisibility(visible = trayExpanded, modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Box(Modifier.fillMaxWidth().padding(top = 10.dp)) { attachmentTray() }
                }
            }
        }
    }
}

/**
 * 输入框里的引用条，提示正在回复哪条消息。放在 [MochiComposerBar] 的 `replyBanner` 里。
 *
 * @param sender 被回复的人。
 * @param previewText 被回复消息的摘要，只显示一行。
 * @param onDismiss 点击关闭按钮、取消引用时调用。
 */
@Composable
public fun MochiComposerReplyBanner(sender: String, previewText: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val senderStyle = MochiTheme.textStyles.footnote.emphasized()
    val previewStyle = MochiTheme.textStyles.footnote

    Row(
        modifier.fillMaxWidth().height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Spacer(Modifier.width(3.dp).fillMaxHeight().background(cs.primary, MochiCapsule))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(sender, style = senderStyle, color = cs.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(previewText, style = previewStyle, color = cs.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Box(
            Modifier
                .size(28.dp)
                .mochiPressDeform()
                .semantics {
                    role = Role.Button
                    contentDescription = "取消回复"
                }
                .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            MochiGlyphs.Close(cs.onSurfaceVariant, size = 10.dp)
        }
    }
}
