// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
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
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.effect.content.MochiBlurPortal
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiProgressiveImage
import ui.feice.mochi.effect.content.createMochiBlurThumbnail
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme

/**
 * 12 个模糊整合组件的 FrameMetrics 性能基准测试：
 * 对每个组件分别采集「开启模糊」与「同动画无模糊对照」各 140 帧交互期间的 work_ms、cpu_ms、gpu_ms（P50 / P90 / P99）。
 */
@RunWith(AndroidJUnit4::class)
class BlurFxBenchmarkTest {
    @get:Rule
    val rule = ActivityScenarioRule(MainActivity::class.java)

    private data class Sample(val totalNs: Long, val cpuNs: Long, val gpuNs: Long, val swapNs: Long)

    private fun outDir(): File {
        val dl = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "blur-fx")
        if (dl.mkdirs() || dl.canWrite()) return dl
        return InstrumentationRegistry.getInstrumentation().targetContext.filesDir
    }

    @Test
    fun benchmarkAll12Components() {
        val samples = Collections.synchronizedList(ArrayList<Sample>(512))
        val recording = AtomicBoolean(false)
        val metricsThread = HandlerThread("blur-fx-frame-metrics").apply { start() }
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

        fun runScene(name: String, scene: @Composable (onStartRecord: () -> Unit, onFinishRecord: () -> Unit) -> Unit) {
            val done = CountDownLatch(1)
            samples.clear()
            recording.set(false)
            rule.scenario.onActivity { act ->
                act.setContent {
                    key(name) {
                        MochiTheme(colors = iosColorScheme(isDark = false), materials = MochiMaterials(scrollEdge = null)) {
                            scene(
                                {
                                    samples.clear()
                                    recording.set(true)
                                },
                                {
                                    recording.set(false)
                                    done.countDown()
                                },
                            )
                        }
                    }
                }
            }
            done.await(60, TimeUnit.SECONDS)
            SystemClock.sleep(120)
            val stat = formatStats(name, samples.toList(), periodNs)
            Log.i("BlurFxBench", stat)
            lines += stat
        }

        // VelocityBlur (ctrl vs blur)
        for (blurOn in listOf(false, true)) {
            val tag = if (blurOn) "02_velocity_blur" else "02_velocity_ctrl"
            runScene(tag) { start, end ->
                val listState = rememberLazyListState(initialFirstVisibleItemIndex = 6)
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MochiDefaults.groupedBackground())
                        .mochiVelocityBlur(listState, enabled = blurOn, maxBlur = 6.dp),
                ) {
                    items(120, key = { it }) { BenchRowCard(it) }
                }
                LaunchedEffect(Unit) {
                    repeat(20) { withFrameNanos { } }
                    var dir = 1f
                    var moved = 0f
                    listState.scroll {
                        repeat(35) {
                            withFrameNanos { }
                            val c = scrollBy(dir * 58f)
                            moved += abs(c)
                            if (moved > 2800f || abs(c) < 1f) {
                                dir = -dir
                                moved = 0f
                            }
                        }
                        start()
                        repeat(140) {
                            withFrameNanos { }
                            val c = scrollBy(dir * 58f)
                            moved += abs(c)
                            if (moved > 2800f || abs(c) < 1f) {
                                dir = -dir
                                moved = 0f
                            }
                        }
                    }
                    end()
                }
            }
        }

        // BlurPortal (ctrl vs blur)
        for (blurOn in listOf(false, true)) {
            val tag = if (blurOn) "04_blur_portal_blur" else "04_blur_portal_ctrl"
            runScene(tag) { start, end ->
                var step by remember { mutableIntStateOf(0) }
                Box(
                    Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiBlurPortal(
                        targetState = step,
                        maxBlur = if (blurOn) 14.dp else 0.dp,
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                    ) { s ->
                        BenchBackdropCards(count = 3 + (s % 2))
                    }
                }
                LaunchedEffect(Unit) {
                    repeat(20) { withFrameNanos { } }
                    step = 1
                    repeat(25) { withFrameNanos { } }
                    start()
                    repeat(5) { i ->
                        step = (i + 2) % 3
                        repeat(28) { withFrameNanos { } }
                    }
                    end()
                }
            }
        }

        // Lightbox (ctrl vs blur)
        for (blurOn in listOf(false, true)) {
            val tag = if (blurOn) "06_lightbox_blur" else "06_lightbox_ctrl"
            runScene(tag) { start, end ->
                val photos = rememberPreloadedPhotos(listOf(R.drawable.photo_jellyfish))
                val bmp = photos[R.drawable.photo_jellyfish]
                var drag by remember { mutableFloatStateOf(0f) }
                val backdrop = rememberMochiBackdrop()
                val lb = rememberMochiLightboxState()
                LaunchedEffect(Unit) { lb.open("p") }
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                        BenchBackdropCards()
                        Box(Modifier.size(80.dp).mochiLightboxSource(lb, "p"))
                    }
                    MochiLightbox(
                        state = lb,
                        backdrop = backdrop,
                        blurRadius = if (blurOn) 24.dp else 0.dp,
                        dragProgressOverride = { drag * 0.75f },
                    ) {
                        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
                OscillateDriver(start, end) { drag = it }
            }
        }

        // BlurRevealText (ctrl vs blur)
        for (blurOn in listOf(false, true)) {
            val tag = if (blurOn) "08_reveal_text_blur" else "08_reveal_text_ctrl"
            runScene(tag) { start, end ->
                var p by remember { mutableFloatStateOf(0f) }
                Box(
                    Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiBlurRevealText(
                        text = "多行逐字模糊揭示文字基准测试采样段落，检验分档桶合批渲染效率",
                        progress = { p },
                        unit = MochiBlurRevealUnit.Character,
                        maxBlur = if (blurOn) 10.dp else 0.dp,
                        style = MochiTheme.textStyles.titleLarge,
                    )
                }
                OscillateDriver(start, end) { p = it }
            }
        }

        // ProgressiveImage (ctrl vs blur)
        for (blurOn in listOf(false, true)) {
            val tag = if (blurOn) "11_progressive_image_blur" else "11_progressive_image_ctrl"
            runScene(tag) { start, end ->
                val photos = rememberPreloadedPhotos(listOf(R.drawable.photo_lemons))
                val bmp = photos[R.drawable.photo_lemons]
                val thumb = remember(bmp) { bmp?.createMochiBlurThumbnail(28) }
                var rev by remember { mutableFloatStateOf(0f) }
                Box(
                    Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    MochiProgressiveImage(
                        image = bmp,
                        thumbnail = thumb,
                        maxBlur = if (blurOn) 18.dp else 0.dp,
                        revealOverride = { rev },
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                    )
                }
                OscillateDriver(start, end) { rev = it }
            }
        }

        // 12. FocusLens (ctrl vs blur)
        for (blurOn in listOf(false, true)) {
            val tag = if (blurOn) "12_focus_lens_blur" else "12_focus_lens_ctrl"
            runScene(tag) { start, end ->
                val lens = rememberMochiFocusLensState(pinned = true, initialCenter = Offset(540f, 800f))
                MochiFocusLens(
                    state = lens,
                    lensSize = DpSize(148.dp, 148.dp),
                    backdropBlur = if (blurOn) 10.dp else 0.dp,
                    progressOverride = { 1f },
                    modifier = Modifier.fillMaxSize(),
                ) {
                    BenchBackdropCards(count = 7)
                }
                LaunchedEffect(Unit) {
                    repeat(20) { withFrameNanos { } }
                    repeat(30) { idx ->
                        withFrameNanos { }
                        val a = idx * 0.1f
                        lens.center = Offset(540f + cos(a) * 220f, 800f + sin(a) * 280f)
                    }
                    start()
                    repeat(140) { idx ->
                        withFrameNanos { }
                        val a = idx * 0.08f
                        lens.center = Offset(540f + cos(a) * 220f, 800f + sin(a) * 280f)
                    }
                    end()
                }
            }
        }

        rule.scenario.onActivity { window?.removeOnFrameMetricsAvailableListener(listener) }
        metricsThread.quitSafely()

        val content = lines.joinToString("\n") + "\n"
        val primary = File(outDir(), "metrics_blur_fx.txt")
        val target = try {
            primary.apply { writeText(content) }
        } catch (_: Throwable) {
            File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "metrics_blur_fx.txt").apply {
                writeText(content)
            }
        }
        Log.i("BlurFxBench", "Wrote metrics to ${target.absolutePath}")
    }

    private fun formatStats(name: String, list: List<Sample>, periodNs: Long): String {
        if (list.isEmpty()) return "$name | n=0"
        val works = list.map { (it.totalNs - it.swapNs).coerceAtLeast(0L) / 1e6 }.sorted()
        val cpus = list.map { it.cpuNs / 1e6 }.sorted()
        val gpus = list.map { it.gpuNs / 1e6 }.sorted()
        fun pct(sorted: List<Double>, p: Double): Double {
            val idx = ((sorted.size - 1) * p).toInt().coerceIn(0, sorted.lastIndex)
            return sorted[idx]
        }
        val jankWork = list.count { (it.totalNs - it.swapNs) > periodNs }
        return String.format(
            Locale.US,
            "%s | n=%d | work_ms p50=%.2f p90=%.2f p99=%.2f | cpu_ms p50=%.2f p90=%.2f p99=%.2f | gpu_ms p50=%.2f p90=%.2f p99=%.2f | jank_work=%.1f%% (%d/%d)",
            name,
            list.size,
            pct(works, 0.50),
            pct(works, 0.90),
            pct(works, 0.99),
            pct(cpus, 0.50),
            pct(cpus, 0.90),
            pct(cpus, 0.99),
            pct(gpus, 0.50),
            pct(gpus, 0.90),
            pct(gpus, 0.99),
            jankWork * 100.0 / list.size,
            jankWork,
            list.size,
        )
    }
}

