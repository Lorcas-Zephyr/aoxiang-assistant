// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import ui.feice.mochi.platform.readBundledResource

// 网页画布读不到系统字体，必须自带。每个字族只有一个可变字重文件，每个字重用 FontVariation 取对应的 wght。
private fun variableFamily(name: String, vararg weights: Int): FontFamily = FontFamily(
    weights.map { weight ->
        Font(
            identity = "$name-$weight",
            getData = { readBundledResource("files/font/$name.ttf") },
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        )
    },
)

internal val demoSans by lazy { variableFamily("noto_sans", 400, 500, 600, 700) }

internal val demoSerif by lazy { variableFamily("noto_serif", 400, 700) }

internal val demoMono by lazy {
    FontFamily(Font(identity = "noto_mono", getData = { readBundledResource("files/font/noto_mono.otf") }))
}
