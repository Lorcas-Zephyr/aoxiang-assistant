// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiTabBarDefaults
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/**
 * 底部标签栏（`MochiTabScaffold` + `iconOnlyBehavior(selectedLabelOnly = true)`）16ms 逐帧稳定性防回归测试：
 * 覆盖纯色材质与液态玻璃材质下的静止态、内容滚动、相邻切页（首次未预热）、跨项点选（`2 -> 0` 与 `0 -> 2` 快点）及连续快速打断切页，
 * 校验无静止抖动、无松手旧标签文字闪回、无跨项中间标签误撑开、无玻璃按压透镜首帧闪洞/重影、无滚动与切页背景源冻结突变。
 */
@OptIn(ExperimentalComposeUiApi::class)
class TabBarFlickerDesktopTest {
    private data class FrameMetrics(
        val frameIndex: Int,
        val timeMs: Long,
        val note: String,
        val meanLuma: Float,
        val meanAbsDelta: Float,
        val maxPixelDelta: Float,
        val innerMeanDelta: Float,
        val innerMaxDelta: Float,
        val pillAccentCount: Int,
        val leftLabelInk: Int,
        val midLabelInk: Int,
        val rightLabelInk: Int,
        val leftGlassWarmth: Float,
    )

    @Test
    fun tabBarRemainsContinuousAcrossIdleScrollAndTabSwitches() {
        val outDir = resolveArtifactDir()
        val exportEvidence = outDir != null && File(outDir, "export.trigger").exists()
        val reportLines = if (exportEvidence) ArrayList<String>() else null

        for (glass in listOf(false, true)) {
            val modeTag = if (glass) "glass-on" else "glass-off"
            runScenarioSuite(
                glass = glass,
                dark = false,
                modeTag = modeTag,
                outDir = if (exportEvidence) outDir else null,
                reportLines = reportLines,
            )
        }

        if (exportEvidence && reportLines != null) {
            File(outDir, "after-report.txt").writeText(reportLines.joinToString("\n"))
        }
    }

    private fun resolveArtifactDir(): File? {
        val candidates = listOf(
            File("artifacts/tab19"),
            File("../artifacts/tab19"),
        )
        return candidates.firstOrNull { it.isDirectory }
    }

