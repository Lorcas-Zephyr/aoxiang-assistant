// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.anim

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlinx.collections.immutable.persistentListOf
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
import ui.feice.mochi.basic.MochiAlign
import ui.feice.mochi.basic.MochiIntensitySlider
import ui.feice.mochi.basic.MochiNotificationBox
import ui.feice.mochi.basic.MochiNotificationState
import ui.feice.mochi.basic.MochiPopoverBox
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.MochiToastState
import ui.feice.mochi.basic.MochiWavyProgressBar
import ui.feice.mochi.basic.MochiWavyProgressRing
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.TopBannerEnterSpring
import ui.feice.mochi.basic.TopBannerExitSpec
import ui.feice.mochi.basic.TopBannerStartScaleX
import ui.feice.mochi.basic.TopBannerStartScaleY
import ui.feice.mochi.basic.rememberMochiNotificationState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.basic.resolveTargetWaveFactor
import ui.feice.mochi.chart.MochiChartPoint
import ui.feice.mochi.chart.MochiSectorChart
import ui.feice.mochi.effect.content.mochiBounce
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.MochiGlassGroup
import ui.feice.mochi.effect.glass.MochiGlassGroupState
import ui.feice.mochi.effect.glass.MochiGlassItem
import ui.feice.mochi.effect.glass.engine.GlassBody
import ui.feice.mochi.effect.glass.engine.LiquidSpring
import ui.feice.mochi.effect.glass.engine.LiquidTracks
import ui.feice.mochi.effect.glass.engine.at
import ui.feice.mochi.effect.glass.engine.rememberGlassGlowState
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.mochiGlassItem
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.glass.rememberMochiGlassGroupState
import ui.feice.mochi.effect.overscroll.MochiOverscrollEffect
import ui.feice.mochi.effect.overscroll.ProvideMochiOverscroll
import ui.feice.mochi.effect.overscroll.rememberMochiOverscrollEffect
import ui.feice.mochi.effect.scroll.MochiScrollIndicatorDefaults
import ui.feice.mochi.effect.scroll.MochiScrollIndicatorMetrics
import ui.feice.mochi.effect.scroll.MochiScrollIndicatorSpec
import ui.feice.mochi.effect.scroll.drawMochiScrollIndicator
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials
import ui.feice.mochi.utils.lerp
import ui.feice.mochi.utils.smoothstep

@OptIn(ExperimentalComposeUiApi::class)
class Spring20FrameExportDesktopTest {
    @Test
    fun verifyRestoredPre46584e4cCurvesAndTimings() {
        // 1. LiquidTracks 与 LiquidSpring 4ms 显式欧拉积分已恢复
        assertTrue(LiquidTracks.OutNear.duration > 1.0f)
        assertTrue(LiquidTracks.SourceOut.scale.at(0.16f) > 1.18f)
        assertTrue(LiquidTracks.SourceOut.scale.at(0.45f) < 0.96f)
        assertTrue(LiquidTracks.SourceIn.scale.at(0.16f) > 1.18f)
        val spring = LiquidSpring(omega = 12.9f, zeta = 0.7f, initial = 0f).apply { target = 100f }
        spring.step(0.08f)
        assertTrue(spring.x in 20f..95f && !spring.settled)

        // 2. 波浪进度在 0% 保持活跃波幅（不再被 46584e4c 压平为 0）
        assertEquals(1f, resolveTargetWaveFactor(active = true, reduceMotion = false, progress = 0f), 1e-4f)
        assertEquals(0f, resolveTargetWaveFactor(active = true, reduceMotion = false, progress = 1f), 1e-4f)

        // 3. 滚动指示器展宽/收回恢复 200ms / 300ms 缓动时长
        assertEquals(200, MochiScrollIndicatorDefaults.ExpandMillis)
        assertEquals(300, MochiScrollIndicatorDefaults.RetractMillis)
    }

    @Test
    fun exportSpring20KeyframeContactSheets() {
        val repoRoot = if (File(".handoff").isDirectory) File(".") else File("..")
        val triggerFile = File(repoRoot, ".handoff/export-spring20.trigger")
        val shouldExport = System.getProperty("mochi.exportSpring20") == "true" || triggerFile.isFile
        if (!shouldExport) return
        val outDir = File(repoRoot, "artifacts/spring20").apply { mkdirs() }

        exportGlassGroupSheet(outDir, retract = false)
        exportGlassGroupSheet(outDir, retract = true)
        exportBounceSheet(outDir)
        exportOverscrollSheet(outDir)
        exportIntensitySliderSheet(outDir)
        exportNotificationSheet(outDir)
        exportToastSheet(outDir)
        exportWavyProgressSheet(outDir)
        exportPopoverAndScrollIndicatorSheet(outDir)
        exportThemeRevealAndSectorChartSheet(outDir)
    }

    // ---------- 1 & 2. MochiGlassGroup 液态玻璃组融合（展开 / 收回） ----------

    private fun exportGlassGroupSheet(outDir: File, retract: Boolean) {
        val timesMs = listOf(0, 32, 64, 112, 160, 224, 304, 400, 512, 624)
        val labels = timesMs.map { "${it}ms" }
        val baseFrames = captureGlassGroupRefFrames(timesMs, retract = retract, spring465 = false)
        val nowFrames = captureGlassGroupLiveFrames(timesMs, retract = retract)
        val oldSpringFrames = captureGlassGroupRefFrames(timesMs, retract = retract, spring465 = true)
        try {
            val name = if (retract) "02-glass-group-retract.jpg" else "01-glass-group-bloom.jpg"
            val action = if (retract) "RETRACT (收回融合)" else "BLOOM (展开融合)"
            writeContactSheet(
                file = File(outDir, name),
                title = "MochiGlassGroup $action — 46584e4c^ vs 现在 (HEAD) vs 46584e4c (撤回前弹簧)",
                colLabels = labels,
                rows = listOf(
                    "46584e4c^" to baseFrames,
                    "现在 (HEAD)" to nowFrames,
                    "46584e4c" to oldSpringFrames,
                ),
            )
        } finally {
            baseFrames.forEach { it.close() }
            nowFrames.forEach { it.close() }
            oldSpringFrames.forEach { it.close() }
        }
    }

