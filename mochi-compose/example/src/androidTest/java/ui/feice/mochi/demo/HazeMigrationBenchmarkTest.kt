// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.graphics.Bitmap
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.Collections
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.collections.immutable.persistentListOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ui.feice.mochi.basic.MochiBarButton
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiReactionBar
import ui.feice.mochi.basic.MochiReactionItem
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.demo.theme.GlassPresetPage
import ui.feice.mochi.effect.glass.MochiVibrant
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.mask.MochiFadeEdges
import ui.feice.mochi.effect.mask.mochiFadeMask
import ui.feice.mochi.effect.mask.mochiProgressiveBlur
import ui.feice.mochi.ios.IosVibrancy
import ui.feice.mochi.ios.IosVibrancyLevel
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.navigation.MochiLazyCompactTitleScaffold
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiTabScaffold
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

@RunWith(AndroidJUnit4::class)
class HazeMigrationBenchmarkTest {
    @get:Rule
    val rule = ActivityScenarioRule(MainActivity::class.java)

    private val inst = InstrumentationRegistry.getInstrumentation()
    private val prefix: String
        get() = InstrumentationRegistry.getArguments().getString("shotPrefix") ?: "before"

    private data class Sample(val totalNs: Long, val cpuNs: Long, val gpuNs: Long, val swapNs: Long)

