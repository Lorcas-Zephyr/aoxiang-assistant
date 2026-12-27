// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import ui.feice.mochi.utils.MochiHapticProfile

/** 纵向滑块的默认尺寸。 */
public object MochiVerticalSliderDefaults {
    /** 纵向滑块的默认轨道总高度。 */
    public val Height: Dp = 180.dp

    /** 纵向滑块的默认触控宽度。 */
    public val Width: Dp = 44.dp
}

/**
 * 竖向滑块，向上增大、向下减小，适合均衡器或放在画面侧边的音量调节。
 * 用 `Modifier.height` 设置长度。一般的设置页用横向的 [MochiSlider]。
 *
 * @param value 当前值，应在 [valueRange] 内。
 * @param onValueChange 拖动时持续调用。
 * @param valueRange 数值范围。
 * @param steps 两端之间的停顿点数量。`0` 表示可以停在任意位置。
 * @param origin 从哪个值开始填充，用于有正负的调节。传 `null` 时从最小值开始。
 * @param detents 需要特别标出的值，拖到附近会轻轻吸住。只在 [steps] 为 `0` 时有效。
 * @param onValueChangeFinished 手指松开后调用。
 * @param gel 圆钮移动时拉长的程度。`0f` 表示不变形。
 * @param hapticProfile 到达两端和经过刻度时的震动方式。
 */
@Composable
public fun MochiVerticalSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    origin: Float? = null,
    detents: List<Float> = emptyList(),
    onValueChangeFinished: (() -> Unit)? = null,
    colors: MochiSliderColors = MochiSliderDefaults.colors(),
    gel: Float = 0.6f,
    hapticProfile: MochiHapticProfile = MochiHapticProfile.IosLike,
) {
    // 旋转整套局部坐标，拖动方向判断、点击范围和拇指用同一条轴。竖向的大小方向与文字方向无关。
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, LocalMochiHostControls provides null) {
        MochiSlider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier
                .width(MochiVerticalSliderDefaults.Width)
                .height(MochiVerticalSliderDefaults.Height)
                .layout { measurable, constraints ->
                    val child = measurable.measure(Constraints.fixed(constraints.maxHeight, constraints.maxWidth))
                    layout(child.height, child.width) {
                        child.placeWithLayer(0, child.width) {
                            transformOrigin = TransformOrigin(0f, 0f)
                            rotationZ = -90f
                        }
                    }
                },
            enabled = enabled,
            valueRange = valueRange,
            steps = steps,
            origin = origin,
            detents = detents,
            onValueChangeFinished = onValueChangeFinished,
            colors = colors,
            gel = gel,
            hapticProfile = hapticProfile,
        )
    }
}
