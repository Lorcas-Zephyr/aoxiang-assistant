// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.ui.text.font.FontFamily

// 安卓直接用手机的系统字体。Windows 没有合适的中文字体，才在桌面端打包 Noto。
internal val demoSans: FontFamily = FontFamily.Default

internal val demoSerif: FontFamily = FontFamily.Serif

internal val demoMono: FontFamily = FontFamily.Monospace
