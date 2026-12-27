// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

internal actual typealias HapticTarget = View

@Composable
internal actual fun currentHapticTarget(): HapticTarget? = LocalView.current.nativeView.takeUnless { it.isInEditMode }

internal actual fun HapticTarget.performMochiHaptic(type: HapticFeedbackType) {
    if (isInEditMode) return
    val constant = when (type) {
        HapticFeedbackType.ContextClick -> HapticFeedbackConstants.CONTEXT_CLICK

        HapticFeedbackType.LongPress -> HapticFeedbackConstants.LONG_PRESS

        HapticFeedbackType.SegmentTick -> HapticFeedbackConstants.CLOCK_TICK

        HapticFeedbackType.Confirm -> confirmConstant()

        HapticFeedbackType.GestureThresholdActivate -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
        } else {
            confirmConstant()
        }

        HapticFeedbackType.Reject -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }

        else -> return
    }
    performHapticFeedback(constant)
}

private fun confirmConstant(): Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
    HapticFeedbackConstants.CONFIRM
} else {
    HapticFeedbackConstants.CONTEXT_CLICK
}
