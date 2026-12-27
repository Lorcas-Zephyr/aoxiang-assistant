// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.menu

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.pointer.PointerButton
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.skia.Data
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Font
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.FontStyle
import org.jetbrains.skia.Image as SkiaImage
import org.jetbrains.skia.Paint as SkiaPaint
import org.jetbrains.skia.Rect as SkiaRect
import org.jetbrains.skia.Surface
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.basic.MochiButton
import ui.feice.mochi.basic.MochiButtonGroup
import ui.feice.mochi.basic.MochiButtonStyle
import ui.feice.mochi.basic.MochiConfirmationDialogBox
import ui.feice.mochi.basic.MochiContextMenu
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiDropdown
import ui.feice.mochi.basic.MochiDropdownDefaults
import ui.feice.mochi.basic.MochiItem
import ui.feice.mochi.basic.MochiOpenMode
import ui.feice.mochi.basic.MochiPageMenuHost
import ui.feice.mochi.basic.MochiReactionBar
import ui.feice.mochi.basic.MochiReactionItem
import ui.feice.mochi.basic.Text
import ui.feice.mochi.effect.glass.LocalMochiBackdrop
import ui.feice.mochi.effect.glass.mochiBackdropSource
import ui.feice.mochi.effect.glass.rememberMochiBackdrop
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiMaterials
import ui.feice.mochi.theme.MochiMaterialsScope
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.lightColorScheme
import ui.feice.mochi.theme.mochiGlassMaterials

/**
 * 菜单功能（二级菜单、富预览、滚动条、回应条、勾选/禁用/分割线）桌面端渲染核验：
 * 导出核验图到 artifacts/menu28/：
 * 1) 01-submenu.jpg（二级菜单 + 自定义面板，且验证高度弹簧无横滑）
 * 2) 02-rich-preview.jpg（MochiContextMenu 长按富预览 + 22.dp 背景毛玻璃）
 * 3) 03-scrollbar.jpg（长菜单 3.dp G2 胶囊滚动条 + 边缘渐隐遮罩）
 * 4) 04-reaction-bar.jpg（MochiReactionBar 表情回应条与上下文菜单弹簧同步）
 * 5) 05-checked-disabled-divider.jpg（MochiItem 勾选、禁用项、分组分割线）
 */
@OptIn(ExperimentalComposeUiApi::class)
class Menu28FeaturesAndInvariantDesktopTest {
    private val outDir = File("../artifacts/menu28").apply { mkdirs() }

    @Test
    fun submenuAndCustomPanelExpandWithoutHorizontalSlideAndExportScreenshot() {
        var dropdownOpen by mutableStateOf(true)
        var pickedTag by mutableStateOf("蓝色")
        val subItems = persistentListOf(
            MochiItem("最近编辑", checked = true),
            MochiItem("创建时间"),
            MochiItem("文件大小", divider = true),
        )
        val rootItems = persistentListOf(
            MochiItem("重命名"),
            MochiItem("排序方式", submenu = subItems),
            MochiItem("移到废纸篓", destructive = true, divider = true),
        )
        val contextItems = persistentListOf(
            MochiItem("置顶会话"),
            MochiItem(
                label = "标记颜色",
                panel = { close ->
                    val swatches = listOf(
                        "蓝色" to Color(0xFF2563EB),
                        "绿色" to Color(0xFF16A34A),
                        "琥珀" to Color(0xFFD97706),
                        "莓红" to Color(0xFFE11D48),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "选择会话标签色（当前：$pickedTag）",
                            style = MochiTheme.textStyles.footnote,
                            color = MochiTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            swatches.forEach { (name, col) ->
                                Box(
                                    Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(col)
                                        .border(
                                            width = if (pickedTag == name) 2.5.dp else 0.dp,
                                            color = if (pickedTag == name) Color.White else Color.Transparent,
                                            shape = CircleShape,
                                        )
                                        .clickable {
                                            pickedTag = name
                                            close()
                                        },
                                )
                            }
                        }
                    }
                },
            ),
            MochiItem("删除会话", destructive = true, divider = true),
        )

