// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.theme

import android.annotation.SuppressLint
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext

/** Android 12+ 的系统取色种子（system_accent1 的 500 色阶）；更老的系统返回 null */
@SuppressLint("LocalContextGetResourceValueCall") // 换壁纸取色会触发配置变化，按 uiMode 与实际系统色值缓存，避免软键盘/分屏等无关配置变化重算配色
@Composable
internal actual fun systemSeedColor(): Color? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val context = LocalContext.current
    val uiMode = LocalConfiguration.current.uiMode
    val accentArgb = context.getColor(android.R.color.system_accent1_500)
    return remember(context, uiMode, accentArgb) { Color(accentArgb) }
}
