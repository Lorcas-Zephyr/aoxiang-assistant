// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.effect.privacy

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiGraphicsLevel
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.utils.MochiRuntimeShader

@OptIn(ExperimentalComposeUiApi::class)
class MochiPrivacyDesktopTest {

    private fun repoRoot(): File = if (File(".handoff").isDirectory) File(".") else File("..")

    private fun artifactsDir(): File = File(repoRoot(), "artifacts/privacy2").apply { mkdirs() }

    private fun loadDemoLorikeetPhoto(): ImageBitmap? {
        val candidate = File(repoRoot(), "example/src/commonMain/composeResources/files/drawable-nodpi/photo_lorikeet.webp")
        if (!candidate.isFile) return null
        return runCatching {
            SkiaImage.makeFromEncoded(candidate.readBytes()).use { it.toComposeImageBitmap() }
        }.getOrNull()
    }

    @Test
    fun privacyShaderCompilesOnSkiaAndMosaicIsRemoved() {
        assertEquals(
            listOf(MochiPrivacyStyle.Particles, MochiPrivacyStyle.Frosted, MochiPrivacyStyle.Redacted),
            MochiPrivacyStyle.entries,
        )
        val shader = MochiRuntimeShader(PRIVACY_MASK_AGSL)
        shader.setFloatUniform("uSize", 200f, 80f)
        shader.setFloatUniform("uGrid", 8f, 4f)
    }

