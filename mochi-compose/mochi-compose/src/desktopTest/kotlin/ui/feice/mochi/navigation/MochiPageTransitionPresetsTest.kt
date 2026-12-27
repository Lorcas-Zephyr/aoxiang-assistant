// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEvent
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventDispatcherOwner
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import java.awt.image.BufferedImage
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme

@OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
class MochiPageTransitionPresetsTest {
    private data class PresetCaptureSpec(
        val preset: MochiPageTransition,
        val useSourceCard: Boolean,
        val rowTitle: String,
        val rowSubtitle: String,
        val accent: Color,
        val detailTitle: String,
        val detailMetricLabel: String,
        val detailMetricValue: String,
    )

    @Test
    fun allPresetsCompleteEnterExitMidFlightInterruptionAndPredictiveBackAndExportFilmstrips() {
        val dispatcher = NavigationEventDispatcher()
        val owner = object : NavigationEventDispatcherOwner {
            override val navigationEventDispatcher: NavigationEventDispatcher = dispatcher
        }
        val backInput = PresetBackInput()
        dispatcher.addInput(backInput)

        lateinit var nav: MochiNavigator
        var activeSpec by mutableStateOf(
            PresetCaptureSpec(
                preset = MochiPageTransition.IosPush,
                useSourceCard = false,
                rowTitle = "",
                rowSubtitle = "",
                accent = Color(0xFF007AFF),
                detailTitle = "音频输出路由",
                detailMetricLabel = "采样率",
                detailMetricValue = "48 kHz / 24-bit",
            ),
        )

        val scene = ImageComposeScene(width = 360, height = 300, density = Density(1f)) {
            CompositionLocalProvider(
                LocalNavigationEventDispatcherOwner provides owner,
                LocalMochiReduceMotion provides false,
            ) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    nav = rememberMochiNavigator("root")
                    PresetShowcaseStage(
                        navigator = nav,
                        spec = activeSpec,
                    )
                }
            }
        }

        try {
            var clock = 0L
            fun stepFrame(capture: Boolean = false): BufferedImage? {
                Snapshot.sendApplyNotifications()
                clock += 16_000_000L
                return if (capture) {
                    Trans18FilmstripWriter.captureBufferedImage(scene, clock)
                } else {
                    scene.render(clock).close()
                    null
                }
            }

            repeat(5) { stepFrame() }

            val iosSpecs = listOf(
                PresetCaptureSpec(
                    preset = MochiPageTransition.IosPush,
                    useSourceCard = false,
                    rowTitle = "IosPush — 横向视差侧推",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   新页自右向左全幅推入，底层页 30% 视差退让并压暗，共享顶栏原位过渡",
                    accent = Color(0xFF007AFF),
                    detailTitle = "网络接口诊断",
                    detailMetricLabel = "往返时延",
                    detailMetricValue = "11.4 ms",
                ),
                PresetCaptureSpec(
                    preset = MochiPageTransition.IosModal,
                    useSourceCard = false,
                    rowTitle = "IosModal — 底部模态面板升起",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   顶部连续圆角模态页自底边升起保留顶部留白，底层页向后退缩至 0.94x 并压暗",
                    accent = Color(0xFF2E6BE6),
                    detailTitle = "新建签名证书",
                    detailMetricLabel = "密钥算法",
                    detailMetricValue = "Ed25519",
                ),
                PresetCaptureSpec(
                    preset = MochiPageTransition.IosCover,
                    useSourceCard = false,
                    rowTitle = "IosCover — 全屏覆盖升起",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   不透明整页自底边垂直升起铺满窗口，底层页原位 1.0x 保持静止并压暗",
                    accent = Color(0xFF1B7F5C),
                    detailTitle = "离线包校验终端",
                    detailMetricLabel = "已校验分片",
                    detailMetricValue = "128 / 128",
                ),
                PresetCaptureSpec(
                    preset = MochiPageTransition.IosZoom,
                    useSourceCard = true,
                    rowTitle = "IosZoom（配 mochiNavSource）— 卡片放大成整页",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   对齐 iOS 18 navigationTransition .zoom，源卡片沿 G2 连续曲率轮廓展开为目标页",
                    accent = Color(0xFF5856D6),
                    detailTitle = "空间音频校准",
                    detailMetricLabel = "头部追踪延迟",
                    detailMetricValue = "4.2 ms",
                ),
                PresetCaptureSpec(
                    preset = MochiPageTransition.IosZoom,
                    useSourceCard = false,
                    rowTitle = "IosZoom（无源回退）— 纵深错峰缩放交替",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   旧页向近处放大至 1.06x 先行淡出净空，新页随后自 0.90x 放大淡入，零双页重叠",
                    accent = Color(0xFF4F46E5),
                    detailTitle = "着色器编译缓存",
                    detailMetricLabel = "命中管线数",
                    detailMetricValue = "64 条",
                ),
            )

            val materialSharedAxisSpecs = listOf(
                PresetCaptureSpec(
                    preset = MochiPageTransition.MaterialSharedAxisX,
                    useSourceCard = false,
                    rowTitle = "MaterialSharedAxisX — 水平共享轴",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   旧页向左位移 30dp 先行淡出，新页自右侧 +30dp 滑入并淡入",
                    accent = Color(0xFF0B6E99),
                    detailTitle = "步骤二：同步索引",
                    detailMetricLabel = "增量条目",
                    detailMetricValue = "1,420 项",
                ),
                PresetCaptureSpec(
                    preset = MochiPageTransition.MaterialSharedAxisY,
                    useSourceCard = false,
                    rowTitle = "MaterialSharedAxisY — 垂直共享轴",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   旧页向上位移 30dp 先行淡出，新页自下方 +30dp 滑入并淡入",
                    accent = Color(0xFF2B6CB0),
                    detailTitle = "存储卷挂载详情",
                    detailMetricLabel = "读写吞吐",
                    detailMetricValue = "3.4 GB/s",
                ),
                PresetCaptureSpec(
                    preset = MochiPageTransition.MaterialSharedAxisZ,
                    useSourceCard = false,
                    rowTitle = "MaterialSharedAxisZ — 纵深共享轴",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   旧页放大至 1.08x 先行淡出，新页自 0.88x 放大至 1.0x 显出",
                    accent = Color(0xFF3B5BDB),
                    detailTitle = "渲染图层树检查",
                    detailMetricLabel = "离屏合成层",
                    detailMetricValue = "3 层",
                ),
            )

            val materialFadeAndContainerSpecs = listOf(
                PresetCaptureSpec(
                    preset = MochiPageTransition.MaterialFadeThrough,
                    useSourceCard = false,
                    rowTitle = "MaterialFadeThrough — 淡入穿透",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   旧页前 35% 原位淡出让位，新页随后自 0.92x 舒展至 1.0x 清晰显出",
                    accent = Color(0xFF0F766E),
                    detailTitle = "帧耗时采样报告",
                    detailMetricLabel = "P99 帧耗时",
                    detailMetricValue = "6.8 ms",
                ),
                PresetCaptureSpec(
                    preset = MochiPageTransition.MaterialContainerTransform,
                    useSourceCard = true,
                    rowTitle = "MaterialContainerTransform（配 mochiNavSource）— 临界阻尼容器展开",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   源卡片以零过冲临界阻尼弹簧平滑展开为整页，返回时沿原位缩回卡片",
                    accent = Color(0xFF047857),
                    detailTitle = "构建缓存清单",
                    detailMetricLabel = "本地命中率",
                    detailMetricValue = "96.2%",
                ),
                PresetCaptureSpec(
                    preset = MochiPageTransition.MaterialContainerTransform,
                    useSourceCard = false,
                    rowTitle = "MaterialContainerTransform（无源回退）— 错峰居中容器展开",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   旧页先行淡出让位，新页随后自 0.86x 圆角容器上移展开为直角窗口，零双页重叠",
                    accent = Color(0xFF1D4ED8),
                    detailTitle = "依赖校验摘要",
                    detailMetricLabel = "签名制品",
                    detailMetricValue = "42 个",
                ),
                PresetCaptureSpec(
                    preset = MochiPageTransition.MaterialFade,
                    useSourceCard = false,
                    rowTitle = "MaterialFade — 错峰纯净淡入淡出",
                    rowSubtitle = "0% / 25% / 50% / 75% / 100%   旧页原位 1.0x 先行淡出净空，随后新页原位平滑淡入，避免双页文字混叠",
                    accent = Color(0xFF4338CA),
                    detailTitle = "快捷键映射表",
                    detailMetricLabel = "当前方案",
                    detailMetricValue = "桌面标准键位",
                ),
            )

            fun verifyAndCaptureRow(spec: PresetCaptureSpec): FilmstripRow {
                activeSpec = spec
                nav.popTo(0)
                nav.durationScale = 3f
                repeat(12) { stepFrame() }
                val rootImg = checkNotNull(stepFrame(capture = true))

                val fromKey = if (spec.useSourceCard) "preset-source-card" else null
                nav.push("detail/${spec.preset.name}", spec.preset, from = fromKey)
                Snapshot.sendApplyNotifications()
                val entry = nav.entries.last()
                assertEquals(spec.preset, nav.effectiveTransition(entry))
                assertEquals(spec.useSourceCard, entry.source != null)

                val captured = ArrayList<CapturedAnimFrame>(96)
                captured += CapturedAnimFrame(0f, rootImg)
                for (i in 0 until 150) {
                    val img = checkNotNull(stepFrame(capture = true))
                    val p = entry.progress.value.coerceIn(0f, 1f)
                    captured += CapturedAnimFrame(p, img)
                    if (!nav.isTransitioning && p >= 0.999f && i > 10) {
                        captured += CapturedAnimFrame(1f, checkNotNull(stepFrame(capture = true)))
                        break
                    }
                }
                assertEquals("${spec.rowTitle} 推入应收敛到 1f", 1f, entry.progress.value, 1e-3f)

                if (spec.preset == MochiPageTransition.IosModal) {
                    // 像素级校验 IosModal 停稳在 100% 静止态后：顶部保持连续圆角（非直角），背后保留 0.94x 压暗父页与黑底衬
                    val restImg = captured.last().image
                    val topGapY = 24
                    val cornerOutside = Color(restImg.getRGB(2, topGapY + 2))
                    val bannerInside = Color(restImg.getRGB(40, topGapY + 14))
                    assertTrue(
                        "IosModal 100% 静止态顶部左上角外侧像素 (2, ${topGapY + 2}) 必须被连续圆角裁掉而非直角蓝条: $cornerOutside",
                        abs(cornerOutside.blue - spec.accent.blue) > 0.25f,
                    )
                    assertTrue(
                        "IosModal 100% 静止态顶栏内部像素应为标题栏蓝色: $bannerInside",
                        abs(bannerInside.blue - spec.accent.blue) < 0.08f,
                    )
                }

                // 恢复 1x 速度做预测性返回跟手、取消恢复与正常返回校验
                nav.durationScale = 1f

                // 1) 预测性返回手势拖动跟手 -> 取消恢复
                backInput.start()
                repeat(2) { stepFrame() }
                backInput.progress(0.45f)
                repeat(4) { stepFrame() }
                val effectiveVis = if (entry.source == null) slideProgress(entry) else 1f - entry.back.value
                assertTrue(
                    "${spec.rowTitle} 预测性返回应驱动进度回退（实测 $effectiveVis）",
                    effectiveVis < 0.88f,
                )
                backInput.cancel()
                repeat(55) { stepFrame() }
                assertEquals("${spec.rowTitle} 预测性返回取消后 back 应归零", 0f, entry.back.value, 1e-3f)
                assertEquals("${spec.rowTitle} 预测性返回取消后应弹回 1f", 1f, entry.progress.value, 1e-3f)

                // 2) 正常 pop 退出收敛回根页
                assertTrue(nav.pop())
                repeat(60) { stepFrame() }
                assertEquals(listOf("root"), nav.backStack)

                // 3) 中途打断连续衔接：推入到半程时立即反向 pop()，验证下一帧不跳变并平滑退回根页
                nav.push("detail/${spec.preset.name}", spec.preset, from = fromKey)
                Snapshot.sendApplyNotifications()
                val interruptEntry = nav.entries.last()
                var midProgress = 0f
                for (i in 0 until 45) {
                    stepFrame()
                    val cur = interruptEntry.progress.value
                    if (cur in 0.30f..0.75f) {
                        midProgress = cur
                        break
                    }
                }
                assertTrue("${spec.rowTitle} 应能捕获到推入半程进度（实测 $midProgress）", midProgress in 0.25f..0.80f)
                assertTrue(nav.pop())
                stepFrame()
                val firstReverseFrameP = if (interruptEntry in nav.entries) interruptEntry.progress.value else 0f
                assertTrue(
                    "${spec.rowTitle} 中途反向打断首帧应从当前进度 $midProgress 连续衔接（实测 $firstReverseFrameP），不得瞬跳 1f",
                    abs(firstReverseFrameP - midProgress) < 0.16f && firstReverseFrameP < 0.96f,
                )
                repeat(60) { stepFrame() }
                assertEquals(listOf("root"), nav.backStack)

                return FilmstripRow(
                    title = spec.rowTitle,
                    subtitle = spec.rowSubtitle,
                    frames = Trans18FilmstripWriter.pickFiveFrames(captured, listOf(0f, 0.25f, 0.50f, 0.75f, 1f)),
                )
            }

            val iosRows = iosSpecs.map(::verifyAndCaptureRow)
            Trans18FilmstripWriter.writeFilmstripSheetIfConfigured(
                fileName = "06-ios-presets-audit-frames.jpg",
                sheetTitle = "BRIEF20 iOS 页面切换动画预设不重叠排查五帧分镜（0% / 25% / 50% / 75% / 100%）",
                rows = iosRows,
                subdir = "artifacts/nav20",
            )

            val sharedAxisRows = materialSharedAxisSpecs.map(::verifyAndCaptureRow)
            Trans18FilmstripWriter.writeFilmstripSheetIfConfigured(
                fileName = "07-material-shared-axis-audit-frames.jpg",
                sheetTitle = "BRIEF20 Material 3 共享轴对称不重叠五帧分镜（Shared Axis X / Y / Z）",
                rows = sharedAxisRows,
                subdir = "artifacts/nav20",
            )

            val fadeAndContainerRows = materialFadeAndContainerSpecs.map(::verifyAndCaptureRow)
            Trans18FilmstripWriter.writeFilmstripSheetIfConfigured(
                fileName = "08-material-fade-container-audit-frames.jpg",
                sheetTitle = "BRIEF20 Material 3 淡入穿透、容器变换与淡入淡出不重叠五帧分镜",
                rows = fadeAndContainerRows,
                subdir = "artifacts/nav20",
            )
        } finally {
            dispatcher.removeInput(backInput)
            scene.close()
        }
    }

    @Test
    fun routeMappingPerPushOverrideAndThreeTimesSlowMotionWorkTogether() {
        lateinit var nav: MochiNavigator
        val scene = ImageComposeScene(width = 320, height = 240, density = Density(1f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    nav = rememberMochiNavigator("home")
                    MochiNavHost(
                        navigator = nav,
                        defaultTransition = MochiPageTransition.DesktopVertical,
                        pageTransition = { route ->
                            when {
                                route.startsWith("modal/") -> MochiPageTransition.IosModal
                                route.startsWith("axis-x/") -> MochiPageTransition.MaterialSharedAxisX
                                else -> MochiPageTransition.DesktopVertical
                            }
                        },
                    ) { route ->
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(if (route == "home") Color(0xFFF2F3F7) else Color(0xFFE8EEF8)),
                        )
                    }
                }
            }
        }

        try {
            var clock = 0L
            fun step() {
                Snapshot.sendApplyNotifications()
                clock += 16_000_000L
                scene.render(clock).close()
            }

            repeat(3) { step() }

            // 1. 默认按主机 defaultTransition
            nav.push("plain")
            Snapshot.sendApplyNotifications()
            assertEquals(MochiPageTransition.DesktopVertical, nav.effectiveTransition(nav.entries.last()))
            repeat(45) { step() }
            nav.pop()
            repeat(45) { step() }

            // 2. 按路由映射 pageTransition
            nav.push("modal/cert")
            Snapshot.sendApplyNotifications()
            assertEquals(MochiPageTransition.IosModal, nav.effectiveTransition(nav.entries.last()))
            repeat(45) { step() }

            // 3. 单次 push 显式传入的 transition 优先级高于路由映射
            nav.push("modal/override", MochiPageTransition.MaterialFadeThrough)
            Snapshot.sendApplyNotifications()
            assertEquals(MochiPageTransition.MaterialFadeThrough, nav.effectiveTransition(nav.entries.last()))
            repeat(45) { step() }
            nav.popTo(0)
            repeat(55) { step() }

            // 4. 验证 durationScale = 3f 慢放帧数约为 1f 的 3 倍
            fun measureSettleFrames(scale: Float): Int {
                nav.durationScale = scale
                nav.push("axis-x/step")
                Snapshot.sendApplyNotifications()
                var frames = 0
                while (frames < 220) {
                    step()
                    frames++
                    if (!nav.isTransitioning && nav.entries.last().progress.value >= 0.999f) break
                }
                nav.pop()
                repeat((50 * scale).toInt()) { step() }
                return frames
            }

            val normalFrames = measureSettleFrames(1f)
            val slowFrames = measureSettleFrames(3f)
            assertTrue(
                "3x 慢放收敛帧数 ($slowFrames) 应显著长于常速 ($normalFrames)，比例应在 2.4x..3.6x 之间",
                slowFrames.toFloat() / normalFrames.coerceAtLeast(1) in 2.4f..3.6f,
            )
        } finally {
            scene.close()
        }
    }

    private class PresetBackInput : NavigationEventInput() {
        fun start() = dispatchOnBackStarted(NavigationEvent())
        fun progress(p: Float) = dispatchOnBackProgressed(NavigationEvent(progress = p))
        fun cancel() = dispatchOnBackCancelled()
    }

    @Composable
    private fun PresetShowcaseStage(navigator: MochiNavigator, spec: PresetCaptureSpec) {
        val rootBg = Color(0xFFF2F3F7)
        val detailBg = Color(0xFFF7F9FC)
        val cardColor = MochiTheme.colorScheme.surfaceContainerLowest
        val cardShape = MochiRoundedRectangle(MochiListDefaults.SectionCorner)

        MochiNavHost(
            navigator = navigator,
            modifier = Modifier.fillMaxSize(),
        ) { route ->
            if (route == "root") {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(rootBg)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "工作区控制台",
                        style = MochiTheme.textStyles.titleSmall,
                        color = MochiTheme.colorScheme.onSurface,
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .mochiNavSource(
                                key = "preset-source-card",
                                cornerRadius = MochiListDefaults.SectionCorner,
                                color = cardColor,
                            )
                            .background(cardColor, cardShape)
                            .clickable {
                                val fromKey = if (spec.useSourceCard) "preset-source-card" else null
                                navigator.push("detail/${spec.preset.name}", spec.preset, from = fromKey)
                            }
                            .padding(14.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .background(spec.accent, CircleShape),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = spec.detailTitle,
                                    style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                    color = MochiTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${spec.detailMetricLabel}：${spec.detailMetricValue}",
                                    style = MochiTheme.textStyles.labelSmall,
                                    color = MochiTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    MochiListSection {
                        MochiListRow(
                            title = "渲染后端",
                            value = "Direct3D 11",
                        )
                        MochiListRow(
                            title = "帧步进同步",
                            value = "已开启",
                        )
                    }
                }
            } else {
                val entry = LocalMochiNavEntry.current
                SideEffect {
                    entry?.pageBackground = detailBg
                }
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(detailBg),
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(spec.accent)
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = spec.detailTitle,
                            style = MochiTheme.textStyles.subhead.copy(fontWeight = FontWeight.SemiBold),
                            color = Color.White,
                        )
                        Text(
                            text = spec.preset.name,
                            style = MochiTheme.textStyles.labelSmall,
                            color = Color.White.copy(alpha = 0.88f),
                        )
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        MochiListSection {
                            MochiListRow(
                                title = spec.detailMetricLabel,
                                value = spec.detailMetricValue,
                            )
                            MochiListRow(
                                title = "状态采样",
                                value = "正常",
                            )
                        }
                        MochiSurface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MochiRoundedRectangle(12.dp),
                            color = MochiDefaults.groupedContainer(),
                        ) {
                            Text(
                                text = "支持手势跟手返回与中途打断反向衔接",
                                modifier = Modifier.padding(12.dp),
                                style = MochiTheme.textStyles.labelSmall,
                                color = MochiTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