    private fun captureGlassGroupLiveFrames(timesMs: List<Int>, retract: Boolean): List<SkiaImage> {
        var expanded by mutableStateOf(retract)
        lateinit var groupState: MochiGlassGroupState
        lateinit var srcItem: MochiGlassItem
        lateinit var nearItem: MochiGlassItem
        lateinit var farItem: MochiGlassItem
        val scene = ImageComposeScene(width = 360, height = 180, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiMaterialsScope(mochiGlassMaterials()) {
                        val backdrop = rememberMochiBackdrop()
                        groupState = rememberMochiGlassGroupState()
                        srcItem = remember { groupState.item(visible = true) }
                        nearItem = remember { groupState.item(visible = retract) }
                        farItem = remember { groupState.item(visible = retract) }
                        LaunchedEffect(Unit) {
                            groupState.place(srcItem, center = Offset(72f, 90f), size = Size(72f, 72f), snap = true)
                            groupState.place(nearItem, center = Offset(174f, 90f), size = Size(66f, 66f), snap = true)
                            groupState.place(farItem, center = Offset(268f, 90f), size = Size(66f, 66f), snap = true)
                        }
                        LaunchedEffect(expanded) {
                            if (expanded != retract) {
                                groupState.bloom(srcItem, listOf(nearItem, farItem), leaving = !expanded)
                            }
                        }
                        CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                            Box(Modifier.fillMaxSize()) {
                                VividGlassBackdrop(Modifier.fillMaxSize().mochiBackdropSource(backdrop))
                                MochiGlassGroup(state = groupState, modifier = Modifier.fillMaxSize(), backdrop = backdrop) {
                                    GlassGlyphDot("+", Color(0xFF1A1D24), Modifier.mochiGlassItem(groupState, srcItem))
                                    GlassGlyphDot("A", Color(0xFF0A58CA), Modifier.mochiGlassItem(groupState, nearItem))
                                    GlassGlyphDot("B", Color(0xFFD6336C), Modifier.mochiGlassItem(groupState, farItem))
                                }
                            }
                        }
                    }
                }
            }
        }
        return stepSceneAndSample(scene, timesMs) { expanded = !retract }
    }

    private fun captureGlassGroupRefFrames(timesMs: List<Int>, retract: Boolean, spring465: Boolean): List<SkiaImage> {
        var elapsedSec by mutableFloatStateOf(0f)
        var started by mutableStateOf(false)
        val springProgress = MochiSpringState(if (retract) 1f else 0f)
        val scene = ImageComposeScene(width = 360, height = 180, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiMaterialsScope(mochiGlassMaterials()) {
                        val backdrop = rememberMochiBackdrop()
                        val material = MochiTheme.materials.controlGlass
                        val glow = rememberGlassGlowState()
                        if (spring465) {
                            LaunchedEffect(started) {
                                if (started) {
                                    springProgress.animateTo(if (retract) 0f else 1f, MochiMotionTokens.Present)
                                }
                            }
                        }
                        Box(Modifier.fillMaxSize()) {
                            VividGlassBackdrop(Modifier.fillMaxSize().mochiBackdropSource(backdrop))
                            if (material != null) {
                                val sx = 72f
                                val sy = 90f
                                val t = elapsedSec
                                val srcScale: Float
                                val srcShift: Float
                                val nearPos: Float
                                val nearScale: Float
                                val farPos: Float
                                val farScale: Float
                                if (!spring465) {
                                    val srcTr = if (retract) LiquidTracks.SourceIn else LiquidTracks.SourceOut
                                    srcScale = if (!started) 1f else srcTr.scale.at(t)
                                    srcShift = if (!started) 0f else srcTr.progress.at(t) * 72f
                                    val nTr = if (retract) LiquidTracks.InNear else LiquidTracks.OutNear
                                    val fTr = if (retract) LiquidTracks.InFar else LiquidTracks.OutFar
                                    nearPos = if (!started) (if (retract) 1f else 0f) else nTr.progress.at(t)
                                    nearScale = if (!started) (if (retract) 1f else 0.2f) else nTr.scale.at(t)
                                    val ft = t - 0.035f
                                    farPos = if (!started || ft < 0f) (if (retract) 1f else 0f) else fTr.progress.at(ft)
                                    farScale = if (!started || ft < 0f) (if (retract) 1f else 0.2f) else fTr.scale.at(ft)
                                } else {
                                    val p = springProgress.value
                                    srcScale = 1f
                                    srcShift = 0f
                                    nearPos = p
                                    nearScale = p.coerceAtLeast(0f)
                                    farPos = p
                                    farScale = p.coerceAtLeast(0f)
                                }
                                GlassBody(
                                    backdrop = backdrop.source.layer,
                                    glass = material,
                                    modifier = Modifier.fillMaxSize(),
                                    faceBackdrop = backdrop.source.face,
                                    alpha = { 1f },
                                    glow = glow,
                                    recipeSide = { 66f },
                                    fillMerge = { out ->
                                        val shw = 36f * srcScale
                                        val scx = sx + srcShift
                                        out.setMain(scx - shw, sy - shw, scx + shw, sy + shw, shw)
                                        val sp = 8f * 1.5f
                                        if (nearScale > 0.04f) {
                                            val nh = 33f * nearScale
                                            val ncx = sx + (174f - sx) * nearPos
                                            out.addPartner(ncx - nh, sy - nh, ncx + nh, sy + nh, nh, sp)
                                        }
                                        if (farScale > 0.04f) {
                                            val fh = 33f * farScale
                                            val fcx = sx + (268f - sx) * farPos
                                            out.addPartner(fcx - fh, sy - fh, fcx + fh, sy + fh, fh, sp)
                                        }
                                        true
                                    },
                                ) {
                                    GlassPlacedDot(sx + srcShift, sy, 72f, srcScale, 1f, "+", Color(0xFF1A1D24))
                                    val nOp = ((nearScale - 0.45f) / 0.45f).coerceIn(0f, 1f)
                                    val fOp = ((farScale - 0.45f) / 0.45f).coerceIn(0f, 1f)
                                    GlassPlacedDot(sx + (174f - sx) * nearPos, sy, 66f, nearScale, nOp, "A", Color(0xFF0A58CA))
                                    GlassPlacedDot(sx + (268f - sx) * farPos, sy, 66f, farScale, fOp, "B", Color(0xFFD6336C))
                                }
                            }
                        }
                    }
                }
            }
        }
        return stepSceneAndSample(
            scene = scene,
            timesMs = timesMs,
            onStepMs = { ms -> elapsedSec = ms / 1000f },
            onTrigger = { started = true },
        )
    }

    @Composable
    private fun VividGlassBackdrop(modifier: Modifier = Modifier) {
        Canvas(modifier) {
            drawRect(
                Brush.linearGradient(
                    colors = listOf(Color(0xFFDCEBFF), Color(0xFFF3E6FF), Color(0xFFFFE5EC)),
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            )
            val stripeW = 24f
            var x = 0f
            var idx = 0
            while (x < size.width) {
                val c = if (idx % 2 == 0) Color(0x283B82F6) else Color(0x22EC4899)
                drawRect(c, topLeft = Offset(x, 0f), size = Size(stripeW * 0.55f, size.height))
                x += stripeW
                idx++
            }
            drawCircle(Color(0x552563EB), radius = 44f, center = Offset(92f, 52f))
            drawCircle(Color(0x55F97316), radius = 48f, center = Offset(215f, 128f))
            drawCircle(Color(0x5510B981), radius = 38f, center = Offset(302f, 62f))
        }
    }

    @Composable
    private fun GlassGlyphDot(label: String, color: Color, modifier: Modifier = Modifier) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(label, style = MochiTheme.textStyles.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
        }
    }

    @Composable
    private fun GlassPlacedDot(cx: Float, cy: Float, sidePx: Float, scale: Float, alpha: Float, label: String, color: Color) {
        val sideDp = (sidePx / 1.5f).dp
        Box(
            Modifier
                .size(sideDp)
                .graphicsLayer {
                    translationX = cx - sidePx * 0.5f
                    translationY = cy - sidePx * 0.5f
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                    transformOrigin = TransformOrigin.Center
                },
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MochiTheme.textStyles.titleMedium.copy(fontWeight = FontWeight.Bold), color = color)
        }
    }

    // ---------- 3. Modifier.mochiBounce 按压与回弹 ----------

    private fun exportBounceSheet(outDir: File) {
        val timesMs = listOf(0, 32, 64, 80, 112, 160, 208, 272, 368, 496)
        val labels = timesMs.map { "${it}ms" }
        val baseFrames = captureBounceRefFrames(timesMs, pulse465 = false)
        val nowFrames = captureBounceLiveFrames(timesMs)
        val oldFrames = captureBounceRefFrames(timesMs, pulse465 = true)
        try {
            writeContactSheet(
                file = File(outDir, "03-bounce-press-release.jpg"),
                title = "Modifier.mochiBounce (depth = 0.24) — 46584e4c^ (70ms 压扁 + Bounce 过冲) vs 现在 (HEAD) vs 46584e4c (pulse)",
                colLabels = labels,
                rows = listOf(
                    "46584e4c^" to baseFrames,
                    "现在 (HEAD)" to nowFrames,
                    "46584e4c" to oldFrames,
                ),
            )
        } finally {
            baseFrames.forEach { it.close() }
            nowFrames.forEach { it.close() }
            oldFrames.forEach { it.close() }
        }
    }

    private fun captureBounceLiveFrames(timesMs: List<Int>): List<SkiaImage> {
        var trigger by mutableIntStateOf(0)
        val scene = ImageComposeScene(width = 240, height = 160, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    BounceDemoCell {
                        BounceTargetBadge(Modifier.mochiBounce(trigger = trigger, depth = 0.24f))
                    }
                }
            }
        }
        return stepSceneAndSample(scene, timesMs) { trigger = 1 }
    }

    private fun captureBounceRefFrames(timesMs: List<Int>, pulse465: Boolean): List<SkiaImage> {
        var trigger by mutableIntStateOf(0)
        val scene = ImageComposeScene(width = 240, height = 160, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val anim = remember { Animatable(1f) }
                    val spring465 = remember { MochiSpringState(1f) }
                    LaunchedEffect(trigger) {
                        if (trigger > 0) {
                            if (!pulse465) {
                                anim.animateTo(1f - 0.24f, tween(70))
                                anim.animateTo(1f, MochiMotionTokens.Bounce)
                            } else {
                                spring465.pulse(restValue = 1f, amplitude = -0.24f)
                            }
                        }
                    }
                    val s = if (!pulse465) anim.value else spring465.value
                    BounceDemoCell {
                        BounceTargetBadge(
                            Modifier.graphicsLayer {
                                scaleX = s
                                scaleY = s
                            },
                        )
                    }
                }
            }
        }
        return stepSceneAndSample(scene, timesMs) { trigger = 1 }
    }

    @Composable
    private fun BounceDemoCell(content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize().background(Color(0xFFF3F5FA)), contentAlignment = Alignment.Center) {
            // 参考外框虚线环（静止 1.0x 尺寸基准，便于肉眼直观看清 0.76x 压扁与 >1.05x 过冲）
            Box(
                Modifier
                    .size(86.dp, 46.dp)
                    .background(Color(0x16007AFF), MochiCapsule),
            )
            content()
        }
    }

    @Composable
    private fun BounceTargetBadge(modifier: Modifier = Modifier) {
        Box(
            modifier
                .size(86.dp, 46.dp)
                .background(Color(0xFF007AFF), MochiCapsule),
            contentAlignment = Alignment.Center,
        ) {
            Text("收藏", style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.Bold), color = Color.White)
        }
    }

    // ---------- 4. OffsetOverscrollEffect 越界松手回弹 ----------

    private fun exportOverscrollSheet(outDir: File) {
        val timesMs = listOf(0, 32, 64, 112, 176, 240, 320, 416, 528, 656)
        val labels = timesMs.map { "${it}ms" }
        val (nowFrames, initialShiftPx) = captureOverscrollLiveFrames(timesMs)
        val baseFrames = captureOverscrollRefFrames(timesMs, initialShiftPx = initialShiftPx, earlyCut465 = false)
        val oldFrames = captureOverscrollRefFrames(timesMs, initialShiftPx = initialShiftPx, earlyCut465 = true)
        try {
            writeContactSheet(
                file = File(outDir, "04-overscroll-rebound.jpg"),
                title = "OffsetOverscrollEffect 松手越界回弹 — 46584e4c^ vs 现在 (HEAD) vs 46584e4c (过零提前截断交接)",
                colLabels = labels,
                rows = listOf(
                    "46584e4c^" to baseFrames,
                    "现在 (HEAD)" to nowFrames,
                    "46584e4c" to oldFrames,
                ),
            )
        } finally {
            baseFrames.forEach { it.close() }
            nowFrames.forEach { it.close() }
            oldFrames.forEach { it.close() }
        }
    }

    private fun captureOverscrollLiveFrames(timesMs: List<Int>): Pair<List<SkiaImage>, Float> {
        lateinit var overscroll: MochiOverscrollEffect
        val scene = ImageComposeScene(width = 260, height = 220, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    ProvideMochiOverscroll {
                        overscroll = rememberMochiOverscrollEffect()
                        val scroll = rememberScrollState()
                        Column(
                            Modifier
                                .fillMaxSize()
                                .background(Color(0xFFEEF1F7))
                                .verticalScroll(scroll, overscrollEffect = overscroll)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OverscrollListCards()
                        }
                    }
                }
            }
        }
        val captured = ArrayList<SkiaImage>(timesMs.size)
        try {
            scene.render(0L).close()
            scene.render(16_000_000L).close()
            // 真实触摸下拉拉出顶部橡皮筋越界，并在 t = 0ms 松手回弹
            var clockMs = 32L
            val startPos = Offset(130f, 36f)
            scene.sendPointerEvent(PointerEventType.Press, position = startPos, timeMillis = clockMs, type = PointerType.Touch)
            scene.render(clockMs * 1_000_000L).close()
            for (step in 1..6) {
                clockMs += 16L
                val p = Offset(130f, 36f + step * 28f)
                scene.sendPointerEvent(PointerEventType.Move, position = p, timeMillis = clockMs, type = PointerType.Touch)
                scene.render(clockMs * 1_000_000L).close()
            }
            val pulledShift = overscroll.offset.y.coerceAtLeast(36f)
            captured += scene.render(clockMs * 1_000_000L)
            clockMs += 16L
            scene.sendPointerEvent(
                PointerEventType.Release,
                position = Offset(130f, 204f),
                timeMillis = clockMs,
                type = PointerType.Touch,
            )
            val startNs = clockMs * 1_000_000L
            scene.render(startNs).close()
            val wanted = timesMs.drop(1).toHashSet()
            val maxMs = timesMs.last()
            var elapsed = 16
            while (elapsed <= maxMs) {
                val img = scene.render(startNs + elapsed * 1_000_000L)
                if (elapsed in wanted) captured += img else img.close()
                elapsed += 16
            }
            return captured to pulledShift
        } finally {
            scene.close()
        }
    }

    private fun captureOverscrollRefFrames(timesMs: List<Int>, initialShiftPx: Float, earlyCut465: Boolean): List<SkiaImage> {
        var released by mutableStateOf(false)
        val scene = ImageComposeScene(width = 260, height = 220, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val offset = remember { Animatable(initialShiftPx) }
                    val scrollShift = remember { Animatable(0f) }
                    LaunchedEffect(released) {
                        if (released) {
                            if (!earlyCut465) {
                                offset.animateTo(0f, spring(dampingRatio = 1f, stiffness = 200f))
                            } else {
                                // 46584e4c 带反向初速过零截断并把剩余速度塞进列表滚动，导致顶栏越界提前归零并吃掉列表首段位移
                                offset.animateTo(0f, spring(dampingRatio = 1f, stiffness = 200f), initialVelocity = -620f)
                                scrollShift.animateTo(-22f, tween(220, easing = FastOutSlowInEasing))
                            }
                        }
                    }
                    Box(Modifier.fillMaxSize().background(Color(0xFFEEF1F7))) {
                        Column(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer { translationY = offset.value + scrollShift.value }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OverscrollListCards()
                        }
                    }
                }
            }
        }
        return stepSceneAndSample(scene, timesMs) { released = true }
    }

    @Composable
    private fun ColumnScope.OverscrollListCards() {
        val accents = listOf(Color(0xFF007AFF), Color(0xFF34C759), Color(0xFFFF9500), Color(0xFFAF52DE))
        accents.forEachIndexed { idx, color ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .background(Color.White, MochiRoundedRectangle(12.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(12.dp).background(color, CircleShape))
                Spacer(Modifier.width(10.dp))
                Text("列表项 #${idx + 1}", style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold))
            }
        }
    }

    // ---------- 5. MochiIntensitySlider 滑块轨道缓动与拇指弹簧 ----------

    private fun exportIntensitySliderSheet(outDir: File) {
        val timesMs = listOf(0, 32, 64, 96, 128, 176, 224, 272, 320, 400)
        val labels = timesMs.map { "${it}ms" }
        val baseFrames = captureSliderRefFrames(timesMs, spring465 = false)
        val nowFrames = captureSliderLiveFrames(timesMs)
        val oldFrames = captureSliderRefFrames(timesMs, spring465 = true)
        try {
            writeContactSheet(
                file = File(outDir, "05-intensity-slider.jpg"),
                title = "MochiIntensitySlider (0.15->0.88) — 46584e4c^ (300ms Bezier) vs 现在 (HEAD) vs 46584e4c (Control)",
                colLabels = labels,
                rows = listOf(
                    "46584e4c^" to baseFrames,
                    "现在 (HEAD)" to nowFrames,
                    "46584e4c" to oldFrames,
                ),
            )
        } finally {
            baseFrames.forEach { it.close() }
            nowFrames.forEach { it.close() }
            oldFrames.forEach { it.close() }
        }
    }

    private fun captureSliderLiveFrames(timesMs: List<Int>): List<SkiaImage> {
        var value by mutableFloatStateOf(0.15f)
        val scene = ImageComposeScene(width = 340, height = 130, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier.fillMaxSize().background(Color(0xFFF3F5FA)).padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiIntensitySlider(
                            value = value,
                            onValueChange = { value = it },
                            detent = 0.5f,
                        )
                    }
                }
            }
        }
        return stepSceneAndSample(scene, timesMs) { value = 0.88f }
    }

    private fun captureSliderRefFrames(timesMs: List<Int>, spring465: Boolean): List<SkiaImage> {
        var target by mutableFloatStateOf(0.15f)
        val motionEasing = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)
        val scene = ImageComposeScene(width = 340, height = 130, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val anim = remember { Animatable(0.15f) }
                    val sp465 = remember { MochiSpringState(0.15f) }
                    LaunchedEffect(target) {
                        if (target > 0.5f) {
                            if (!spring465) {
                                anim.animateTo(target, tween(300, easing = motionEasing))
                            } else {
                                sp465.animateTo(target, MochiMotionTokens.Control)
                            }
                        }
                    }
                    val cur = if (!spring465) anim.value else sp465.value
                    Box(
                        Modifier.fillMaxSize().background(Color(0xFFF3F5FA)).padding(horizontal = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 用 reduced-motion 快照喂入精确轨迹值 cur，使轨道与拇指外观完全一致、仅对比曲线时序
                        MochiIntensitySlider(
                            value = cur,
                            onValueChange = {},
                            detent = 0.5f,
                        )
                    }
                }
            }
        }
        return stepSceneAndSample(scene, timesMs) { target = 0.88f }
    }

    // ---------- 6. MochiNotification 顶部横幅进场与 280ms S 曲线退场 ----------

    private fun exportNotificationSheet(outDir: File) {
        val enterSampleMs = listOf(0, 64, 160, 384)
        val exitSampleMs = listOf(0, 48, 96, 160, 224, 288)
        val colLabels = enterSampleMs.map { "进${it}ms" } + exitSampleMs.map { "退${it}ms" }
        val baseFrames = captureBannerRefFrames(enterSampleMs, exitSampleMs, isToast = false, quickSettle465 = false)
        val nowFrames = captureNotificationLiveFrames(enterSampleMs, exitSampleMs)
        val oldFrames = captureBannerRefFrames(enterSampleMs, exitSampleMs, isToast = false, quickSettle465 = true)
        try {
            writeContactSheet(
                file = File(outDir, "06-notification-enter-exit.jpg"),
                title = "MochiNotification (进场 0.57s/0.64 + 退场 280ms S曲线) — 46584e4c^ vs 现在 (HEAD) vs 46584e4c",
                colLabels = colLabels,
                rows = listOf(
                    "46584e4c^" to baseFrames,
                    "现在 (HEAD)" to nowFrames,
                    "46584e4c" to oldFrames,
                ),
            )
        } finally {
            baseFrames.forEach { it.close() }
            nowFrames.forEach { it.close() }
            oldFrames.forEach { it.close() }
        }
    }

    private fun captureNotificationLiveFrames(enterMs: List<Int>, exitMs: List<Int>): List<SkiaImage> {
        lateinit var state: MochiNotificationState
        val scene = ImageComposeScene(width = 360, height = 165, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    state = rememberMochiNotificationState()
                    MochiNotificationBox(
                        state = state,
                        modifier = Modifier.fillMaxSize(),
                        backgroundColor = Color(0xFFECEFF6),
                    ) {
                        Box(Modifier.fillMaxSize().background(Color(0xFFECEFF6)))
                    }
                }
            }
        }
        return captureEnterThenExitBannerScene(
            scene = scene,
            enterMs = enterMs,
            exitMs = exitMs,
            settleLeadFrames = 3,
            onShow = {
                state.show(
                    title = "隔空投送",
                    message = "已接收来自 MacBook 的设计稿",
                    time = "现在",
                    durationMillis = 60_000L,
                )
            },
            onDismiss = { state.dismiss() },
        )
    }

    // ---------- 7. MochiToastHost 胶囊提示进场与 280ms S 曲线退场 ----------

    private fun exportToastSheet(outDir: File) {
        val enterSampleMs = listOf(0, 64, 160, 384)
        val exitSampleMs = listOf(0, 48, 96, 160, 224, 288)
        val colLabels = enterSampleMs.map { "进${it}ms" } + exitSampleMs.map { "退${it}ms" }
        val baseFrames = captureBannerRefFrames(enterSampleMs, exitSampleMs, isToast = true, quickSettle465 = false)
        val nowFrames = captureToastLiveFrames(enterSampleMs, exitSampleMs)
        val oldFrames = captureBannerRefFrames(enterSampleMs, exitSampleMs, isToast = true, quickSettle465 = true)
        try {
            writeContactSheet(
                file = File(outDir, "07-toast-enter-exit.jpg"),
                title = "MochiToastHost (进场 0.57s/0.64 + 退场 280ms S曲线) — 46584e4c^ vs 现在 (HEAD) vs 46584e4c",
                colLabels = colLabels,
                rows = listOf(
                    "46584e4c^" to baseFrames,
                    "现在 (HEAD)" to nowFrames,
                    "46584e4c" to oldFrames,
                ),
            )
        } finally {
            baseFrames.forEach { it.close() }
            nowFrames.forEach { it.close() }
            oldFrames.forEach { it.close() }
        }
    }

    private fun captureToastLiveFrames(enterMs: List<Int>, exitMs: List<Int>): List<SkiaImage> {
        lateinit var state: MochiToastState
        val scene = ImageComposeScene(width = 360, height = 140, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    state = rememberMochiToastState()
                    Box(Modifier.fillMaxSize().background(Color(0xFFECEFF6)))
                    MochiToastHost(state = state)
                }
            }
        }
        return captureEnterThenExitBannerScene(
            scene = scene,
            enterMs = enterMs,
            exitMs = exitMs,
            settleLeadFrames = 3,
            onShow = { state.show(title = "已复制到剪贴板", subtitle = "共 3 项图层样式", durationMillis = 60_000L) },
            onDismiss = { state.dismiss() },
        )
    }

    private fun captureBannerRefFrames(enterMs: List<Int>, exitMs: List<Int>, isToast: Boolean, quickSettle465: Boolean): List<SkiaImage> {
        var mode by mutableIntStateOf(0) // 0=hidden, 1=entering, 2=exiting
        val h = if (isToast) 140 else 165
        val scene = ImageComposeScene(width = 360, height = h, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val anim = remember { Animatable(0f) }
                    val sp465 = remember { MochiSpringState(0f) }
                    LaunchedEffect(mode) {
                        when (mode) {
                            1 -> if (!quickSettle465) {
                                anim.animateTo(1f, TopBannerEnterSpring)
                            } else {
                                sp465.animateTo(1f, MochiMotionTokens.bounceSpring)
                            }

                            2 -> if (!quickSettle465) {
                                anim.animateTo(0f, TopBannerExitSpec)
                            } else {
                                sp465.animateTo(0f, MochiMotionTokens.QuickSettle)
                            }
                        }
                    }
                    val p = if (!quickSettle465) anim.value else sp465.value
                    Box(Modifier.fillMaxSize().background(Color(0xFFECEFF6)), contentAlignment = Alignment.TopCenter) {
                        if (mode > 0 && (p > 0.002f || mode == 1)) {
                            val cardH = if (isToast) 66f else 102f
                            val topInset = 12f
                            val startShiftY = -(topInset + 0.5f * cardH * (1f + TopBannerStartScaleY))
                            val sx = (lerp(TopBannerStartScaleX, 1f, p)).coerceAtLeast(0.2f)
                            val sy = (lerp(TopBannerStartScaleY, 1f, p)).coerceAtLeast(0.2f)
                            val ty = startShiftY * (1f - p)
                            val a = smoothstep(0f, 0.30f, p.coerceIn(0f, 1f))
                            if (isToast) {
                                Box(
                                    Modifier
                                        .padding(top = 8.dp)
                                        .graphicsLayer {
                                            scaleX = sx
                                            scaleY = sy
                                            translationY = ty
                                            alpha = a
                                            transformOrigin = TransformOrigin.Center
                                        }
                                        .background(MochiTheme.colorScheme.inverseSurface, MochiCapsule)
                                        .padding(horizontal = 18.dp, vertical = 10.dp),
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            "已复制到剪贴板",
                                            style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                            color = MochiTheme.colorScheme.inverseOnSurface,
                                        )
                                        Text(
                                            "共 3 项图层样式",
                                            style = MochiTheme.textStyles.footnote,
                                            color = MochiTheme.colorScheme.inverseOnSurface.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    Modifier
                                        .padding(top = 8.dp, start = 12.dp, end = 12.dp)
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = sx
                                            scaleY = sy
                                            translationY = ty
                                            alpha = a
                                            transformOrigin = TransformOrigin.Center
                                        }
                                        .background(Color.White, MochiRoundedRectangle(22.dp))
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("隔空投送", style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold))
                                        Text("现在", style = MochiTheme.textStyles.footnote, color = MochiTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(
                                        "已接收来自 MacBook 的设计稿",
                                        style = MochiTheme.textStyles.subhead,
                                        color = MochiTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        return captureEnterThenExitBannerScene(
            scene = scene,
            enterMs = enterMs,
            exitMs = exitMs,
            settleLeadFrames = 0,
            onShow = { mode = 1 },
            onDismiss = { mode = 2 },
        )
    }

    private fun captureEnterThenExitBannerScene(
        scene: ImageComposeScene,
        enterMs: List<Int>,
        exitMs: List<Int>,
        settleLeadFrames: Int,
        onShow: () -> Unit,
        onDismiss: () -> Unit,
    ): List<SkiaImage> {
        val captured = ArrayList<SkiaImage>(enterMs.size + exitMs.size)
        try {
            var nowNs = 0L
            scene.render(nowNs).close()
            nowNs += 16_000_000L
            scene.render(nowNs).close()

            onShow()
            Snapshot.sendApplyNotifications()
            repeat(settleLeadFrames + 1) {
                nowNs += 16_000_000L
                val img = scene.render(nowNs)
                if (it == settleLeadFrames && 0 in enterMs) {
                    captured += img
                } else {
                    img.close()
                }
            }
            val enterStartNs = nowNs
            val enterWanted = enterMs.filter { it > 0 }.toHashSet()
            var elapsed = 16
            while (elapsed <= 640) {
                nowNs = enterStartNs + elapsed * 1_000_000L
                val img = scene.render(nowNs)
                if (elapsed in enterWanted) captured += img else img.close()
                elapsed += 16
            }

            // 触发退场：第 0ms 取退场前落定帧，随后逐步采样 280ms 退场曲线
            if (0 in exitMs) {
                captured += scene.render(nowNs)
            }
            onDismiss()
            Snapshot.sendApplyNotifications()
            nowNs += 16_000_000L
            val exitStartNs = nowNs
            scene.render(exitStartNs).close()
            val exitWanted = exitMs.filter { it > 0 }.toHashSet()
            val maxExit = exitMs.last()
            elapsed = 16
            while (elapsed <= maxExit) {
                val img = scene.render(exitStartNs + elapsed * 1_000_000L)
                if (elapsed in exitWanted) captured += img else img.close()
                elapsed += 16
            }
            return captured
        } finally {
            scene.close()
        }
    }

    // ---------- 8. MochiWavyProgressBar & Ring 波浪进度（0% 活跃波 -> 60% -> 100% 收平） ----------

    private fun exportWavyProgressSheet(outDir: File) {
        val colLabels = listOf(
            "0%@0ms",
            "0%@96ms",
            "->55%@48ms",
            "->55%@128ms",
            "->55%@256ms",
            "55%稳态",
            "->100%@64ms",
            "->100%@160ms",
            "->100%@288ms",
            "100%收平",
        )
        val baseFrames = captureWavyFrames(mode = 0)
        val nowFrames = captureWavyFrames(mode = 1)
        val oldFrames = captureWavyFrames(mode = 2)
        try {
            writeContactSheet(
                file = File(outDir, "08-wavy-progress.jpg"),
                title = "MochiWavyProgress (0%->55%->100% 收平) — 46584e4c^ vs 现在 (HEAD) vs 46584e4c (0% 压平 + Control)",
                colLabels = colLabels,
                rows = listOf(
                    "46584e4c^" to baseFrames,
                    "现在 (HEAD)" to nowFrames,
                    "46584e4c" to oldFrames,
                ),
            )
        } finally {
            baseFrames.forEach { it.close() }
            nowFrames.forEach { it.close() }
            oldFrames.forEach { it.close() }
        }
    }

    private fun captureWavyFrames(mode: Int): List<SkiaImage> {
        // mode: 0 = 46584e4c^ reference, 1 = live MochiWavyProgressBar + Ring, 2 = 46584e4c (0% flat + Control spring)
        var progress by mutableFloatStateOf(0.08f)
        var atZeroForTest by mutableStateOf(true)
        val scene = ImageComposeScene(width = 300, height = 160, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0xFFF3F5FA))
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when (mode) {
                            1 -> {
                                // 实装组件：同时展示环形（0% 起算亦能看到相位与波幅）与线性波浪条
                                MochiWavyProgressBar(progress = if (atZeroForTest) 0.14f else progress, modifier = Modifier.fillMaxWidth())
                                MochiWavyProgressRing(progress = if (atZeroForTest) 0.18f else progress, modifier = Modifier.size(48.dp))
                            }

                            0 -> {
                                WavyRefPreview(
                                    targetProgress = if (atZeroForTest) 0.14f else progress,
                                    ringTarget = if (atZeroForTest) 0.18f else progress,
                                    flatAtStart465 = false,
                                )
                            }

                            else -> {
                                WavyRefPreview(
                                    targetProgress = if (atZeroForTest) 0.14f else progress,
                                    ringTarget = if (atZeroForTest) 0.18f else progress,
                                    flatAtStart465 = true,
                                )
                            }
                        }
                    }
                }
            }
        }
        val captured = ArrayList<SkiaImage>(10)
        try {
            var ns = 0L
            scene.render(ns).close()
            ns += 16_000_000L
            // Col 1 & 2: 初始低进度/零点波幅与行波对比（0ms, 96ms）
            captured += scene.render(ns)
            repeat(6) {
                ns += 16_000_000L
                val img = scene.render(ns)
                if (it == 5) captured += img else img.close()
            }
            // Col 3..6: 推进到 55%（48ms, 128ms, 256ms, 512ms 稳态）
            atZeroForTest = false
            progress = 0.55f
            Snapshot.sendApplyNotifications()
            val p1Wanted = setOf(48, 128, 256, 512)
            var elapsed = 16
            val p1Start = ns
            while (elapsed <= 512) {
                ns = p1Start + elapsed * 1_000_000L
                val img = scene.render(ns)
                if (elapsed in p1Wanted) captured += img else img.close()
                elapsed += 16
            }
            // Col 7..10: 推进到 100% 完成并平滑拉直（64ms, 160ms, 288ms, 512ms）
            progress = 1.0f
            Snapshot.sendApplyNotifications()
            val p2Wanted = setOf(64, 160, 288, 512)
            elapsed = 16
            val p2Start = ns
            while (elapsed <= 512) {
                ns = p2Start + elapsed * 1_000_000L
                val img = scene.render(ns)
                if (elapsed in p2Wanted) captured += img else img.close()
                elapsed += 16
            }
            return captured
        } finally {
            scene.close()
        }
    }

    @Composable
    private fun ColumnScope.WavyRefPreview(targetProgress: Float, ringTarget: Float, flatAtStart465: Boolean) {
        val barP by animateFloatAsState(
            targetValue = targetProgress,
            animationSpec = if (flatAtStart465) MochiMotionTokens.Control else MochiMotionTokens.Page,
            label = "ref-bar-p",
        )
        val ringP by animateFloatAsState(
            targetValue = ringTarget,
            animationSpec = if (flatAtStart465) MochiMotionTokens.Control else MochiMotionTokens.Page,
            label = "ref-ring-p",
        )
        val waveTarget = when {
            targetProgress >= 0.999f -> 0f
            flatAtStart465 && targetProgress <= 0.15f -> 0f
            else -> 1f
        }
        val wave by animateFloatAsState(targetValue = waveTarget, animationSpec = MochiMotionTokens.Settle, label = "ref-wave")
        val primary = MochiTheme.colorScheme.primary
        val track = primary.copy(alpha = 0.2f)
        // 用相位随进度推进的参考正弦路径 + 圆环展示 46584e4c^ 与 46584e4c 曲线差异
        Canvas(Modifier.fillMaxWidth().height(18.dp)) {
            val cy = size.height * 0.5f
            val stroke = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
            val endX = size.width * barP.coerceIn(0f, 1f)
            if (endX + 14.dp.toPx() < size.width) {
                drawLine(track, Offset(endX + 14.dp.toPx(), cy), Offset(size.width, cy), strokeWidth = 6.dp.toPx(), cap = StrokeCap.Round)
            }
            val path = Path()
            val amp = 4.dp.toPx() * wave
            val steps = 64
            for (i in 0..steps) {
                val f = i / steps.toFloat()
                val x = endX * f
                val env = min(f * 5f, (1f - f) * 5f).coerceIn(0f, 1f)
                val y = cy + amp * env * sin(x / 24.dp.toPx() * (2.0 * PI) - barP * 8.0).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, primary, style = stroke)
        }
        Canvas(Modifier.size(48.dp)) {
            val r = size.minDimension * 0.5f - 6.dp.toPx()
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            val stroke = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
            val sweep = 360f * ringP.coerceIn(0f, 1f)
            if (sweep < 340f) {
                drawArc(
                    color = track,
                    startAngle = -90f + sweep + 14f,
                    sweepAngle = (360f - sweep - 28f).coerceAtLeast(0f),
                    useCenter = false,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = Size(r * 2f, r * 2f),
                    style = stroke,
                )
            }
            val path = Path()
            val steps = 72
            val amp = 2.5.dp.toPx() * wave
            for (i in 0..steps) {
                val f = i / steps.toFloat()
                val deg = -90.0 + sweep * f
                val rad = deg * PI / 180.0
                val env = min(f * 5f, (1f - f) * 5f).coerceIn(0f, 1f)
                val rr = r + amp * env * sin(f * 6.0 * 2.0 * PI).toFloat()
                val x = c.x + (rr * kotlin.math.cos(rad)).toFloat()
                val y = c.y + (rr * sin(rad)).toFloat()
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, primary, style = stroke)
        }
    }

    // ---------- 9. MochiPopoverBox & MochiScrollIndicator 气泡弹层与滚动条展宽收回 ----------

    private fun exportPopoverAndScrollIndicatorSheet(outDir: File) {
        val openMs = listOf(0, 64, 144, 256, 416)
        val closeMs = listOf(0, 64, 128, 208, 304)
        val colLabels = openMs.map { "开${it}ms" } + closeMs.map { "收${it}ms" }
        val baseFrames = capturePopoverScrollFrames(mode = 0, openMs = openMs, closeMs = closeMs)
        val nowFrames = capturePopoverScrollFrames(mode = 1, openMs = openMs, closeMs = closeMs)
        val oldFrames = capturePopoverScrollFrames(mode = 2, openMs = openMs, closeMs = closeMs)
        try {
            writeContactSheet(
                file = File(outDir, "09-popover-and-scroll-indicator.jpg"),
                title = "MochiPopoverBox + ScrollIndicator (200ms 展宽 / 300ms 收回) — 46584e4c^ vs 现在 (HEAD) vs 46584e4c",
                colLabels = colLabels,
                rows = listOf(
                    "46584e4c^" to baseFrames,
                    "现在 (HEAD)" to nowFrames,
                    "46584e4c" to oldFrames,
                ),
            )
        } finally {
            baseFrames.forEach { it.close() }
            nowFrames.forEach { it.close() }
            oldFrames.forEach { it.close() }
        }
    }

    private fun capturePopoverScrollFrames(mode: Int, openMs: List<Int>, closeMs: List<Int>): List<SkiaImage> {
        var expanded by mutableStateOf(false)
        val indicatorEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
        val metrics = object : MochiScrollIndicatorMetrics {
            override val viewportSize: Int = 220
            override val contentSize: Int = 680
            override val scrollOffset: Int = 110
        }
        val indicatorSpec = MochiScrollIndicatorSpec(
            thickness = 3.dp,
            expandedThickness = 9.dp,
            color = Color(0xCC1E293B),
        )
        val scene = ImageComposeScene(width = 320, height = 220, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val menuMotion = MochiTheme.motionScheme.menu
                    val thumbExp = remember { Animatable(0f) }
                    val thumbSp465 = remember { MochiSpringState(0f) }
                    val popRef = remember { Animatable(0f) }
                    val popSp465 = remember { MochiSpringState(0f) }
                    LaunchedEffect(expanded, menuMotion) {
                        if (mode != 2) {
                            launch {
                                val dur = if (expanded) {
                                    MochiScrollIndicatorDefaults.ExpandMillis
                                } else {
                                    MochiScrollIndicatorDefaults.RetractMillis
                                }
                                thumbExp.animateTo(if (expanded) 1f else 0f, tween(dur, easing = indicatorEasing))
                            }
                            if (mode == 0) {
                                popRef.animateTo(
                                    if (expanded) 1f else 0f,
                                    if (expanded) menuMotion.openSpatial else menuMotion.closeSpatial,
                                )
                            }
                        } else {
                            launch { thumbSp465.animateTo(if (expanded) 1f else 0f, MochiMotionTokens.Control) }
                            val spec = if (expanded) MochiMotionTokens.Present else MochiMotionTokens.QuickSettle
                            popSp465.animateTo(if (expanded) 1f else 0f, spec)
                        }
                    }
                    val curThumb = if (mode != 2) thumbExp.value else thumbSp465.value
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0xFFEEF1F7))
                            .drawMochiScrollIndicator(
                                metrics = metrics,
                                orientation = Orientation.Vertical,
                                spec = indicatorSpec,
                                alpha = { 1f },
                                expansion = { curThumb },
                            )
                            .padding(14.dp),
                    ) {
                        if (mode == 1) {
                            MochiPopoverBox(
                                expanded = expanded,
                                onExpandedChange = { expanded = it },
                                width = 164.dp,
                                align = MochiAlign.Start,
                                popover = {
                                    Text("字号与排版", style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold))
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "连续圆角弹出面板",
                                        style = MochiTheme.textStyles.footnote,
                                        color = MochiTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                            ) {
                                PopoverAnchorChip()
                            }
                        } else {
                            val p = if (mode == 0) popRef.value else popSp465.value
                            Column {
                                PopoverAnchorChip()
                                Spacer(Modifier.height(8.dp))
                                if (p > 0.01f) {
                                    Column(
                                        Modifier
                                            .width(164.dp)
                                            .graphicsLayer {
                                                val s = (0.55f + 0.45f * p).coerceAtLeast(0.2f)
                                                scaleX = s
                                                scaleY = s
                                                alpha = p.coerceIn(0f, 1f)
                                                transformOrigin = TransformOrigin(0.2f, 0f)
                                            }
                                            .background(MochiTheme.colorScheme.surfaceContainerHigh, MochiRoundedRectangle(22.dp))
                                            .padding(14.dp),
                                    ) {
                                        Text("字号与排版", style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold))
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            "连续圆角弹出面板",
                                            style = MochiTheme.textStyles.footnote,
                                            color = MochiTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return captureEnterThenExitBannerScene(
            scene = scene,
            enterMs = openMs,
            exitMs = closeMs,
            settleLeadFrames = if (mode == 1) 3 else 0,
            onShow = { expanded = true },
            onDismiss = { expanded = false },
        )
    }

    @Composable
    private fun PopoverAnchorChip() {
        Box(
            Modifier
                .background(Color(0xFF007AFF), MochiCapsule)
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text("Aa 外观", style = MochiTheme.textStyles.footnote.copy(fontWeight = FontWeight.Bold), color = Color.White)
        }
    }

    // ---------- 10. MochiThemeReveal 640ms 圆形揭开 & MochiSectorChart 环形图过渡 ----------

    private fun exportThemeRevealAndSectorChartSheet(outDir: File) {
        val timesMs = listOf(0, 64, 128, 192, 272, 352, 432, 512, 592, 672)
        val labels = timesMs.map { "${it}ms" }
        val baseFrames = captureRevealAndSectorFrames(timesMs, mode = 0)
        val nowFrames = captureRevealAndSectorFrames(timesMs, mode = 1)
        val oldFrames = captureRevealAndSectorFrames(timesMs, mode = 2)
        try {
            writeContactSheet(
                file = File(outDir, "10-theme-reveal-and-sector-chart.jpg"),
                title = "MochiThemeReveal (640ms Bezier) + MochiSectorChart — 46584e4c^ vs 现在 (HEAD) vs 46584e4c (Present)",
                colLabels = labels,
                rows = listOf(
                    "46584e4c^" to baseFrames,
                    "现在 (HEAD)" to nowFrames,
                    "46584e4c" to oldFrames,
                ),
            )
        } finally {
            baseFrames.forEach { it.close() }
            nowFrames.forEach { it.close() }
            oldFrames.forEach { it.close() }
        }
    }

    private fun captureRevealAndSectorFrames(timesMs: List<Int>, mode: Int): List<SkiaImage> {
        var switched by mutableStateOf(false)
        val revealEasing = CubicBezierEasing(0.3f, 0f, 0.12f, 1f)
        val pointsA = persistentListOf(
            MochiChartPoint("应用", 68f),
            MochiChartPoint("照片", 46f),
            MochiChartPoint("媒体", 29f),
            MochiChartPoint("系统", 19f),
        )
        val pointsB = persistentListOf(
            MochiChartPoint("应用", 26f),
            MochiChartPoint("照片", 74f),
            MochiChartPoint("媒体", 44f),
            MochiChartPoint("系统", 18f),
        )
        val scene = ImageComposeScene(width = 340, height = 170, density = Density(1.5f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                val revealAnim = remember { Animatable(0f) }
                val revealSp465 = remember { MochiSpringState(0f) }
                LaunchedEffect(switched) {
                    if (switched) {
                        if (mode != 2) {
                            revealAnim.animateTo(1f, tween(640, easing = revealEasing))
                        } else {
                            revealSp465.animateTo(1f, MochiMotionTokens.Present)
                        }
                    }
                }
                val rp = if (mode != 2) revealAnim.value else revealSp465.value
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Row(
                        Modifier.fillMaxSize().background(Color(0xFFF3F5FA)).padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 左半格：主题圆形揭开（深色快照被圆形镂空揭开露出浅色新界面）
                        Box(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(MochiRoundedRectangle(14.dp)),
                        ) {
                            ThemeMiniCard(dark = false)
                            if (rp < 0.999f) {
                                Box(
                                    Modifier
                                        .fillMaxSize()
                                        .drawWithContent {
                                            val origin = Offset(24f, 24f)
                                            val maxR = hypot(size.width - origin.x, size.height - origin.y)
                                            val r = maxR * rp.coerceIn(0f, 1f)
                                            val hole = Path().apply {
                                                addOval(Rect(origin.x - r, origin.y - r, origin.x + r, origin.y + r))
                                            }
                                            clipPath(hole, ClipOp.Difference) {
                                                this@drawWithContent.drawContent()
                                            }
                                        },
                                ) {
                                    MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                                        ThemeMiniCard(dark = true)
                                    }
                                }
                            }
                        }
                        // 右半格：MochiSectorChart 数据切换动画
                        Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                            MochiSectorChart(
                                points = if (switched) pointsB else pointsA,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        return stepSceneAndSample(scene, timesMs, warmUpFrames = 45) { switched = true }
    }

    @Composable
    private fun ThemeMiniCard(dark: Boolean) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MochiDefaults.groupedBackground())
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                if (dark) "深色" else "浅色",
                style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.Bold),
                color = MochiTheme.colorScheme.onSurface,
            )
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .background(MochiTheme.colorScheme.primary, MochiCapsule),
            )
        }
    }

    // ---------- 通用逐帧步进与拼图输出 ----------

    private fun stepSceneAndSample(
        scene: ImageComposeScene,
        timesMs: List<Int>,
        warmUpFrames: Int = 2,
        onStepMs: (Int) -> Unit = {},
        onTrigger: () -> Unit,
    ): List<SkiaImage> {
        val captured = ArrayList<SkiaImage>(timesMs.size)
        try {
            var warmNs = 0L
            repeat(warmUpFrames) {
                scene.render(warmNs).close()
                warmNs += 16_000_000L
            }
            val baseNs = warmNs
            onStepMs(0)
            Snapshot.sendApplyNotifications()
            captured += scene.render(baseNs)
            onTrigger()
            Snapshot.sendApplyNotifications()
            val startNs = baseNs + 16_000_000L
            scene.render(startNs).close()
            val wanted = timesMs.drop(1).toHashSet()
            val maxMs = timesMs.last()
            var elapsedMs = 16
            while (elapsedMs <= maxMs) {
                onStepMs(elapsedMs)
                Snapshot.sendApplyNotifications()
                val img = scene.render(startNs + elapsedMs * 1_000_000L)
                if (elapsedMs in wanted) {
                    captured += img
                } else {
                    img.close()
                }
                elapsedMs += 16
            }
            return captured
        } finally {
            scene.close()
        }
    }

    private fun writeContactSheet(file: File, title: String, colLabels: List<String>, rows: List<Pair<String, List<SkiaImage>>>) {
        file.parentFile?.mkdirs()
        val cellW = rows.first().second.first().width
        val cellH = rows.first().second.first().height
        val cols = colLabels.size
        val labelW = 128
        val headerH = 66
        val gap = 6
        val pad = 16
        val sheetW = pad * 2 + labelW + cols * cellW + (cols - 1) * gap
        val sheetH = pad * 2 + headerH + rows.size * cellH + (rows.size - 1) * gap

        val typeface = FontMgr.default.matchFamilyStyle("Microsoft YaHei", FontStyle.BOLD)
            ?: FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
            ?: FontMgr.default.legacyMakeTypeface("", FontStyle.BOLD)
        val titleFont = Font(typeface, 18f)
        val labelFont = Font(typeface, 14f)

        val surface = Surface.makeRasterN32Premul(sheetW, sheetH)
        try {
            val c = surface.canvas
            c.clear(Color(0xFFE7EAF0).toArgb())
            val textColor = Color(0xFF1A1D24).toArgb()
            val subColor = Color(0xFF525866).toArgb()
            val borderColor = Color(0xFFC8CED8).toArgb()

            SkiaPaint().use { p ->
                p.color = textColor
                c.drawString(title, pad.toFloat(), (pad + 20).toFloat(), titleFont, p)
                p.color = subColor
                colLabels.forEachIndexed { col, label ->
                    val x = pad + labelW + col * (cellW + gap)
                    c.drawString(label, (x + 6).toFloat(), (pad + 50).toFloat(), labelFont, p)
                }
                rows.forEachIndexed { rowIdx, (rowLabel, frames) ->
                    val y = pad + headerH + rowIdx * (cellH + gap)
                    p.color = textColor
                    c.drawString(rowLabel, pad.toFloat(), (y + cellH / 2 + 6).toFloat(), labelFont, p)
                    frames.forEachIndexed { col, img ->
                        val x = pad + labelW + col * (cellW + gap)
                        c.drawImage(img, x.toFloat(), y.toFloat())
                        p.color = borderColor
                        p.setStroke(true)
                        p.strokeWidth = 1f
                        c.drawRect(SkiaRect.makeXYWH(x.toFloat(), y.toFloat(), cellW.toFloat(), cellH.toFloat()), p)
                        p.setStroke(false)
                    }
                }
            }

            surface.makeImageSnapshot().use { snap ->
                val encoded = checkNotNull(snap.encodeToData(EncodedImageFormat.JPEG, 90))
                file.writeBytes(encoded.bytes)
            }
        } finally {
            titleFont.close()
            labelFont.close()
            surface.close()
        }
    }
}
