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
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.random.Random
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonDefaults
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.DemoLanguage
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.DemoIcon
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.DemoSection
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.elapsedMillis
import ui.feice.mochi.demo.tr
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurText
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiCounterText
import ui.feice.mochi.effect.content.MochiDrawIcon
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.content.MochiRollText
import ui.feice.mochi.effect.content.MochiRoomVisibility
import ui.feice.mochi.effect.content.MochiStreamingText
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.content.mochiShift
import ui.feice.mochi.theme.LocalContentColor
import ui.feice.mochi.theme.MochiTheme

/** 内容变换：图标变形、文字模糊替换、计数器、流式文字、景深切换 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContentPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    // 提升到列表外，按单调时钟推进：滚出屏幕不停表，进后台暂停
    var running by rememberSaveable { mutableStateOf(false) }
    var baseSeconds by rememberSaveable { mutableLongStateOf(0L) }
    var startedAtMs by rememberSaveable { mutableLongStateOf(0L) }
    var seconds by rememberSaveable { mutableLongStateOf(0L) }
    LaunchedEffect(running, windowFocused) {
        if (!running || !windowFocused) return@LaunchedEffect
        while (true) {
            val elapsedMs = (elapsedMillis() - startedAtMs).coerceAtLeast(0L)
            seconds = baseSeconds + elapsedMs / 1000L
            delay(1000L - (elapsedMs % 1000L))
        }
    }

    DemoPanelsPage(entry, modifier) {
        panel(key = "icons") {
            DemoSection(tr("图标")) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    IconCycle(
                        listOf(DemoIcons.PLUS, DemoIcons.CLOSE, DemoIcons.CHECK),
                        tr("切换加号、叉号和对勾图标", "Cycle plus, cross and checkmark icons", "Alternar los iconos de suma, equis y verificación"),
                    )
                    IconCycle(
                        listOf(DemoIcons.SUN, DemoIcons.MOON),
                        tr("切换太阳和月亮图标", "Cycle sun and moon icons", "Alternar los iconos de sol y luna"),
                    )
                    IconCycle(
                        listOf(DemoIcons.VOLUME_LOW, DemoIcons.VOLUME_HIGH),
                        tr("切换音量图标", "Cycle volume icons", "Alternar los iconos de volumen"),
                    )
                    IconCycle(
                        listOf(DemoIcons.HEART, DemoIcons.STAR),
                        tr("切换爱心和星星图标", "Cycle heart and star icons", "Alternar los iconos de corazón y estrella"),
                    )
                }
                var drawn by rememberSaveable { mutableStateOf(true) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (icon in listOf(DemoIcons.CHECK, DemoIcons.HEART, DemoIcons.STAR, DemoIcons.WIFI)) {
                        MochiDrawIcon(icon.vector(), drawn, tint = cs.primary, size = 40.dp)
                    }
                }
                MochiButton({ drawn = !drawn }, Modifier.align(Alignment.CenterHorizontally), style = MochiButtonStyle.Tonal) {
                    MochiBlurText(if (drawn) tr("擦掉") else tr("画出"))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    val bounceExamples = listOf(
                        DemoIcons.BELL to tr("弹跳铃铛图标", "Bounce bell icon", "Hacer rebotar la campana"),
                        DemoIcons.HEART to tr("弹跳爱心图标", "Bounce heart icon", "Hacer rebotar el corazón"),
                        DemoIcons.MIC to tr("弹跳麦克风图标", "Bounce microphone icon", "Hacer rebotar el micrófono"),
                        DemoIcons.CAMERA to tr("弹跳相机图标", "Bounce camera icon", "Hacer rebotar la cámara"),
                    )
                    for ((icon, description) in bounceExamples) {
                        var taps by rememberSaveable { mutableIntStateOf(0) }
                        MochiIconButton({ taps++ }, Modifier.semantics { contentDescription = description }, size = 56.dp) {
                            Glyph(icon, LocalContentColor.current, size = 28, modifier = Modifier.mochiBounce(taps.takeIf { it > 0 }))
                        }
                    }
                }
            }
        }
        panel(key = "blur-text") {
            DemoSection(tr("文字模糊替换")) {
                val states = remember { listOf(tr("未连接"), tr("正在连接…"), tr("已连接")) }
                var i by rememberSaveable { mutableIntStateOf(0) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Wi-Fi", style = ts.body)
                    Spacer(Modifier.width(8.dp))
                    MochiBlurText(states[i], style = ts.body.copy(fontWeight = FontWeight.SemiBold))
                    Spacer(Modifier.weight(1f))
                    MochiButton({ i = (i + 1) % states.size }, style = MochiButtonStyle.Tonal) { Text(tr("下一个")) }
                }
                var phase by rememberSaveable { mutableIntStateOf(0) }
                LaunchedEffect(phase) {
                    if (phase == 1) {
                        delay(1200)
                        phase = 2
                    } else if (phase == 2) {
                        delay(1600)
                        phase = 0
                    }
                }
                MochiButton({ if (phase == 0) phase = 1 }, Modifier.align(Alignment.CenterHorizontally)) {
                    val icon = when (phase) {
                        0 -> DemoIcons.SHARE
                        1 -> DemoIcons.PULSE
                        else -> DemoIcons.CHECK
                    }
                    MochiMorphIcon(icon.vector(), tint = LocalContentColor.current, size = 20.dp)
                    MochiBlurText(listOf(tr("发送"), tr("发送中…"), tr("已发送"))[phase])
                }
            }
        }
        panel(key = "visibility") {
            DemoSection(tr("出现与消失")) {
                var shown by rememberSaveable { mutableStateOf(true) }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("收件箱"), style = ts.body)
                    MochiRoomVisibility(shown) {
                        Text(
                            tr("3 条新消息"),
                            style = ts.footnote.copy(fontWeight = FontWeight.SemiBold),
                            color = cs.onPrimary,
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .background(cs.primary, MochiTheme.shapes.full)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    Glyph(DemoIcons.CHEVRON_RIGHT, cs.onSurfaceVariant, Modifier.padding(start = 4.dp), size = 17)
                    Spacer(Modifier.weight(1f))
                }
                MochiButton({ shown = !shown }, Modifier.align(Alignment.CenterHorizontally), style = MochiButtonStyle.Tonal) {
                    MochiBlurText(if (shown) tr("隐藏新消息") else tr("显示新消息"))
                }
            }
        }
        panel(key = "shift") {
            DemoSection(tr("换位置", "Changing places", "Cambio de lugar")) {
                var sort by rememberSaveable { mutableIntStateOf(0) }
                MochiSegmentedControl(
                    items = listOf(
                        tr("从北到南", "North to south", "De norte a sur"),
                        tr("从暖到冷", "Warm to cold", "De cálido a frío"),
                    ).toImmutableList(),
                    selectedIndex = sort,
                    onSelect = { sort = it },
                )
                Column(Modifier.fillMaxWidth()) {
                    for (city in if (sort == 0) CityWeather else CityWeather.sortedByDescending { it.second }) {
                        key(city.second) {
                            Row(Modifier.mochiShift().fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(city.first(), style = ts.body)
                                Spacer(Modifier.weight(1f))
                                Text("${city.second}°", style = ts.body, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        panel(key = "roll") {
            DemoSection(tr("前后翻动", "Back and forth", "Atrás y adelante")) {
                var day by rememberSaveable { mutableIntStateOf(2) }
                var forward by remember { mutableStateOf(true) }
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    MochiIconButton(
                        {
                            forward = false
                            day--
                        },
                        Modifier.semantics { contentDescription = tr("前一天", "Previous day", "Día anterior") },
                        enabled = day > 0,
                    ) { Glyph(DemoIcons.BACK, LocalContentColor.current, size = 20) }
                    MochiRollText(Weekdays[day](), style = ts.headlineSmall, forward = forward)
                    MochiIconButton(
                        {
                            forward = true
                            day++
                        },
                        Modifier.semantics { contentDescription = tr("后一天", "Next day", "Día siguiente") },
                        enabled = day < Weekdays.lastIndex,
                    ) { Glyph(DemoIcons.CHEVRON_RIGHT, LocalContentColor.current, size = 20) }
                }
            }
        }
        panel(key = "counter") {
            DemoSection(tr("数字计数器")) {
                var n by rememberSaveable { mutableLongStateOf(128L) }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    val counterStyle = ts.displayLarge.copy(fontFeatureSettings = "tnum")
                    MochiCounterText(n, style = counterStyle)
                }
                MochiButtonGroup(Modifier.fillMaxWidth()) {
                    MochiButton({ n = (n - 1).coerceAtLeast(0) }, Modifier.weight(1f), style = MochiButtonStyle.Glass) { Text("−1") }
                    MochiButton({ n += 1 }, Modifier.weight(1f), style = MochiButtonStyle.Glass) { Text("+1") }
                    MochiButton({
                        n = Random.nextLong(0, 100_000)
                    }, Modifier.weight(1f), style = MochiButtonStyle.ProminentGlass) { Text(tr("随机")) }
                }
                val locale = Locale.forLanguageTag(DemoLanguage.locale.tag)
                val price = remember(locale) {
                    NumberFormat.getCurrencyInstance(locale).apply {
                        currency = Currency.getInstance("CNY")
                        minimumFractionDigits = 0
                        maximumFractionDigits = 0
                    }
                }
                var cents by rememberSaveable { mutableLongStateOf(129_900L) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("合计"), style = ts.body)
                    Spacer(Modifier.weight(1f))
                    MochiCounterText(cents, style = ts.body.copy(fontWeight = FontWeight.SemiBold), format = {
                        price.format(it / 100)
                    })
                    Spacer(Modifier.padding(start = 12.dp))
                    MochiButton({
                        cents += Random.nextLong(5_000, 400_000) * if (Random.nextBoolean()) 1 else -1
                    }, style = MochiButtonStyle.Tonal) {
                        Text(tr("改价"))
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("计时"), style = ts.body)
                    Spacer(Modifier.weight(1f))
                    MochiCounterText(seconds, style = ts.body.copy(fontWeight = FontWeight.SemiBold), format = {
                        "%02d:%02d".format(
                            locale,
                            it / 60,
                            it % 60,
                        )
                    })
                    Spacer(Modifier.padding(start = 12.dp))
                    MochiButton({
                        if (running) {
                            baseSeconds = seconds
                            running = false
                        } else {
                            baseSeconds = seconds
                            startedAtMs = elapsedMillis()
                            running = true
                        }
                    }, style = MochiButtonStyle.Tonal) { MochiBlurText(if (running) tr("暂停") else tr("开始")) }
                }
            }
        }
        panel(key = "expandable") {
            DemoSection(tr("可展开的长文字", "Expandable text", "Texto desplegable"), container = false) { ExpandableTextDemo() }
        }
        panel(key = "fly-in") {
            DemoSection(tr("流式文字")) {
                val script = listOf(
                    tr("周四下午", "We meet", "Nos vemos"),
                    tr("周四下午三点开会，", "We meet Thursday at 3 pm", "Nos vemos el jueves a las tres"),
                    tr(
                        "周四下午三点开会，地点是二楼。",
                        "We meet Thursday at 3 pm on the second floor.",
                        "Nos vemos el jueves a las tres en la segunda planta.",
                    ),
                )
                var step by rememberSaveable { mutableIntStateOf(-1) }
                var corrected by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(step) {
                    if (step in 0 until script.size - 1) {
                        delay(420)
                        step++
                    }
                }
                val line = when {
                    step < 0 -> ""
                    corrected -> script[step].replace(tr("二楼", "second", "segunda"), tr("三楼", "third", "tercera"))
                    else -> script[step]
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(cs.surfaceVariant, MochiTheme.shapes.medium)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    MochiStreamingText(line, style = ts.body)
                }
                MochiButtonGroup(Modifier.fillMaxWidth()) {
                    MochiButton({
                        corrected = false
                        step = 0
                    }, Modifier.weight(1f), style = MochiButtonStyle.ProminentGlass) { Text(tr("播放", "Play", "Iniciar")) }
                    MochiButton(
                        { corrected = !corrected },
                        Modifier.weight(1f),
                        enabled = step == script.lastIndex,
                        style = MochiButtonStyle.Glass,
                    ) { Text(tr("更正", "Correct", "Corregir")) }
                    MochiButton(
                        { step = -1 },
                        Modifier.weight(1f),
                        enabled = step >= 0,
                        style = MochiButtonStyle.Glass,
                        behavior = MochiButtonDefaults.behavior(fuseGroup = "clear"),
                    ) { Text(tr("清空")) }
                }
            }
        }
        panel(key = "depth") {
            DemoSection(tr("景深切换")) {
                val steps = remember {
                    listOf(
                        listOf(tr("你"), tr("呢"), tr("那"), tr("年", "E", "E")),
                        listOf(tr("你"), tr("尼"), tr("泥"), tr("逆")),
                        listOf(tr("你会"), tr("你还"), tr("你好"), tr("你和")),
                        listOf(tr("你哈"), tr("你还"), tr("你好"), tr("尼哈")),
                        listOf(tr("你好"), tr("拟好"), tr("你号"), tr("泥好")),
                    )
                }
                var k by rememberSaveable { mutableIntStateOf(0) }
                val firstDepth = remember { MochiBlurTransitions.Depth.copy(blur = 4.dp) }
                FlowRow(
                    Modifier
                        .fillMaxWidth()
                        .background(cs.surfaceVariant, MochiTheme.shapes.medium)
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    steps[k].forEachIndexed { i, word ->
                        MochiBlurCrossfade(
                            word,
                            Modifier.padding(horizontal = 10.dp),
                            transition = if (i == 0) firstDepth else MochiBlurTransitions.Depth,
                        ) { Text(it, style = ts.body) }
                    }
                }
                MochiButtonGroup(Modifier.fillMaxWidth()) {
                    MochiButton({
                        k = (k + 1) % steps.size
                    }, Modifier.weight(1f), style = MochiButtonStyle.ProminentGlass) { Text(tr("打下一个字母")) }
                    MochiButton({ k = 0 }, Modifier.weight(1f), style = MochiButtonStyle.Glass) { Text(tr("重来")) }
                }
            }
        }
    }
}

/** 点一下变形到下一个图标 */
@Composable
private fun IconCycle(icons: List<DemoIcon>, description: String) {
    var i by rememberSaveable { mutableIntStateOf(0) }
    MochiIconButton({ i = (i + 1) % icons.size }, Modifier.semantics { contentDescription = description }, size = 56.dp) {
        MochiMorphIcon(icons[i].vector(), tint = LocalContentColor.current, size = 28.dp)
    }
}

private val CityWeather: List<Pair<() -> String, Int>> = listOf(
    { tr("哈尔滨", "Harbin", "Harbin") } to -16,
    { tr("北京", "Beijing", "Pekín") } to 2,
    { tr("杭州", "Hangzhou", "Hangzhou") } to 9,
    { tr("昆明", "Kunming", "Kunming") } to 15,
    { tr("广州", "Guangzhou", "Cantón") } to 21,
)

private val Weekdays: List<() -> String> = listOf(
    { tr("周日", "Sunday", "Domingo") },
    { tr("周一", "Monday", "Lunes") },
    { tr("周二", "Tuesday", "Martes") },
    { tr("周三", "Wednesday", "Miércoles") },
    { tr("周四", "Thursday", "Jueves") },
    { tr("周五", "Friday", "Viernes") },
    { tr("周六", "Saturday", "Sábado") },
)
