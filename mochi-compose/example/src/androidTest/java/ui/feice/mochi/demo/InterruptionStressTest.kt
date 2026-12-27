// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.View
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicReferenceArray
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBadge
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.MochiHoldButton
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.MochiPopoverButton
import ui.feice.mochi.basic.MochiSheet
import ui.feice.mochi.basic.MochiSwitch
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.mochiSheetBackdrop
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.basic.rememberMochiSheetState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.demo.pages.blurfx.BlurPhotoIds
import ui.feice.mochi.demo.pages.vibrancy.rememberPreloadedPhotos
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurPortal
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiBlurVisibility
import ui.feice.mochi.effect.content.MochiProgressiveImage
import ui.feice.mochi.effect.content.createMochiBlurThumbnail
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.navigation.MochiNavHost
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.navigation.rememberMochiNavigator
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGlassDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.mochiGlassMaterials

/**
 * 组件连续打断与随机折返压测。
 * 每个组件执行 22 次 30~120ms 随机间隔的高频打断/反向切换，实时抓取硬件合成帧序列，
 * 检测单帧闪白/闪黑（1-frame flash）与瞬时跳变（step discontinuity），断言突变帧数为 0。
 */
@RunWith(AndroidJUnit4::class)
class InterruptionStressTest {
    @get:Rule
    val rule = ActivityScenarioRule(MainActivity::class.java)

    private class CapturedFrame(val timeMs: Long, val pixels: IntArray)

    private data class StressResult(
        val name: String,
        val frames: Int,
        val flashSpikes: Int,
        val stepSpikes: Int,
        val maxNormDiff: Double,
    ) {
        val totalSpikes: Int get() = flashSpikes + stepSpikes
    }