    private fun outDir(): File =
        File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "haze-migration").apply { mkdirs() }

    private fun shell(cmd: String) {
        val pfd = inst.uiAutomation.executeShellCommand(cmd)
        ParcelFileDescriptor.AutoCloseInputStream(pfd).use { it.readBytes() }
    }

    private fun saveShot(name: String) {
        inst.waitForIdleSync()
        SystemClock.sleep(350)
        val bmp = checkNotNull(inst.uiAutomation.takeScreenshot())
        val file = File(outDir(), "${prefix}_$name.png")
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        Log.i("HazeBench", "Saved screenshot: ${file.absolutePath}")
    }

    @Test
    fun runAll() {
        runBlurBenchmarks()
        captureVisualShots()
    }

    @Test
    fun benchOnly() {
        runBlurBenchmarks()
    }

    @Test
    fun shotsOnly() {
        captureVisualShots()
    }

    private fun runBlurBenchmarks() {
        val samples = Collections.synchronizedList(ArrayList<Sample>(512))
        val recording = AtomicBoolean(false)
        val metricsThread = HandlerThread("haze-frame-metrics").apply { start() }
        var window: Window? = null
        var periodNs = 16_666_667L

        val listener = Window.OnFrameMetricsAvailableListener { _, m, _ ->
            if (!recording.get()) return@OnFrameMetricsAvailableListener
            if (m.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val total = m.getMetric(FrameMetrics.TOTAL_DURATION)
            val cpu = m.getMetric(FrameMetrics.ANIMATION_DURATION).coerceAtLeast(0L) +
                m.getMetric(FrameMetrics.LAYOUT_MEASURE_DURATION).coerceAtLeast(0L) +
                m.getMetric(FrameMetrics.DRAW_DURATION).coerceAtLeast(0L) +
                m.getMetric(FrameMetrics.SYNC_DURATION).coerceAtLeast(0L) +
                m.getMetric(FrameMetrics.COMMAND_ISSUE_DURATION).coerceAtLeast(0L)
            val gpu = m.getMetric(FrameMetrics.GPU_DURATION).coerceAtLeast(0L)
            val swap = m.getMetric(FrameMetrics.SWAP_BUFFERS_DURATION).coerceAtLeast(0L)
            if (total > 0L) {
                samples += Sample(total, cpu, gpu, swap)
            }
        }

        rule.scenario.onActivity { act ->
            window = act.window
            @Suppress("DEPRECATION")
            val hz = act.windowManager.defaultDisplay.refreshRate
            if (hz > 1f) periodNs = (1e9 / hz).toLong()
            act.window.addOnFrameMetricsAvailableListener(listener, Handler(metricsThread.looper))
        }

        val lines = ArrayList<String>()
        lines += "period_ms=%.2f".format(Locale.US, periodNs / 1e6)

        fun measureScrollScenario(name: String, materials: MochiMaterials, content: @Composable (LazyListState) -> Unit) {
            val done = CountDownLatch(1)
            samples.clear()
            recording.set(false)
            rule.scenario.onActivity { act ->
                act.setContent {
                    key(name) {
                        MochiTheme(colors = iosColorScheme(isDark = false), materials = materials) {
                            val listState = rememberLazyListState(initialFirstVisibleItemIndex = 4)
                            content(listState)
                            LaunchedEffect(name) {
                                repeat(20) { withFrameNanos { } }
                                var dir = 1f
                                var moved = 0f
                                val maxSpan = 2600f
                                val step = 18f
                                listState.scroll {
                                    // 60 帧预热
                                    repeat(60) {
                                        withFrameNanos { }
                                        val consumed = scrollBy(dir * step)
                                        moved += kotlin.math.abs(consumed)
                                        if (moved >= maxSpan || kotlin.math.abs(consumed) < 1f) {
                                            dir = -dir
                                            moved = 0f
                                        }
                                    }
                                    samples.clear()
                                    recording.set(true)
                                    repeat(240) {
                                        withFrameNanos { }
                                        val consumed = scrollBy(dir * step)
                                        moved += kotlin.math.abs(consumed)
                                        if (moved >= maxSpan || kotlin.math.abs(consumed) < 1f) {
                                            dir = -dir
                                            moved = 0f
                                        }
                                    }
                                    recording.set(false)
                                }
                                repeat(4) { withFrameNanos { } }
                                done.countDown()
                            }
                        }
                    }
                }
            }
            done.await(60, TimeUnit.SECONDS)
            SystemClock.sleep(150)
            val line = formatStats(name, samples.toList(), periodNs)
            Log.i("HazeBench", line)
            lines += line
        }

        // 0. 对照组：实心渐隐顶栏（无模糊）+ 连续滚动
        measureScrollScenario(
            name = "0_scroll_solid_fade",
            materials = MochiMaterials(scrollEdge = MochiScrollEdge.of(MochiTopBarStyle.SolidFade)),
        ) { listState ->
            BenchScaffold("实心渐隐对照", listState)
        }

        // 1. 顶栏滚动渐变模糊（GradientBlur）+ 连续滚动
        measureScrollScenario(
            name = "1_scroll_topbar_gradient_blur",
            materials = MochiMaterials(scrollEdge = MochiScrollEdge.of(MochiTopBarStyle.GradientBlur)),
        ) { listState ->
            BenchScaffold("渐变模糊顶栏", listState)
        }

        // 2. 顶栏毛玻璃（Frosted）+ 连续滚动
        measureScrollScenario(
            name = "2_scroll_topbar_frosted",
            materials = MochiMaterials(scrollEdge = MochiScrollEdge.of(MochiTopBarStyle.Frosted)),
        ) { listState ->
            BenchScaffold("毛玻璃顶栏", listState)
        }

        // 3. 容器上下双边渐进模糊（mochiProgressiveBlur）+ 连续滚动
        measureScrollScenario(
            name = "3_scroll_progressive_blur_edges",
            materials = MochiMaterials(scrollEdge = null),
        ) { listState ->
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MochiDefaults.groupedBackground()),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .mochiFadeMask(MochiFadeEdges(top = 36.dp, bottom = 44.dp))
                        .mochiProgressiveBlur(MochiFadeEdges(top = 72.dp, bottom = 88.dp), blur = 12.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 72.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(120, key = { it }) { index ->
                        ColorfulRowCard(index)
                    }
                }
            }
        }

        // 4. 长按上下文菜单全屏背景模糊（ContextMenuBackdropVeil）反复开合
        run {
            samples.clear()
            recording.set(false)
            rule.scenario.onActivity { act ->
                act.setContent {
                    key("bench-ctx-menu") {
                        MochiTheme(
                            colors = iosColorScheme(isDark = false),
                            materials = mochiGlassMaterials(
                                MochiGlassDefaults.Regular,
                                scrollEdge = MochiScrollEdge.of(MochiTopBarStyle.Frosted),
                            ),
                        ) {
                            ContextMenuBenchScene()
                        }
                    }
                }
            }
            SystemClock.sleep(800)
            // 预热一次开合
            shell("input swipe 540 960 540 960 560")
            SystemClock.sleep(500)
            shell("input tap 120 220")
            SystemClock.sleep(500)

            samples.clear()
            recording.set(true)
            repeat(5) {
                shell("input swipe 540 960 540 960 560")
                SystemClock.sleep(520)
                shell("input tap 120 220")
                SystemClock.sleep(480)
            }
            recording.set(false)
            SystemClock.sleep(150)
            val line = formatStats("4_context_menu_backdrop_blur", samples.toList(), periodNs)
            Log.i("HazeBench", line)
            lines += line
        }

        // 5. 液态玻璃控件 + 顶栏渐变模糊融合滚动
        measureScrollScenario(
            name = "5_scroll_liquid_glass_plus_gradient_blur",
            materials = mochiGlassMaterials(
                MochiGlassDefaults.Regular,
                scrollEdge = MochiScrollEdge.of(MochiTopBarStyle.GradientBlur),
            ),
        ) { listState ->
            val tabs = remember {
                persistentListOf(
                    MochiTabItem("发现") { Glyph(DemoIcons.GRID, it, size = 22) },
                    MochiTabItem("效果") { Glyph(DemoIcons.EFFECTS, it, size = 22) },
                    MochiTabItem("导航") { Glyph(DemoIcons.NAVIGATION, it, size = 22) },
                )
            }
            MochiTabScaffold(
                items = tabs,
                collapseOnScroll = false,
                behavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true),
            ) {
                BenchScaffold("液态玻璃与渐变模糊", listState)
            }
        }

        rule.scenario.onActivity { window?.removeOnFrameMetricsAvailableListener(listener) }
        metricsThread.quitSafely()

        val metricsFile = File(outDir(), "metrics_$prefix.txt")
        metricsFile.writeText(lines.joinToString("\n") + "\n")
        Log.i("HazeBench", "Wrote metrics to ${metricsFile.absolutePath}")
    }

    private fun captureVisualShots() {
        // 1 & 2: 顶栏毛玻璃 & 渐变模糊（浅色 / 深色）
        for ((styleName, style) in listOf(
            "frosted" to MochiTopBarStyle.Frosted,
            "gradient" to MochiTopBarStyle.GradientBlur,
        )) {
            for ((modeName, dark) in listOf("light" to false, "dark" to true)) {
                val shotKey = "shot-topbar-$styleName-$modeName"
                val settled = CountDownLatch(1)
                rule.scenario.onActivity { act ->
                    act.setContent {
                        key(shotKey) {
                            MochiTheme(
                                colors = iosColorScheme(isDark = dark),
                                materials = mochiGlassMaterials(
                                    MochiGlassDefaults.Regular,
                                    scrollEdge = MochiScrollEdge.of(style),
                                ),
                            ) {
                                val listState = rememberLazyListState(
                                    initialFirstVisibleItemIndex = 1,
                                    initialFirstVisibleItemScrollOffset = 90,
                                )
                                BenchScaffold(
                                    title = if (style == MochiTopBarStyle.Frosted) "毛玻璃顶栏" else "渐变模糊顶栏",
                                    listState = listState,
                                )
                                LaunchedEffect(shotKey) {
                                    repeat(10) { withFrameNanos { } }
                                    settled.countDown()
                                }
                            }
                        }
                    }
                }
                settled.await(10, TimeUnit.SECONDS)
                saveShot("topbar_${styleName}_$modeName")
            }
        }

        // 3: 容器四边渐进模糊（浅色 / 深色）
        for ((modeName, scheme) in listOf(
            "light" to lightColorScheme(),
            "dark" to darkColorScheme(),
        )) {
            val shotKey = "shot-prog-$modeName"
            val settled = CountDownLatch(1)
            rule.scenario.onActivity { act ->
                act.setContent {
                    key(shotKey) {
                        MochiTheme(colors = scheme) {
                            ProgressiveBlurShotScene(scheme)
                            LaunchedEffect(shotKey) {
                                repeat(10) { withFrameNanos { } }
                                settled.countDown()
                            }
                        }
                    }
                }
            }
            settled.await(10, TimeUnit.SECONDS)
            saveShot("progressive_blur_$modeName")
        }

        // 4: 长按菜单全屏背景毛玻璃（浅色 / 深色）
        for ((modeName, dark) in listOf("light" to false, "dark" to true)) {
            val shotKey = "shot-ctx-$modeName"
            rule.scenario.onActivity { act ->
                act.setContent {
                    key(shotKey) {
                        MochiTheme(
                            colors = iosColorScheme(isDark = dark),
                            materials = mochiGlassMaterials(
                                MochiGlassDefaults.Regular,
                                scrollEdge = MochiScrollEdge.of(MochiTopBarStyle.Frosted),
                            ),
                        ) {
                            ContextMenuBenchScene()
                        }
                    }
                }
            }
            SystemClock.sleep(700)
            shell("input swipe 540 960 540 960 580")
            SystemClock.sleep(650)
            saveShot("context_menu_$modeName")
            shell("input tap 120 220")
            SystemClock.sleep(350)
        }

        // 5: 液态玻璃三档样式对照（标准 Regular / 毛玻璃 Frosted / 厚实 Thick）
        for ((modeName, dark) in listOf("light" to false, "dark" to true)) {
            val shotKey = "shot-glass-$modeName"
            val settled = CountDownLatch(1)
            rule.scenario.onActivity { act ->
                act.setContent {
                    key(shotKey) {
                        MochiTheme(
                            colors = iosColorScheme(isDark = dark),
                            materials = mochiGlassMaterials(MochiGlassDefaults.Regular),
                        ) {
                            MochiNavHost(rememberMochiNavigator("glass-preset")) {
                                GlassPresetPage()
                            }
                            LaunchedEffect(shotKey) {
                                repeat(10) { withFrameNanos { } }
                                settled.countDown()
                            }
                        }
                    }
                }
            }
            settled.await(10, TimeUnit.SECONDS)
            SystemClock.sleep(1600)
            saveShot("liquid_glass_presets_$modeName")
            SystemClock.sleep(1300)
        }

        // 6: MochiVibrant（带实时模糊 blur = 14.dp 与无模糊对照）
        rule.scenario.onActivity { act ->
            act.setContent {
                key("shot-vibrancy") {
                    MochiTheme(colors = iosColorScheme(isDark = false)) {
                        VibrancyShotScene()
                    }
                }
            }
        }
        SystemClock.sleep(900)
        saveShot("vibrancy_light")

        rule.scenario.onActivity { it.setContent { } }
    }

    private fun formatStats(name: String, list: List<Sample>, periodNs: Long): String {
        if (list.isEmpty()) return "$name | n=0"
        val totals = list.map { it.totalNs / 1e6 }.sorted()
        val works = list.map { (it.totalNs - it.swapNs).coerceAtLeast(0L) / 1e6 }.sorted()
        val cpus = list.map { it.cpuNs / 1e6 }.sorted()
        val gpus = list.map { it.gpuNs / 1e6 }.sorted()
        fun pct(sorted: List<Double>, p: Double): Double {
            val idx = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.lastIndex)
            return sorted[idx]
        }
        val jank16 = list.count { it.totalNs > periodNs }
        val jankWork16 = list.count { (it.totalNs - it.swapNs) > periodNs }
        return String.format(
            Locale.US,
            "%s | n=%d | total_ms p50=%.2f p90=%.2f p99=%.2f max=%.2f | work_ms p50=%.2f p90=%.2f p99=%.2f | cpu_ms p50=%.2f p90=%.2f p99=%.2f | gpu_ms p50=%.2f p90=%.2f p99=%.2f | jank_total=%.1f%% (%d/%d) jank_work=%.1f%% (%d/%d)",
            name,
            list.size,
            pct(totals, 0.50),
            pct(totals, 0.90),
            pct(totals, 0.99),
            totals.last(),
            pct(works, 0.50),
            pct(works, 0.90),
            pct(works, 0.99),
            pct(cpus, 0.50),
            pct(cpus, 0.90),
            pct(cpus, 0.99),
            pct(gpus, 0.50),
            pct(gpus, 0.90),
            pct(gpus, 0.99),
            jank16 * 100.0 / list.size,
            jank16,
            list.size,
            jankWork16 * 100.0 / list.size,
            jankWork16,
            list.size,
        )
    }
}

