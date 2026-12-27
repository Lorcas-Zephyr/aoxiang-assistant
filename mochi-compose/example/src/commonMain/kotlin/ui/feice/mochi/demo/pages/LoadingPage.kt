// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiActivityIndicator
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiDownloadButton
import ui.feice.mochi.basic.MochiDownloadState
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiProgressBar
import ui.feice.mochi.basic.MochiProgressRing
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.MochiSkeleton
import ui.feice.mochi.basic.MochiTaskProgressCard
import ui.feice.mochi.basic.MochiWavyProgressBar
import ui.feice.mochi.basic.MochiWavyProgressRing
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoPhotoImage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.demoPhoto
import ui.feice.mochi.demo.common.rememberDemoPhotos
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiTheme

/** 加载与进度：转圈、进度环、进度条、骨架占位等。 */
@Composable
fun LoadingPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    DemoPanelsPage(entry, modifier) {
        panel {
            DemoSection(tr("转圈")) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MochiActivityIndicator(size = 20.dp)
                    MochiActivityIndicator(size = 36.dp)
                    Box(
                        Modifier.size(56.dp).background(cs.inverseSurface, MochiRoundedRectangle(16.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiActivityIndicator(size = 28.dp, color = cs.inverseOnSurface)
                    }
                    MochiActivityIndicator(size = 28.dp, color = cs.primary)
                }
                Box(
                    Modifier.fillMaxWidth().height(180.dp).background(cs.scrim.copy(alpha = 0.12f), MochiRoundedRectangle(20.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        Modifier
                            .size(124.dp)
                            .background(cs.surfaceContainerHighest, MochiRoundedRectangle(24.dp)),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MochiActivityIndicator(size = 36.dp, color = cs.onSurface)
                        Spacer(Modifier.height(12.dp))
                        Text(tr("正在同步"), style = ts.subhead, color = cs.onSurface)
                    }
                }
            }
        }
        panel {
            DemoSection(tr("按钮里的加载")) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    DemoPhotoImage(StoreCover[0], rememberDemoPhotos(StoreCover), Modifier.size(56.dp).clip(MochiRoundedRectangle(14.dp)))
                    Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                        Text(tr("Mochi 相册"), style = ts.body, color = cs.onSurface, maxLines = 1)
                        Text(tr("照片与视频"), style = ts.footnote, color = cs.onSurfaceVariant, maxLines = 1)
                    }
                    DownloadButton()
                }
                LoadingButton(Modifier.align(Alignment.CenterHorizontally))
            }
            DemoSection(tr("进度")) {
                AutoProgressDemo()
                StorageBar()
            }
        }
        panel {
            DemoSection(
                title = tr("波浪进度"),
            ) {
                WavyProgressDemo()
            }
        }
        panel { TransferCard() }
        panel {
            DemoSection(tr("骨架占位")) {
                var loading by rememberSaveable { mutableStateOf(true) }
                var round by rememberSaveable { mutableIntStateOf(0) }
                LaunchedEffect(round) {
                    loading = true
                    delay(1800)
                    loading = false
                }
                repeat(3) { i ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        MochiSkeleton(loading, shape = MochiCapsule) {
                            Box(
                                Modifier.size(
                                    40.dp,
                                ).background(listOf(cs.primaryContainer, cs.secondaryContainer, cs.tertiaryContainer)[i], MochiCapsule),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MochiSkeleton(loading) { Text(listOf(tr("小明"), tr("设计组"), tr("妈妈"))[i], style = ts.body, color = cs.onSurface) }
                            MochiSkeleton(loading) {
                                Text(listOf(tr("今晚吃什么？"), tr("评审改到明天下午"), tr("到家了吗"))[i], style = ts.footnote, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
                MochiButton({ round++ }, Modifier.align(Alignment.CenterHorizontally), style = MochiButtonStyle.Tonal) { Text(tr("重新加载")) }
            }
        }
    }
}

private enum class TransferPhase { Connecting, Sending, Cancelled, Complete }

private const val FileSizeMb = 192

/** 传输任务卡片 */
@Composable
private fun TransferCard() {
    var phase by rememberSaveable { mutableStateOf(TransferPhase.Sending) }
    var sent by rememberSaveable { mutableIntStateOf(72) }
    LaunchedEffect(phase) {
        when (phase) {
            TransferPhase.Connecting -> {
                delay(1200)
                if (phase == TransferPhase.Connecting) phase = TransferPhase.Sending
            }

            TransferPhase.Sending -> {
                while (phase == TransferPhase.Sending && sent < FileSizeMb) {
                    delay(500)
                    if (phase == TransferPhase.Sending) sent = (sent + 2).coerceAtMost(FileSizeMb)
                }
                if (sent == FileSizeMb) phase = TransferPhase.Complete
            }

            TransferPhase.Cancelled, TransferPhase.Complete -> Unit
        }
    }
    val running = phase == TransferPhase.Sending || phase == TransferPhase.Connecting
    val action = if (running) {
        tr("取消传输", "Cancel transfer", "Cancelar transferencia")
    } else {
        tr("重新发送", "Send again", "Volver a enviar")
    }
    MochiTaskProgressCard(
        title = tr(
            "城市声音档案_春季录音_傍晚的渡口与最后一班轮船_立体声原始录音.wav",
            "City sound archive_Spring_Ferry landing at dusk and the last boat_Stereo master.wav",
            "Archivo sonoro urbano_Primavera_El muelle al anochecer y el último barco_Original estéreo.wav",
        ),
        progress = if (phase == TransferPhase.Connecting) null else sent.toFloat() / FileSizeMb,
        status = when (phase) {
            TransferPhase.Connecting -> tr("正在连接", "Connecting", "Conectando")
            TransferPhase.Sending -> tr("正在发送", "Sending", "Enviando")
            TransferPhase.Cancelled -> tr("已取消", "Cancelled", "Cancelada")
            TransferPhase.Complete -> tr("已发送", "Sent", "Enviado")
        },
        rate = if (phase == TransferPhase.Sending) "4 MB/s" else null,
    ) {
        MochiIconButton(
            onClick = {
                if (running) {
                    phase = TransferPhase.Cancelled
                } else {
                    sent = 0
                    phase = TransferPhase.Connecting
                }
            },
            modifier = Modifier.semantics { contentDescription = action },
        ) {
            MochiMorphIcon((if (running) DemoIcons.CLOSE else DemoIcons.REFRESH).vector())
        }
    }
}

private enum class Download { Get, Waiting, Loading, Open }

/** App Store 的「获取」按钮：获取 → 等待 → 下载 → 打开 */
@Composable
private fun DownloadButton() {
    val cs = MochiTheme.colorScheme
    var state by rememberSaveable { mutableStateOf(Download.Get) }
    var progress by rememberSaveable { mutableFloatStateOf(0f) }
    LaunchedEffect(state) {
        when (state) {
            Download.Waiting -> {
                delay(1200)
                progress = 0f
                state = Download.Loading
            }

            Download.Loading -> {
                while (progress < 1f) {
                    delay(40)
                    progress = (progress + 0.012f).coerceAtMost(1f)
                }
                delay(250)
                state = Download.Open
            }

            else -> Unit
        }
    }
    MochiDownloadButton(
        state = when (state) {
            Download.Get -> MochiDownloadState.Idle
            Download.Waiting -> MochiDownloadState.Waiting
            Download.Loading -> MochiDownloadState.Loading(progress)
            Download.Open -> MochiDownloadState.Done
        },
        label = tr("获取"),
        doneLabel = tr("打开"),
        onClick = {
            state = when (state) {
                Download.Get -> Download.Waiting
                Download.Waiting, Download.Loading -> Download.Get
                Download.Open -> Download.Get
            }
        },
    )
}

/** 自动推进的进度演示，窗口失焦时暂停 */
@Composable
private fun AutoProgressDemo() {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val active = LocalWindowInfo.current.isWindowFocused
    var p by rememberSaveable { mutableFloatStateOf(0f) }
    var bar by rememberSaveable { mutableFloatStateOf(0.35f) }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            delay(60)
            p = if (p >= 1f) 0f else (p + 0.012f).coerceAtMost(1f)
        }
    }
    LaunchedEffect(active) {
        if (!active) return@LaunchedEffect
        while (true) {
            delay(1200)
            bar = if (bar > 0.9f) 0.1f else bar + 0.2f
        }
    }
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MochiProgressRing(p)
        MochiProgressRing(null)
        MochiProgressRing(p, size = 56.dp, strokeWidth = 6.dp) {
            Text(
                "${(p * 100).roundToInt()}%",
                style = ts.footnote.copy(fontFeatureSettings = "tnum"),
                color = cs.onSurface,
            )
        }
        MochiProgressRing(p, size = 44.dp, strokeWidth = 4.dp, color = cs.tertiary)
    }
    MochiProgressBar(bar, height = 4.dp)
    MochiProgressBar(color = cs.tertiary)
}

