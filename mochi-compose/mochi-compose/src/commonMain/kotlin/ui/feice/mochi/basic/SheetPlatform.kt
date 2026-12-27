// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.runtime.Composable
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** 动画被别的动画 / 拖动打断时不往外抛（返回 false），协程真被取消时照常抛出 */
internal suspend fun interruptible(block: suspend () -> Unit): Boolean = try {
    block()
    true
} catch (c: CancellationException) {
    currentCoroutineContext().ensureActive()
    false
}

internal expect val defaultSheetBackdropShrink: Boolean

@Composable
internal expect fun TransparentSheetNavigationBar()

@Composable
internal expect fun HideNavBarWhileFloating(state: MochiSheetState)

@Composable
internal expect fun ComposerTextToolbar(modifier: androidx.compose.ui.Modifier, content: @Composable () -> Unit)