    @Test
    fun hiddenStateNeverLeaksSharpPixelsAndRespectsTgMonochromeAndSmoothFrosted() {
        val previousLevel = MochiGraphics.level
        try {
            for (level in listOf(MochiGraphicsLevel.High, MochiGraphicsLevel.Mid)) {
                MochiGraphics.level = level
                for (style in MochiPrivacyStyle.entries) {
                    val scene = ImageComposeScene(width = 240, height = 80, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
                        CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                            MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                                Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                                    Box(
                                        Modifier
                                            .size(100.dp, 32.dp)
                                            .mochiPrivacy(hidden = true, style = style, shape = MochiRoundedRectangle(8.dp)),
                                    ) {
                                        Canvas(Modifier.fillMaxSize()) {
                                            var x = 0f
                                            var toggle = false
                                            while (x < size.width) {
                                                drawRect(
                                                    color = if (toggle) Color(0xFFFF0000) else Color(0xFF00FFFF),
                                                    topLeft = Offset(x, 0f),
                                                    size = Size(2f, size.height),
                                                )
                                                x += 2f
                                                toggle = !toggle
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    try {
                        scene.render(0L).close()
                        scene.render(32_000_000L).use { img ->
                            val pm = img.toComposeImageBitmap().toPixelMap()
                            var leakedPureStripe = 0
                            for (y in 24 until 56) {
                                for (x in 40 until 200) {
                                    val c = pm[x, y]
                                    val pureRed = c.red > 0.94f && c.green < 0.06f && c.blue < 0.06f
                                    val pureCyan = c.red < 0.06f && c.green > 0.94f && c.blue > 0.94f
                                    if (pureRed || pureCyan) leakedPureStripe++
                                }
                            }
                            assertEquals("档位 $level 样式 $style 隐藏态不应泄露任何原图高频纯色像素", 0, leakedPureStripe)
                        }
                    } finally {
                        scene.close()
                    }
                }
            }
        } finally {
            MochiGraphics.level = previousLevel
        }

        // TG 文本点云在单色深灰文字上必须保持同色系单色，不注入杂乱彩点
        val monoScene = ImageComposeScene(width = 300, height = 90, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        Text(
                            text = "门禁密码 2408# 接入密钥 K9m4",
                            color = Color(0xFF202024),
                            modifier = Modifier.mochiPrivacy(hidden = true, style = MochiPrivacyStyle.Particles),
                        )
                    }
                }
            }
        }
        try {
            monoScene.render(0L).close()
            monoScene.render(120_000_000L).use { img ->
                val pm = img.toComposeImageBitmap().toPixelMap()
                var maxChroma = 0f
                var nonWhiteCount = 0
                for (y in 10 until pm.height - 10) {
                    for (x in 10 until pm.width - 10) {
                        val c = pm[x, y]
                        val hi = max(c.red, max(c.green, c.blue))
                        val lo = min(c.red, min(c.green, c.blue))
                        maxChroma = max(maxChroma, hi - lo)
                        if (hi < 0.97f) nonWhiteCount++
                    }
                }
                assertTrue("TG 文本点云应渲染可见单色颗粒", nonWhiteCount > 20)
                assertTrue("TG 文本点云在单色灰黑文本上不应出现彩色杂点 (maxChroma=$maxChroma)", maxChroma < 0.045f)
            }
        } finally {
            monoScene.close()
        }

        // Frosted 毛玻璃在左红右蓝强对比原图上必须连续平滑过渡，内部相邻像素无马赛克阶跃
        val frostedScene = ImageComposeScene(width = 320, height = 160, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier
                                .size(140.dp, 64.dp)
                                .mochiPrivacy(hidden = true, style = MochiPrivacyStyle.Frosted, shape = MochiRoundedRectangle(12.dp)),
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                drawRect(Color(0xFFE53935), topLeft = Offset.Zero, size = Size(size.width * 0.5f, size.height))
                                drawRect(
                                    Color(0xFF1E88E5),
                                    topLeft = Offset(size.width * 0.5f, 0f),
                                    size = Size(size.width * 0.5f, size.height),
                                )
                            }
                        }
                    }
                }
            }
        }
        try {
            frostedScene.render(0L).close()
            frostedScene.render(16_000_000L).use { img ->
                val pm = img.toComposeImageBitmap().toPixelMap()
                var maxStep = 0f
                val midY = pm.height / 2
                for (x in 50 until pm.width - 51) {
                    val a = pm[x, midY]
                    val b = pm[x + 1, midY]
                    val step = max(abs(a.red - b.red), max(abs(a.green - b.green), abs(a.blue - b.blue)))
                    maxStep = max(maxStep, step)
                }
                assertTrue("Frosted 毛玻璃内部应无块状阶跃伪影 (maxStep=$maxStep)", maxStep < 0.035f)
            }
        } finally {
            frostedScene.close()
        }

        // Redacted 实色涂抹样式对完全不同的机密内容输出完全一致的像素（零颜色侧信道）
        val pixelsA = renderSingleSecret("000000", MochiPrivacyStyle.Redacted, Color(0xFFD32F2F))
        val pixelsB = renderSingleSecret("999999", MochiPrivacyStyle.Redacted, Color(0xFF1976D2))
        assertTrue("Redacted 样式应对不同原文输出完全相同的像素", pixelsA.contentEquals(pixelsB))

        // 开启减弱动态效果时，点云保持静止；未开启时粒子按各自生命周期游走淡入淡出
        val movingDiff = measureParticleFrameDelta(reduceMotion = false)
        val reducedDiff = measureParticleFrameDelta(reduceMotion = true)
        assertTrue("正常模式下点云粒子应随生命周期游走与淡入淡出 (diff=$movingDiff)", movingDiff > 25)
        assertEquals("减弱动态效果开启时点云粒子应保持静止", 0, reducedDiff)
    }

    @Test
    fun backgroundPrivacyScreenMasksImmediatelyOnWindowBlurAndRevealsOnFocus() {
        val photo = loadDemoLorikeetPhoto()
        val windowState = MutableWindowInfo(focused = true, containerSize = IntSize(560, 380))
        var callbackMasked = false
        val scene = ImageComposeScene(width = 560, height = 380, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(
                LocalWindowInfo provides windowState,
                LocalMochiReduceMotion provides false,
            ) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    MochiPrivacyScreen(
                        enabled = true,
                        onBackgroundPrivacyChange = { callbackMasked = it },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        PrivacySampleCardContent(photo)
                    }
                }
            }
        }
        try {
            val fgImg = scene.render(0L)
            scene.render(16_000_000L).close()
            assertFalse("窗口聚焦时不应触发后台打码", callbackMasked)

            windowState.focused = false
            Snapshot.sendApplyNotifications()
            val bgImg = scene.render(32_000_000L)
            assertTrue("窗口失焦后应立即进入后台打码态", callbackMasked)

            windowState.focused = true
            Snapshot.sendApplyNotifications()
            scene.render(48_000_000L).close()
            val revealingImg = scene.render(176_000_000L)
            assertFalse("窗口重获焦点后后台打码标志应解除", callbackMasked)

            val outDir = artifactsDir()
            writeLabeledRowPng(
                file = File(outDir, "background-screen-masked.png"),
                title = "MochiPrivacyScreen: Foreground -> Window Unfocused (TG Particles) -> Returning Scatter",
                cells = listOf(
                    "Foreground" to fgImg,
                    "Background (Masked)" to bgImg,
                    "Resume Scatter (128ms)" to revealingImg,
                ),
                dark = false,
            )
            fgImg.close()
            bgImg.close()
            revealingImg.close()
        } finally {
            scene.close()
        }
    }

    @Test
    fun exportPrivacy2VisualArtifacts() {
        val outDir = artifactsDir()
        val photo = loadDemoLorikeetPhoto()

        // 1. TG 风格点云完整场景截图（浅色与深色：包含媒体照片点云、多行文本单色点云，以及底部三种独立样式列表行）
        for (dark in listOf(false, true)) {
            val scene = ImageComposeScene(width = 820, height = 1560, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                        PrivacyIndependentShowcaseScene(photo = photo, stageStyle = MochiPrivacyStyle.Particles, allHidden = true)
                    }
                }
            }
            try {
                scene.render(0L).close()
                scene.render(180_000_000L).use { img ->
                    val mode = if (dark) "dark" else "light"
                    savePng(img, File(outDir, "tg-particles-$mode.png"))
                }
            } finally {
                scene.close()
            }
        }

        // 2. 照片与文字在三种样式（TG 点云浅/深色、高质量毛玻璃浅/深色、实色涂抹浅色）与原图的细节对照图
        val styleCells = ArrayList<Pair<String, SkiaImage>>()
        for ((label, dark, pair) in listOf(
            Triple("Original (Unmasked)", false, false to MochiPrivacyStyle.Particles),
            Triple("Particles - TG Light", false, true to MochiPrivacyStyle.Particles),
            Triple("Particles - TG Dark", true, true to MochiPrivacyStyle.Particles),
            Triple("Frosted Blur - Light", false, true to MochiPrivacyStyle.Frosted),
            Triple("Frosted Blur - Dark", true, true to MochiPrivacyStyle.Frosted),
            Triple("Redacted Solid - Light", false, true to MochiPrivacyStyle.Redacted),
        )) {
            val (isHidden, maskStyle) = pair
            val scene = ImageComposeScene(width = 560, height = 500, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
                CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                    MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                        StyleDetailComparisonTile(photo = photo, style = maskStyle, hidden = isHidden)
                    }
                }
            }
            try {
                scene.render(0L).close()
                styleCells += label to scene.render(220_000_000L)
            } finally {
                scene.close()
            }
        }
        writeGridPng(
            file = File(outDir, "styles-photo-and-text.png"),
            title = "Privacy Styles (Photo + Note + Inline Code): TG Particles, High-Quality Frosted Blur & Redacted",
            cells = styleCells,
            columns = 3,
            dark = false,
        )
        styleCells.forEach { it.second.close() }

        // 3. 三种样式各自的专属弹簧揭开过渡中间帧（点云触点推散 / 毛玻璃模糊半径收回 / 涂抹块从一侧擦除抹开）
        exportTransitionStrip(
            photo = photo,
            style = MochiPrivacyStyle.Particles,
            revealOrigin = Offset(128f, 184f),
            file = File(outDir, "transition-particles-scatter.png"),
            title = "Particles Transition: Outward Scatter & Fade from Tap Point (MochiMotionTokens.Page)",
        )
        exportTransitionStrip(
            photo = photo,
            style = MochiPrivacyStyle.Frosted,
            revealOrigin = Offset.Unspecified,
            file = File(outDir, "transition-frosted-retract.png"),
            title = "Frosted Transition: Smooth Optical Blur Radius Retract 24dp -> 0dp (MochiMotionTokens.Page)",
        )
        exportTransitionStrip(
            photo = photo,
            style = MochiPrivacyStyle.Redacted,
            revealOrigin = Offset.Unspecified,
            file = File(outDir, "transition-redacted-wipe.png"),
            title = "Redacted Transition: Side-Wipe Erase from Leading Edge (MochiMotionTokens.Page)",
        )
    }

    private fun exportTransitionStrip(photo: ImageBitmap?, style: MochiPrivacyStyle, revealOrigin: Offset, file: File, title: String) {
        var hidden by mutableStateOf(true)
        val timesMs = listOf(0, 64, 128, 208, 304, 464)
        val frames = ArrayList<Pair<String, SkiaImage>>()
        val scene = ImageComposeScene(width = 680, height = 360, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .padding(16.dp),
                    ) {
                        val cardShape = MochiRoundedRectangle(24.dp)
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(MochiDefaults.groupedContainer(), cardShape)
                                .padding(16.dp)
                                .mochiPrivacy(
                                    hidden = hidden,
                                    style = style,
                                    shape = MochiRoundedRectangle(14.dp),
                                    revealOrigin = revealOrigin,
                                ),
                        ) {
                            Row(
                                Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                DemoPhotoOrArtwork(
                                    photo,
                                    Modifier
                                        .size(108.dp)
                                        .clip(MochiRoundedRectangle(16.dp)),
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "门禁与网络密钥",
                                        style = MochiTheme.textStyles.body.copy(fontWeight = FontWeight.SemiBold),
                                        color = MochiTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        "密码 2408#，接入码 K9m4-Qp72",
                                        style = MochiTheme.textStyles.subhead,
                                        color = MochiTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        "¥ 128,450.00",
                                        style = MochiTheme.textStyles.headlineSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = MochiTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        try {
            scene.render(0L).close()
            val baseNs = 64_000_000L
            frames += "0ms (Hidden)" to scene.render(baseNs)
            hidden = false
            Snapshot.sendApplyNotifications()
            val startNs = baseNs + 16_000_000L
            scene.render(startNs).close()
            var elapsed = 16
            val wanted = timesMs.drop(1).toHashSet()
            while (elapsed <= timesMs.last()) {
                val frame = scene.render(startNs + elapsed * 1_000_000L)
                if (elapsed in wanted) {
                    frames += "${elapsed}ms" to frame
                } else {
                    frame.close()
                }
                elapsed += 16
            }
            writeGridPng(
                file = file,
                title = title,
                cells = frames,
                columns = 3,
                dark = false,
            )
        } finally {
            frames.forEach { it.second.close() }
            scene.close()
        }
    }

    private fun renderSingleSecret(secret: String, style: MochiPrivacyStyle, color: Color): IntArray {
        val scene = ImageComposeScene(width = 180, height = 64, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        Text(
                            text = secret,
                            color = color,
                            style = MochiTheme.textStyles.headlineSmall,
                            modifier = Modifier
                                .size(72.dp, 24.dp)
                                .mochiPrivacy(hidden = true, style = style),
                        )
                    }
                }
            }
        }
        try {
            scene.render(0L).close()
            scene.render(16_000_000L).use { img ->
                return img.toComposeImageBitmap().toPixelMap().buffer
            }
        } finally {
            scene.close()
        }
    }

    private fun measureParticleFrameDelta(reduceMotion: Boolean): Int {
        val scene = ImageComposeScene(width = 220, height = 84, density = Density(2f), layoutDirection = LayoutDirection.Ltr) {
            CompositionLocalProvider(LocalMochiReduceMotion provides reduceMotion) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                        Text(
                            text = "机密余额 ¥ 128,450.00",
                            color = MochiTheme.colorScheme.onSurface,
                            modifier = Modifier.mochiPrivacy(hidden = true, style = MochiPrivacyStyle.Particles),
                        )
                    }
                }
            }
        }
        try {
            scene.render(0L).close()
            val f1 = scene.render(32_000_000L)
            val f2 = scene.render(360_000_000L)
            try {
                val p1 = f1.toComposeImageBitmap().toPixelMap()
                val p2 = f2.toComposeImageBitmap().toPixelMap()
                var changed = 0
                for (y in 0 until p1.height) {
                    for (x in 0 until p1.width) {
                        val c1 = p1[x, y]
                        val c2 = p2[x, y]
                        if (abs(c1.red - c2.red) > 0.015f || abs(c1.green - c2.green) > 0.015f || abs(c1.blue - c2.blue) > 0.015f) {
                            changed++
                        }
                    }
                }
                return changed
            } finally {
                f1.close()
                f2.close()
            }
        } finally {
            scene.close()
        }
    }
}