    private fun outDir(): File {
        val dl = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "blur-fx")
        if (dl.mkdirs() || dl.canWrite()) return dl
        return InstrumentationRegistry.getInstrumentation().targetContext.filesDir
    }

    private fun meanAbsRgbDiff(a: IntArray, b: IntArray): Double {
        val n = min(a.size, b.size)
        if (n == 0) return 0.0
        var sum = 0L
        for (i in 0 until n) {
            val ca = a[i]
            val cb = b[i]
            val dr = abs(((ca ushr 16) and 0xFF) - ((cb ushr 16) and 0xFF))
            val dg = abs(((ca ushr 8) and 0xFF) - ((cb ushr 8) and 0xFF))
            val db = abs((ca and 0xFF) - (cb and 0xFF))
            sum += (dr + dg + db)
        }
        return sum.toDouble() / (n * 3.0)
    }

    private fun analyzeSeries(name: String, times: List<Long>, rawDiffs: List<Double>, bridgeDiffs: List<Double>): StressResult {
        val n = times.size
        check(n >= 4) { "$name: insufficient PixelCopy samples ($n)" }
        val normDiffs = DoubleArray(n)
        var maxNorm = 0.0
        for (i in 1 until n) {
            val dt = max(16L, times[i] - times[i - 1]).toDouble()
            val norm = rawDiffs[i] * (16.0 / dt)
            normDiffs[i] = norm
            if (norm > maxNorm) maxNorm = norm
        }

        var flashSpikes = 0
        var stepSpikes = 0
        for (i in 1 until n - 1) {
            val dPrev = rawDiffs[i]
            val dNext = rawDiffs[i + 1]
            if (dPrev > 9.5 && dNext > 9.5) {
                val bridge = bridgeDiffs[i + 1]
                if (bridge < 0.36 * min(dPrev, dNext)) {
                    flashSpikes++
                    Log.w("InterruptionStress", "FLASH spike in $name at frame $i: prev=$dPrev next=$dNext bridge=$bridge")
                    continue
                }
            }
            val nCur = normDiffs[i]
            if (nCur > 22.0) {
                val nLeft = if (i >= 2) max(normDiffs[i - 1], normDiffs[i - 2]) else normDiffs[i - 1]
                val nRight = if (i + 2 < n) max(normDiffs[i + 1], normDiffs[i + 2]) else normDiffs[i + 1]
                val neighborMax = max(nLeft, nRight).coerceAtLeast(1.0)
                if (nCur > 3.6 * neighborMax) {
                    stepSpikes++
                    Log.w("InterruptionStress", "STEP spike in $name at frame $i: norm=$nCur neighborMax=$neighborMax")
                }
            }
        }
        return StressResult(name, n, flashSpikes, stepSpikes, maxNorm)
    }

    @Composable
    private fun StressBackdropPattern() {
        val cs = MochiTheme.colorScheme
        val ts = MochiTheme.textStyles
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MochiDefaults.groupedBackground())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("背景内容参考层", style = ts.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface)
            repeat(5) { idx ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MochiRoundedRectangle(16.dp))
                        .background(cs.surfaceContainerLow)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(MochiRoundedRectangle(10.dp))
                            .background(
                                Brush.linearGradient(
                                    if (idx % 2 == 0) {
                                        listOf(Color(0xFF1E88E5), Color(0xFF26C6DA))
                                    } else {
                                        listOf(Color(0xFF43A047), Color(0xFF9CCC65))
                                    },
                                ),
                            ),
                    )
                    Column {
                        Text("条目 ${idx + 1}", style = ts.body.copy(fontWeight = FontWeight.Medium), color = cs.onSurface)
                        Text("连续打断压测样本", style = ts.footnote, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }

    @Test
    fun recreateDuringReplacementDisposesOldLayersAndMountsOnlyLatestTarget() {
        var target by mutableIntStateOf(0)
        val mounted = CountDownLatch(1)
        val overlapping = CountDownLatch(1)
        val disposed = CountDownLatch(2)
        val restored = CountDownLatch(1)
        val live = mutableSetOf<Int>()
        fun mount(rebuilt: Boolean) {
            rule.scenario.onActivity { activity ->
                activity.setContent {
                    CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                        MochiBlurCrossfade(target, transition = MochiBlurTransitions.Depth) { item ->
                            DisposableEffect(item) {
                                live += item
                                if (rebuilt) {
                                    restored.countDown()
                                } else if (live.size == 2) {
                                    overlapping.countDown()
                                } else {
                                    mounted.countDown()
                                }
                                onDispose {
                                    live -= item
                                    if (!rebuilt) disposed.countDown()
                                }
                            }
                            Box(Modifier.size(96.dp).background(if (item == 0) Color.Black else Color.Blue))
                        }
                    }
                }
            }
        }

        mount(false)
        assertTrue(mounted.await(5, TimeUnit.SECONDS))
        rule.scenario.onActivity { target = 1 }
        assertTrue(overlapping.await(5, TimeUnit.SECONDS))
        rule.scenario.recreate()
        assertTrue(disposed.await(5, TimeUnit.SECONDS))
        mount(true)
        assertTrue(restored.await(5, TimeUnit.SECONDS))
        rule.scenario.onActivity { assertEquals(setOf(1), live) }
    }

    @Test
    fun stressAllNewAndExistingComponentsZeroSpikes() {
        val copyThread = HandlerThread("stress-pixel-copy").apply { start() }
        try {
            runStressCases(Handler(copyThread.looper))
        } finally {
            copyThread.quitSafely()
        }
    }

    private fun runStressCases(copyHandler: Handler) {
        var window: Window? = null
        var decorView: View? = null
        rule.scenario.onActivity { act ->
            window = act.window
            decorView = act.window.decorView
        }
        val win = checkNotNull(window)
        val sampleW = 160
        val sampleH = 284
        val sharedBmp = Bitmap.createBitmap(sampleW, sampleH, Bitmap.Config.ARGB_8888)
        val sharedRing = Array(3) { IntArray(sampleW * sampleH) }

        fun runStressCase(
            name: String,
            useGlassMaterials: Boolean = false,
            toggleCount: Int = 22,
            seed: Int = name.hashCode(),
            driveTouchHoldOnCenter: (() -> Offset?)? = null,
            assetsReady: CountDownLatch? = null,
            sampleBounds: (() -> Rect)? = null,
            scene: @Composable (step: Int) -> Unit,
        ): StressResult {
            var stepState by mutableIntStateOf(0)
            val mounted = CountDownLatch(1)
            rule.scenario.onActivity { act ->
                act.setContent {
                    key(name) {
                        val mats = if (useGlassMaterials) {
                            mochiGlassMaterials(MochiGlassDefaults.Regular)
                        } else {
                            MochiMaterials(scrollEdge = null)
                        }
                        MochiTheme(colors = iosColorScheme(isDark = false), materials = mats) {
                            scene(stepState)
                        }
                        LaunchedEffect(Unit) {
                            mounted.countDown()
                        }
                    }
                }
            }
            check(mounted.await(5, TimeUnit.SECONDS)) { "$name: scene did not mount" }
            if (assetsReady != null) {
                check(assetsReady.await(5, TimeUnit.SECONDS)) { "$name: scene assets not ready" }
            }
            // 已组合不等于新场景已提交到窗口。先确认首帧，再沿用原有稳定时间。
            val committed = CountDownLatch(1)
            rule.scenario.onActivity { act ->
                check(act.window === win) { "$name: activity window changed" }
                val decor = win.decorView
                if (Build.VERSION.SDK_INT >= 29 && decor.isHardwareAccelerated) {
                    decor.viewTreeObserver.registerFrameCommitCallback { committed.countDown() }
                } else {
                    decor.postOnAnimation { decor.postOnAnimation { committed.countDown() } }
                }
                decor.invalidate()
            }
            check(committed.await(5, TimeUnit.SECONDS)) { "$name: scene frame not committed" }
            SystemClock.sleep(160)

            val sampleRect = sampleBounds?.invoke()
            val ring = sharedRing
            val times = ArrayList<Long>(256)
            val rawDiffList = ArrayList<Double>(256)
            val bridgeDiffList = ArrayList<Double>(256)
            val running = AtomicBoolean(true)
            var slowCopies = 0
            var longestCopyMs = 0L
            fun sample(): Long {
                val count = times.size
                val latch = CountDownLatch(1)
                var result = PixelCopy.ERROR_UNKNOWN
                val t0 = SystemClock.uptimeMillis()
                val listener = PixelCopy.OnPixelCopyFinishedListener { res ->
                    result = res
                    latch.countDown()
                }
                if (sampleRect == null) {
                    PixelCopy.request(win, sharedBmp, listener, copyHandler)
                } else {
                    PixelCopy.request(win, Rect(sampleRect), sharedBmp, listener, copyHandler)
                }
                // 超时不会取消异步写入。终止本次测试，禁止下一次请求复用仍在写入的位图。
                check(latch.await(1, TimeUnit.SECONDS)) { "$name: PixelCopy timeout at frame $count" }
                check(result == PixelCopy.SUCCESS) { "$name: PixelCopy error $result at frame $count" }
                val now = SystemClock.uptimeMillis()
                val elapsed = now - t0
                if (elapsed > 150L) slowCopies++
                longestCopyMs = max(longestCopyMs, elapsed)
                val curBuf = ring[count % 3]
                sharedBmp.getPixels(curBuf, 0, sampleW, 0, 0, sampleW, sampleH)
                val dPrev = if (count >= 1) meanAbsRgbDiff(ring[(count - 1) % 3], curBuf) else 0.0
                // 过滤同一 VSync 缓冲区的重复抓取，保证 dt 与邻帧包络对应真实新渲染帧
                if (count == 0 || dPrev >= 0.02 || now - times.last() >= 48L) {
                    times += now
                    rawDiffList += dPrev
                    bridgeDiffList += if (count >= 2) meanAbsRgbDiff(ring[(count - 2) % 3], curBuf) else 0.0
                }
                return t0
            }

            fun driveInterruptions() {
                val mainHandler = Handler(android.os.Looper.getMainLooper())
                val rng = Random(seed)
                if (driveTouchHoldOnCenter != null) {
                    val dv = checkNotNull(decorView)
                    repeat(toggleCount) { i ->
                        val holdMs = rng.nextLong(35L, 115L)
                        val pt = driveTouchHoldOnCenter()
                        if (pt != null) {
                            val downTime = SystemClock.uptimeMillis()
                            mainHandler.post {
                                val evDown = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, pt.x, pt.y, 0)
                                dv.dispatchTouchEvent(evDown)
                                evDown.recycle()
                            }
                            SystemClock.sleep(holdMs)
                            val upTime = SystemClock.uptimeMillis()
                            mainHandler.post {
                                val evUp = MotionEvent.obtain(downTime, upTime, MotionEvent.ACTION_UP, pt.x, pt.y, 0)
                                dv.dispatchTouchEvent(evUp)
                                evUp.recycle()
                            }
                            SystemClock.sleep(rng.nextLong(30L, 95L))
                        } else {
                            SystemClock.sleep(50L)
                        }
                        if (i == toggleCount - 1) SystemClock.sleep(240L)
                    }
                } else {
                    repeat(toggleCount) {
                        val waitMs = rng.nextLong(30L, 120L)
                        mainHandler.post {
                            stepState++
                        }
                        SystemClock.sleep(waitMs)
                    }
                    SystemClock.sleep(280L)
                }
            }

            // 打断前保留一张已成功复制的基线。采样线程异常由 get 传回，不能带着残缺数据判定成功。
            val baseline = sample()
            val sampler = FutureTask<Unit> {
                var previous = baseline
                while (running.get()) {
                    val spent = SystemClock.uptimeMillis() - previous
                    if (spent < 16L) SystemClock.sleep(16L - spent)
                    if (running.get()) previous = sample()
                }
            }
            Thread(sampler, "stress-sampler").start()
            try {
                driveInterruptions()
            } finally {
                running.set(false)
            }
            sampler.get(3, TimeUnit.SECONDS)

            val res = analyzeSeries(name, times, rawDiffList, bridgeDiffList)
            Log.i(
                "InterruptionStress",
                String.format(
                    Locale.US,
                    "%s | frames=%d | flash=%d | step=%d | maxNormDiff=%.2f | slowCopies=%d | longestCopyMs=%d",
                    res.name,
                    res.frames,
                    res.flashSpikes,
                    res.stepSpikes,
                    res.maxNormDiff,
                    slowCopies,
                    longestCopyMs,
                ),
            )
            return res
        }

        val results = ArrayList<StressResult>()

        // ─────────── 一、模糊特效组件 ───────────

        // 02. VelocityBlur：滚动途中高频反向与急停
        results += runStressCase("02_velocity_blur") { step ->
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = 20)
            val scope = rememberCoroutineScope()
            val scrollJob = remember { arrayOfNulls<Job>(1) }
            LaunchedEffect(step) {
                scrollJob[0]?.cancel()
                if (step % 4 != 0) {
                    val sign = if (step % 2 == 0) 1f else -1f
                    scrollJob[0] = scope.launch {
                        listState.scroll {
                            while (isActive) {
                                scrollBy(sign * 52f)
                                delay(16L)
                            }
                        }
                    }
                }
            }
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .background(MochiDefaults.groupedBackground())
                    .mochiVelocityBlur(listState, enabled = true, maxBlur = 6.dp),
            ) {
                items(100, key = { it }) { idx ->
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(MochiRoundedRectangle(14.dp))
                            .background(Color.White)
                            .padding(14.dp),
                    ) {
                        Text("消息行 $idx")
                    }
                }
            }
        }

        // 04. BlurPortal：前进与后退高频折返
        results += runStressCase("04_blur_portal") { step ->
            val page = step % 3
            val prev = remember { mutableIntStateOf(0) }
            val fwd = page >= prev.intValue
            prev.intValue = page
            MochiBlurPortal(
                targetState = page,
                forward = fwd,
                modifier = Modifier.fillMaxSize(),
            ) { p ->
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            if (p == 0) {
                                Color(0xFFF2F2F7)
                            } else if (p == 1) {
                                Color(0xFFEAF0F8)
                            } else {
                                Color(0xFFF5EFEA)
                            },
                        )
                        .padding(24.dp),
                ) {
                    Text("步骤 ${p + 1}", style = MochiTheme.textStyles.headlineSmall)
                }
            }
        }

        // 06. Lightbox：打开与收起同一张图中途连续重开
        val lightboxPhotoReady = CountDownLatch(1)
        results += runStressCase("06_lightbox", assetsReady = lightboxPhotoReady) { step ->
            val photos = rememberPreloadedPhotos(listOf(BlurPhotoIds.first()))
            val bmp = photos[BlurPhotoIds.first()]
            if (bmp != null) LaunchedEffect(bmp) { lightboxPhotoReady.countDown() }
            val backdrop = rememberMochiBackdrop(MochiDefaults.groupedBackground())
            val lbState = rememberMochiLightboxState()
            LaunchedEffect(step) {
                if (step % 2 == 1) lbState.open("p0") else lbState.dismiss()
            }
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                    StressBackdropPattern()
                    Box(
                        Modifier
                            .padding(24.dp)
                            .size(96.dp)
                            .mochiLightboxSource(lbState, "p0"),
                    ) {
                        if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
                MochiLightbox(state = lbState, backdrop = backdrop) {
                    if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                }
            }
        }

        // 08. BlurRevealText：显隐折返与重播打断
        results += runStressCase("08_blur_reveal_text") { step ->
            Box(Modifier.fillMaxSize().background(Color.White).padding(24.dp), contentAlignment = Alignment.Center) {
                MochiBlurRevealText(
                    text = "早晨雨停之后，院子里的空气很干净。",
                    visible = step % 2 == 0,
                    trigger = step / 3,
                    unit = MochiBlurRevealUnit.Character,
                    style = MochiTheme.textStyles.titleMedium,
                )
            }
        }

        // 11. ProgressiveImage：加载等待与原图到达高频切换
        results += runStressCase("11_progressive_image") { step ->
            val photos = rememberPreloadedPhotos(listOf(BlurPhotoIds[0], BlurPhotoIds[1]))
            val full = photos[BlurPhotoIds[step % 2]]
            val thumb = remember(full) { full?.createMochiBlurThumbnail(24) }
            Box(Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).padding(24.dp), contentAlignment = Alignment.Center) {
                MochiProgressiveImage(
                    image = if (step % 3 == 0) null else full,
                    thumbnail = thumb,
                    skipIfCached = false,
                    modifier = Modifier.fillMaxWidth().height(190.dp),
                )
            }
        }

        // 12. FocusLens：弹出、移焦与收起高频反转
        results += runStressCase("12_focus_lens") { step ->
            val lensState = rememberMochiFocusLensState(pinned = false, initialCenter = Offset(320f, 420f))
            LaunchedEffect(step) {
                if (step % 2 == 1) {
                    lensState.focusAt(Offset(260f + (step % 4) * 55f, 380f + (step % 3) * 60f), keepPinned = true)
                } else {
                    lensState.dismiss()
                }
            }
            MochiFocusLens(state = lensState, modifier = Modifier.fillMaxSize()) {
                StressBackdropPattern()
            }
        }

        // ─────────── 二、12 个既有核心动画组件 ───────────

        // 13. MochiContextMenu：真实长按弹出与收起半途连续打断
        var ctxCenter: Offset? = null
        var ctxForceDisable by mutableStateOf(false)
        results += runStressCase(
            name = "13_existing_context_menu",
            useGlassMaterials = true,
            toggleCount = 14,
            driveTouchHoldOnCenter = {
                // 交替执行长按满弹出后半途打断收起，以及未满时长松手缩回打断
                ctxForceDisable = false
                ctxCenter
            },
        ) { _ ->
            val backdrop = rememberMochiBackdrop(MochiDefaults.groupedBackground())
            LaunchedEffect(Unit) {
                while (true) {
                    delay(460L)
                    ctxForceDisable = true
                    delay(75L)
                    ctxForceDisable = false
                }
            }
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { StressBackdropPattern() }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MochiContextMenu(
                        items = persistentListOf(MochiItem("复制"), MochiItem("转发"), MochiItem("收藏")),
                        onItemClick = {},
                        enabled = !ctxForceDisable,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            if (coords.isAttached) {
                                ctxCenter = coords.boundsInWindow().center
                            }
                        },
                    ) {
                        Box(Modifier.size(160.dp, 64.dp).clip(MochiRoundedRectangle(16.dp)).background(Color.White).padding(16.dp)) {
                            Text("消息气泡")
                        }
                    }
                }
            }
        }

        // 14. MochiDropdown：水滴下拉菜单开合中途重开
        results += runStressCase("14_existing_dropdown", useGlassMaterials = true) { step ->
            val backdrop = rememberMochiBackdrop(MochiDefaults.groupedBackground())
            val exp = step % 2 == 1
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { StressBackdropPattern() }
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MochiDropdown(
                        expanded = exp,
                        onExpandedChange = {},
                        items = persistentListOf(MochiItem("按时间"), MochiItem("按名称"), MochiItem("按大小")),
                        onItemClick = {},
                    ) {
                        Text("排序")
                    }
                }
            }
        }

        // 15. MochiSheet：底部面板开合与换档连续打断
        results += runStressCase("15_existing_sheet") { step ->
            val sheetState = rememberMochiSheetState()
            LaunchedEffect(step) {
                if (step % 2 == 1) sheetState.show() else sheetState.hide()
            }
            Box(Modifier.fillMaxSize().mochiSheetBackdrop(sheetState)) {
                StressBackdropPattern()
            }
            MochiSheet(state = sheetState, onDismiss = { sheetState.hide() }) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("面板标题", style = MochiTheme.textStyles.titleMedium)
                    Text("半途收起与重开连续性校验")
                }
            }
        }

        // 16. MochiDialog：警告框弹出与关闭中途折返
        results += runStressCase("16_existing_dialog") { step ->
            val vis = step % 2 == 1
            Box(Modifier.fillMaxSize()) {
                StressBackdropPattern()
                MochiDialog(
                    visible = vis,
                    onDismissRequest = {},
                    title = "保存更改",
                    message = "关闭前是否保留草稿？",
                    actions = persistentListOf(
                        MochiDialogAction("取消", role = MochiDialogActionRole.Cancel) {},
                        MochiDialogAction("保存", role = MochiDialogActionRole.Primary) {},
                    ),
                )
            }
        }

        // 17. MochiPopoverButton：弹出层开合中途折返
        results += runStressCase("17_existing_popover") { step ->
            val exp = step % 2 == 1
            Box(Modifier.fillMaxSize()) {
                StressBackdropPattern()
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MochiPopoverButton(
                        expanded = exp,
                        onExpandedChange = {},
                        popover = {
                            Text("快捷筛选设置")
                            Spacer(Modifier.height(8.dp))
                            Text("仅显示未读项")
                        },
                    ) {
                        Text("筛选")
                    }
                }
            }
        }

        // 18. MochiToastHost：顶部提示连续弹出替换与变形
        results += runStressCase("18_existing_toast") { step ->
            val toastState = rememberMochiToastState()
            LaunchedEffect(step) {
                if (step % 2 == 1) {
                    toastState.show(title = "已归档会话 #${step % 5}", subtitle = "可随时撤销", durationMillis = 10_000L)
                } else {
                    toastState.show(title = "同步完成", durationMillis = 10_000L)
                }
            }
            Box(Modifier.fillMaxSize()) {
                StressBackdropPattern()
                MochiToastHost(state = toastState)
            }
        }

        // 19. MochiNavHost：push 与 pop 转场中途连续掉头
        results += runStressCase("19_existing_nav_host") { step ->
            val nav = rememberMochiNavigator("home")
            LaunchedEffect(step) {
                if (step % 2 == 1) {
                    nav.push("detail")
                } else {
                    nav.pop()
                }
            }
            MochiNavHost(navigator = nav, modifier = Modifier.fillMaxSize(), windowGlass = false) { route ->
                if (route == "home") {
                    StressBackdropPattern()
                } else {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(MochiTheme.colorScheme.surface)
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("详情页", style = MochiTheme.textStyles.headlineSmall)
                        Text("推入与返回途中连续掉头验证")
                    }
                }
            }
        }

        // 20. MochiSwitch：果冻开关高频正反切换
        results += runStressCase("20_existing_switch") { step ->
            Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                MochiSwitch(checked = step % 2 == 1, onCheckedChange = {})
            }
        }

        // 21. MochiTabBar（实色模式）：选中块跨标签高频跳切
        val tabItems = persistentListOf(
            MochiTabItem("首页") { c -> Box(Modifier.size(18.dp).background(c, CircleShape)) },
            MochiTabItem("发现") { c -> Box(Modifier.size(18.dp).background(c, CircleShape)) },
            MochiTabItem("消息") { c -> Box(Modifier.size(18.dp).background(c, CircleShape)) },
            MochiTabItem("我的") { c -> Box(Modifier.size(18.dp).background(c, CircleShape)) },
        )
        results += runStressCase("21_existing_tab_bar_solid") { step ->
            Box(Modifier.fillMaxSize()) {
                StressBackdropPattern()
                MochiTabBar(
                    selectedIndex = step % tabItems.size,
                    onSelect = {},
                    items = tabItems,
                    material = null,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                )
            }
        }

        // 22. MochiTabBar（液态玻璃模式）：玻璃胶囊选中块高频跳切
        results += runStressCase("22_existing_tab_bar_glass", useGlassMaterials = true) { step ->
            val backdrop = rememberMochiBackdrop(MochiDefaults.groupedBackground())
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { StressBackdropPattern() }
                MochiTabBar(
                    selectedIndex = step % tabItems.size,
                    onSelect = {},
                    items = tabItems,
                    backdrop = backdrop,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
                )
            }
        }

        // 23. MochiBlurVisibility：出现与消失半途高频反转
        results += runStressCase("23_existing_blur_visibility") { step ->
            Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                MochiBlurVisibility(visible = step % 2 == 0) {
                    MochiButton(onClick = {}) {
                        Text("模糊显隐按钮")
                    }
                }
            }
        }

        // 24. MochiHoldButton：真实触摸按下蓄力与松手衰减半途高频重按
        var holdBtnCenter: Offset? = null
        results += runStressCase(
            name = "24_existing_hold_button",
            driveTouchHoldOnCenter = { holdBtnCenter },
        ) { _ ->
            var count by remember { mutableLongStateOf(0L) }
            Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                MochiHoldButton(
                    onConfirm = { count++ },
                    holdMillis = 360,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            holdBtnCenter = coords.boundsInWindow().center
                        }
                    },
                ) {
                    Text("长按确认 $count")
                }
            }
        }

        for (glass in listOf(false, true)) {
            val bounds = AtomicReference<Rect>()
            val centers = AtomicReferenceArray<Offset>(tabItems.size)
            val changes = AtomicInteger()
            val order = intArrayOf(3, 0, 1, 2, 1, 3, 2, 0)
            var nextTap = 0
            val items = tabItems.mapIndexed { index, item ->
                MochiTabItem(item.label) { tint ->
                    Box(
                        Modifier.size(18.dp).background(tint, CircleShape)
                            .onGloballyPositioned { centers.set(index, it.boundsInWindow().center) },
                    )
                }
            }.toImmutableList()
            results += runStressCase(
                name = if (glass) "26_rail_glass" else "25_rail_solid",
                useGlassMaterials = glass,
                driveTouchHoldOnCenter = {
                    val point = centers.get(order[nextTap++ % order.size])
                    point?.let { Offset(checkNotNull(bounds.get()).exactCenterX(), it.y) }
                },
                // 只比较侧栏所在的窄条，避免整屏静止区域稀释单帧突变。
                sampleBounds = { checkNotNull(bounds.get()) },
            ) {
                var selected by remember { mutableIntStateOf(0) }
                val backdrop = rememberMochiBackdrop(MochiDefaults.groupedBackground())
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { StressBackdropPattern() }
                    CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                        MochiNavigationRail(
                            items = items,
                            selectedIndex = selected,
                            onSelect = {
                                if (selected != it) changes.incrementAndGet()
                                selected = it
                            },
                            modifier = Modifier.onGloballyPositioned {
                                val r = it.boundsInWindow()
                                bounds.set(Rect(r.left.roundToInt(), r.top.roundToInt(), r.right.roundToInt(), r.bottom.roundToInt()))
                            },
                        )
                    }
                }
            }
            assertTrue("Rail did not switch destinations", changes.get() > 1)
        }

        results += runStressCase("27_replacement_and_badge") { step ->
            Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MochiBlurCrossfade(step % 2, transition = MochiBlurTransitions.Depth) { index ->
                        Text(if (index == 0) "全部消息" else "未读", style = MochiTheme.textStyles.headlineSmall)
                    }
                    MochiBadge(
                        when (step % 5) {
                            0 -> null
                            1 -> ""
                            else -> (step + 90).toString()
                        },
                    )
                }
            }
        }

        val summary = buildString {
            for (r in results) {
                appendLine(
                    String.format(
                        Locale.US,
                        "%s | frames=%d | flash=%d | step=%d | total_spikes=%d | maxNormDiff=%.2f",
                        r.name,
                        r.frames,
                        r.flashSpikes,
                        r.stepSpikes,
                        r.totalSpikes,
                        r.maxNormDiff,
                    ),
                )
            }
        }
        try {
            File(outDir(), "interruption_stress.txt").writeText(summary)
        } catch (_: Throwable) {
            File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "interruption_stress.txt").writeText(summary)
        }

        val failed = results.filter { it.totalSpikes > 0 }
        assertEquals(
            "Components with spike frames: ${failed.joinToString { "${it.name}(flash=${it.flashSpikes},step=${it.stepSpikes})" }}",
            0,
            failed.size,
        )
    }
}
