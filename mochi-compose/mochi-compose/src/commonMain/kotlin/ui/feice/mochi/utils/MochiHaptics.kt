// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** 触感档位。Rich 额外反馈打开操作，Off 关闭全部触感。 */
public enum class MochiHapticProfile {
    IosLike,
    Rich,
    Off,
}

// Android 端直接使用 View，保留原构造器的 JVM 签名。
internal expect open class HapticTarget

@Composable
internal expect fun currentHapticTarget(): HapticTarget?

internal expect fun HapticTarget.performMochiHaptic(type: HapticFeedbackType)

/** 按触感档位向宿主发送反馈。 */
@Stable
public class MochiHaptics internal constructor(private val view: HapticTarget?, private val profile: MochiHapticProfile) {
    private var lastTickAt = 0L

    /** 打开菜单时的轻触反馈，仅 Rich 档启用。 */
    public fun tapOpen() {
        if (profile != MochiHapticProfile.Rich) return
        view?.performMochiHaptic(HapticFeedbackType.ContextClick)
    }

    /** 长按手势成立时触发反馈。 */
    public fun longPress() {
        if (profile == MochiHapticProfile.Off) return
        view?.performMochiHaptic(HapticFeedbackType.LongPress)
    }

    /** 滚过刻度时触发反馈，同一实例内两次反馈至少间隔 24 ms。 */
    public fun tick() {
        if (profile == MochiHapticProfile.Off) return
        val now = SystemClock.uptimeMillis()
        if (now - lastTickAt < TickGapMillis) return
        lastTickAt = now
        view?.performMochiHaptic(HapticFeedbackType.SegmentTick)
    }

    /** 操作确认或选中状态发生变化时触发反馈。 */
    public fun confirm() {
        if (profile == MochiHapticProfile.Off) return
        view?.performMochiHaptic(HapticFeedbackType.Confirm)
    }

    /** 越过会改变松手结果的手势阈值时触发反馈。 */
    public fun threshold() {
        if (profile == MochiHapticProfile.Off) return
        view?.performMochiHaptic(HapticFeedbackType.GestureThresholdActivate)
    }

    /** 操作被拒绝时触发反馈。 */
    public fun reject() {
        if (profile == MochiHapticProfile.Off) return
        view?.performMochiHaptic(HapticFeedbackType.Reject)
    }

    /** 提供无需宿主的静默实现。 */
    public companion object {
        /** 所有方法均不发送触感反馈，适用于关闭触感或宿主不支持触感的情况。 */
        public val NoOp: MochiHaptics = MochiHaptics(view = null, profile = MochiHapticProfile.Off)
    }
}

private const val TickGapMillis = 24L

/**
 * 创建并记住震动反馈。设备或平台不支持时，调用它不会有任何效果。
 *
 * @param profile 震动的强弱风格。
 */
@Composable
public fun rememberMochiHaptics(profile: MochiHapticProfile = MochiHapticProfile.IosLike): MochiHaptics {
    val view = currentHapticTarget()
    return remember(view, profile) {
        if (profile == MochiHapticProfile.Off || view == null) MochiHaptics.NoOp else MochiHaptics(view, profile)
    }
}
