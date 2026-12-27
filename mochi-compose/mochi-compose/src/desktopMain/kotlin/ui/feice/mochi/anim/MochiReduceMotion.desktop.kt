// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import kotlin.coroutines.CoroutineContext

@Composable
internal actual fun systemMotionDisabled(): Boolean = rememberCoroutineScope().coroutineContext.motionDisabled()

internal actual fun CompositionLocalConsumerModifierNode.isNodeMotionDisabled(): Boolean =
    node.coroutineScope.coroutineContext.motionDisabled()

private fun CoroutineContext.motionDisabled(): Boolean = (this[MotionDurationScale]?.scaleFactor ?: 1f) <= 0f
