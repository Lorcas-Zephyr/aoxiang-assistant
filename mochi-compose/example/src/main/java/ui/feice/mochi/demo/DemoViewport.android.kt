// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import kotlin.math.roundToInt

internal const val supportsTabletPreview = true

/** 系统开发者选项中的最小宽度。输入法弹出时不根据键盘剩余高度重新判断。 */
@Composable
internal fun systemSmallestWidth(): Int {
    val config = LocalConfiguration.current
    if (config.smallestScreenWidthDp > 0) return config.smallestScreenWidthDp
    val size = LocalWindowInfo.current.containerSize
    return (minOf(size.width, size.height) / LocalDensity.current.density).roundToInt()
}

@Composable
internal fun DemoViewport(layout: DemoLayout, widthOverride: Int?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // 分开两套导航状态，避免把手机路由栈当成平板卡片栈。
    key(layout) {
        val config = LocalConfiguration.current
        val density = LocalDensity.current
        val size = LocalWindowInfo.current.containerSize
        val custom = widthOverride?.takeIf { it in SmallestWidthRange && size.width > 0 && size.height > 0 }
        val scale = if (custom != null) minOf(size.width, size.height).toFloat() / custom else density.density
        val effectiveDensity = remember(density, scale) { Density(scale, density.fontScale) }
        val effectiveConfig = remember(config, custom, size, scale) {
            if (custom == null) {
                config
            } else {
                Configuration(config).apply {
                    screenWidthDp = (size.width / scale).roundToInt()
                    screenHeightDp = (size.height / scale).roundToInt()
                    smallestScreenWidthDp = custom
                    densityDpi = (scale * 160f).roundToInt()
                }
            }
        }
        CompositionLocalProvider(
            LocalDensity provides effectiveDensity,
            LocalConfiguration provides effectiveConfig,
        ) {
            Box(modifier.fillMaxSize()) { content() }
        }
    }
}