@Composable
private fun BenchScaffold(title: String, listState: LazyListState) {
    MochiLazyCompactTitleScaffold(
        title = title,
        subtitle = "120 项彩色卡片连续滚动",
        listState = listState,
        navigationIcon = { MochiBarButton("返回", onClick = {}) },
        actions = { MochiBarButton("操作", onClick = {}) },
    ) {
        items(120, key = { it }) { index ->
            ColorfulRowCard(index)
        }
    }
}

@Composable
private fun ColorfulRowCard(index: Int) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val palette = PaletteColors[index % PaletteColors.size]
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MochiRoundedRectangle(18.dp))
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(MochiRoundedRectangle(12.dp))
                .background(Brush.linearGradient(listOf(palette.first, palette.second))),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(16.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                "色彩图层卡片 #${index + 1}",
                style = ts.body.copy(fontWeight = FontWeight.SemiBold),
                color = cs.onSurface,
            )
            Text(
                "用于检验滚动边缘渐进模糊与底色过渡细节 ABC 123",
                style = ts.footnote,
                color = cs.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ProgressiveBlurShotScene(cs: MochiColorScheme) {
    val ts = MochiTheme.textStyles
    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text("渐进模糊对比", style = ts.navTitle, color = cs.onSurface)
        Box(
            Modifier
                .fillMaxWidth()
                .height(240.dp)
                .clip(MochiRoundedRectangle(24.dp))
                .background(Brush.linearGradient(listOf(cs.tertiaryContainer, cs.primaryContainer))),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .mochiFadeMask(MochiFadeEdges(top = 28.dp, bottom = 36.dp))
                    .mochiProgressiveBlur(MochiFadeEdges(top = 64.dp, bottom = 80.dp), blur = 8.dp)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(8) { i ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(PaletteColors[i % PaletteColors.size].first),
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "第 ${i + 1} 行渐进模糊与边缘渐隐示例文字",
                            style = ts.body,
                            color = cs.onPrimaryContainer,
                        )
                    }
                }
            }
        }

        Box(
            Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(MochiRoundedRectangle(24.dp))
                .background(cs.surfaceContainerLow),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .mochiProgressiveBlur(MochiFadeEdges(top = 56.dp, bottom = 72.dp), blur = 12.dp)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(4) { i ->
                    ColorfulRowCard(i + 2)
                }
            }
        }
    }
}

