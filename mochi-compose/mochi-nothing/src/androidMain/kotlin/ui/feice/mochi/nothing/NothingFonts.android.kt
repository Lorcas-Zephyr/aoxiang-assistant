// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.nothing

import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

@OptIn(ExperimentalTextApi::class)
internal actual fun nothingInterFont(weight: FontWeight, settings: FontVariation.Settings): Font =
    Font(R.font.nothing_inter, weight, variationSettings = settings)

internal actual fun nothingDotFont(): Font = Font(R.font.nothing_dot)