    private fun runScenarioSuite(glass: Boolean, dark: Boolean, modeTag: String, outDir: File?, reportLines: MutableList<String>?) {
        val sceneW = 720
        val sceneH = 1040
        val barCropTop = sceneH - 168
        val barCropH = 168
        val barClickY = sceneH - 76f

        val listStates = arrayOfNulls<LazyListState>(3)
        val iconCenterX = floatArrayOf(180f, 420f, 540f)
        var composeScope: CoroutineScope? = null
        var scaffoldState: MochiTabScaffoldState? = null

        val tabs = persistentListOf(
            tabItem(0, "我的设备", Color(0xFF3D7BF7), iconCenterX),
            tabItem(1, "远程协助", Color(0xFF3D7BF7), iconCenterX),
            tabItem(2, "我的", Color(0xFF3D7BF7), iconCenterX),
        )
        val edge = MochiScrollEdge.of(MochiTopBarStyle.Frosted)
        val materials = if (glass) mochiGlassMaterials(scrollEdge = edge) else MochiMaterials(scrollEdge = edge)
        val colors = if (dark) darkColorScheme() else lightColorScheme()

        val scene = ImageComposeScene(
            width = sceneW,
            height = sceneH,
            density = Density(2f),
            layoutDirection = LayoutDirection.Ltr,
        ) {
            composeScope = rememberCoroutineScope()
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = colors, materials = materials, systemBarAppearance = false) {
                    ProvideMochiOverscroll {
                        val nav = rememberMochiNavigator("home")
                        val tabState = rememberMochiTabScaffoldState()
                        scaffoldState = tabState
                        MochiNavHost(nav) { route ->
                            if (route == "home") {
                                MochiTabScaffold(
                                    items = tabs,
                                    state = tabState,
                                    collapseOnScroll = false,
                                    behavior = MochiTabBarDefaults.iconOnlyBehavior(selectedLabelOnly = true),
                                ) { page ->
                                    val ls = rememberLazyListState()
                                    listStates[page] = ls
                                    val pageTitle = when (page) {
                                        0 -> "可控设备"
                                        1 -> "开始协助"
                                        else -> "我的"
                                    }
                                    MochiLazyLargeTitleScaffold(
                                        title = pageTitle,
                                        listState = ls,
                                        actions = {
                                            MochiBarIconButton(onClick = {}, navId = "scan-$page", contentKey = "scan") {
                                                Box(Modifier.size(18.dp).background(Color(0xFF3D7BF7), CircleShape))
                                            }
                                        },
                                        onRefresh = {},
                                    ) {
                                        items(20, key = { "card-$page-$it" }) { idx ->
                                            val stripe = when ((page + idx) % 3) {
                                                0 -> Color(0xFF2B5B9E)
                                                1 -> Color(0xFFD96B38)
                                                else -> Color(0xFF2E8B6E)
                                            }
                                            Row(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(92.dp)
                                                    .clip(MochiRoundedRectangle(18.dp))
                                                    .background(MochiDefaults.groupedContainer()),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(Modifier.size(116.dp, 92.dp).background(stripe))
                                                Column(
                                                    Modifier.padding(horizontal = 16.dp),
                                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Text("设备 $page-$idx", style = MochiTheme.textStyles.titleMedium)
                                                    Text("空闲可连接", style = MochiTheme.textStyles.footnote)
                                                }
                                            }
                                        }
                                        item(key = "bottom-$page") {
                                            Spacer(Modifier.height(MochiTabScaffoldDefaults.contentBottomPadding()))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        try {
            var clock = 0L
            var prevMap: PixelMap? = null
            var globalFrame = 0

            fun stepFrame(note: String = "", keepCrop: MutableList<Pair<String, SkiaImage>>? = null): FrameMetrics {
                clock += 16_000_000L
                Snapshot.sendApplyNotifications()
                val img = scene.render(clock)
                try {
                    val fullBmp = img.toComposeImageBitmap()
                    val map = fullBmp.toPixelMap(startX = 0, startY = barCropTop, width = sceneW, height = barCropH)
                    if (keepCrop != null) {
                        val cropSurf = Surface.makeRasterN32Premul(sceneW / 2, barCropH / 2)
                        val subset = try {
                            cropSurf.canvas.drawImageRect(
                                img,
                                SkiaRect.makeXYWH(0f, barCropTop.toFloat(), sceneW.toFloat(), barCropH.toFloat()),
                                SkiaRect.makeWH((sceneW / 2).toFloat(), (barCropH / 2).toFloat()),
                            )
                            cropSurf.makeImageSnapshot()
                        } finally {
                            cropSurf.close()
                        }
                        keepCrop += "${clock / 1_000_000L}ms${if (note.isNotEmpty()) " $note" else ""}" to subset
                    }
                    val metrics = computeMetrics(
                        frameIndex = globalFrame++,
                        timeMs = clock / 1_000_000L,
                        note = note,
                        cur = map,
                        prev = prevMap,
                        iconCenterX = iconCenterX,
                    )
                    prevMap = map
                    return metrics
                } finally {
                    img.close()
                }
            }

            fun exportScenario(tag: String, title: String, crops: List<Pair<String, SkiaImage>>) {
                if (outDir == null || crops.isEmpty()) return
                val afterFile = File(outDir, "after-$modeTag-$tag.jpg")
                writeStrip(afterFile, "AFTER $title", crops)
                val beforeFile = File(outDir, "before-$modeTag-$tag.jpg")
                if (beforeFile.isFile) {
                    writeBeforeAfterComparison(
                        beforeFile = beforeFile,
                        afterFile = afterFile,
                        destFile = File(outDir, "compare-$modeTag-$tag.jpg"),
                    )
                }
            }

            repeat(4) { stepFrame("init") }

            // 1. 静止态（16 帧 @ 16ms）：零像素抖动
            prevMap = null
            stepFrame("idle-base")
            val idleFrames = ArrayList<FrameMetrics>()
            val idleCrops = if (outDir != null) ArrayList<Pair<String, SkiaImage>>() else null
            repeat(16) { idx ->
                val f = stepFrame("idle-$idx", if (idx < 10) idleCrops else null)
                idleFrames += f
                assertEquals("[$modeTag] 静止态第 $idx 帧不应出现任何像素抖动", 0f, f.maxPixelDelta, 0f)
            }
            if (reportLines != null) logSection(reportLines, "[$modeTag] 1. IDLE", idleFrames)
            if (idleCrops != null) {
                exportScenario("idle", "$modeTag IDLE", idleCrops)
                idleCrops.forEach { it.second.close() }
            }

            // 2. 内容纵向滚动（24 帧 @ 16ms）：纯色胶囊内部恒定不动，玻璃胶囊实时透出蓝 -> 橙 -> 绿背景变化
            prevMap = null
            val scrollBase = stepFrame("scroll-base")
            val scrollFrames = ArrayList<FrameMetrics>()
            val scrollCrops = if (outDir != null) ArrayList<Pair<String, SkiaImage>>() else null
            repeat(24) { idx ->
                composeScope?.launch { listStates[0]?.scrollBy(28f) }
                Snapshot.sendApplyNotifications()
                scrollFrames += stepFrame(
                    "scrollDown-$idx",
                    if (idx % 2 == 0 && (scrollCrops?.size ?: 0) < 12) scrollCrops else null,
                )
            }
            if (reportLines != null) logSection(reportLines, "[$modeTag] 2. SCROLLING CONTENT", scrollFrames)
            if (scrollCrops != null) {
                exportScenario("scroll", "$modeTag SCROLL", scrollCrops)
                scrollCrops.forEach { it.second.close() }
            }
            if (!glass) {
                for (f in scrollFrames) {
                    assertEquals("[$modeTag] 列表滚动期间不透明纯色胶囊内部像素必须严格恒定", 0f, f.innerMaxDelta, 0.004f)
                }
            } else {
                val minWarmth = minOf(scrollBase.leftGlassWarmth, scrollFrames.minOf { it.leftGlassWarmth })
                val maxWarmth = scrollFrames.maxOf { it.leftGlassWarmth }
                assertTrue(
                    "[$modeTag] 程序化滚动经过蓝/橙色块时玻璃底栏背景必须实时刷新，实际 warmth 范围 [$minWarmth, $maxWarmth]",
                    maxWarmth - minWarmth > 0.06f,
                )
            }

            repeat(14) { stepFrame("scroll-settle") }

            // 3A. 相邻标签点选 0 -> 1（首次进入未预热页，5 帧按压 + 松手）
            prevMap = null
            val base01 = stepFrame("tap0to1-base")
            val tap01Frames = ArrayList<FrameMetrics>()
            val tap01Crops = if (outDir != null) ArrayList<Pair<String, SkiaImage>>() else null
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(420f, barClickY), timeMillis = clock / 1_000_000L)
            repeat(5) { idx ->
                tap01Frames += stepFrame("hold1-$idx", if ((tap01Crops?.size ?: 0) < 16) tap01Crops else null)
            }
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(420f, barClickY), timeMillis = clock / 1_000_000L)
            repeat(25) { idx ->
                tap01Frames += stepFrame("rel1-$idx", if (idx < 11 && (tap01Crops?.size ?: 0) < 16) tap01Crops else null)
            }
            if (reportLines != null) logSection(reportLines, "[$modeTag] 3A. TAP 0 -> 1", tap01Frames)
            if (tap01Crops != null) {
                exportScenario("tap0to1", "$modeTag TAP 0->1 (5f press + release)", tap01Crops)
                tap01Crops.forEach { it.second.close() }
            }
            assertEquals(1, scaffoldState?.selectedIndex)
            val holdEndLeftInk = tap01Frames[4].leftLabelInk
            val maxPostReleaseLeftInk = tap01Frames.subList(5, 13).maxOf { it.leftLabelInk }
            assertTrue(
                "[$modeTag] 0->1 松手瞬间旧标签文字绝不可闪回清晰态：base=${base01.leftLabelInk}, holdEnd=$holdEndLeftInk, postReleaseMax=$maxPostReleaseLeftInk",
                maxPostReleaseLeftInk <= holdEndLeftInk + 45,
            )
            if (glass) {
                // 按压首帧不得出现空源闪洞（accent 突跌再暴涨）
                val a0 = tap01Frames[0].pillAccentCount
                val a1 = tap01Frames[1].pillAccentCount
                val a2 = tap01Frames[2].pillAccentCount
                val dipAndRebound = (a0 - a1) > 400 && (a2 - a1) > 400
                assertTrue("[$modeTag] 玻璃按压起手帧不得出现空背景闪洞：accent=[$a0, $a1, $a2]", !dipAndRebound)
                assertNoTailBackdropSnap(modeTag, "TAP 0->1", tap01Frames.subList(19, tap01Frames.size))
            }

            repeat(15) { stepFrame("settle-1") }

            // 3B. 相邻标签点选 1 -> 2（首次进入未预热页，5 帧按压 + 松手）
            prevMap = null
            stepFrame("tap1to2-base")
            val tap12Frames = ArrayList<FrameMetrics>()
            val tap12Crops = if (outDir != null) ArrayList<Pair<String, SkiaImage>>() else null
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(540f, barClickY), timeMillis = clock / 1_000_000L)
            repeat(5) { idx ->
                tap12Frames += stepFrame("hold2-$idx", if ((tap12Crops?.size ?: 0) < 16) tap12Crops else null)
            }
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(540f, barClickY), timeMillis = clock / 1_000_000L)
            repeat(25) { idx ->
                tap12Frames += stepFrame("rel2-$idx", if (idx < 11 && (tap12Crops?.size ?: 0) < 16) tap12Crops else null)
            }
            if (reportLines != null) logSection(reportLines, "[$modeTag] 3B. TAP 1 -> 2", tap12Frames)
            if (tap12Crops != null) {
                exportScenario("tap1to2", "$modeTag TAP 1->2 (5f press + release)", tap12Crops)
                tap12Crops.forEach { it.second.close() }
            }
            assertEquals(2, scaffoldState?.selectedIndex)
            val holdEndMidInk = tap12Frames[4].midLabelInk
            val maxPostReleaseMidInk = tap12Frames.subList(5, 13).maxOf { it.midLabelInk }
            assertTrue(
                "[$modeTag] 1->2 松手瞬间旧标签文字绝不可闪回清晰态：holdEnd=$holdEndMidInk, postReleaseMax=$maxPostReleaseMidInk",
                maxPostReleaseMidInk <= holdEndMidInk + 45,
            )
            if (glass) {
                assertNoTailBackdropSnap(modeTag, "TAP 1->2", tap12Frames.subList(19, tap12Frames.size))
            }

            repeat(15) { stepFrame("settle-2") }

            // 3C. 跨项点选 2 -> 0（已预热页，跨越中间项 1「远程协助」，5 帧按压 + 松手）
            prevMap = null
            val base20 = stepFrame("tap2to0-base")
            val tap20Frames = ArrayList<FrameMetrics>()
            val tap20Crops = if (outDir != null) ArrayList<Pair<String, SkiaImage>>() else null
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(180f, barClickY), timeMillis = clock / 1_000_000L)
            repeat(5) { idx ->
                tap20Frames += stepFrame("hold0-$idx", if ((tap20Crops?.size ?: 0) < 16) tap20Crops else null)
            }
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(180f, barClickY), timeMillis = clock / 1_000_000L)
            repeat(25) { idx ->
                tap20Frames += stepFrame("rel0-$idx", if (idx < 11 && (tap20Crops?.size ?: 0) < 16) tap20Crops else null)
            }
            if (reportLines != null) logSection(reportLines, "[$modeTag] 3C. NON-ADJACENT TAP 2 -> 0", tap20Frames)
            if (tap20Crops != null) {
                exportScenario("tap2to0", "$modeTag TAP 2->0 (non-adjacent)", tap20Crops)
                tap20Crops.forEach { it.second.close() }
            }
            assertEquals(0, scaffoldState?.selectedIndex)
            val holdEndRightInk = tap20Frames[4].rightLabelInk
            val maxPostReleaseRightInk = tap20Frames.subList(5, 13).maxOf { it.rightLabelInk }
            assertTrue(
                "[$modeTag] 2->0 松手瞬间右侧「我的」文字绝不可闪回：base=${base20.rightLabelInk}, holdEnd=$holdEndRightInk, postReleaseMax=$maxPostReleaseRightInk",
                maxPostReleaseRightInk <= holdEndRightInk + 45,
            )
            // 跨项点选期间中间项「远程协助」区域不应像选中态那样撑开涌现大量文字墨迹
            val peakMidInkDuringJump = tap20Frames.maxOf { it.midLabelInk }
            assertTrue(
                "[$modeTag] 跨项点选 2->0 期间中间项不应撑开闪现文字：base=${base20.midLabelInk}, peakMidInk=$peakMidInkDuringJump",
                peakMidInkDuringJump <= base20.midLabelInk + 90,
            )
            if (glass) {
                assertNoTailBackdropSnap(modeTag, "TAP 2->0", tap20Frames.subList(19, tap20Frames.size))
            }

            repeat(15) { stepFrame("settle-0") }

            // 3D. 1 帧极速点选 0 -> 2（跨项快点）
            prevMap = null
            stepFrame("quick0to2-base")
            val quick02Frames = ArrayList<FrameMetrics>()
            val quick02Crops = if (outDir != null) ArrayList<Pair<String, SkiaImage>>() else null
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(540f, barClickY), timeMillis = clock / 1_000_000L)
            quick02Frames += stepFrame("qhold2-0", quick02Crops)
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(540f, barClickY), timeMillis = clock / 1_000_000L)
            repeat(25) { idx ->
                quick02Frames += stepFrame("qrel2-$idx", if ((quick02Crops?.size ?: 0) < 16) quick02Crops else null)
            }
            if (reportLines != null) logSection(reportLines, "[$modeTag] 3D. QUICK 1F TAP 0 -> 2", quick02Frames)
            if (quick02Crops != null) {
                exportScenario("quick0to2", "$modeTag QUICK 1F TAP 0->2", quick02Crops)
                quick02Crops.forEach { it.second.close() }
            }
            assertEquals(2, scaffoldState?.selectedIndex)
            // 极速快点松手后旧标签「我的设备」应在 3 帧内彻底淡出且后续绝不闪回（玻璃态首帧气泡微放大允许 <=90px 光学膨胀）
            val qHoldInk = quick02Frames[0].leftLabelInk
            val qRel0Ink = quick02Frames[1].leftLabelInk
            val swellAllowance = if (glass) 90 else 30
            assertTrue(
                "[$modeTag] 极速快点 0->2 松手帧旧标签文字不得异常暴增：qhold=$qHoldInk, qrel0=$qRel0Ink",
                qRel0Ink <= qHoldInk + swellAllowance,
            )
            val maxPostFadeLeftInk = quick02Frames.subList(4, 15).maxOf { it.leftLabelInk }
            assertTrue(
                "[$modeTag] 极速快点 0->2 旧标签淡出后绝不可二次闪回：postFadeMax=$maxPostFadeLeftInk",
                maxPostFadeLeftInk <= 35,
            )
            if (glass) {
                assertNoTailBackdropSnap(modeTag, "QUICK 0->2", quick02Frames.subList(15, quick02Frames.size))
            }

            repeat(15) { stepFrame("settle-2b") }

            // 3E. 连续快速打断切页（2 -> 0 半途 5 帧改点 1，再半途 5 帧改点 2）：验证残差衰减零突变
            prevMap = null
            stepFrame("interrupt-base")
            val interruptFrames = ArrayList<FrameMetrics>()
            scene.sendPointerEvent(PointerEventType.Press, position = Offset(180f, barClickY), timeMillis = clock / 1_000_000L)
            interruptFrames += stepFrame("int0-hold")
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(180f, barClickY), timeMillis = clock / 1_000_000L)
            repeat(5) { idx -> interruptFrames += stepFrame("int0-fly-$idx") }

