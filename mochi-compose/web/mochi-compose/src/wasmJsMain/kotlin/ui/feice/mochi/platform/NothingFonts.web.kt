// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font as SkiaFont
import ui.feice.mochi.platform.readBundledResource

private val interBytes by lazy { readBundledResource("font/nothing_inter.ttf") }
private val dotBytes by lazy { readBundledResource("font/doto.ttf") }

@OptIn(ExperimentalTextApi::class)
internal actual fun nothingInterFont(weight: FontWeight, settings: FontVariation.Settings): Font = SkiaFont(
    identity = "mochi-nothing-inter-${weight.weight}",
    getData = { interBytes },
    weight = weight,
    variationSettings = settings,
)

/** Ndot 没有再分发授权，网页上用字宽相同的开源点阵字体 Doto。 */
@OptIn(ExperimentalTextApi::class)
internal actual fun nothingDotFont(): Font = SkiaFont(
    identity = "mochi-doto",
    getData = { dotBytes },
    variationSettings = FontVariation.Settings(),
)