@Composable
private fun ContextMenuBenchScene() {
    val nav = rememberMochiNavigator("ctx")
    val menuItems = remember {
        listOf(
            MochiItem("回复消息", onClick = {}),
            MochiItem("拷贝文本", onClick = {}),
            MochiItem("置顶会话", onClick = {}),
            MochiItem("删除记录", destructive = true, onClick = {}),
        )
    }
    val reactions = remember {
        persistentListOf(
            MochiReactionItem("like", "赞") { Text("👍") },
            MochiReactionItem("heart", "心") { Text("❤️") },
            MochiReactionItem("laugh", "笑") { Text("😄") },
            MochiReactionItem("wow", "惊") { Text("😮") },
        )
    }
    MochiNavHost(nav) {
        MochiLazyCompactTitleScaffold(
            title = "长按预览背景模糊",
            navigationIcon = { MochiBarButton("返回", onClick = {}) },
        ) {
            item(key = "cards-top") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ColorfulRowCard(0)
                    ColorfulRowCard(1)
                }
            }
            item(key = "target") {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiContextMenu(
                        items = menuItems,
                        blurBackdrop = true,
                        cornerRadius = 22.dp,
                        accessory = { close ->
                            MochiReactionBar(
                                items = reactions,
                                onSelect = { close() },
                            )
                        },
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(MochiRoundedRectangle(22.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF3A7BD5), Color(0xFF3A6073))))
                                .padding(horizontal = 20.dp, vertical = 22.dp),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("长按此处展开上下文菜单", color = Color.White, style = MochiTheme.textStyles.navTitle)
                                Text("检查全屏 22dp 背景毛玻璃与压暗遮罩过渡", color = Color.White.copy(alpha = 0.85f))
                            }
                        }
                    }
                }
            }
            item(key = "cards-bottom") {
                MochiListSection(header = "背景列表详情") {
                    MochiListRow("无线局域网", value = "Mochi-5G", chevron = true, onClick = {})
                    MochiListRow("蓝牙", value = "已开启", chevron = true, onClick = {})
                    MochiListRow("专注模式", value = "工作", chevron = true, onClick = {})
                }
            }
            items(6, key = { "extra-$it" }) { idx ->
                ColorfulRowCard(idx + 3)
            }
        }
    }
}