            scene.sendPointerEvent(PointerEventType.Press, position = Offset(360f, barClickY), timeMillis = clock / 1_000_000L)
            interruptFrames += stepFrame("int1-hold")
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(360f, barClickY), timeMillis = clock / 1_000_000L)
            repeat(5) { idx -> interruptFrames += stepFrame("int1-fly-$idx") }

            scene.sendPointerEvent(PointerEventType.Press, position = Offset(540f, barClickY), timeMillis = clock / 1_000_000L)
            interruptFrames += stepFrame("int2-hold")
            scene.sendPointerEvent(PointerEventType.Release, position = Offset(540f, barClickY), timeMillis = clock / 1_000_000L)
            repeat(20) { idx -> interruptFrames += stepFrame("int2-fly-$idx") }
            if (reportLines != null) logSection(reportLines, "[$modeTag] 3E. RAPID INTERRUPT 2->0->1->2", interruptFrames)
            val maxInterruptMeanDelta = interruptFrames.maxOf { it.meanAbsDelta }
            val maxInterruptInnerMeanDelta = interruptFrames.maxOf { it.innerMeanDelta }
            val innerLimit = if (glass) 0.25f else 0.15f
            assertTrue(
                "[$modeTag] 连续打断切页期间底栏与胶囊内部不得出现整块闪灭或断崖跳变：maxMeanDelta=$maxInterruptMeanDelta, maxInnerMeanDelta=$maxInterruptInnerMeanDelta",
                maxInterruptMeanDelta < 0.11f && maxInterruptInnerMeanDelta < innerLimit,
            )
        } finally {
            scene.close()
        }
    }

    private fun assertNoTailBackdropSnap(modeTag: String, label: String, tailFrames: List<FrameMetrics>) {
        // 切页收尾期（过渡完成移除旧页层前后）帧间变化应平滑衰减，绝不能像背景源冻结后单帧弹变那样突然回跳激增
        for (i in 1 until tailFrames.size) {
            val prev = tailFrames[i - 1]
            val cur = tailFrames[i]
            val meanJump = cur.meanAbsDelta - prev.meanAbsDelta
            val warmthJump = abs(cur.leftGlassWarmth - prev.leftGlassWarmth)
            assertTrue(
                "[$modeTag] $label 切页收尾帧 ${cur.note} 不得发生旧页到新页的单帧背景突跳：prevMeanD=${prev.meanAbsDelta}, curMeanD=${cur.meanAbsDelta}, warmthJump=$warmthJump",
                meanJump < 0.012f && warmthJump < 0.08f,
            )
        }
        val settledTailMax = tailFrames.takeLast(4).maxOf { it.meanAbsDelta }
        assertTrue(
            "[$modeTag] $label 切页尾声应平稳落定：settledTailMax=$settledTailMax",
            settledTailMax < 0.016f,
        )
    }

    private fun computeMetrics(
        frameIndex: Int,
        timeMs: Long,
        note: String,
        cur: PixelMap,
        prev: PixelMap?,
        iconCenterX: FloatArray,
    ): FrameMetrics {
        var lumaSum = 0.0
        var absDeltaSum = 0.0
        var maxDelta = 0f

        // 胶囊稳态核心带（避开两侧随标签伸缩平移的圆头与外部滚动卡片）：x in [230, 490), y in [74, 110)
        val innerX0 = 230
        val innerX1 = 490
        val innerY0 = 74
        val innerY1 = 110
        var innerDeltaSum = 0.0
        var innerMaxDelta = 0f
        val innerPixels = (innerX1 - innerX0) * (innerY1 - innerY0)

        // 根据本帧各格图标中心实时跟踪其右侧文字空档（与左右图标均保持 >=30px 净距，避免把平移中的图标误计为文字墨迹）
        val leftTextX0 = (iconCenterX[0] + 30f).toInt()
        val leftTextX1 = min((iconCenterX[0] + 132f).toInt(), (iconCenterX[1] - 30f).toInt())
        val midTextX0 = (iconCenterX[1] + 30f).toInt()
        val midTextX1 = min((iconCenterX[1] + 132f).toInt(), (iconCenterX[2] - 30f).toInt())
        val rightTextX0 = (iconCenterX[2] + 30f).toInt()
        val rightTextX1 = (iconCenterX[2] + 62f).toInt()

        var pillAccent = 0
        var leftInk = 0
        var midInk = 0
        var rightInk = 0
        var warmthSum = 0.0
        var warmthCount = 0

        for (y in 0 until cur.height) {
            for (x in 0 until cur.width) {
                val c = cur[x, y]
                val lum = 0.2126f * c.red + 0.7152f * c.green + 0.0722f * c.blue
                lumaSum += lum

                if (y in 66..118 && x in 110..610) {
                    // 主题强调色（深绿/蓝选中前景）像素统计
                    if (c.green > c.red + 0.08f || c.blue > c.red + 0.12f) {
                        pillAccent++
                    }
                }

                // 三格横排文字区域的深色/着色字形墨迹计数（y in [78, 105] 避开上下边框）
                if (y in 78..105 && lum < 0.55f) {
                    when {
                        x in leftTextX0..leftTextX1 -> leftInk++
                        x in midTextX0..midTextX1 -> midInk++
                        x in rightTextX0..rightTextX1 -> rightInk++
                    }
                }

                // 左侧玻璃背景采样区（位于左侧图标与胶囊左缘之间，避开文字区）：红减蓝衡量蓝卡 -> 橙卡过渡
                if (x in 132..152 && y in 76..108) {
                    warmthSum += (c.red - c.blue)
                    warmthCount++
                }

                if (prev != null) {
                    val p = prev[x, y]
                    val d = max(max(abs(c.red - p.red), abs(c.green - p.green)), abs(c.blue - p.blue))
                    absDeltaSum += d
                    if (d > maxDelta) maxDelta = d
                    if (x in innerX0 until innerX1 && y in innerY0 until innerY1) {
                        innerDeltaSum += d
                        if (d > innerMaxDelta) innerMaxDelta = d
                    }
                }
            }
        }
        val total = (cur.width * cur.height).coerceAtLeast(1)
        return FrameMetrics(
            frameIndex = frameIndex,
            timeMs = timeMs,
            note = note,
            meanLuma = (lumaSum / total).toFloat(),
            meanAbsDelta = if (prev == null) 0f else (absDeltaSum / total).toFloat(),
            maxPixelDelta = maxDelta,
            innerMeanDelta = if (prev == null) 0f else (innerDeltaSum / innerPixels).toFloat(),
            innerMaxDelta = innerMaxDelta,
            pillAccentCount = pillAccent,
            leftLabelInk = leftInk,
            midLabelInk = midInk,
            rightLabelInk = rightInk,
            leftGlassWarmth = if (warmthCount > 0) (warmthSum / warmthCount).toFloat() else 0f,
        )
    }

    private fun logSection(out: MutableList<String>, header: String, frames: List<FrameMetrics>) {
        out += "============================================================"
        out += header
        for (f in frames) {
            out += String.format(
                Locale.US,
                "  f=%03d (%4dms) %-14s | luma=%.4f | meanD=%.4f maxD=%.3f | inMeanD=%.4f inMaxD=%.3f | acc=%4d | ink=[%4d,%4d,%4d] | warm=%+.4f",
                f.frameIndex,
                f.timeMs,
                f.note,
                f.meanLuma,
                f.meanAbsDelta,
                f.maxPixelDelta,
                f.innerMeanDelta,
                f.innerMaxDelta,
                f.pillAccentCount,
                f.leftLabelInk,
                f.midLabelInk,
                f.rightLabelInk,
                f.leftGlassWarmth,
            )
        }
    }

    private fun writeStrip(file: File, title: String, crops: List<Pair<String, SkiaImage>>) {
        if (crops.isEmpty()) return
        file.parentFile?.mkdirs()
        val cols = 4
        val rows = (crops.size + cols - 1) / cols
        val cellW = crops.first().second.width
        val cellH = crops.first().second.height
        val pad = 12
        val gap = 8
        val labelH = 20
        val titleH = 28
        val sheetW = pad * 2 + cols * cellW + (cols - 1) * gap
        val sheetH = pad * 2 + titleH + rows * (cellH + labelH) + (rows - 1) * gap

        val typeface = FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
            ?: FontMgr.default.legacyMakeTypeface("", FontStyle.BOLD)
        val titleFont = Font(typeface, 15f)
        val labelFont = Font(typeface, 12f)
        val surface = Surface.makeRasterN32Premul(sheetW, sheetH)
        try {
            val c = surface.canvas
            c.clear(Color(0xFF1A1A20).toArgb())
            SkiaPaint().use { p ->
                p.color = Color(0xFFF0F0F5).toArgb()
                c.drawString(title, pad.toFloat(), (pad + 16).toFloat(), titleFont, p)
                crops.forEachIndexed { idx, (label, img) ->
                    val col = idx % cols
                    val row = idx / cols
                    val x = pad + col * (cellW + gap)
                    val y = pad + titleH + row * (cellH + labelH + gap)
                    p.color = Color(0xFFB8B8C4).toArgb()
                    c.drawString(label, x.toFloat(), (y + 13).toFloat(), labelFont, p)
                    c.drawImageRect(
                        img,
                        SkiaRect.makeWH(img.width.toFloat(), img.height.toFloat()),
                        SkiaRect.makeXYWH(x.toFloat(), (y + labelH).toFloat(), cellW.toFloat(), cellH.toFloat()),
                    )
                }
            }
            surface.makeImageSnapshot().use { snap ->
                val bytes = checkNotNull(snap.encodeToData(EncodedImageFormat.JPEG, 86)).bytes
                file.writeBytes(bytes)
            }
        } finally {
            titleFont.close()
            labelFont.close()
            surface.close()
        }
    }

    private fun writeBeforeAfterComparison(beforeFile: File, afterFile: File, destFile: File) {
        val beforeImg = SkiaImage.makeFromEncoded(beforeFile.readBytes())
        val afterImg = SkiaImage.makeFromEncoded(afterFile.readBytes())
        try {
            val w = maxOf(beforeImg.width, afterImg.width)
            val divider = 6
            val h = beforeImg.height + divider + afterImg.height
            val surface = Surface.makeRasterN32Premul(w, h)
            try {
                val c = surface.canvas
                c.clear(Color(0xFF3A3A46).toArgb())
                c.drawImage(beforeImg, 0f, 0f)
                c.drawImage(afterImg, 0f, (beforeImg.height + divider).toFloat())
                surface.makeImageSnapshot().use { snap ->
                    val bytes = checkNotNull(snap.encodeToData(EncodedImageFormat.JPEG, 85)).bytes
                    destFile.writeBytes(bytes)
                }
            } finally {
                surface.close()
            }
        } finally {
            beforeImg.close()
            afterImg.close()
        }
    }

    private fun tabItem(index: Int, label: String, fallbackColor: Color, iconCenterX: FloatArray): MochiTabItem = MochiTabItem(
        label = label,
        selectedIcon = { tint ->
            val c = if (tint == Color.Unspecified) fallbackColor else tint
            Box(
                Modifier
                    .size(20.dp)
                    .onGloballyPositioned { coords ->
                        iconCenterX[index] = coords.positionInRoot().x + coords.size.width / 2f
                    }
                    .background(c, CircleShape),
            )
        },
    ) { tint ->
        val c = if (tint == Color.Unspecified) fallbackColor else tint
        Box(
            Modifier
                .size(20.dp)
                .onGloballyPositioned { coords ->
                    iconCenterX[index] = coords.positionInRoot().x + coords.size.width / 2f
                }
                .background(c.copy(alpha = c.alpha * 0.65f), MochiRoundedRectangle(6.dp)),
        )
    }
}
