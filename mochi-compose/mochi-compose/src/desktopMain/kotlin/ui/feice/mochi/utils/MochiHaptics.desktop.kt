// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

internal actual open class HapticTarget(val feedback: HapticFeedback)

@Composable
internal actual fun currentHapticTarget(): HapticTarget? {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { HapticTarget(feedback) }
}

internal actual fun HapticTarget.performMochiHaptic(type: HapticFeedbackType) {
    feedback.performHapticFeedback(type)
}
