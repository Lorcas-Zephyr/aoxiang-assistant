// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.MochiIconButton
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.effect.glass.GlassRole
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberGlassFill
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.darkColorScheme
import ui.feice.mochi.theme.dynamicMochiColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

class MochiWindowTooltipTest {
    @Test
    fun positionProviderHonorsAboveBelowAndWindowEdges() {
        val windowSize = IntSize(400, 300)
        val popupSize = IntSize(120, 32)
        // 顶栏靠右按钮：下方足够空间且横向不越出右边界
        val topRightProvider = FixedRectTooltipPositionProvider(
            target = IntRect(350, 8, 390, 38),
            gap = 6,
            margin = 8,
            placement = MochiWindowTooltipPlacement.Auto,
        )
        assertEquals(
            IntOffset(272, 44),
            topRightProvider.calculatePosition(IntRect.Zero, windowSize, LayoutDirection.Ltr, popupSize),
        )

        // 显式指定 Above：在上方空间充足时优先放上方
        val aboveProvider = FixedRectTooltipPositionProvider(
            target = IntRect(180, 120, 220, 160),
            gap = 6,
            margin = 8,
            placement = MochiWindowTooltipPlacement.Above,
        )
        assertEquals(
            IntOffset(140, 82),
            aboveProvider.calculatePosition(IntRect.Zero, windowSize, LayoutDirection.Ltr, popupSize),
        )

        // 底部按钮使用 Auto：下方不足时自动翻转到上方
        val bottomProvider = FixedRectTooltipPositionProvider(
            target = IntRect(180, 260, 220, 292),
            gap = 6,
            margin = 8,
            placement = MochiWindowTooltipPlacement.Auto,
        )
        assertEquals(
            IntOffset(140, 222),
            bottomProvider.calculatePosition(IntRect.Zero, windowSize, LayoutDirection.Ltr, popupSize),
        )
    }

    @OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
    @Test
    fun universalWindowTooltipWrapsIconButtonAndBarButtonShowsOnHoverAndDismissesOnClick() {
        var iconClicks = 0
        var barClicks = 0

        val scene = ImageComposeScene(width = 480, height = 280, density = Density(1f)) {
            MochiTheme(
                colors = dynamicMochiColorScheme(false),
                materials = mochiGlassMaterials(),
                systemBarAppearance = false,
            ) {
                MochiWindowScaffold(
                    title = "Tooltip Host",
                    onMinimize = {},
                    onToggleMaximize = {},
                    onClose = {},
                ) {
                    Row(
                        Modifier.fillMaxSize().padding(24.dp),
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MochiWindowTooltip(text = "刷新资源目录", delayMillis = 20L) {
                            MochiIconButton(onClick = { iconClicks++ }) {
                                Box(Modifier.size(16.dp).background(Color.Black, CircleShape))
                            }
                        }
                        MochiWindowTooltip(
                            text = "打开构建终端",
                            delayMillis = 20L,
                            placement = MochiWindowTooltipPlacement.Above,
                        ) {
                            MochiBarIconButton(onClick = { barClicks++ }) {
                                Box(Modifier.size(16.dp).background(Color.DarkGray, CircleShape))
                            }
                        }
                    }
                }
            }
        }

        fun findText(txt: String): SemanticsNode? {
            for (owner in scene.semanticsOwners) {
                val queue = ArrayDeque<SemanticsNode>()
                queue.add(owner.unmergedRootSemanticsNode)
                while (queue.isNotEmpty()) {
                    val n = queue.removeFirst()
                    if (n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == txt } == true) {
                        return n
                    }
                    queue.addAll(n.children)
                }
            }
            return null
        }

