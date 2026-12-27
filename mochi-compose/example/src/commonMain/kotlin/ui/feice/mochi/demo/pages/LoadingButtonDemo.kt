// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiLoadingButton
import ui.feice.mochi.demo.tr

/** 加载按钮：带文字和只有转圈两种 */
@Composable
internal fun LoadingButtonDemo(modifier: Modifier = Modifier) {
    var sending by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    LaunchedEffect(sending) {
        if (sending) {
            delay(WorkMillis)
            sending = false
        }
    }
    LaunchedEffect(refreshing) {
        if (refreshing) {
            delay(WorkMillis)
            refreshing = false
        }
    }
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MochiLoadingButton(
            onClick = { sending = true },
            text = tr("获取验证码", "Get code", "Obtener código"),
            loading = sending,
            loadingText = tr("正在发送", "Sending", "Enviando"),
        )
        MochiLoadingButton(
            onClick = { refreshing = true },
            text = tr("检查更新", "Check for updates", "Buscar actualizaciones"),
            loading = refreshing,
            style = MochiButtonStyle.Tonal,
        )
    }
}

private const val WorkMillis = 2000L