/** iOS 储存空间条 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StorageBar() {
    val cs = MochiTheme.colorScheme
    val parts = remember(cs.primary, cs.tertiary, cs.secondary, cs.outline) {
        listOf(
            Triple(tr("照片"), 0.32f, cs.primary),
            Triple(tr("应用"), 0.22f, cs.tertiary),
            Triple(tr("系统"), 0.14f, cs.secondary),
            Triple(tr("其他"), 0.08f, cs.outline),
        )
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(12.dp)
                .clip(MochiCapsule)
                .background(cs.surfaceContainerHighest),
        ) {
            parts.forEach { (_, w, c) ->
                Box(Modifier.weight(w).height(12.dp).background(c))
                Box(Modifier.width(1.5.dp).height(12.dp).background(cs.surfaceContainerLowest))
            }
            Spacer(Modifier.weight(0.24f))
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            parts.forEach { (label, _, c) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).background(c, MochiCapsule))
                    Spacer(Modifier.width(5.dp))
                    Text(label, style = MochiTheme.textStyles.footnote, color = cs.onSurfaceVariant)
                }
            }
        }
    }
}

private enum class Submit { Idle, Busy, Done }

/** 按钮里的加载：提交 → 转圈 → 已提交 → 恢复 */
@Composable
private fun LoadingButton(modifier: Modifier = Modifier) {
    var state by rememberSaveable { mutableStateOf(Submit.Idle) }
    LaunchedEffect(state) {
        when (state) {
            Submit.Busy -> {
                delay(1500)
                state = Submit.Done
            }

            Submit.Done -> {
                delay(1200)
                state = Submit.Idle
            }

            Submit.Idle -> Unit
        }
    }
    MochiButton({ if (state == Submit.Idle) state = Submit.Busy }, modifier) {
        MochiBlurCrossfade(state) { s ->
            val on = MochiTheme.colorScheme.onPrimary
            when (s) {
                Submit.Idle -> Text(tr("提交"), color = on)

                Submit.Busy -> Row(verticalAlignment = Alignment.CenterVertically) {
                    MochiActivityIndicator(size = 18.dp, color = on)
                    Spacer(Modifier.width(8.dp))
                    Text(tr("提交中"), color = on)
                }

                Submit.Done -> Text(tr("已提交"), color = on)
            }
        }
    }
}