        try {
            var nowMs = 0L
            fun step(ms: Long = 16L) {
                nowMs += ms
                scene.render(nowMs * 1_000_000L).close()
            }

            step()
            assertNull(findText("刷新资源目录"))

            // 1. 悬停在 MochiIconButton 上，延迟到达后弹出玻璃主题气泡
            val firstTarget = Offset(46f, 158f)
            scene.sendPointerEvent(PointerEventType.Move, firstTarget, timeMillis = nowMs + 4L, type = PointerType.Mouse)
            step()
            Thread.sleep(45)
            repeat(4) { step() }
            assertNotNull("悬停满延迟后应显示 MochiIconButton 的悬浮提示气泡", findText("刷新资源目录"))

            // 2. 点击 MochiIconButton：点击正常触发且提示气泡立即收起
            scene.sendPointerEvent(
                PointerEventType.Press,
                firstTarget,
                timeMillis = nowMs + 4L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            scene.sendPointerEvent(
                PointerEventType.Release,
                firstTarget,
                timeMillis = nowMs + 12L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            repeat(4) { step() }
            assertEquals(1, iconClicks)
            assertNull("点击按钮后悬浮提示应立即收起", findText("刷新资源目录"))

            // 3. 热切换移入相邻 MochiBarIconButton：同样正常弹出并可点击
            val secondTarget = Offset(114f, 158f)
            scene.sendPointerEvent(PointerEventType.Move, secondTarget, timeMillis = nowMs + 4L, type = PointerType.Mouse)
            step()
            Thread.sleep(45)
            repeat(4) { step() }
            assertNotNull("相邻 MochiBarIconButton 应正常弹出悬浮提示", findText("打开构建终端"))

            scene.sendPointerEvent(
                PointerEventType.Press,
                secondTarget,
                timeMillis = nowMs + 4L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            scene.sendPointerEvent(
                PointerEventType.Release,
                secondTarget,
                timeMillis = nowMs + 12L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            repeat(4) { step() }
            assertEquals(1, barClicks)
            assertTrue(iconClicks == 1 && barClicks == 1)
        } finally {
            scene.close()
        }
    }

    @Test
    fun rendersWindowTooltipSolidAndGlassShowcaseWhenArtifactDirExists() {
        Win16ArtifactWriter.renderJpegIfConfigured(
            fileName = "03-window-tooltip.jpg",
            widthPx = 1440,
            heightPx = 860,
            density = 2f,
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xFFE7ECEA))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 1. 浅色实色主题悬浮提示（下方与上方定位）
                MochiTheme(colors = dynamicMochiColorScheme(false), systemBarAppearance = false) {
                    MochiSurface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = MochiRoundedRectangle(18.dp),
                        color = MochiDefaults.groupedBackground(),
                    ) {
                        Row(
                            Modifier.fillMaxSize().padding(horizontal = 32.dp),
                            horizontalArrangement = Arrangement.SpaceAround,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                MochiIconButton(onClick = {}) {
                                    MochiMorphIcon(
                                        icon = MochiDesktopTopBarDefaults.BackIcon,
                                        tint = MochiTheme.colorScheme.onSurface,
                                        size = 20.dp,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                MochiWindowTooltipBubbleSurface(text = "返回上一级 (Alt+←)")
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                MochiWindowTooltipBubbleSurface(text = "上方定位（触底自动上翻）")
                                Spacer(Modifier.height(6.dp))
                                MochiBarIconButton(onClick = {}) {
                                    MochiMorphIcon(
                                        icon = MochiDesktopTopBarDefaults.HomeIcon,
                                        tint = MochiTheme.colorScheme.onSurface,
                                        size = 20.dp,
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. 深色实色主题与液态玻璃主题悬浮提示气泡对比
                Row(
                    Modifier.fillMaxWidth().weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    MochiTheme(colors = darkColorScheme(), systemBarAppearance = false) {
                        MochiSurface(
                            modifier = Modifier.weight(1f).height(200.dp),
                            shape = MochiRoundedRectangle(18.dp),
                            color = MochiDefaults.groupedBackground(),
                        ) {
                            Column(
                                Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                MochiBarIconButton(onClick = {}) {
                                    MochiMorphIcon(
                                        icon = MochiDesktopTopBarDefaults.HomeIcon,
                                        tint = MochiTheme.colorScheme.onSurface,
                                        size = 20.dp,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                MochiWindowTooltipBubbleSurface(text = "深色实色气泡")
                            }
                        }
                    }

                    MochiTheme(
                        colors = dynamicMochiColorScheme(false),
                        materials = mochiGlassMaterials(),
                        systemBarAppearance = false,
                    ) {
                        val backdrop = rememberMochiBackdrop(Color(0xFFDCEBE5))
                        val fill = rememberGlassFill(GlassRole.Menu, backdrop.source)
                        Box(
                            Modifier
                                .weight(1f)
                                .height(200.dp),
                        ) {
                            Box(
                                Modifier
                                    .matchParentSize()
                                    .mochiBackdropSource(backdrop)
                                    .background(MochiTheme.colorScheme.secondaryContainer, MochiRoundedRectangle(18.dp)),
                            ) {
                                Box(
                                    Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(160.dp, 96.dp)
                                        .background(MochiTheme.colorScheme.tertiaryContainer, MochiRoundedRectangle(18.dp)),
                                )
                            }
                            Column(
                                Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                MochiBarIconButton(onClick = {}) {
                                    MochiMorphIcon(
                                        icon = MochiDesktopTopBarDefaults.HomeIcon,
                                        tint = MochiTheme.colorScheme.onSurface,
                                        size = 20.dp,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                MochiWindowTooltipBubbleSurface(
                                    text = "液态玻璃折射气泡",
                                    glassFill = fill,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun desktopMainWindowSourceTreeObeysShadowAndBorderWhitelists() {
        val desktopRoot = sequenceOf(
            java.nio.file.Path.of("src/desktopMain/kotlin/ui/feice/mochi/window"),
            java.nio.file.Path.of("mochi-compose/src/desktopMain/kotlin/ui/feice/mochi/window"),
        ).first { java.nio.file.Files.isDirectory(it) }

        val shadowAllowlist = setOf("MochiWindowTooltip.kt", "MochiWindowFrame.kt")
        val shadowDrawCall = Regex("""\b(drawMochiShadow|drawRoundRectShadow)\s*\(""")
        val modifierShadowCall = Regex("""\.\s*(shadow|dropShadow)\s*\(""")
        val borderCall = Regex("""\.\s*(mochiBorder|border)\s*\(""")

        val violations = mutableListOf<String>()
        java.nio.file.Files.walk(desktopRoot).use { stream ->
            val ktFiles = stream.iterator().asSequence().filter {
                java.nio.file.Files.isRegularFile(it) && it.fileName.toString().endsWith(".kt")
            }
            for (file in ktFiles) {
                val name = file.fileName.toString()
                java.nio.file.Files.readAllLines(file).forEachIndexed { idx, raw ->
                    val line = raw.trim()
                    if (line.startsWith("//") || line.startsWith("*")) return@forEachIndexed
                    val lineNo = idx + 1
                    if (shadowDrawCall.containsMatchIn(line) && name !in shadowAllowlist) {
                        violations += "$name:$lineNo unauthorized shadow draw call: $line"
                    }
                    if (modifierShadowCall.containsMatchIn(line)) {
                        violations += "$name:$lineNo forbidden Modifier.shadow/dropShadow: $line"
                    }
                    if (borderCall.containsMatchIn(line)) {
                        violations += "$name:$lineNo forbidden decorative border: $line"
                    }
                }
            }
        }
        assertTrue("desktopMain window shadow/border violations:\n" + violations.joinToString("\n"), violations.isEmpty())
    }
}
