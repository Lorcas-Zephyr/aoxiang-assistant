// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.MochiTabBar
import ui.feice.mochi.basic.MochiTabItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.content.MochiMorphIcon
import ui.feice.mochi.navigation.MochiNavigationRail
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiScrollEdge
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.MochiTopBarStyle
import ui.feice.mochi.theme.dynamicMochiColorScheme
import ui.feice.mochi.theme.lightColorScheme

class MochiDesktopTopBarTest {
    private val settingsVector: ImageVector = ImageVector.Builder(
        name = "TestSliders",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(4f, 7f)
            lineTo(20f, 7f)
            moveTo(4f, 17f)
            lineTo(20f, 17f)
        }
    }.build()

    private val tasksVector: ImageVector = ImageVector.Builder(
        name = "TestTasks",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        path(stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round) {
            moveTo(5f, 12f)
            lineTo(10f, 17f)
            lineTo(19f, 7f)
        }
    }.build()

    @OptIn(ExperimentalComposeUiApi::class, InternalComposeUiApi::class)
    @Test
    fun topBarSpansAcrossRailWithoutSeamTransitionsBackAndBreadcrumbsAndRegistersHitRegions() {
        val stack = mutableStateListOf("版本库")
        var selectedDest by mutableIntStateOf(0)
        val hitRegions = MochiWindowHitRegions()
        val canvas = Color(0xFFF2F3F7)
        val railItems = persistentListOf(
            MochiTabItem("主页") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
            MochiTabItem("资源") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
            MochiTabItem("终端") { tint -> Box(Modifier.size(18.dp).background(tint, CircleShape)) },
        )
        val topDestinations = persistentListOf(
            MochiDesktopTopBarDestination("任务队列", tasksVector, showLabel = true, badgeCount = 2),
            MochiDesktopTopBarDestination("全局偏好", settingsVector, showLabel = true),
        )

        val scene = ImageComposeScene(width = 880, height = 500, density = Density(1f)) {
            MochiTheme(
                colors = lightColorScheme(),
                materials = MochiMaterials(scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.Frosted)),
                systemBarAppearance = false,
            ) {
                MochiDesktopTopBarScaffold(
                    background = canvas,
                    topBar = {
                        MochiDesktopTopBar(
                            breadcrumbs = stack.toImmutableList(),
                            onMinimize = {},
                            onToggleMaximize = {},
                            onClose = {},
                            canNavigateBack = stack.size > 1,
                            onNavigateBack = { if (stack.size > 1) stack.removeAt(stack.lastIndex) },
                            canNavigateHome = stack.size > 2,
                            onNavigateHome = { while (stack.size > 1) stack.removeAt(stack.lastIndex) },
                            onBreadcrumbClick = { idx -> while (stack.lastIndex > idx) stack.removeAt(stack.lastIndex) },
                            destinations = topDestinations,
                            selectedDestinationIndex = selectedDest,
                            onSelectDestination = { selectedDest = it },
                            background = canvas,
                            hitRegions = hitRegions,
                        )
                    },
                    navigationRail = {
                        MochiNavigationRail(
                            items = railItems,
                            selectedIndex = 0,
                            onSelect = {},
                        )
                    },
                ) {
                    Box(Modifier.fillMaxSize().background(canvas))
                }
            }
        }

        fun findDesc(desc: String): SemanticsNode? {
            for (owner in scene.semanticsOwners) {
                val queue = ArrayDeque<SemanticsNode>()
                queue.add(owner.unmergedRootSemanticsNode)
                while (queue.isNotEmpty()) {
                    val n = queue.removeFirst()
                    if (n.config.getOrNull(SemanticsProperties.ContentDescription)?.contains(desc) == true) {
                        if (n.boundsInWindow.width > 4f && n.boundsInWindow.height > 4f) return n
                    }
                    queue.addAll(n.children)
                }
            }
            return null
        }

        try {
            var clock = 0L
            fun advance(frames: Int = 8) {
                repeat(frames) {
                    clock += 16_000_000L
                    scene.render(clock).close()
                }
            }

            advance(10)
            // 1. 根层级无返回键与回首页键
            assertNull(findDesc("返回"))
            assertNull(findDesc("回到首页"))

            // 2. 顶栏磨砂材质与下沿 1px 细线完整横跨 88px 侧栏与正文无接缝
            val pixels = scene.render(clock).use { it.toComposeImageBitmap().toPixelMap() }
            val railTopFill = pixels[44, 22]
            val bodyTopFill = pixels[280, 22]
            assertTrue(
                "顶栏在侧栏上方与正文上方材质填充应完全一致无接缝: rail=$railTopFill body=$bodyTopFill",
                abs(railTopFill.red - bodyTopFill.red) < 0.01f &&
                    abs(railTopFill.green - bodyTopFill.green) < 0.01f &&
                    abs(railTopFill.blue - bodyTopFill.blue) < 0.01f,
            )
            val railHairline = pixels[44, 45]
            val bodyHairline = pixels[280, 45]
            assertTrue(
                "顶栏底边 1px 细线应横跨侧栏与正文: rail=$railHairline body=$bodyHairline",
                abs(railHairline.red - bodyHairline.red) < 0.01f &&
                    railHairline.red < railTopFill.red - 0.015f,
            )

            // 3. 验证 HTCAPTION 命中区：中部空白处为拖拽区，右侧快捷项与红绿灯均排除在拖拽区之外
            assertTrue("中部空白顶栏区应为可拖拽 HTCAPTION 区", hitRegions.isCaptionArea(360f, 22f))
            val taskDestCenter = checkNotNull(findDesc("任务队列")).boundsInWindow.center
            assertTrue("右侧顶栏快捷入口必须排除在 HTCAPTION 拖拽区之外", !hitRegions.isCaptionArea(taskDestCenter.x, taskDestCenter.y))

            // 4. 进入二级与三级子页：返回按钮与回首页按钮平滑浮现，点击返回退回上一级，点击回首页退回根页
            stack.add("实例配置")
            advance(16)
            assertNotNull("二级页面应浮现返回按钮", findDesc("返回"))
            assertNull("二级页面尚未显示三级回首页按钮", findDesc("回到首页"))

            stack.add("图形与着色器")
            advance(16)
            val backBtn = checkNotNull(findDesc("返回"))
            val homeBtn = checkNotNull(findDesc("回到首页"))
            assertTrue(
                "左侧返回按钮必须排除在 HTCAPTION 拖拽区之外",
                !hitRegions.isCaptionArea(backBtn.boundsInWindow.center.x, backBtn.boundsInWindow.center.y),
            )

            // 点击单步返回：从三级退回二级
            val bc = backBtn.boundsInWindow.center
            scene.sendPointerEvent(PointerEventType.Press, bc, timeMillis = 600L, type = PointerType.Mouse, button = PointerButton.Primary)
            scene.sendPointerEvent(
                PointerEventType.Release,
                bc,
                timeMillis = 616L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            advance(16)
            assertEquals(listOf("版本库", "实例配置"), stack.toList())

            // 再次进入三级并点击回到首页：一步退回根页
            stack.add("高级参数")
            advance(16)
            val hc = checkNotNull(findDesc("回到首页")).boundsInWindow.center
            scene.sendPointerEvent(PointerEventType.Press, hc, timeMillis = 900L, type = PointerType.Mouse, button = PointerButton.Primary)
            scene.sendPointerEvent(
                PointerEventType.Release,
                hc,
                timeMillis = 916L,
                type = PointerType.Mouse,
                button = PointerButton.Primary,
            )
            advance(16)
            assertEquals(listOf("版本库"), stack.toList())
        } finally {
            scene.close()
        }
    }

    @Test
    fun rendersDesktopTopBarStatesWhenArtifactDirExists() {
        val railItems = persistentListOf(
            MochiTabItem("工作台") { tint -> MochiMorphIcon(MochiDesktopTopBarDefaults.HomeIcon, tint = tint, size = 20.dp) },
            MochiTabItem("扩展库") { tint -> MochiMorphIcon(tasksVector, tint = tint, size = 20.dp) },
            MochiTabItem("日志") { tint -> MochiMorphIcon(settingsVector, tint = tint, size = 20.dp) },
        )
        val topDestinations = persistentListOf(
            MochiDesktopTopBarDestination("任务", tasksVector, showLabel = true, badgeCount = 3),
            MochiDesktopTopBarDestination("全局设置", settingsVector, showLabel = true),
        )
        Win16ArtifactWriter.renderJpegIfConfigured(
            fileName = "02-desktop-top-bar.jpg",
            widthPx = 1520,
            heightPx = 980,
            density = 2f,
        ) {
            MochiTheme(
                colors = dynamicMochiColorScheme(false),
                materials = MochiMaterials(scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.Frosted)),
                systemBarAppearance = false,
            ) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFFE7ECEA))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // 状态 A：根层级（无返回键，通栏横跨新常驻侧栏与正文）
                    MochiSurface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = MochiRoundedRectangle(18.dp),
                        color = MochiDefaults.groupedBackground(),
                    ) {
                        MochiDesktopTopBarScaffold(
                            topBar = {
                                MochiDesktopTopBar(
                                    breadcrumbs = persistentListOf("工作台"),
                                    subtitle = "根层级页面",
                                    onMinimize = {},
                                    onToggleMaximize = {},
                                    onClose = {},
                                    destinations = topDestinations,
                                    selectedDestinationIndex = 0,
                                    onSelectDestination = {},
                                )
                            },
                            navigationRail = {
                                MochiNavigationRail(
                                    items = railItems,
                                    selectedIndex = 0,
                                    onSelect = {},
                                    modifier = Modifier.fillMaxHeight(),
                                )
                            },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(16.dp)
                                    .background(MochiDefaults.groupedContainer(), MochiRoundedRectangle(16.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("根层级：顶栏材质与底边细线横跨常驻侧栏与内容区")
                            }
                        }
                    }

                    // 状态 B：三级深入（返回键 + 回首页键浮现，可点击层级面包屑 + 右侧同源选中块 + 红绿灯）
                    MochiSurface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = MochiRoundedRectangle(18.dp),
                        color = MochiDefaults.groupedBackground(),
                    ) {
                        MochiDesktopTopBarScaffold(
                            topBar = {
                                MochiDesktopTopBar(
                                    breadcrumbs = persistentListOf("扩展库", "环境与运行时", "图形渲染参数"),
                                    onMinimize = {},
                                    onToggleMaximize = {},
                                    onClose = {},
                                    canNavigateBack = true,
                                    onNavigateBack = {},
                                    canNavigateHome = true,
                                    onNavigateHome = {},
                                    onBreadcrumbClick = {},
                                    destinations = topDestinations,
                                    selectedDestinationIndex = 1,
                                    onSelectDestination = {},
                                    actions = {
                                        MochiDesktopTopBarIconButton(
                                            icon = settingsVector,
                                            contentDescription = "更多选项",
                                            onClick = {},
                                            showBadgeDot = true,
                                        )
                                    },
                                )
                            },
                            navigationRail = {
                                MochiNavigationRail(
                                    items = railItems,
                                    selectedIndex = 1,
                                    onSelect = {},
                                    modifier = Modifier.fillMaxHeight(),
                                )
                            },
                        ) {
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .padding(16.dp)
                                    .background(MochiDefaults.groupedContainer(), MochiRoundedRectangle(16.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("三级子页：左侧显示单步返回与回根页按钮，支持点击祖先面包屑回跳")
                            }
                        }
                    }
                }
            }
        }
    }

    @androidx.compose.runtime.Composable
    private fun UnifiedSelectionComparisonStage(
        dark: Boolean,
        navItems: kotlinx.collections.immutable.ImmutableList<MochiTabItem>,
        topDestinations: kotlinx.collections.immutable.ImmutableList<MochiDesktopTopBarDestination>,
        onExpectedColor: (Color) -> Unit = {},
    ) {
        val scheme = dynamicMochiColorScheme(dark)
        onExpectedColor(scheme.secondaryContainer)
        MochiTheme(
            colors = scheme,
            materials = MochiMaterials(scrollEdge = MochiScrollEdge(style = MochiTopBarStyle.SolidFade)),
            systemBarAppearance = false,
        ) {
            MochiDesktopTopBarScaffold(
                topBar = {
                    MochiDesktopTopBar(
                        breadcrumbs = persistentListOf("工作台", "环境与运行时"),
                        onMinimize = {},
                        onToggleMaximize = {},
                        onClose = {},
                        canNavigateBack = true,
                        onNavigateBack = {},
                        destinations = topDestinations,
                        selectedDestinationIndex = 0,
                        onSelectDestination = {},
                    )
                },
                navigationRail = {
                    MochiNavigationRail(
                        items = navItems,
                        selectedIndex = 0,
                        onSelect = {},
                        modifier = Modifier.fillMaxHeight(),
                    )
                },
            ) {
                Box(Modifier.fillMaxSize().padding(16.dp)) {
                    Column(
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .background(MochiDefaults.groupedContainer(), MochiRoundedRectangle(18.dp))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (dark) "深色外观选中块同源对照" else "浅色外观选中块同源对照",
                            style = MochiTheme.textStyles.titleSmall,
                            color = MochiTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "顶栏快捷项、左侧常驻侧栏与底部标签栏共用 secondaryContainer 选中底块与 onSecondaryContainer 前景。",
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MochiTabBar(
                        selectedIndex = 0,
                        onSelect = {},
                        items = navItems,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }

    @OptIn(InternalComposeUiApi::class)
    @Test
    fun topBarSelectedIndicatorMatchesTabBarAndNavigationRailInLightAndDark() {
        val navItems = persistentListOf(
            MochiTabItem("工作台") { tint -> MochiMorphIcon(MochiDesktopTopBarDefaults.HomeIcon, tint = tint, size = 20.dp) },
            MochiTabItem("扩展库") { tint -> MochiMorphIcon(tasksVector, tint = tint, size = 20.dp) },
            MochiTabItem("日志") { tint -> MochiMorphIcon(settingsVector, tint = tint, size = 20.dp) },
        )
        val topDestinations = persistentListOf(
            MochiDesktopTopBarDestination("任务", tasksVector, showLabel = true, badgeCount = 2),
            MochiDesktopTopBarDestination("全局设置", settingsVector, showLabel = true),
        )

        // 像素级校验浅色与深色模式下顶栏选中块色值等于 secondaryContainer（无描边、无白色硬编码底块）
        for (dark in listOf(false, true)) {
            var expected = Color.Unspecified
            val scene = ImageComposeScene(width = 780, height = 520, density = Density(1f)) {
                UnifiedSelectionComparisonStage(
                    dark = dark,
                    navItems = navItems,
                    topDestinations = topDestinations,
                    onExpectedColor = { expected = it },
                )
            }
            try {
                repeat(12) { idx ->
                    scene.render((idx + 1) * 16_000_000L).close()
                }
                var pillNode: SemanticsNode? = null
                for (owner in scene.semanticsOwners) {
                    val queue = ArrayDeque<SemanticsNode>()
                    queue.add(owner.unmergedRootSemanticsNode)
                    while (queue.isNotEmpty()) {
                        val n = queue.removeFirst()
                        if (n.config.getOrNull(SemanticsProperties.ContentDescription)?.contains("任务") == true &&
                            n.config.getOrNull(SemanticsProperties.Selected) == true
                        ) {
                            pillNode = n
                            break
                        }
                        queue.addAll(n.children)
                    }
                }
                val bounds = checkNotNull(pillNode).boundsInWindow
                val pixels = scene.render(300_000_000L).use { it.toComposeImageBitmap().toPixelMap() }
                // 采样胶囊左上内侧背景像素（避开中间图标、文字与右侧角标）
                val sampleX = (bounds.left + 4f).toInt().coerceIn(0, pixels.width - 1)
                val sampleY = (bounds.top + 6f).toInt().coerceIn(0, pixels.height - 1)
                val actual = pixels[sampleX, sampleY]
                assertTrue(
                    "dark=$dark 顶栏选中块应使用 secondaryContainer ($expected)，实测 ($actual)",
                    abs(actual.red - expected.red) < 0.03f &&
                        abs(actual.green - expected.green) < 0.03f &&
                        abs(actual.blue - expected.blue) < 0.03f,
                )
            } finally {
                scene.close()
            }
        }

        Win16ArtifactWriter.renderSideBySideJpegIfConfigured(
            fileName = "06-topbar-selected-light-dark.jpg",
            paneWidthPx = 1040,
            paneHeightPx = 960,
            gapPx = 20,
            density = 2f,
            left = { UnifiedSelectionComparisonStage(dark = false, navItems = navItems, topDestinations = topDestinations) },
            right = { UnifiedSelectionComparisonStage(dark = true, navItems = navItems, topDestinations = topDestinations) },
        )
    }
}