private class MutableWindowInfo(focused: Boolean, override val containerSize: IntSize) : WindowInfo {
    var focused by mutableStateOf(focused)
    override val isWindowFocused: Boolean get() = focused
}

@Composable
private fun PrivacySampleCardContent(photo: ImageBitmap?) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("账户概览", style = ts.navTitle, color = cs.onSurface)
        Box(
            Modifier
                .fillMaxWidth()
                .background(MochiDefaults.groupedContainer(), MochiRoundedRectangle(20.dp))
                .padding(16.dp),
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("可用余额", style = ts.subhead, color = cs.onSurfaceVariant)
                    Text(
                        "¥ 128,450.00",
                        style = ts.headlineSmall.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                        color = cs.primary,
                    )
                }
                DemoPhotoOrArtwork(photo, Modifier.size(56.dp).clip(CircleShape))
            }
        }
    }
}

@Composable
private fun PrivacyIndependentShowcaseScene(photo: ImageBitmap?, stageStyle: MochiPrivacyStyle, allHidden: Boolean) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    val photoShape = MochiRoundedRectangle(26.dp)
    val cardShape = MochiRoundedRectangle(26.dp)

    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Text(
            "隐私保护",
            style = ts.largeTitle.copy(fontWeight = FontWeight.Bold),
            color = cs.onSurface,
        )

        MochiPrivacyBox(
            hidden = allHidden,
            style = stageStyle,
            shape = photoShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(196.dp)
                .clip(photoShape),
        ) {
            DemoPhotoOrArtwork(photo, Modifier.fillMaxSize())
        }

        Column(
            Modifier
                .fillMaxWidth()
                .background(MochiDefaults.groupedContainer(), cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("入户与网络备忘", style = ts.subhead.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface)
                Text("仅自己可见", style = ts.footnote, color = cs.onSurfaceVariant)
            }
            MochiPrivacyBox(
                hidden = allHidden,
                style = stageStyle,
                shape = MochiRoundedRectangle(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "门禁密码 2408#，备用钥匙放在入户玄关第二格抽屉；无线网络 Mochi-5G 的接入密钥为 K9m4-Qp72-Vx81。",
                    style = ts.body,
                    color = cs.onSurface,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }

        MochiListSection(header = "三种样式与专属过渡") {
            MochiListRow(
                title = "动态验证码",
                subtitle = "点云，从点按处推散",
                trailing = {
                    Text(
                        "492 817",
                        style = ts.body.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                        color = cs.primary,
                        modifier = Modifier
                            .mochiPrivacy(hidden = allHidden, style = MochiPrivacyStyle.Particles, shape = MochiRoundedRectangle(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                },
            )
            MochiListRow(
                title = "可用余额",
                subtitle = "毛玻璃，模糊半径收回",
                trailing = {
                    Text(
                        "¥ 128,450.00",
                        style = ts.body.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurface,
                        modifier = Modifier
                            .mochiPrivacy(hidden = allHidden, style = MochiPrivacyStyle.Frosted, shape = MochiRoundedRectangle(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                },
            )
            MochiListRow(
                title = "紧急联系人",
                subtitle = "实色涂抹，从一侧抹开",
                trailing = {
                    Text(
                        "林知夏  138 0013 8420",
                        style = ts.subhead.copy(fontFeatureSettings = "tnum"),
                        color = cs.onSurfaceVariant,
                        modifier = Modifier
                            .mochiPrivacy(hidden = allHidden, style = MochiPrivacyStyle.Redacted, shape = MochiRoundedRectangle(6.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun StyleDetailComparisonTile(photo: ImageBitmap?, style: MochiPrivacyStyle, hidden: Boolean) {
    val cs = MochiTheme.colorScheme
    val ts = MochiTheme.textStyles
    Column(
        Modifier
            .fillMaxSize()
            .background(MochiDefaults.groupedBackground())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MochiPrivacyBox(
            hidden = hidden,
            style = style,
            shape = MochiRoundedRectangle(18.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(108.dp)
                .clip(MochiRoundedRectangle(18.dp)),
        ) {
            DemoPhotoOrArtwork(photo, Modifier.fillMaxSize())
        }
        Column(
            Modifier
                .fillMaxWidth()
                .background(MochiDefaults.groupedContainer(), MochiRoundedRectangle(16.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MochiPrivacyBox(
                hidden = hidden,
                style = style,
                shape = MochiRoundedRectangle(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    "门禁密码 2408#，接入密钥 K9m4-Qp72",
                    style = ts.subhead,
                    color = cs.onSurface,
                    modifier = Modifier.padding(vertical = 2.dp),
                )
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("动态验证码", style = ts.footnote, color = cs.onSurfaceVariant)
                Text(
                    "492 817",
                    style = ts.subhead.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                    color = cs.primary,
                    modifier = Modifier
                        .mochiPrivacy(hidden = hidden, style = style, shape = MochiRoundedRectangle(6.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun DemoPhotoOrArtwork(photo: ImageBitmap?, modifier: Modifier = Modifier) {
    if (photo != null) {
        Image(
            bitmap = photo,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    } else {
        ColorfulArtworkCanvas(modifier)
    }
}

@Composable
private fun ColorfulArtworkCanvas(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        drawRect(
            brush = Brush.linearGradient(
                listOf(Color(0xFF1A56B8), Color(0xFF159A8C), Color(0xFFF27D3B)),
                start = Offset.Zero,
                end = Offset(size.width, size.height),
            ),
        )
        drawCircle(
            color = Color(0xFFFF5252),
            radius = size.minDimension * 0.34f,
            center = Offset(size.width * 0.28f, size.height * 0.42f),
        )
        drawCircle(
            color = Color(0xFFFFCA28),
            radius = size.minDimension * 0.26f,
            center = Offset(size.width * 0.68f, size.height * 0.35f),
        )
        drawCircle(
            color = Color(0xFF26C6DA),
            radius = size.minDimension * 0.30f,
            center = Offset(size.width * 0.54f, size.height * 0.74f),
        )
    }
}

private fun savePng(image: SkiaImage, file: File) {
    file.parentFile?.mkdirs()
    val encoded = checkNotNull(image.encodeToData(EncodedImageFormat.PNG, 100))
    file.writeBytes(encoded.bytes)
}

private fun writeLabeledRowPng(file: File, title: String, cells: List<Pair<String, SkiaImage>>, dark: Boolean) {
    writeGridPng(file, title, cells, columns = cells.size, dark = dark)
}

private fun writeGridPng(file: File, title: String, cells: List<Pair<String, SkiaImage>>, columns: Int, dark: Boolean) {
    file.parentFile?.mkdirs()
    val cellW = cells.first().second.width
    val cellH = cells.first().second.height
    val rows = (cells.size + columns - 1) / columns
    val pad = 18
    val gap = 14
    val titleH = 38
    val captionH = 26
    val totalW = pad * 2 + columns * cellW + (columns - 1) * gap
    val totalH = pad * 2 + titleH + rows * (cellH + captionH) + (rows - 1) * gap

    val typeface = FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
        ?: FontMgr.default.legacyMakeTypeface("", FontStyle.BOLD)
    val titleFont = Font(typeface, 17f)
    val labelFont = Font(typeface, 14f)

    val surface = Surface.makeRasterN32Premul(totalW, totalH)
    try {
        val c = surface.canvas
        c.clear(if (dark) Color(0xFF101014).toArgb() else Color(0xFFE7E8EE).toArgb())
        val textColor = if (dark) Color(0xFFEFEFF5).toArgb() else Color(0xFF1C1C22).toArgb()
        val subColor = if (dark) Color(0xFFA8A8B4).toArgb() else Color(0xFF52525C).toArgb()
        val borderColor = if (dark) Color(0xFF2E2E38).toArgb() else Color(0xFFCCCED8).toArgb()

        SkiaPaint().use { p ->
            p.isAntiAlias = true
            p.color = textColor
            c.drawString(title, pad.toFloat(), (pad + 20).toFloat(), titleFont, p)

            cells.forEachIndexed { idx, (label, img) ->
                val col = idx % columns
                val row = idx / columns
                val x = pad + col * (cellW + gap)
                val y = pad + titleH + row * (cellH + captionH + gap)
                p.color = subColor
                c.drawString(label, x.toFloat(), (y + 17).toFloat(), labelFont, p)
                val imgY = y + captionH
                c.drawImage(img, x.toFloat(), imgY.toFloat())
                p.color = borderColor
                p.setStroke(true)
                p.strokeWidth = 1f
                c.drawRect(SkiaRect.makeXYWH(x.toFloat(), imgY.toFloat(), cellW.toFloat(), cellH.toFloat()), p)
                p.setStroke(false)
            }
        }
        surface.makeImageSnapshot().use { snap ->
            savePng(snap, file)
        }
    } finally {
        titleFont.close()
        labelFont.close()
        surface.close()
    }
}
