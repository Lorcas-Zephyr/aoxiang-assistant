// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.window

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Test
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiSurface
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.LocalMochiControlPalette
import ui.feice.mochi.theme.MochiControlPalette
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.dynamicMochiColorScheme

internal object Win16ArtifactWriter {
    fun resolveOutDir(): File? {
        val cwd = File(System.getProperty("user.dir") ?: return null)
        val repoRoot = if (File(cwd, "settings.gradle.kts").isFile) cwd else cwd.parentFile ?: return null
        return File(repoRoot, "artifacts/win16").takeIf { it.isDirectory }
    }

    @OptIn(InternalComposeUiApi::class)
    private fun renderSceneImage(
        widthPx: Int,
        heightPx: Int,
        density: Float,
        frames: Int,
        content: @Composable () -> Unit,
    ): BufferedImage {
        val scene = ImageComposeScene(width = widthPx, height = heightPx, density = Density(density), content = content)
        try {
            var nowNs = 0L
            repeat(frames - 1) {
                nowNs += 16_000_000L
                scene.render(nowNs).close()
            }
            nowNs += 16_000_000L
            val pngBytes = scene.render(nowNs).use { img ->
                checkNotNull(img.encodeToData(EncodedImageFormat.PNG)).bytes
            }
            return ImageIO.read(ByteArrayInputStream(pngBytes))
        } finally {
            scene.close()
        }
    }

    private fun saveJpeg(outFile: File, rgb: BufferedImage) {
        val writer = ImageIO.getImageWritersByFormatName("jpg").next()
        ImageIO.createImageOutputStream(outFile).use { ios ->
            writer.output = ios
            val param = writer.defaultWriteParam.apply {
                compressionMode = ImageWriteParam.MODE_EXPLICIT
                compressionQuality = 0.91f
            }
            writer.write(null, IIOImage(rgb, null, null), param)
        }
        writer.dispose()
    }

    fun renderJpegIfConfigured(
        fileName: String,
        widthPx: Int = 1440,
        heightPx: Int = 960,
        density: Float = 2f,
        frames: Int = 28,
        content: @Composable () -> Unit,
    ) {
        val outDir = resolveOutDir() ?: return
        val src = renderSceneImage(widthPx, heightPx, density, frames, content)
        val rgb = BufferedImage(src.width, src.height, BufferedImage.TYPE_INT_RGB)
        val g = rgb.createGraphics()
        g.drawImage(src, 0, 0, java.awt.Color.WHITE, null)
        g.dispose()
        saveJpeg(File(outDir, fileName), rgb)
    }

    fun renderSideBySideJpegIfConfigured(
        fileName: String,
        paneWidthPx: Int = 780,
        paneHeightPx: Int = 960,
        gapPx: Int = 20,
        density: Float = 2f,
        frames: Int = 28,
        left: @Composable () -> Unit,
        right: @Composable () -> Unit,
    ) {
        val outDir = resolveOutDir() ?: return
        val leftImg = renderSceneImage(paneWidthPx, paneHeightPx, density, frames, left)
        val rightImg = renderSceneImage(paneWidthPx, paneHeightPx, density, frames, right)
        val totalW = paneWidthPx * 2 + gapPx
        val rgb = BufferedImage(totalW, paneHeightPx, BufferedImage.TYPE_INT_RGB)
        val g = rgb.createGraphics()
        g.color = java.awt.Color(28, 30, 35)
        g.fillRect(0, 0, totalW, paneHeightPx)
        g.drawImage(leftImg, 0, 0, null)
        g.drawImage(rightImg, paneWidthPx + gapPx, 0, null)
        g.dispose()
        saveJpeg(File(outDir, fileName), rgb)
    }
}

class MochiDesktopWindowShellVisualTest {
    @OptIn(ExperimentalComposeUiApi::class)
    @Test
    fun rendersWindowShellStatesWhenArtifactDirExists() {
        val stdPalette = MochiControlPalette(
            thumb = Color.White,
            sliderThumb = Color.White,
            inactiveTrack = Color(0xFFE5E5EA),
            switchTrack = Color(0xFF34C759),
            fill = Color(0x1F767680),
            tabSelected = Color(0xFF007AFF),
            listDivider = Color(0xFFE5E5EA),
            listChevron = Color(0xFFC7C7CC),
        )
        Win16ArtifactWriter.renderSideBySideJpegIfConfigured(
            fileName = "01-window-shell-lib.jpg",
            paneWidthPx = 760,
            paneHeightPx = 960,
            gapPx = 16,
            density = 2f,
            left = {
                MochiTheme(colors = dynamicMochiColorScheme(false), systemBarAppearance = false) {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0xFFE9ECEF))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        MochiSurface(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            shape = MochiRoundedRectangle(18.dp),
                            color = MochiDefaults.groupedBackground(),
                        ) {
                            MochiWindowScaffold(
                                title = "工作台",
                                onMinimize = {},
                                onToggleMaximize = {},
                                onClose = {},
                            ) {
                                BackHandler(enabled = true) {}
                                Column(
                                    Modifier.fillMaxSize().padding(20.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "莫奈派生红绿灯（关闭键在最右外侧）",
                                        style = MochiTheme.textStyles.titleSmall,
                                        color = MochiTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "保留系统窗口动画与贴边分屏，向上拖动不越出显示器工作区顶边。",
                                        style = MochiTheme.textStyles.subhead,
                                        color = MochiTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        CompositionLocalProvider(LocalMochiControlPalette provides stdPalette) {
                            MochiSurface(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                shape = MochiRoundedRectangle(18.dp),
                                color = MochiDefaults.groupedBackground(),
                            ) {
                                MochiWindowScaffold(
                                    title = "偏好设置",
                                    onMinimize = {},
                                    onToggleMaximize = {},
                                    onClose = {},
                                ) {
                                    BackHandler(enabled = true) {}
                                    Column(
                                        Modifier.fillMaxSize().padding(20.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = "标准红黄绿圆点（iOS 与 Nothing 外观）",
                                            style = MochiTheme.textStyles.titleSmall,
                                            color = MochiTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "自动绑定鼠标后退侧键与 Alt+← 返回。",
                                            style = MochiTheme.textStyles.subhead,
                                            color = MochiTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            right = {
                MochiTheme(colors = dynamicMochiColorScheme(false), systemBarAppearance = false) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color(0xFFE9ECEF))
                            .padding(16.dp),
                    ) {
                        MochiSurface(
                            modifier = Modifier.fillMaxSize(),
                            shape = MochiRoundedRectangle(18.dp),
                            color = MochiDefaults.groupedBackground(),
                        ) {
                            MochiWindowScaffold(
                                title = "网络连接",
                                onMinimize = {},
                                onToggleMaximize = {},
                                onClose = {},
                            ) {
                                Box(Modifier.fillMaxSize()) {
                                    MochiDialog(
                                        visible = true,
                                        onDismissRequest = {},
                                        title = "窗口级遮罩同步压暗",
                                        message = "弹出对话框或底部面板时，顶栏与正文同步压暗，右上角窗口控制按钮仍可悬停点亮并点击。",
                                        actions = persistentListOf(MochiDialogAction("确定", MochiDialogActionRole.Primary)),
                                    )
                                }
                            }
                        }
                    }
                }
            },
        )
    }
}
