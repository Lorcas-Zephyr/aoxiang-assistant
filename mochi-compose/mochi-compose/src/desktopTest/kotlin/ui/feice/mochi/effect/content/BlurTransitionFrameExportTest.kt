// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.content

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.MochiSpringState
import ui.feice.mochi.anim.MochiSprings
import ui.feice.mochi.basic.Text
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.utils.drawFilteredLayer
import ui.feice.mochi.utils.smoothstep

@OptIn(ExperimentalComposeUiApi::class)
class BlurTransitionFrameExportTest {
    private val sampleTimesMs = listOf(0, 48, 96, 144, 192, 240, 288, 352, 416, 480)

    @Test
    fun badgeBlurHaloExtendsBeyondTightBoundsWithoutRectangularClip() {
        var shown by mutableStateOf(true)
        val scene = ImageComposeScene(width = 320, height = 120, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        MochiBlurVisibility(shown) {
                            Box(Modifier.size(80.dp, 24.dp).background(Color(0xFF007AFF), MochiTheme.shapes.full))
                        }
                    }
                }
            }
        }
        try {
            scene.render(0L).close()
            scene.render(16_000_000L).close()
            // 静止态胶囊位于 y = [36, 84] px（高 48px，居中于 120px 画布），y = 28px 处应为纯白背景
            scene.render(32_000_000L).use { settledImg ->
                val settledMap = settledImg.toComposeImageBitmap().toPixelMap()
                assertTrue("静止态胶囊边界外应为纯白", settledMap[160, 28].red > 0.99f && settledMap[160, 28].green > 0.99f)
            }
            shown = false
            Snapshot.sendApplyNotifications()
            var sawUnclippedHaloOutsideTopEdge = false
            var t = 48_000_000L
            repeat(12) {
                scene.render(t).use { frame ->
                    val pm = frame.toComposeImageBitmap().toPixelMap()
                    // 模糊退场中途，高斯柔边应自然溢出原顶边 y = 36px 向上扩散到 y = 30..33px，而不是被 saveLayerAlpha 切成直角
                    val topOutside = pm[160, 31]
                    if (topOutside.red < 0.985f && topOutside.blue > topOutside.red) {
                        sawUnclippedHaloOutsideTopEdge = true
                    }
                }
                t += 16_000_000L
            }
            assertTrue("模糊显隐过渡中柔边应自然溢出元素上边界而不被硬裁切", sawUnclippedHaloOutsideTopEdge)
        } finally {
            scene.close()
        }
    }

    @Test
    fun exportOldVsNewBlurTransitionFrameStrips() {
        val repoRoot = if (File(".handoff").isDirectory) File(".") else File("..")
        val triggerFile = File(repoRoot, ".handoff/export-blur15.trigger")
        val exportDirProp = System.getProperty("mochi.blur15.dir")
        val outDir = when {
            !exportDirProp.isNullOrBlank() -> File(exportDirProp)
            System.getProperty("mochi.exportBlur15") == "true" || triggerFile.exists() -> File(repoRoot, "artifacts/blur15")
            else -> null
        }

        // 1. MochiBlurText（浅色与深色）
        for (dark in listOf(false, true)) {
            val oldFrames = captureSequence(width = 340, height = 110, dark = dark) { triggered ->
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Wi-Fi", style = MochiTheme.textStyles.body)
                    Spacer(Modifier.width(10.dp))
                    LegacyBlurCrossfade(
                        targetState = if (triggered) "正在连接…" else "未连接",
                        blur = 8.dp,
                        scale = 0.9f,
                        contentAlignment = Alignment.CenterStart,
                    ) { label ->
                        Text(label, style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
            val newFrames = captureSequence(width = 340, height = 110, dark = dark) { triggered ->
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Wi-Fi", style = MochiTheme.textStyles.body)
                    Spacer(Modifier.width(10.dp))
                    MochiBlurText(
                        text = if (triggered) "正在连接…" else "未连接",
                        style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
            assertEqualsCount(oldFrames, newFrames)
            if (outDir != null) {
                val mode = if (dark) "dark" else "light"
                writeContactSheet(
                    file = File(outDir, "blur-text-$mode-10frames.jpg"),
                    title = "MochiBlurText ($mode) - OLD (300ms snappy + stepped downsample) vs " +
                        "NEW (480/280ms smooth + continuous full-res)",
                    rows = listOf("OLD" to oldFrames, "NEW" to newFrames),
                    dark = dark,
                )
            }
            oldFrames.forEach { it.close() }
            newFrames.forEach { it.close() }
        }

        // 2. MochiBlurVisibility 实心胶囊角标（浅色与深色：检验直角裁切与边缘纯净度）
        for (dark in listOf(false, true)) {
            val oldFrames = captureSequence(width = 340, height = 110, dark = dark) { triggered ->
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("收件箱", style = MochiTheme.textStyles.body)
                    LegacyBlurCrossfade(
                        targetState = !triggered,
                        blur = 10.dp,
                        scale = 0.8f,
                    ) { vis ->
                        if (vis) {
                            BadgePill()
                        }
                    }
                }
            }
            val newFrames = captureSequence(width = 340, height = 110, dark = dark) { triggered ->
                Row(
                    Modifier.fillMaxSize().padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("收件箱", style = MochiTheme.textStyles.body)
                    MochiBlurVisibility(visible = !triggered) {
                        BadgePill()
                    }
                }
            }
            if (outDir != null) {
                val mode = if (dark) "dark" else "light"
                writeContactSheet(
                    file = File(outDir, "blur-visibility-badge-$mode-10frames.jpg"),
                    title = "MochiBlurVisibility Badge ($mode) - OLD (clipped halo + 300ms) vs " +
                        "NEW (3-sigma unclipped halo + smooth)",
                    rows = listOf("OLD" to oldFrames, "NEW" to newFrames),
                    dark = dark,
                )
            }
            oldFrames.forEach { it.close() }
            newFrames.forEach { it.close() }
        }

        // 3. MochiMorphIcon（太阳 -> 月亮，旧版 300ms 分档模糊 vs 新版 440ms 连续留白模糊）
        val sun = rememberSunVector()
        val moon = rememberMoonVector()
        val oldIconFrames = captureSequence(width = 160, height = 140, dark = false) { triggered ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MochiMorphIcon(
                    icon = if (triggered) moon else sun,
                    tint = MochiTheme.colorScheme.onSurface,
                    size = 40.dp,
                    spec = MochiSprings.snappy(300, visibilityThreshold = 0.001f),
                    blur = 1.5.dp,
                )
            }
        }
        val newIconFrames = captureSequence(width = 160, height = 140, dark = false) { triggered ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                MochiMorphIcon(
                    icon = if (triggered) moon else sun,
                    tint = MochiTheme.colorScheme.onSurface,
                    size = 40.dp,
                )
            }
        }
        if (outDir != null) {
            writeContactSheet(
                file = File(outDir, "morph-icon-10frames.jpg"),
                title = "MochiMorphIcon Sun -> Moon - Row 1: OLD (300ms snappy) vs Row 2: NEW (440ms subtle-bounce + continuous blur)",
                rows = listOf("OLD" to oldIconFrames, "NEW" to newIconFrames),
                dark = false,
            )
        }
        oldIconFrames.forEach { it.close() }
        newIconFrames.forEach { it.close() }

        // 4. 新版 .downUp（默认 exitScale = 0.86）与 .upUp（exitScale = 1.12）对照
        if (outDir != null) {
            val downUpFrames = captureSequence(width = 280, height = 110, dark = false) { triggered ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MochiBlurCrossfade(
                        targetState = if (triggered) "已完成同步" else "等待连接",
                        transition = MochiBlurTransitions.Replace,
                    ) { label ->
                        Text(label, style = MochiTheme.textStyles.headlineSmall.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
            val upUpFrames = captureSequence(width = 280, height = 110, dark = false) { triggered ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MochiBlurCrossfade(
                        targetState = if (triggered) "已完成同步" else "等待连接",
                        transition = MochiBlurTransitions.Replace.copy(exitScale = 1.14f),
                    ) { label ->
                        Text(label, style = MochiTheme.textStyles.headlineSmall.copy(fontWeight = FontWeight.SemiBold))
                    }
                }
            }
            writeContactSheet(
                file = File(outDir, "blur-replace-downup-vs-upup-10frames.jpg"),
                title = "MochiBlurTransition Scaling Direction - Row 1: .downUp (exitScale = 0.86) vs Row 2: .upUp (exitScale = 1.14)",
                rows = listOf("downUp" to downUpFrames, "upUp" to upUpFrames),
                dark = false,
            )
            downUpFrames.forEach { it.close() }
            upUpFrames.forEach { it.close() }

            // 5. MochiCounterText（单步进位 99 -> 100 与大数滚动 128 -> 129）
            val stepFrames = captureSequence(width = 220, height = 110, dark = false) { triggered ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MochiCounterText(
                        value = if (triggered) 129L else 128L,
                        style = MochiTheme.textStyles.displaySmall.copy(fontFeatureSettings = "tnum"),
                    )
                }
            }
            val carryFrames = captureSequence(width = 220, height = 110, dark = false) { triggered ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    MochiCounterText(
                        value = if (triggered) 100L else 99L,
                        style = MochiTheme.textStyles.displaySmall.copy(fontFeatureSettings = "tnum"),
                    )
                }
            }
            writeContactSheet(
                file = File(outDir, "counter-text-10frames.jpg"),
                title = "MochiCounterText Full-Res Continuous Motion Blur - Row 1: 128 -> 129 vs Row 2: 99 -> 100 (smooth width expansion)",
                rows = listOf("128->129" to stepFrames, "99->100" to carryFrames),
                dark = false,
            )
            stepFrames.forEach { it.close() }
            carryFrames.forEach { it.close() }
        }
    }

    private fun assertEqualsCount(a: List<SkiaImage>, b: List<SkiaImage>) {
        assertTrue(a.size == sampleTimesMs.size && b.size == sampleTimesMs.size)
    }

    @Composable
    private fun BadgePill() {
        val cs = MochiTheme.colorScheme
        Text(
            "3 条新消息",
            style = MochiTheme.textStyles.footnote.copy(fontWeight = FontWeight.SemiBold),
            color = cs.onPrimary,
            modifier = Modifier
                .padding(start = 8.dp)
                .background(cs.primary, MochiTheme.shapes.full)
                .padding(horizontal = 10.dp, vertical = 3.dp),
        )
    }

    private fun captureSequence(
        width: Int,
        height: Int,
        dark: Boolean,
        content: @Composable (triggered: Boolean) -> Unit,
    ): List<SkiaImage> {
        var triggered by mutableStateOf(false)
        val scene = ImageComposeScene(width = width, height = height, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(MochiDefaults.groupedContainer())) {
                        content(triggered)
                    }
                }
            }
        }
        val captured = ArrayList<SkiaImage>(sampleTimesMs.size)
        try {
            scene.render(0L).close()
            val baseNs = 32_000_000L
            // t = 0ms（触发前静止帧）
            captured += scene.render(baseNs)
            triggered = true
            Snapshot.sendApplyNotifications()
            // 第一帧触发协程启动动画并锁定起始帧时钟
            val startNs = baseNs + 16_000_000L
            scene.render(startNs).close()
            var elapsedMs = 16
            val wanted = sampleTimesMs.drop(1).toHashSet()
            val maxMs = sampleTimesMs.last()
            while (elapsedMs <= maxMs) {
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

    private fun writeContactSheet(file: File, title: String, rows: List<Pair<String, List<SkiaImage>>>, dark: Boolean) {
        file.parentFile?.mkdirs()
        val cellW = rows.first().second.first().width
        val cellH = rows.first().second.first().height
        val cols = sampleTimesMs.size
        val labelW = 86
        val headerH = 62
        val gap = 6
        val pad = 14
        val sheetW = pad * 2 + labelW + cols * cellW + (cols - 1) * gap
        val sheetH = pad * 2 + headerH + rows.size * cellH + (rows.size - 1) * gap

        val typeface = FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
            ?: FontMgr.default.legacyMakeTypeface("", FontStyle.BOLD)
        val titleFont = Font(typeface, 16f)
        val labelFont = Font(typeface, 14f)

        val surface = Surface.makeRasterN32Premul(sheetW, sheetH)
        try {
            val c = surface.canvas
            c.clear(if (dark) Color(0xFF0E0E11).toArgb() else Color(0xFFE9E9EE).toArgb())
            val textColor = if (dark) Color(0xFFEAEAF0).toArgb() else Color(0xFF1C1C20).toArgb()
            val subColor = if (dark) Color(0xFFA0A0AA).toArgb() else Color(0xFF5A5A64).toArgb()
            val borderColor = if (dark) Color(0xFF2C2C34).toArgb() else Color(0xFFD0D0D8).toArgb()

            SkiaPaint().use { p ->
                p.color = textColor
                c.drawString(title, pad.toFloat(), (pad + 18).toFloat(), titleFont, p)
                p.color = subColor
                sampleTimesMs.forEachIndexed { col, ms ->
                    val x = pad + labelW + col * (cellW + gap)
                    c.drawString("${ms}ms", (x + 8).toFloat(), (pad + 48).toFloat(), labelFont, p)
                }
                rows.forEachIndexed { rowIdx, (rowLabel, frames) ->
                    val y = pad + headerH + rowIdx * (cellH + gap)
                    p.color = textColor
                    c.drawString(rowLabel, pad.toFloat(), (y + cellH / 2 + 5).toFloat(), titleFont, p)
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

/** 复刻改前旧版实现（300ms snappy 对称弹簧 + smoothstep 透明度 + 线性模糊 + 1.5× 分档 1/2~1/8 降采样 + 紧贴边界透明层），供逐帧对照导出。 */
private class LegacySlot<T>(val key: T, initial: Float) {
    val p = MochiSpringState(initial)
    var leaving by mutableStateOf(false)
    var job: Job? = null
}

@Composable
private fun <T> LegacyBlurCrossfade(
    targetState: T,
    blur: Dp,
    scale: Float,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable (T) -> Unit,
) {
    val oldSpring = remember { MochiSprings.snappy<Float>(300, visibilityThreshold = 0.001f) }
    val slots = remember { mutableStateListOf(LegacySlot(targetState, 1f)) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(targetState) {
        for (s in slots.toList()) {
            if (s.key == targetState || s.leaving) continue
            s.leaving = true
            s.job?.cancel()
            s.job = scope.launch {
                s.p.animateTo(0f, oldSpring)
                slots.remove(s)
            }
        }
        val incoming = slots.firstOrNull { it.key == targetState } ?: LegacySlot(targetState, 0f).also { slots.add(it) }
        incoming.leaving = false
        incoming.job?.cancel()
        incoming.job = scope.launch { incoming.p.animateTo(1f, oldSpring) }
    }
    Layout(
        content = {
            for (s in slots) {
                key(s) {
                    val p = s.p.value.coerceIn(0f, 1f)
                    val a = smoothstep(0f, 1f, p)
                    val curBlur = if (a < 0.02f) 0.dp else blur * (1f - p)
                    val k = scale + (1f - scale) * s.p.value
                    Box(
                        Modifier
                            .graphicsLayer {
                                this.alpha = a
                                scaleX = k
                                scaleY = k
                            }
                            .legacySteppedDownsampleBlur(curBlur),
                        contentAlignment = contentAlignment,
                    ) {
                        content(s.key)
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val pls = measurables.map { it.measure(loose) }
        var sw = 0f
        var sh = 0f
        var sp = 0f
        pls.forEachIndexed { i, pl ->
            val p = slots.getOrNull(i)?.p?.value?.coerceIn(0f, 1f) ?: 0f
            sw += pl.width * p
            sh += pl.height * p
            sp += p
        }
        val lw = (if (sp > 0.001f) (sw / sp).roundToInt() else 0).coerceIn(constraints.minWidth, constraints.maxWidth)
        val lh = (if (sp > 0.001f) (sh / sp).roundToInt() else 0).coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(lw, lh) {
            pls.forEach { pl ->
                pl.place(contentAlignment.align(IntSize(pl.width, pl.height), IntSize(lw, lh), layoutDirection))
            }
        }
    }
}

@Composable
private fun Modifier.legacySteppedDownsampleBlur(radiusDp: Dp): Modifier {
    val inner = rememberGraphicsLayer()
    val outer = rememberGraphicsLayer()
    return this.drawWithContent {
        val level = steppedBlurLevel(radiusDp.toPx())
        if (level < 0 || size.width < 1f || size.height < 1f) {
            drawContent()
            return@drawWithContent
        }
        val r = StepRatio.pow(level)
        val sigma = blurSigma(r)
        val k = when {
            sigma >= 10f -> 8
            sigma >= 5f -> 4
            sigma >= 2.5f -> 2
            else -> 1
        }
        val interp = k / 2.45f
        val low = if (k == 1) {
            r
        } else {
            val ls = sqrt((sigma * sigma - interp * interp).coerceAtLeast(0f)) / k
            ((ls - 0.5f) / 0.57735f).coerceAtLeast(0.5f)
        }
        val w = ceil(size.width / k).toInt().coerceAtLeast(1)
        val h = ceil(size.height / k).toInt().coerceAtLeast(1)
        val eff = layerBlurEffect(low, low, TileMode.Decal)
        inner.record(IntSize(w, h)) {
            if (k == 1) this@drawWithContent.drawContent() else scale(1f / k, pivot = Offset.Zero) { this@drawWithContent.drawContent() }
        }
        if (k == 1) {
            drawFilteredLayer(inner, eff)
        } else {
            outer.compositingStrategy = CompositingStrategy.Offscreen
            val pad = ceil(3f * sigma / k).roundToInt() + 1
            outer.record(IntSize(w + pad * 2, h + pad * 2)) {
                withTransform({ translate(pad.toFloat(), pad.toFloat()) }) {
                    drawFilteredLayer(inner, eff)
                }
            }
            withTransform({
                translate(-pad.toFloat() * k, -pad.toFloat() * k)
                scale(k.toFloat(), k.toFloat(), pivot = Offset.Zero)
            }) {
                drawLayer(outer)
            }
        }
    }
}

private fun rememberSunVector(): ImageVector = ImageVector.Builder("sun", 24.dp, 24.dp, 24f, 24f).apply {
    path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f) {
        moveTo(16f, 12f)
        arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 8f, 12f)
        arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16f, 12f)
        close()
    }
    for (deg in 0 until 360 step 45) {
        val rad = Math.toRadians(deg.toDouble())
        val x0 = (12.0 + cos(rad) * 6.5).toFloat()
        val y0 = (12.0 + sin(rad) * 6.5).toFloat()
        val x1 = (12.0 + cos(rad) * 9.5).toFloat()
        val y1 = (12.0 + sin(rad) * 9.5).toFloat()
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f) {
            moveTo(x0, y0)
            lineTo(x1, y1)
        }
    }
}.build()

private fun rememberMoonVector(): ImageVector = ImageVector.Builder("moon", 24.dp, 24.dp, 24f, 24f).apply {
    path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f) {
        moveTo(20f, 14.5f)
        arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.5f, 4f)
        arcTo(6.8f, 6.8f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20f, 14.5f)
        close()
    }
}.build()
