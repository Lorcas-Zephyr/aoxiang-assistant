// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable

/**
 * 屏幕四个角的圆角半径，单位为像素，用来让页面动画与屏幕形状一致。
 * 屏幕是直角或系统没有提供时为 0。
 *
 * @property topLeft 左上角。
 * @property topRight 右上角。
 * @property bottomRight 右下角。
 * @property bottomLeft 左下角。
 */
@Immutable
public data class MochiScreenCorners(val topLeft: Float, val topRight: Float, val bottomRight: Float, val bottomLeft: Float) {
    /** 提供没有圆角时的屏幕几何。 */
    public companion object {
        /** 直角屏幕。 */
        public val None: MochiScreenCorners = MochiScreenCorners(0f, 0f, 0f, 0f)
    }
}

/** 读取当前屏幕的圆角，旋转屏幕后会更新。Android 12 以下无法读取，返回 [MochiScreenCorners.None]。 */
@Composable
public fun rememberMochiScreenCorners(): MochiScreenCorners = rememberPlatformScreenCorners()