@Composable
private fun VibrancyShotScene() {
    val photos = rememberPreloadedPhotos(listOf(R.drawable.photo_lemons, R.drawable.photo_jellyfish))
    val lemons = photos[R.drawable.photo_lemons]
    val jellyfish = photos[R.drawable.photo_jellyfish]
    val ts = MochiTheme.textStyles
    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .statusBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("MochiVibrant 实时模糊取色", style = ts.navTitle)
        for ((idx, bmp) in listOf(0 to lemons, 1 to jellyfish)) {
            val isDark = idx == 1
            val backdrop = rememberMochiBackdrop(if (isDark) Color.Black else Color.White)
            val matrix = IosVibrancy.label(IosVibrancyLevel.Secondary, isDark = isDark)
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(MochiRoundedRectangle(24.dp)),
            ) {
                Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                    if (bmp != null) {
                        Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
                MochiVibrant(
                    backdrop = backdrop,
                    matrix = matrix,
                    blur = 14.dp,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Secondary Vibrancy · 14dp Blur", style = ts.navTitle)
                        Text("文字与图标对底层背景做实时高斯模糊并套用 4×5 混合色矩阵", style = ts.subhead)
                    }
                }
            }
        }
    }
}

private val PaletteColors = listOf(
    Color(0xFFFF5F6D) to Color(0xFFFFC371),
    Color(0xFF36D1DC) to Color(0xFF5B86E5),
    Color(0xFF11998E) to Color(0xFF38EF7D),
    Color(0xFF8E2DE2) to Color(0xFF4A00E0),
    Color(0xFFF953C6) to Color(0xFFB91D73),
    Color(0xFF00B4DB) to Color(0xFF0083B0),
)
