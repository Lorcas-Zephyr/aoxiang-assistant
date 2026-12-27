// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.runtime.Composable
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.semantics.SemanticsOwner

internal fun windowSemanticsOwners(window: ComposeWindow): List<SemanticsOwner> = window.semanticsOwners

/** 原生窗口把侧键当普通指针事件送进场景，标题栏脚手架上的修饰符已经处理。 */
@Suppress("UNUSED_PARAMETER")
@Composable
internal fun WindowSideButtonBackEffect(window: ComposeWindow?, state: MochiWindowBackState) = Unit
