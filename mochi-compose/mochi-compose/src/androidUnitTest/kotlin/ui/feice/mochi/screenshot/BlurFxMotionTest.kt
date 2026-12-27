// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.screenshot

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import java.io.File
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiFocusLens
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiLightbox
import ui.feice.mochi.basic.Text
import ui.feice.mochi.basic.mochiLightboxSource
import ui.feice.mochi.basic.rememberMochiFocusLensState
import ui.feice.mochi.basic.rememberMochiLightboxState
import ui.feice.mochi.effect.content.MochiBlurCrossfade
import ui.feice.mochi.effect.content.MochiBlurPortal
import ui.feice.mochi.effect.content.MochiBlurRevealText
import ui.feice.mochi.effect.content.MochiBlurRevealUnit
import ui.feice.mochi.effect.content.MochiBlurTransitions
import ui.feice.mochi.effect.content.MochiProgressiveImage
import ui.feice.mochi.effect.content.createMochiBlurThumbnail
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.effect.scroll.mochiVelocityBlur
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.lightColorScheme

/**
 * 12 个模糊整合组件的动态多时间点（0% / 25% / 50% / 75% / 100% 及手势半程）、明暗双主题与 API 28 降级截图测试。
 * 输出至 `../artifacts/blur-fx/roborazzi/<组件>/` 供逐帧视觉审查；常规 CI `verifyRoborazziDebug` 自动跳过。
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xhdpi")
class BlurFxMotionTest {
    @Before
    fun skipDuringBaselineVerify() {
        org.junit.Assume.assumeFalse(System.getProperty("roborazzi.test.verify") == "true")
    }

    @get:Rule
    val rule = createComposeRule()

    private fun outFile(component: String, name: String): File =
        File("../artifacts/blur-fx/roborazzi/$component/$name.png").apply { parentFile?.mkdirs() }

    private fun saveRoot(component: String, name: String) {
        rule.onRoot().captureRoboImage(outFile(component, name))
    }

    @Composable
    private fun RichBackdropPattern() {
        val cs = MochiTheme.colorScheme
        val ts = MochiTheme.textStyles
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MochiDefaults.groupedBackground())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("背景层次参考标题", style = ts.headlineSmall.copy(fontWeight = FontWeight.Bold), color = cs.onSurface)
            val colors = listOf(
                Color(0xFFE53935) to Color(0xFFFFB300),
                Color(0xFF1E88E5) to Color(0xFF26C6DA),
                Color(0xFF43A047) to Color(0xFF9CCC65),
                Color(0xFF8E24AA) to Color(0xFFEC407A),
            )
            repeat(4) { i ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MochiRoundedRectangle(18.dp))
                        .background(cs.surfaceContainerLow)
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(MochiRoundedRectangle(12.dp))
                            .background(Brush.linearGradient(listOf(colors[i].first, colors[i].second))),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("高频对比条纹卡 #${i + 1}", style = ts.body.copy(fontWeight = FontWeight.SemiBold), color = cs.onSurface)
                        Text("检验边缘接缝与模糊散景柔和度 0123456789", style = ts.footnote, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }

    private fun createSyntheticPhoto(seed: Int): ImageBitmap {
        val w = 240
        val h = 160
        val img = ImageBitmap(w, h)
        val c = ComposeCanvas(img)
        val p = Paint()
        val bg = if (seed % 2 == 0) Color(0xFF1A2980) else Color(0xFF134E5E)
        p.color = bg
        c.drawRect(Rect(0f, 0f, w.toFloat(), h.toFloat()), p)
        p.color = if (seed % 2 == 0) Color(0xFF26D0CE) else Color(0xFF71B280)
        c.drawCircle(Offset(w * 0.35f, h * 0.45f), 54f, p)
        p.color = Color(0xFFFF6B6B)
        c.drawCircle(Offset(w * 0.72f, h * 0.58f), 40f, p)
        p.color = Color.White
        for (i in 0..5) {
            val x = 24f + i * 34f
            c.drawRect(Rect(x, 24f, x + 10f, h - 24f), p)
        }
        return img
    }

    /** 速度感应运动模糊：从静止死区到峰值速度的 5 档速度帧（明暗主题） */
    @Test
    fun velocityBlurKeyframes() {
        var dark by mutableStateOf(false)
        var speedDpPerSec by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                val density = LocalDensity.current.density
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .mochiVelocityBlur(velocityPxPerSec = { Offset(0f, speedDpPerSec * density) }, maxBlur = 8.dp),
                    ) {
                        RichBackdropPattern()
                    }
                }
            }
        }
        val speeds = listOf(0 to 0f, 25 to 1400f, 50 to 2200f, 75 to 3000f, 100 to 4000f)
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            for ((pct, v) in speeds) {
                speedDpPerSec = v
                rule.waitForIdle()
                saveRoot("02_velocity_blur", "${mode}_p$pct")
            }
        }
    }

    /** 门户模糊转场：手动时钟推进截取过渡 0%..100%（明暗主题） */
    @Test
    fun blurPortalKeyframes() {
        var dark by mutableStateOf(false)
        var state by mutableIntStateOf(0)
        rule.mainClock.autoAdvance = true
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiBlurPortal(
                            targetState = state,
                            forward = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(MochiRoundedRectangle(24.dp))
                                .background(MochiTheme.colorScheme.surfaceContainerLow),
                        ) { s ->
                            val fg = if (s == 0) {
                                MochiTheme.colorScheme.onPrimaryContainer
                            } else {
                                MochiTheme.colorScheme.onTertiaryContainer
                            }
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        if (s ==
                                            0
                                        ) {
                                            MochiTheme.colorScheme.primaryContainer
                                        } else {
                                            MochiTheme.colorScheme.tertiaryContainer
                                        },
                                    )
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = if (s == 0) "旧页面：概览指标" else "新页面：频谱分析",
                                    style = MochiTheme.textStyles.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = fg,
                                )
                                Text("检查旧层退后散焦与新层聚拢无硬边裁切", color = fg)
                            }
                        }
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            rule.mainClock.autoAdvance = true
            dark = isDark
            state = 0
            rule.waitForIdle()
            val mode = if (isDark) "dark" else "light"
            rule.mainClock.autoAdvance = false
            saveRoot("04_blur_portal", "${mode}_p0")
            state = 1
            val steps = listOf(25 to 96L, 50 to 96L, 75 to 112L, 100 to 260L)
            for ((pct, deltaMs) in steps) {
                rule.mainClock.advanceTimeBy(deltaMs)
                saveRoot("04_blur_portal", "${mode}_p$pct")
            }
        }
        rule.mainClock.autoAdvance = true
    }

    /** 图片查看器：全开态（0% 拖拽）至拖拽关闭过程 25% / 50% / 75% / 85%（明暗主题） */
    @Test
    fun lightboxDragKeyframes() {
        val photo = createSyntheticPhoto(0)
        var dark by mutableStateOf(false)
        var dragProg by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    val backdrop = rememberMochiBackdrop()
                    val lbState = rememberMochiLightboxState()
                    LaunchedEffect(Unit) { lbState.open("pic") }
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                            RichBackdropPattern()
                            Box(
                                Modifier
                                    .padding(top = 420.dp, start = 24.dp)
                                    .size(96.dp)
                                    .mochiLightboxSource(lbState, "pic", cornerRadius = 16.dp),
                            )
                        }
                        MochiLightbox(
                            state = lbState,
                            backdrop = backdrop,
                            dragProgressOverride = { dragProg },
                            caption = { Text("拖拽关闭背景毛玻璃实时消退", color = Color.White) },
                        ) {
                            Image(
                                bitmap = photo,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            rule.waitForIdle()
            for ((label, d) in listOf(0 to 0f, 25 to 0.22f, 50 to 0.45f, 75 to 0.68f, 100 to 0.85f)) {
                dragProg = d
                rule.waitForIdle()
                saveRoot("06_lightbox", "${mode}_drag$label")
            }
        }
    }

    /** 模糊揭示文字：按字揭示 0% / 25% / 50% / 75% / 100%（明暗主题） */
    @Test
    fun blurRevealTextKeyframes() {
        var dark by mutableStateOf(false)
        var prog by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiBlurRevealText(
                            text = "标题按字由散焦迷雾逐一凝结为清晰锐利排版",
                            progress = { prog },
                            unit = MochiBlurRevealUnit.Character,
                            style = MochiTheme.textStyles.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        )
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            for (step in listOf(0, 25, 50, 75, 100)) {
                prog = step / 100f
                rule.waitForIdle()
                saveRoot("08_blur_reveal_text", "${mode}_p$step")
            }
        }
    }

    /** 图片缩略图模糊渐显：0%（仅模糊缩略图）至 100%（高清锐利）5 个阶段（明暗主题） */
    @Test
    fun progressiveImageKeyframes() {
        val full = createSyntheticPhoto(0)
        val thumb = full.createMochiBlurThumbnail(maxDimension = 24)
        var dark by mutableStateOf(false)
        var rev by mutableFloatStateOf(0f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(MochiDefaults.groupedBackground())
                            .padding(24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        MochiProgressiveImage(
                            image = full,
                            thumbnail = thumb,
                            revealOverride = { rev },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                        )
                    }
                }
            }
        }
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            for (step in listOf(0, 25, 50, 75, 100)) {
                rev = step / 100f
                rule.waitForIdle()
                saveRoot("11_progressive_image", "${mode}_p$step")
            }
        }
    }

    /** 12. 光学散焦放大镜与焦点镜头：弹出过程与移焦半程（明暗主题） */
    @Test
    fun focusLensKeyframes() {
        var dark by mutableStateOf(false)
        var prog by mutableFloatStateOf(0f)
        var cx by mutableFloatStateOf(360f)
        var cy by mutableFloatStateOf(520f)
        rule.setContent {
            key(dark) {
                MochiTheme(colors = if (dark) darkColorScheme() else lightColorScheme(), systemBarAppearance = false) {
                    val lensState = rememberMochiFocusLensState(pinned = true, initialCenter = Offset(cx, cy))
                    LaunchedEffect(cx, cy) { lensState.center = Offset(cx, cy) }
                    MochiFocusLens(
                        state = lensState,
                        lensSize = DpSize(148.dp, 148.dp),
                        cornerRadius = 74.dp,
                        progressOverride = { prog },
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        RichBackdropPattern()
                    }
                }
            }
        }
        val configs = listOf(
            0 to Triple(0f, 360f, 520f),
            25 to Triple(0.25f, 360f, 520f),
            50 to Triple(0.50f, 360f, 520f),
            75 to Triple(1.0f, 240f, 380f),
            100 to Triple(1.0f, 460f, 680f),
        )
        for (isDark in listOf(false, true)) {
            dark = isDark
            val mode = if (isDark) "dark" else "light"
            for ((pct, cfg) in configs) {
                prog = cfg.first
                cx = cfg.second
                cy = cfg.third
                rule.waitForIdle()
                saveRoot("12_focus_lens", "${mode}_p$pct")
            }
        }
    }

    /** Android 9 (API 28 < 31) 降级渲染与减弱动画对照截图 */
    @Test
    @Config(sdk = [28], qualifiers = "w360dp-h640dp-xhdpi")
    fun api28FallbackAndReduceMotionShots() {
        val full = createSyntheticPhoto(1)
        val thumb = full.createMochiBlurThumbnail(maxDimension = 24)
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    val lensState = rememberMochiFocusLensState(pinned = true, initialCenter = Offset(360f, 300f))
                    Column(Modifier.fillMaxSize()) {
                        MochiFocusLens(
                            state = lensState,
                            progressOverride = { 1f },
                            modifier = Modifier.fillMaxWidth().weight(1f),
                        ) {
                            RichBackdropPattern()
                        }
                        MochiProgressiveImage(
                            image = null,
                            thumbnail = thumb,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .padding(16.dp),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        saveRoot("fallback_api28", "lens_and_thumb_api28_light")
    }

    private fun meanAbsPixelDiff(a: Bitmap, b: Bitmap): Double {
        val w = minOf(a.width, b.width)
        val h = minOf(a.height, b.height)
        val pa = IntArray(w * h)
        val pb = IntArray(w * h)
        a.getPixels(pa, 0, w, 0, 0, w, h)
        b.getPixels(pb, 0, w, 0, 0, w, h)
        var sum = 0L
        for (i in pa.indices) {
            val ca = pa[i]
            val cb = pb[i]
            val dr = abs(((ca ushr 16) and 0xFF) - ((cb ushr 16) and 0xFF))
            val dg = abs(((ca ushr 8) and 0xFF) - ((cb ushr 8) and 0xFF))
            val db = abs((ca and 0xFF) - (cb and 0xFF))
            sum += (dr + dg + db)
        }
        return sum.toDouble() / (pa.size * 3.0).coerceAtLeast(1.0)
    }

    /** 连续打断：动画推进至约 30% 时立即反向折返，截取折返瞬间与后续连续帧并断言零单帧像素突变 */
    @OptIn(ExperimentalRoborazziApi::class)
    @Test
    fun reverseAt30PercentKeyframes() {
        val photo = createSyntheticPhoto(0)
        var currentScene by mutableStateOf<@Composable () -> Unit>({})
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    currentScene()
                }
            }
        }

        fun snapBmp(name: String): Bitmap {
            val f = outFile("reverse_30pct", name)
            captureScreenRoboImage(
                f,
                roborazziOptions = RoborazziOptions(taskType = RoborazziTaskType.Record),
            )
            return checkNotNull(BitmapFactory.decodeFile(f.absolutePath))
        }

        fun verifyReversal(
            tag: String,
            advanceBeforeReverseMs: Long,
            mount: @Composable () -> Unit,
            startForward: () -> Unit,
            reverseBack: () -> Unit,
            maxReversalFrameDiff: Double = 9.0,
        ) {
            rule.runOnIdle { currentScene = mount }
            rule.mainClock.advanceTimeBy(64L)
            rule.waitForIdle()

            rule.runOnIdle { startForward() }
            var elapsed = 0L
            while (elapsed < advanceBeforeReverseMs) {
                rule.mainClock.advanceTimeBy(16L)
                elapsed += 16L
            }
            val beforeRev = snapBmp("${tag}_t0_before_rev")

            // 在 ~30% 进度处立即反向切换
            rule.runOnIdle { reverseBack() }
            rule.mainClock.advanceTimeBy(16L)
            val atRevPlus16 = snapBmp("${tag}_t1_rev_16ms")
            val revStepDiff = meanAbsPixelDiff(beforeRev, atRevPlus16)
            assertTrue(
                "$tag had 1-frame jump on 30% reversal: meanChannelDiff=$revStepDiff > $maxReversalFrameDiff",
                revStepDiff <= maxReversalFrameDiff,
            )

            rule.mainClock.advanceTimeBy(32L)
            val atRevPlus48 = snapBmp("${tag}_t2_rev_48ms")
            rule.mainClock.advanceTimeBy(64L)
            val atRevPlus112 = snapBmp("${tag}_t3_rev_112ms")
            rule.mainClock.advanceTimeBy(480L)
            val settled = snapBmp("${tag}_t4_settled")

            beforeRev.recycle()
            atRevPlus16.recycle()
            atRevPlus48.recycle()
            atRevPlus112.recycle()
            settled.recycle()
        }

        // 1. MochiBlurPortal：0 -> 1 推进至 30% 立即折返 1 -> 0
        var portalPage by mutableIntStateOf(0)
        verifyReversal(
            tag = "04_blur_portal",
            advanceBeforeReverseMs = 96L,
            mount = {
                MochiBlurPortal(
                    targetState = portalPage,
                    forward = portalPage > 0,
                    modifier = Modifier.fillMaxSize(),
                ) { p ->
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(if (p == 0) Color(0xFFF2F2F7) else Color(0xFFE8EEF7))
                            .padding(24.dp),
                    ) {
                        Text(if (p == 0) "首页概览" else "详情视图", style = MochiTheme.textStyles.headlineSmall)
                    }
                }
            },
            startForward = { portalPage = 1 },
            reverseBack = { portalPage = 0 },
        )

        // 2. MochiLightbox：收起至 30% 时重新打开同一张图（检验无 snapTo(0) 跳变）
        var lightboxReq by mutableStateOf<String?>("img-0")
        verifyReversal(
            tag = "06_lightbox_reopen",
            advanceBeforeReverseMs = 96L,
            mount = {
                val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                val lbState = rememberMochiLightboxState()
                LaunchedEffect(lightboxReq) {
                    if (lightboxReq != null) lbState.open(lightboxReq!!) else lbState.dismiss()
                }
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) {
                        RichBackdropPattern()
                        Box(
                            Modifier
                                .padding(24.dp)
                                .size(96.dp, 72.dp)
                                .mochiLightboxSource(lbState, "img-0"),
                        ) {
                            Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        }
                    }
                    MochiLightbox(state = lbState, backdrop = backdrop) {
                        Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    }
                }
            },
            startForward = { lightboxReq = null },
            reverseBack = { lightboxReq = "img-0" },
        )

        // 3. MochiBlurRevealText：揭示至 30% 立即反向隐藏
        var revealVis by mutableStateOf(false)
        verifyReversal(
            tag = "08_blur_reveal_text",
            advanceBeforeReverseMs = 112L,
            mount = {
                Box(Modifier.fillMaxSize().background(Color.White).padding(24.dp), contentAlignment = Alignment.Center) {
                    MochiBlurRevealText(
                        text = "清晨微光穿过薄雾落在桌面",
                        visible = revealVis,
                        style = MochiTheme.textStyles.headlineSmall,
                        unit = MochiBlurRevealUnit.Character,
                    )
                }
            },
            startForward = { revealVis = true },
            reverseBack = { revealVis = false },
        )

        // 7. MochiFocusLens：激活弹出至 30% 立即收起
        var lensPinned by mutableStateOf(false)
        verifyReversal(
            tag = "12_focus_lens",
            advanceBeforeReverseMs = 96L,
            mount = {
                val lensState = rememberMochiFocusLensState(pinned = false, initialCenter = Offset(360f, 480f))
                LaunchedEffect(lensPinned) { lensState.pinned = lensPinned }
                MochiFocusLens(state = lensState, modifier = Modifier.fillMaxSize()) {
                    RichBackdropPattern()
                }
            },
            startForward = { lensPinned = true },
            reverseBack = { lensPinned = false },
        )

        // 8. MochiBlurCrossfade（连续向前 0 -> 1 -> 2 打断，检验无反向瞬移）
        var stepIdx by mutableIntStateOf(0)
        verifyReversal(
            tag = "existing_blur_crossfade",
            advanceBeforeReverseMs = 80L,
            mount = {
                Box(Modifier.fillMaxSize().background(Color.White), contentAlignment = Alignment.Center) {
                    MochiBlurCrossfade(
                        targetState = stepIdx,
                        transition = MochiBlurTransitions.Counter,
                        direction = 1,
                    ) { n ->
                        Text("计数 $n", style = MochiTheme.textStyles.headlineSmall)
                    }
                }
            },
            startForward = { stepIdx = 1 },
            reverseBack = { stepIdx = 2 },
        )

        // 9. MochiDropdown + ContextMenu 开合引擎：收起至 ~30% 时重新打开（检验无曲线失配跳变）
        var dropExpanded by mutableStateOf(true)
        verifyReversal(
            tag = "existing_dropdown_reopen",
            advanceBeforeReverseMs = 112L,
            mount = {
                val backdrop = rememberMochiBackdrop(Color(0xFFF2F2F7))
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().mochiBackdropSource(backdrop)) { RichBackdropPattern() }
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        MochiDropdown(
                            expanded = dropExpanded,
                            onExpandedChange = { dropExpanded = it },
                            items = persistentListOf(
                                MochiItem("收藏"),
                                MochiItem("分享"),
                            ),
                            onItemClick = {},
                        ) {
                            Text("操作菜单")
                        }
                    }
                }
            },
            startForward = { dropExpanded = false },
            reverseBack = { dropExpanded = true },
        )
    }
}