private val WavyPresetValues = floatArrayOf(0.25f, 0.60f, 1.00f)
private val WavyPresetLabels = persistentListOf("25%", "60%", "100%")

@Composable
private fun WavyProgressDemo() {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    var active by rememberSaveable { mutableStateOf(true) }
    var presetIndex by rememberSaveable { mutableIntStateOf(1) }
    val progress = WavyPresetValues[presetIndex.coerceIn(0, WavyPresetValues.lastIndex)]
    val percent = (progress * 100f).roundToInt().toLong()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MochiWavyProgressRing(
                progress = progress,
                active = active,
                size = 64.dp,
                strokeWidth = 4.5.dp,
            ) {
                MochiCounterText(
                    value = percent,
                    style = ts.footnote,
                    color = cs.onSurface,
                    format = { "$it%" },
                )
            }
            MochiWavyProgressRing(
                progress = null,
                active = active,
                size = 52.dp,
                color = cs.tertiary,
            )
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MochiWavyProgressBar(
                progress = progress,
                active = active,
            )
            MochiWavyProgressBar(
                progress = null,
                active = active,
                color = cs.tertiary,
            )
        }

        MochiSegmentedControl(
            selectedIndex = presetIndex,
            onSelect = { presetIndex = it },
            items = WavyPresetLabels,
            modifier = Modifier.fillMaxWidth(),
        )

        MochiButtonGroup(Modifier.fillMaxWidth()) {
            MochiButton(
                onClick = { active = true },
                modifier = Modifier.weight(1f),
                style = if (active) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
            ) {
                Text(tr("运行"))
            }
            MochiButton(
                onClick = { active = false },
                modifier = Modifier.weight(1f),
                style = if (!active) MochiButtonStyle.Filled else MochiButtonStyle.Tonal,
            ) {
                Text(tr("暂停"))
            }
        }
    }
}

private val StoreCover = listOf(demoPhoto("macarons"))