@Composable
private fun OscillateDriver(onStart: () -> Unit, onEnd: () -> Unit, update: (Float) -> Unit) {
    val curStart by rememberUpdatedState(onStart)
    val curEnd by rememberUpdatedState(onEnd)
    val curUpdate by rememberUpdatedState(update)
    LaunchedEffect(Unit) {
        repeat(20) { withFrameNanos { } }
        repeat(35) { i ->
            withFrameNanos { }
            curUpdate(0.5f - 0.5f * cos(i * 2f * PI.toFloat() / 70f))
        }
        curStart()
        repeat(140) { i ->
            withFrameNanos { }
            curUpdate(0.5f - 0.5f * cos(i * 2f * PI.toFloat() / 70f))
        }
        curEnd()
    }
}

@Composable
private fun BenchBackdropCards(count: Int = 6) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        repeat(count) { idx ->
            BenchRowCard(idx)
        }
    }
}

@Composable
private fun BenchRowCard(index: Int) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val c1 = if (index % 2 == 0) Color(0xFF36D1DC) else Color(0xFFFF5F6D)
    val c2 = if (index % 2 == 0) Color(0xFF5B86E5) else Color(0xFFFFC371)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MochiRoundedRectangle(16.dp))
            .background(cs.surfaceContainerLow)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(MochiRoundedRectangle(10.dp))
                .background(Brush.linearGradient(listOf(c1, c2))),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("色彩测试卡 #${index + 1}", style = ts.body.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface)
            Text("高频细节纹理 ABC 123456", style = ts.footnote, color = cs.onSurfaceVariant)
        }
    }
}
