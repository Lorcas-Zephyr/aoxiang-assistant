// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkiaFont

// Inter 的九档字重共用一个可变字体文件，首次解析时才读取。
private val interBytes by lazy { readFont("font/nothing_inter.ttf") }
private val dotBytes by lazy { readFont("font/nothing_dot.otf") }

private fun readFont(path: String): ByteArray {
    val stream = NothingColors::class.java.classLoader.getResourceAsStream(path)
    return checkNotNull(stream) { "Missing Mochi Nothing font: $path" }.use { it.readBytes() }
}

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
