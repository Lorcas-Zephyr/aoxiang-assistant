// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

@file:Suppress("ktlint:compose:modifier-missing-check")

package ui.feice.mochi.starter

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import ui.feice.mochi.material3.M3Slider
import ui.feice.mochi.material3.M3Switch

// M3 组件文档开头的最小用法。文档里的片段取自 snippet 标记之间，由 check_docs.py 核对是否一致。

@Composable
internal fun M3SwitchSnippet() {
    // snippet: m3-switch
    var wifi by rememberSaveable { mutableStateOf(true) }

    M3Switch(
        checked = wifi,
        onCheckedChange = { wifi = it },
    )
    // end snippet
}

@Composable
internal fun M3SliderSnippet() {
    // snippet: m3-slider
    var volume by rememberSaveable { mutableFloatStateOf(0.6f) }

    M3Slider(
        value = volume,
        onValueChange = { volume = it },
    )
    // end snippet
}