        val leftScene = ImageComposeScene(width = 360, height = 420, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color(0xFFEEF2F8)).padding(24.dp)) {
                        MochiDropdown(
                            expanded = dropdownOpen,
                            onExpandedChange = { dropdownOpen = it },
                            items = rootItems,
                            onItemClick = {},
                        ) {
                            Text("文件操作")
                        }
                    }
                }
            }
        }

        val rightScene = ImageComposeScene(width = 360, height = 420, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color(0xFFEEF2F8)).padding(24.dp)) {
                        MochiContextMenu(
                            items = contextItems,
                            blurBackdrop = false,
                            cornerRadius = 18.dp,
                            shape = MochiRoundedRectangle(18.dp),
                            modifier = Modifier.testTag("ctx-card"),
                        ) {
                            Row(
                                Modifier
                                    .width(210.dp)
                                    .background(Color.White, MochiRoundedRectangle(18.dp))
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(Modifier.size(14.dp).background(Color(0xFF2563EB), CircleShape))
                                Text("设计评审纪要")
                            }
                        }
                    }
                }
            }
        }

        try {
            var leftNs = 0L
            fun stepLeft(): SkiaImage {
                Snapshot.sendApplyNotifications()
                val img = leftScene.render(leftNs)
                leftNs += 16_000_000L
                return img
            }
            repeat(38) { stepLeft().close() }

            val sortNode = checkNotNull(leftScene.findNodeByText("排序方式"))
            leftScene.clickAt(sortNode.boundsInWindow.center, leftNs / 1_000_000L)
            repeat(5) { stepLeft().close() }
            val midPane = checkNotNull(leftScene.findNode { it.config.getOrNull(SemanticsProperties.PaneTitle) != null })
            val midBounds = midPane.boundsInWindow
            repeat(32) { stepLeft().close() }
            val settledPane = checkNotNull(leftScene.findNode { it.config.getOrNull(SemanticsProperties.PaneTitle) != null })
            val settledBounds = settledPane.boundsInWindow
            assertTrue(
                "二级菜单应沿高度方向弹簧展开：mid=${midBounds.height}, settled=${settledBounds.height}",
                settledBounds.height > midBounds.height + 20f,
            )
            assertTrue(
                "二级菜单不得包含横滑位移（中心横坐标保持不变）：midCenter=${midBounds.center.x}, settledCenter=${settledBounds.center.x}",
                abs(midBounds.center.x - settledBounds.center.x) <= 1.5f,
            )
            assertNotNull("二级菜单子项应已呈现", leftScene.findNodeByText("最近编辑"))

            var rightNs = 0L
            fun stepRight(): SkiaImage {
                Snapshot.sendApplyNotifications()
                val img = rightScene.render(rightNs)
                rightNs += 16_000_000L
                return img
            }
            repeat(4) { stepRight().close() }
            val ctxCard = checkNotNull(rightScene.findNodeByTag("ctx-card"))
            val longClick = ctxCard.config.getOrNull(SemanticsActions.OnLongClick)?.action
            assertNotNull("MochiContextMenu 应暴露长按无障碍动作", longClick)
            longClick!!.invoke()
            repeat(36) { stepRight().close() }
            val colorRow = checkNotNull(rightScene.findNodeByText("标记颜色"))
            rightScene.clickAt(colorRow.boundsInWindow.center, rightNs / 1_000_000L)
            repeat(36) { stepRight().close() }
            assertNotNull("自定义面板内容应已展开", rightScene.findNodeByText("选择会话标签色（当前：蓝色）"))

            val leftImg = stepLeft()
            val rightImg = stepRight()
            try {
                writeSideBySideSheet(
                    file = File(outDir, "01-submenu.jpg"),
                    title = "二级菜单（高度弹簧无横滑）与自定义二级面板核验",
                    panels = listOf(
                        "二级菜单（首行父项 + 旋转箭头 + 勾选）" to leftImg,
                        "自定义二级面板（MochiContextMenu panel）" to rightImg,
                    ),
                )
            } finally {
                leftImg.close()
                rightImg.close()
            }
        } finally {
            leftScene.close()
            rightScene.close()
        }
    }

    @Test
    fun contextMenuRichPreviewAndFrostedBackdropExportScreenshot() {
        val scene = ImageComposeScene(width = 560, height = 560, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(),
                    systemBarAppearance = false,
                ) {
                    val backdrop = rememberMochiBackdrop(Color(0xFFEEF2F8))
                    CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .mochiBackdropSource(backdrop)
                                .background(Color(0xFFEEF2F8))
                                .padding(20.dp),
                        ) {
                            ColorfulPageCards()
                            Box(Modifier.align(Alignment.CenterStart).padding(top = 24.dp)) {
                                MochiContextMenu(
                                    items = persistentListOf(
                                        MochiItem("在新标签页打开"),
                                        MochiItem("拷贝链接"),
                                        MochiItem("移除书签", destructive = true, divider = true),
                                    ),
                                    blurBackdrop = true,
                                    cornerRadius = 16.dp,
                                    previewCornerRadius = 24.dp,
                                    shape = MochiRoundedRectangle(16.dp),
                                    onPreviewClick = {},
                                    modifier = Modifier.testTag("bookmark-link"),
                                    preview = {
                                        Column(
                                            Modifier
                                                .size(280.dp, 196.dp)
                                                .testTag("rich-card")
                                                .background(Color.White)
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            Box(
                                                Modifier
                                                    .fillMaxWidth()
                                                    .height(92.dp)
                                                    .clip(MochiRoundedRectangle(14.dp))
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(Color(0xFF3B82F6), Color(0xFF8B5CF6)),
                                                        ),
                                                    )
                                                    .padding(12.dp),
                                                contentAlignment = Alignment.BottomStart,
                                            ) {
                                                Text("Mochi Compose 0.5", color = Color.White, style = MochiTheme.textStyles.titleMedium)
                                            }
                                            Text("跨平台连续曲率与液态玻璃组件库", style = MochiTheme.textStyles.bodyMedium)
                                            Text(
                                                "github.com/feice11/mochi",
                                                style = MochiTheme.textStyles.footnote,
                                                color = Color(0xFF64748B),
                                            )
                                        }
                                    },
                                ) {
                                    Row(
                                        Modifier
                                            .background(Color.White, MochiRoundedRectangle(16.dp))
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Box(Modifier.size(12.dp).background(Color(0xFF3B82F6), CircleShape))
                                        Text("长按预览书签链接")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        try {
            var nowNs = 0L
            fun step(): SkiaImage {
                Snapshot.sendApplyNotifications()
                val img = scene.render(nowNs)
                nowNs += 16_000_000L
                return img
            }
            repeat(4) { step().close() }
            val beforeImg = step()
            val beforeMap = beforeImg.toComposeImageBitmap().toPixelMap()

            val linkNode = checkNotNull(scene.findNodeByTag("bookmark-link"))
            checkNotNull(linkNode.config.getOrNull(SemanticsActions.OnLongClick)?.action).invoke()
            repeat(40) { step().close() }

            val richBounds = checkNotNull(scene.findNodeByTag("rich-card")).boundsInWindow
            assertTrue("富预览卡片应完整展开（宽 > 380px, 高 > 260px）：$richBounds", richBounds.width > 380f && richBounds.height > 260f)
            assertNotNull("富预览下方操作菜单应可见", scene.findNodeByText("在新标签页打开"))

            val afterImg = step()
            try {
                val afterMap = afterImg.toComposeImageBitmap().toPixelMap()
                // 检查右侧背景色块胶囊列（x = 500 完全位于左侧富预览与菜单面板范围之外）：展开后经 22.dp 毛玻璃模糊，边缘对比度显著柔化
                val sharpContrastBefore = verticalStripeContrast(beforeMap, x = 500, yRange = 30..240)
                val blurredContrastAfter = verticalStripeContrast(afterMap, x = 500, yRange = 30..240)
                assertTrue(
                    "开启 blurBackdrop 后背景条带边缘对比度应被毛玻璃显著柔化：before=$sharpContrastBefore, after=$blurredContrastAfter",
                    blurredContrastAfter < sharpContrastBefore * 0.55f,
                )
                writeSideBySideSheet(
                    file = File(outDir, "02-rich-preview.jpg"),
                    title = "MochiContextMenu 长按富预览与 22.dp 实时背景毛玻璃核验",
                    panels = listOf(
                        "长按前（原位胶囊书签 + 清晰背景卡片）" to beforeImg,
                        "长按展开（22.dp 毛玻璃背景 + 富预览托盘 + 分离操作菜单）" to afterImg,
                    ),
                )
            } finally {
                beforeImg.close()
                afterImg.close()
            }
        } finally {
            scene.close()
        }
    }

    @Test
    fun menuScrollbarRendersG2CapsuleOnScrollAndFadesOutAfterIdle() {
        var expanded by mutableStateOf(true)
        val longItems = (1..14).map { idx ->
            MochiItem(
                label = "世界时区城市 #$idx",
                divider = idx == 5 || idx == 10,
            )
        }.toImmutableList()

        val scene = ImageComposeScene(width = 360, height = 440, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color(0xFFEEF2F8)).padding(24.dp)) {
                        MochiDropdown(
                            expanded = expanded,
                            onExpandedChange = { expanded = it },
                            items = longItems,
                            selectedIndex = 1,
                            onItemClick = {},
                        ) {
                            Text("选择时区")
                        }
                    }
                }
            }
        }

        try {
            var nowNs = 0L
            fun step(deltaMs: Long = 16L): SkiaImage {
                Snapshot.sendApplyNotifications()
                val img = scene.render(nowNs)
                nowNs += deltaMs * 1_000_000L
                return img
            }
            repeat(38) { step().close() }
            val pane = checkNotNull(scene.findNode { it.config.getOrNull(SemanticsProperties.PaneTitle) != null })
            val paneBounds = pane.boundsInWindow

            // 鼠标滚轮向下滚动 3 格，触发右侧内边距中央的 3.dp 胶囊滚动条亮起
            repeat(3) {
                scene.sendPointerEvent(
                    eventType = PointerEventType.Scroll,
                    position = paneBounds.center,
                    scrollDelta = Offset(0f, 1.2f),
                    timeMillis = nowNs / 1_000_000L,
                )
                step().close()
            }
            val activeImg = step()

            // 等待超过两次 700ms 截止续期 + 淡出时长，滚动条自动淡出消失
            repeat(120) { step().close() }
            val fadedImg = step()

            try {
                val activeMap = activeImg.toComposeImageBitmap().toPixelMap()
                val fadedMap = fadedImg.toComposeImageBitmap().toPixelMap()
                val barXRange = (paneBounds.right.roundToInt() - 12)..(paneBounds.right.roundToInt() - 2)
                val barYRange = (paneBounds.top.roundToInt() + 16)..(paneBounds.bottom.roundToInt() - 16)
                val barDiff = maxChannelDiff(activeMap, fadedMap, barXRange, barYRange)
                assertTrue("滚动期间右侧内边距应绘制可见胶囊滚动条并在静止后淡出：barDiff=$barDiff", barDiff >= 25)

                writeSideBySideSheet(
                    file = File(outDir, "03-scrollbar.jpg"),
                    title = "长菜单 3.dp 连续曲率胶囊滚动条与上下渐隐遮罩核验",
                    panels = listOf(
                        "滚动中（右侧胶囊滚动条亮起 + 上下 20.dp 渐隐遮罩）" to activeImg,
                        "静止 1s 后（滚动条自动平滑淡出）" to fadedImg,
                    ),
                )
            } finally {
                activeImg.close()
                fadedImg.close()
            }
        } finally {
            scene.close()
        }
    }

    @Test
    fun reactionBarSynchronizesWithContextMenuAndExportsScreenshot() {
        var selectedReaction by mutableIntStateOf(0)
        val reactions = persistentListOf(
            MochiReactionItem("heart", "爱心", Color(0xFFFF2D55)) { sel ->
                Box(Modifier.size(16.dp).background(if (sel) Color(0xFFFF2D55) else Color(0xFF475569), CircleShape))
            },
            MochiReactionItem("up", "赞同", Color(0xFF2563EB)) { sel ->
                Box(Modifier.size(16.dp).background(if (sel) Color(0xFF2563EB) else Color(0xFF475569), MochiRoundedRectangle(5.dp)))
            },
            MochiReactionItem("star", "收藏", Color(0xFFF59E0B)) { sel ->
                Box(Modifier.size(16.dp).background(if (sel) Color(0xFFF59E0B) else Color(0xFF475569), MochiRoundedRectangle(4.dp)))
            },
            MochiReactionItem("check", "收到", Color(0xFF16A34A)) { sel ->
                Box(Modifier.size(16.dp).background(if (sel) Color(0xFF16A34A) else Color(0xFF475569), CircleShape))
            },
        )

        val scene = ImageComposeScene(width = 440, height = 480, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides false) {
                MochiTheme(
                    colors = lightColorScheme(),
                    materials = mochiGlassMaterials(),
                    systemBarAppearance = false,
                ) {
                    val backdrop = rememberMochiBackdrop(Color(0xFFEEF2F8))
                    CompositionLocalProvider(LocalMochiBackdrop provides backdrop) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .mochiBackdropSource(backdrop)
                                .background(Color(0xFFEEF2F8))
                                .padding(24.dp),
                        ) {
                            ColorfulPageCards()
                            Box(Modifier.align(Alignment.CenterStart).padding(top = 12.dp)) {
                                MochiContextMenu(
                                    items = persistentListOf(
                                        MochiItem("回复消息"),
                                        MochiItem("拷贝文本"),
                                        MochiItem("转发"),
                                        MochiItem("删除消息", destructive = true, divider = true),
                                    ),
                                    cornerRadius = 20.dp,
                                    shape = MochiRoundedRectangle(20.dp),
                                    modifier = Modifier.testTag("chat-bubble"),
                                    accessory = { close ->
                                        MochiReactionBar(
                                            items = reactions,
                                            selectedIndex = selectedReaction,
                                            onSelect = { idx ->
                                                selectedReaction = idx
                                                close()
                                            },
                                            onMoreClick = {},
                                        )
                                    },
                                ) {
                                    Column(
                                        Modifier
                                            .width(236.dp)
                                            .background(Color(0xFF2563EB), MochiRoundedRectangle(20.dp))
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text("今晚发 0.5.5 之前把菜单功能都核验一遍", color = Color.White)
                                        Text("10:24", color = Color.White.copy(alpha = 0.72f), style = MochiTheme.textStyles.footnote)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        try {
            var nowNs = 0L
            fun step(): SkiaImage {
                Snapshot.sendApplyNotifications()
                val img = scene.render(nowNs)
                nowNs += 16_000_000L
                return img
            }
            repeat(4) { step().close() }
            val bubble = checkNotNull(scene.findNodeByTag("chat-bubble"))
            checkNotNull(bubble.config.getOrNull(SemanticsActions.OnLongClick)?.action).invoke()

            // 捕获展开初段（约 96ms，表情胶囊正随菜单弹簧错峰弹出）与完全展开稳态两帧
            repeat(6) { step().close() }
            val midImg = step()
            repeat(34) { step().close() }
            val settledImg = step()

            try {
                val heartNode = checkNotNull(scene.findNodeByContentDescription("爱心"))
                val replyNode = checkNotNull(scene.findNodeByText("回复消息"))
                assertTrue(
                    "表情回应条应位于抬起气泡上方、操作菜单上方：heartBottom=${heartNode.boundsInWindow.bottom}, replyTop=${replyNode.boundsInWindow.top}",
                    heartNode.boundsInWindow.bottom < replyNode.boundsInWindow.top - 60f,
                )
                assertEquals(true, heartNode.config.getOrNull(SemanticsProperties.Selected))

                writeSideBySideSheet(
                    file = File(outDir, "04-reaction-bar.jpg"),
                    title = "MochiReactionBar 表情回应条与上下文菜单弹簧时钟同步核验",
                    panels = listOf(
                        "展开途中 96ms（随 LocalContextMenuMorphClock 错峰生长）" to midImg,
                        "展开稳态（液态玻璃胶囊 + 选中态染色 + 更多按钮）" to settledImg,
                    ),
                )
            } finally {
                midImg.close()
                settledImg.close()
            }
        } finally {
            scene.close()
        }
    }

    @Test
    fun checkedDisabledAndDividerItemsRenderAndBehaveCorrectly() {
        var leftOpen by mutableStateOf(true)
        var rightOpen by mutableStateOf(true)
        var disabledTriggered = false

        val checkItems = persistentListOf(
            MochiItem("显示行号", checked = true),
            MochiItem("自动折行", checked = true),
            MochiItem("显示空白字符", checked = false),
            MochiItem("只读锁定（禁用）", divider = true).also { it.itemEnabled = false },
            MochiItem("重置视图配置", destructive = true, divider = true),
        )
        val confirmActions = persistentListOf(
            MochiDialogAction("归档当前工作区", enabled = true) {},
            MochiDialogAction("彻底删除远端分支（无权限）", role = MochiDialogActionRole.Destructive, enabled = false) {
                disabledTriggered = true
            },
            MochiDialogAction("取消", role = MochiDialogActionRole.Cancel) {},
        )

        val leftScene = ImageComposeScene(width = 360, height = 540, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color(0xFFEEF2F8)).padding(24.dp)) {
                        MochiDropdown(
                            expanded = leftOpen,
                            onExpandedChange = { leftOpen = it },
                            items = checkItems,
                            onItemClick = {},
                        ) {
                            Text("编辑器显示项")
                        }
                    }
                }
            }
        }

        val rightScene = ImageComposeScene(width = 380, height = 540, density = Density(1.5f)) {
            CompositionLocalProvider(LocalMochiReduceMotion provides true) {
                MochiTheme(colors = lightColorScheme(), systemBarAppearance = false) {
                    Box(Modifier.fillMaxSize().background(Color(0xFFEEF2F8)).padding(24.dp), contentAlignment = Alignment.TopCenter) {
                        MochiConfirmationDialogBox(
                            expanded = rightOpen,
                            onExpandedChange = { rightOpen = it },
                            actions = confirmActions,
                            title = "仓库高危操作",
                            message = "无权限的操作项保持禁用且点击不收起菜单",
                        ) {
                            Text("仓库操作确认")
                        }
                    }
                }
            }
        }

        try {
            fun pump(s: ImageComposeScene, t: Long): SkiaImage {
                Snapshot.sendApplyNotifications()
                return s.render(t)
            }
            repeat(3) {
                pump(leftScene, it * 16_000_000L).close()
                pump(rightScene, it * 16_000_000L).close()
            }

            val row2 = checkNotNull(leftScene.findNodeByText("显示空白字符"))
            val row3Disabled = checkNotNull(leftScene.findNodeByText("只读锁定（禁用）"))
            assertNotNull("禁用项应携带 Disabled 语义属性", row3Disabled.config.getOrNull(SemanticsProperties.Disabled))
            val dividerGapPx = row3Disabled.boundsInWindow.top - row2.boundsInWindow.bottom
            assertEquals("divider = true 应留出精确 8.dp (12px @ 1.5x) 分组分割线间距", 12f, dividerGapPx, 1f)

            val disabledConfirmNode = checkNotNull(rightScene.findNodeByText("彻底删除远端分支（无权限）"))
            assertNotNull("MochiConfirmationDialogBox 禁用操作应标记 Disabled", disabledConfirmNode.config.getOrNull(SemanticsProperties.Disabled))
            rightScene.clickAt(disabledConfirmNode.boundsInWindow.center, 80L)
            pump(rightScene, 96_000_000L).close()
            assertTrue("点击禁用项不得触发回调也不得关闭菜单", !disabledTriggered && rightOpen)

            val leftImg = pump(leftScene, 120_000_000L)
            val rightImg = pump(rightScene, 120_000_000L)
            try {
                writeSideBySideSheet(
                    file = File(outDir, "05-checked-disabled-divider.jpg"),
                    title = "MochiItem 勾选、禁用项与分组分割线核验",
                    panels = listOf(
                        "多选勾选 + 分组分割线 + 禁用菜单项" to leftImg,
                        "MochiConfirmationDialogBox 禁用危险项" to rightImg,
                    ),
                )
            } finally {
                leftImg.close()
                rightImg.close()
            }
        } finally {
            leftScene.close()
            rightScene.close()
        }
    }

    @Composable
    private fun ColorfulPageCards() {
        val colors = listOf(
            Color(0xFFDBEAFE) to Color(0xFF1D4ED8),
            Color(0xFFFCE7F3) to Color(0xFFBE185D),
            Color(0xFFDCFCE7) to Color(0xFF15803D),
            Color(0xFFFEF3C7) to Color(0xFFB45309),
            Color(0xFFEDE9FE) to Color(0xFF6D28D9),
            Color(0xFFE0F2FE) to Color(0xFF0369A1),
        )
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            colors.forEachIndexed { idx, (bg, accent) ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .background(bg, MochiRoundedRectangle(14.dp))
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(20.dp).background(accent, MochiRoundedRectangle(6.dp)))
                        Box(Modifier.size(width = (90 + idx * 14).dp, height = 10.dp).background(accent.copy(alpha = 0.35f), CircleShape))
                    }
                    Box(Modifier.size(width = 44.dp, height = 18.dp).background(accent.copy(alpha = 0.85f), CircleShape))
                }
            }
        }
    }

    private fun verticalStripeContrast(pm: PixelMap, x: Int, yRange: IntRange): Float {
        var maxStep = 0f
        for (y in yRange.first until yRange.last) {
            val a = pm[x, y]
            val b = pm[x, y + 1]
            val step = maxOf(abs(a.red - b.red), abs(a.green - b.green), abs(a.blue - b.blue))
            if (step > maxStep) maxStep = step
        }
        return maxStep
    }

    private fun ImageComposeScene.findNode(predicate: (SemanticsNode) -> Boolean): SemanticsNode? {
        for (merged in listOf(true, false)) {
            for (owner in semanticsOwners) {
                val queue = ArrayDeque<SemanticsNode>()
                queue.add(if (merged) owner.rootSemanticsNode else owner.unmergedRootSemanticsNode)
                while (queue.isNotEmpty()) {
                    val node = queue.removeFirst()
                    if (predicate(node)) return node
                    queue.addAll(node.children)
                }
            }
        }
        return null
    }

    private fun ImageComposeScene.findNodeByText(text: String): SemanticsNode? = findNode { node ->
        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == text } == true
    }

    private fun ImageComposeScene.findNodeByTag(tag: String): SemanticsNode? = findNode { node ->
        node.config.getOrNull(SemanticsProperties.TestTag) == tag
    }

    private fun ImageComposeScene.findNodeByContentDescription(desc: String): SemanticsNode? = findNode { node ->
        node.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it == desc } == true
    }

    private fun ImageComposeScene.clickAt(pos: Offset, timeMillis: Long) {
        sendPointerEvent(
            eventType = PointerEventType.Press,
            position = pos,
            timeMillis = timeMillis,
            buttons = PointerButtons(isPrimaryPressed = true),
            button = PointerButton.Primary,
        )
        sendPointerEvent(
            eventType = PointerEventType.Release,
            position = pos,
            timeMillis = timeMillis + 12L,
            buttons = PointerButtons(isPrimaryPressed = false),
            button = PointerButton.Primary,
        )
    }

    private fun maxChannelDiff(a: PixelMap, b: PixelMap, xs: IntRange, ys: IntRange): Int {
        var m = 0
        for (y in ys) {
            if (y < 0 || y >= a.height || y >= b.height) continue
            for (x in xs) {
                if (x < 0 || x >= a.width || x >= b.width) continue
                val ca = a[x, y]
                val cb = b[x, y]
                m = max(
                    m,
                    maxOf(
                        (abs(ca.red - cb.red) * 255f).toInt(),
                        (abs(ca.green - cb.green) * 255f).toInt(),
                        (abs(ca.blue - cb.blue) * 255f).toInt(),
                    ),
                )
            }
        }
        return m
    }

    private fun writeSideBySideSheet(file: File, title: String, panels: List<Pair<String, SkiaImage>>) {
        file.parentFile?.mkdirs()
        val pad = 20
        val gap = 16
        val headerH = 66
        val totalW = pad * 2 + panels.sumOf { it.second.width } + gap * (panels.size - 1)
        val maxH = panels.maxOf { it.second.height }
        val totalH = pad * 2 + headerH + maxH

        val typeface = FontMgr.default.matchFamilyStyle("Microsoft YaHei", FontStyle.BOLD)
            ?: FontMgr.default.matchFamilyStyle("SansSerif", FontStyle.BOLD)
            ?: FontMgr.default.legacyMakeTypeface("", FontStyle.BOLD)
        val titleFont = Font(typeface, 18f)
        val subFont = Font(typeface, 14f)

        val surface = Surface.makeRasterN32Premul(totalW, totalH)
        try {
            val c = surface.canvas
            c.clear(Color(0xFFE5E9F0).toArgb())
            SkiaPaint().use { p ->
                p.color = Color(0xFF1A1D24).toArgb()
                c.drawString(title, pad.toFloat(), (pad + 20).toFloat(), titleFont, p)
                var curX = pad
                val y = pad + headerH
                panels.forEach { (caption, img) ->
                    p.color = Color(0xFF475569).toArgb()
                    c.drawString(caption, curX.toFloat(), (pad + 50).toFloat(), subFont, p)
                    c.drawImage(img, curX.toFloat(), y.toFloat())
                    p.color = Color(0xFFC5CCD8).toArgb()
                    p.setStroke(true)
                    p.strokeWidth = 1f
                    c.drawRect(SkiaRect.makeXYWH(curX.toFloat(), y.toFloat(), img.width.toFloat(), img.height.toFloat()), p)
                    p.setStroke(false)
                    curX += img.width + gap
                }
            }
            surface.makeImageSnapshot().use { snap ->
                val encoded: Data = checkNotNull(snap.encodeToData(EncodedImageFormat.JPEG, 92))
                file.writeBytes(encoded.bytes)
            }
        } finally {
            titleFont.close()
            subFont.close()
            surface.close()
        }
    }
}
