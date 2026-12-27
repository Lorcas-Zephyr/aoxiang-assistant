// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import android.graphics.Bitmap
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RecordingCanvas
import android.graphics.RenderNode
import android.media.ImageReader
import android.view.View
import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.io.File
import java.io.FileOutputStream
import org.junit.Assume
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w320dp-h440dp-mdpi")
class V030BaselineFrameExporterTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun exportAllScenariosAtExactTimestamps() {
        val outPath = System.getenv("MOCHI_V030_CAPTURE_DIR") ?: System.getProperty("mochi.v030.captureDir")
        Assume.assumeTrue("仅在配置 MOCHI_V030_CAPTURE_DIR 时执行 v0.3.0 同时间点序列帧导出", !outPath.isNullOrBlank())
        val outRoot = File(checkNotNull(outPath)).apply { mkdirs() }

        lateinit var nav: MochiNavigator
        lateinit var dispatcher: OnBackPressedDispatcher
        lateinit var hostView: View

        rule.setContent {
            hostView = LocalView.current
            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                dispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
                nav = rememberMochiNavigator("home")
                Box(
                    Modifier
                        .size(320.dp, 440.dp)
                        .testTag("nav-root"),
                ) {
                    MochiNavHost(
                        navigator = nav,
                        modifier = Modifier.fillMaxSize(),
                        windowGlass = false,
                    ) { route ->
                        when (route) {
                            "home" -> BenchmarkHomePage()
                            "detail" -> BenchmarkDetailPage()
                            "card-detail" -> BenchmarkCardDetailPage()
                        }
                    }
                }
            }
        }
        rule.waitForIdle()

        val w = hostView.width.coerceAtLeast(320)
        val h = hostView.height.coerceAtLeast(440)
        val logLines = ArrayList<String>()

        HardwareCapture(w, h).use { hw ->
            hw.capture(hostView)
            rule.waitForIdle()

            fun saveFrame(scenario: String, index: Int, timeMs: Int) {
                val dir = File(outRoot, scenario).apply { mkdirs() }
                val bmp = hw.capture(hostView)
                val file = File(dir, "%02d_t%03dms.png".format(index, timeMs))
                FileOutputStream(file).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                val top = nav.entries.last()
                val p = top.progress.value
                val m = top.move.value
                val b = top.back.value
                logLines += "$scenario,$index,$timeMs,${"%.5f".format(p)},${"%.5f".format(m)},${"%.5f".format(b)},${nav.entries.size}"
            }

            fun recordTimeline(scenario: String, targetsMs: List<Int>, beforeStart: () -> Unit) {
                rule.mainClock.autoAdvance = false
                var elapsed = 0
                rule.runOnIdle { beforeStart() }
                var nextIdx = 0
                if (targetsMs.first() == 0) {
                    saveFrame(scenario, 0, 0)
                    nextIdx = 1
                }
                val endMs = targetsMs.last()
                while (elapsed < endMs) {
                    rule.mainClock.advanceTimeBy(16)
                    rule.waitForIdle()
                    elapsed += 16
                    while (nextIdx < targetsMs.size && elapsed == targetsMs[nextIdx]) {
                        saveFrame(scenario, nextIdx, elapsed)
                        nextIdx++
                    }
                }
                rule.mainClock.autoAdvance = true
                rule.waitForIdle()
            }

            // 1. Push (9 frames: 0..464ms)
            recordTimeline("push", listOf(0, 48, 80, 112, 144, 192, 256, 336, 464)) {
                nav.push("detail")
            }

            // 2. Pop (9 frames: 0..448ms)
            recordTimeline("pop", listOf(0, 32, 64, 96, 144, 192, 256, 336, 448)) {
                nav.pop()
            }

            // 3. Full-screen swipe back -> commit with full release velocity (9 frames)
            rule.runOnIdle { nav.push("detail") }
            rule.waitForIdle()
            rule.mainClock.autoAdvance = false
            saveFrame("swipe_commit", 0, 0)
            rule.onNodeWithTag("nav-root").performTouchInput {
                down(Offset(32f, 220f))
                advanceEventTime(16)
                moveTo(Offset(56f, 220f))
            }
            rule.mainClock.advanceTimeBy(16)
            rule.waitForIdle()
            val swipeCommitDrags = listOf(
                32 to 96f,
                64 to 154f,
                96 to 212f,
            )
            var curSwipeT = 16
            for ((idx, pair) in swipeCommitDrags.withIndex()) {
                val (targetT, targetX) = pair
                while (curSwipeT < targetT - 16) {
                    rule.mainClock.advanceTimeBy(16)
                    rule.waitForIdle()
                    curSwipeT += 16
                }
                rule.onNodeWithTag("nav-root").performTouchInput {
                    advanceEventTime(16)
                    moveTo(Offset(targetX, 220f))
                }
                rule.mainClock.advanceTimeBy(16)
                rule.waitForIdle()
                curSwipeT += 16
                saveFrame("swipe_commit", idx + 1, curSwipeT)
            }
            rule.onNodeWithTag("nav-root").performTouchInput {
                advanceEventTime(16)
                moveTo(Offset(244f, 220f))
                up()
            }
            rule.mainClock.advanceTimeBy(16)
            rule.waitForIdle()
            curSwipeT += 16
            saveFrame("swipe_commit", 4, curSwipeT)
            for ((offsetIdx, targetT) in listOf(144, 192, 256, 384).withIndex()) {
                while (curSwipeT < targetT) {
                    rule.mainClock.advanceTimeBy(16)
                    rule.waitForIdle()
                    curSwipeT += 16
                }
                saveFrame("swipe_commit", 5 + offsetIdx, curSwipeT)
            }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()

            // 4. Full-screen swipe back -> leftward flick cancel rebound (9 frames)
            rule.runOnIdle { nav.push("detail") }
            rule.waitForIdle()
            rule.mainClock.autoAdvance = false
            saveFrame("swipe_cancel", 0, 0)
            rule.onNodeWithTag("nav-root").performTouchInput {
                down(Offset(32f, 220f))
                advanceEventTime(16)
                moveTo(Offset(56f, 220f))
            }
            rule.mainClock.advanceTimeBy(16)
            rule.waitForIdle()
            var curCancelT = 16
            for ((idx, pair) in listOf(32 to 104f, 64 to 168f, 96 to 206f).withIndex()) {
                val (targetT, targetX) = pair
                while (curCancelT < targetT - 16) {
                    rule.mainClock.advanceTimeBy(16)
                    rule.waitForIdle()
                    curCancelT += 16
                }
                rule.onNodeWithTag("nav-root").performTouchInput {
                    advanceEventTime(16)
                    moveTo(Offset(targetX, 220f))
                }
                rule.mainClock.advanceTimeBy(16)
                rule.waitForIdle()
                curCancelT += 16
                saveFrame("swipe_cancel", idx + 1, curCancelT)
            }
            rule.onNodeWithTag("nav-root").performTouchInput {
                advanceEventTime(8)
                moveTo(Offset(172f, 220f))
                advanceEventTime(8)
                moveTo(Offset(136f, 220f))
                up()
            }
            rule.mainClock.advanceTimeBy(16)
            rule.waitForIdle()
            curCancelT += 16
            saveFrame("swipe_cancel", 4, curCancelT)
            for ((offsetIdx, targetT) in listOf(144, 192, 272, 400).withIndex()) {
                while (curCancelT < targetT) {
                    rule.mainClock.advanceTimeBy(16)
                    rule.waitForIdle()
                    curCancelT += 16
                }
                saveFrame("swipe_cancel", 5 + offsetIdx, curCancelT)
            }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()

            // 5. Predictive back -> commit (9 frames)
            rule.mainClock.autoAdvance = false
            saveFrame("pred_commit", 0, 0)
            rule.runOnIdle {
                dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 220f, 0f, BackEventCompat.EDGE_LEFT))
                dispatcher.dispatchOnBackProgressed(BackEventCompat(0f, 220f, 0f, BackEventCompat.EDGE_LEFT))
            }
            rule.mainClock.advanceTimeBy(16)
            rule.waitForIdle()
            var predCommitT = 16
            for ((idx, pair) in listOf(32 to 0.16f, 64 to 0.36f, 96 to 0.56f).withIndex()) {
                val (targetT, prog) = pair
                while (predCommitT < targetT - 16) {
                    rule.mainClock.advanceTimeBy(16)
                    rule.waitForIdle()
                    predCommitT += 16
                }
                rule.runOnIdle {
                    dispatcher.dispatchOnBackProgressed(BackEventCompat(w * prog, 220f, prog, BackEventCompat.EDGE_LEFT))
                }
                rule.mainClock.advanceTimeBy(16)
                rule.waitForIdle()
                predCommitT += 16
                saveFrame("pred_commit", idx + 1, predCommitT)
            }
            rule.runOnIdle {
                dispatcher.onBackPressed()
            }
            rule.mainClock.advanceTimeBy(16)
            rule.waitForIdle()
            predCommitT += 16
            saveFrame("pred_commit", 4, predCommitT)
            for ((offsetIdx, targetT) in listOf(144, 192, 272, 416).withIndex()) {
                while (predCommitT < targetT) {
                    rule.mainClock.advanceTimeBy(16)
                    rule.waitForIdle()
                    predCommitT += 16
                }
                saveFrame("pred_commit", 5 + offsetIdx, predCommitT)
            }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()

            // 6. Predictive back -> cancel rebound (9 frames)
            rule.runOnIdle { nav.push("detail") }
            rule.waitForIdle()
            rule.mainClock.autoAdvance = false
            saveFrame("pred_cancel", 0, 0)
            rule.runOnIdle {
                dispatcher.dispatchOnBackStarted(BackEventCompat(0f, 220f, 0f, BackEventCompat.EDGE_LEFT))
                dispatcher.dispatchOnBackProgressed(BackEventCompat(0f, 220f, 0f, BackEventCompat.EDGE_LEFT))
            }
            rule.mainClock.advanceTimeBy(16)
            rule.waitForIdle()
            var predCancelT = 16
            for ((idx, pair) in listOf(32 to 0.20f, 64 to 0.44f, 96 to 0.64f).withIndex()) {
                val (targetT, prog) = pair
                while (predCancelT < targetT - 16) {
                    rule.mainClock.advanceTimeBy(16)
                    rule.waitForIdle()
                    predCancelT += 16
                }
                rule.runOnIdle {
                    dispatcher.dispatchOnBackProgressed(BackEventCompat(w * prog, 220f, prog, BackEventCompat.EDGE_LEFT))
                }
                rule.mainClock.advanceTimeBy(16)
                rule.waitForIdle()
                predCancelT += 16
                saveFrame("pred_cancel", idx + 1, predCancelT)
            }
            rule.runOnIdle {
                dispatcher.dispatchOnBackCancelled()
            }
            rule.mainClock.advanceTimeBy(16)
            rule.waitForIdle()
            predCancelT += 16
            saveFrame("pred_cancel", 4, predCancelT)
            for ((offsetIdx, targetT) in listOf(144, 192, 256, 384).withIndex()) {
                while (predCancelT < targetT) {
                    rule.mainClock.advanceTimeBy(16)
                    rule.waitForIdle()
                    predCancelT += 16
                }
                saveFrame("pred_cancel", 5 + offsetIdx, predCancelT)
            }
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()

            rule.runOnIdle { nav.pop() }
            rule.waitForIdle()

            // 7. Source card open: smooth(300) + snappy(300) (9 frames)
            recordTimeline("card_open", listOf(0, 48, 80, 112, 144, 192, 256, 320, 416)) {
                nav.push("card-detail", from = "featured-card")
            }

            // 8. Source card close: smooth(300) + snappy(300) (9 frames)
            recordTimeline("card_close", listOf(0, 32, 64, 96, 128, 176, 240, 304, 400)) {
                nav.pop()
            }
        }

        File(outRoot, "metrics.csv").writeText(
            "scenario,frame_idx,time_ms,progress,move,back,stack_size\n" + logLines.joinToString("\n"),
        )
    }

    @Composable
    private fun BenchmarkHomePage() {
        Column(
            Modifier
                .fillMaxSize()
                .background(MochiDefaults.groupedBackground())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Settings & Network",
                style = MochiTheme.textStyles.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MochiTheme.colorScheme.onSurface,
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .mochiNavSource("featured-card", 22.dp, Color(0xFFDCE9FF))
                    .background(Color(0xFFDCE9FF), RoundedCornerShape(22.dp))
                    .padding(16.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.size(14.dp).background(Color(0xFF007AFF), CircleShape))
                        Text(
                            text = "Telemetry Monitor",
                            style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF0B2545),
                        )
                    }
                    Text(
                        text = "Expand with snappy(300) & smooth(300)",
                        style = MochiTheme.textStyles.footnote,
                        color = Color(0xFF355070),
                    )
                }
            }
            MochiListSection {
                MochiListRow(title = "Wi-Fi", value = "Mochi-5G")
                MochiListRow(title = "Bluetooth", value = "2 Connected")
                MochiListRow(title = "Pipeline", value = "Skia / HWUI")
            }
        }
    }

    @Composable
    private fun BenchmarkDetailPage() {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFFF6F7FB)),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .background(Color(0xFF007AFF))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Wi-Fi Details",
                    style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
                Text(
                    text = "5 GHz",
                    style = MochiTheme.textStyles.footnote,
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MochiListSection {
                    MochiListRow(title = "Channel", value = "149 (80 MHz)")
                    MochiListRow(title = "Link Rate", value = "1,200 Mbps")
                    MochiListRow(title = "IPv4", value = "192.168.10.48")
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "1:1 Swipe-Back & Page(0.42s) Push",
                    style = MochiTheme.textStyles.footnote,
                    color = MochiTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    @Composable
    private fun BenchmarkCardDetailPage() {
        Column(
            Modifier
                .fillMaxSize()
                .background(Color(0xFFF4F7FC)),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .background(Color(0xFF1B4965))
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Telemetry Inspector",
                    style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                )
                Text(
                    text = "120 Hz",
                    style = MochiTheme.textStyles.footnote,
                    color = Color.White.copy(alpha = 0.88f),
                )
            }
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MochiListSection {
                    MochiListRow(title = "Move Spring", value = "snappy(300)")
                    MochiListRow(title = "Scale Spring", value = "smooth(300)")
                    MochiListRow(title = "Frame Time", value = "4.1 ms")
                }
            }
        }
    }

    private class HardwareCapture(private val w: Int, private val h: Int) : AutoCloseable {
        private val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 3)
        private val renderer = HardwareRenderer().apply {
            setSurface(reader.surface)
        }
        private val node = RenderNode("v030-capture").apply {
            setPosition(0, 0, w, h)
        }

        fun capture(view: View): Bitmap {
            val rc: RecordingCanvas = node.beginRecording(w, h)
            try {
                view.draw(rc)
            } finally {
                node.endRecording()
            }
            renderer.setContentRoot(node)
            renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            reader.acquireNextImage().use { image ->
                checkNotNull(image) { "HardwareRenderer produced no image" }
                val plane = image.planes[0]
                val rowPadding = plane.rowStride - plane.pixelStride * w
                val padded = Bitmap.createBitmap(w + rowPadding / plane.pixelStride, h, Bitmap.Config.ARGB_8888)
                padded.copyPixelsFromBuffer(plane.buffer)
                return if (padded.width == w) padded else Bitmap.createBitmap(padded, 0, 0, w, h)
            }
        }

        override fun close() {
            renderer.destroy()
            reader.close()
        }
    }
}
