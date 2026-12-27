// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkiaFont
import ui.feice.mochi.nativewin.nativeResourceBytes

// Inter 的九档字重共用一个可变字体文件，首次解析时才读取。
private val interBytes by lazy { nativeResourceBytes("font/nothing_inter.ttf") }
private val dotBytes by lazy { nativeResourceBytes("font/nothing_dot.otf") }

@OptIn(ExperimentalTextApi::class)
internal actual fun nothingInterFont(weight: FontWeight, settings: FontVariation.Settings): Font = SkiaFont(
    identity = "mochi-nothing-inter-${weight.weight}",
    getData = { interBytes },
    weight = weight,
    variationSettings = settings,
)

@OptIn(ExperimentalTextApi::class)
internal actual fun nothingDotFont(): Font = SkiaFont(
    identity = "mochi-nothing-dot",
    getData = { dotBytes },
    variationSettings = FontVariation.Settings(),
)
