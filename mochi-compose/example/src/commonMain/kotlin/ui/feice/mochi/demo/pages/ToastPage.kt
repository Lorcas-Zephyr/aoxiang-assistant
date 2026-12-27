// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.demo.pages

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch
import ui.feice.mochi.basic.MochiNotificationDefaults
import ui.feice.mochi.basic.MochiNotificationHost
import ui.feice.mochi.basic.MochiToastHost
import ui.feice.mochi.basic.rememberMochiNotificationState
import ui.feice.mochi.basic.rememberMochiToastState
import ui.feice.mochi.demo.catalog.CatalogEntry
import ui.feice.mochi.demo.common.AppIcon
import ui.feice.mochi.demo.common.CatalogIconShape
import ui.feice.mochi.demo.common.DemoFooterSlot
import ui.feice.mochi.demo.common.DemoIcons
import ui.feice.mochi.demo.common.DemoPanelsPage
import ui.feice.mochi.demo.common.Glyph
import ui.feice.mochi.demo.common.Tone
import ui.feice.mochi.demo.common.tile
import ui.feice.mochi.demo.tr
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListLeadingStyle
import ui.feice.mochi.list.MochiListRow
import ui.feice.mochi.list.MochiListSection
import ui.feice.mochi.shape.MochiRoundedRectangle

/** 提示 */
@Composable
fun ToastPage(entry: CatalogEntry, modifier: Modifier = Modifier) {
    val notification = rememberMochiNotificationState()
    val toast = rememberMochiToastState()
    val scope = rememberCoroutineScope()
    var favorite by rememberSaveable { mutableStateOf(true) }
    var muted by rememberSaveable { mutableStateOf(false) }
    var last by rememberSaveable { mutableStateOf<String?>(null) }
    val leadingTileShape = remember { MochiRoundedRectangle(MochiListDefaults.LeadingCorner) }

    DemoPanelsPage(entry, modifier) {
        panel(key = "notification-banner") {
            MochiListSection(header = tr("横幅通知")) {
                MochiListRow(
                    tr("车票页面有更新", "Your ticket page changed", "Tu billete ha cambiado"),
                    subtitle = tr("杭州到上海虹桥，G7302", "Hangzhou to Shanghai Hongqiao, G7302", "Hangzhou a Shanghái Hongqiao, G7302"),
                    onClick = {
                        notification.show(
                            title = tr("车票页面有更新", "Your ticket page changed", "Tu billete ha cambiado"),
                            subtitle = tr("杭州到上海虹桥，G7302", "Hangzhou to Shanghai Hongqiao, G7302", "Hangzhou a Shanghái Hongqiao, G7302"),
                            message = tr("8 号检票口，14:20 停止检票。", "Gate 8 closes at 14:20.", "La puerta 8 cierra a las 14:20."),
                            time = tr("现在", "now", "ahora"),
                            icon = { SafariAppIcon(MochiNotificationDefaults.IconSize) },
                            onClick = { last = tr("从横幅打开了页面") },
                        )
                    },
                    leadingStyle = MochiListLeadingStyle.Tile,
                    leading = {
                        SafariAppIcon(
                            size = MochiListDefaults.LeadingSize,
                            shape = leadingTileShape,
                        )
                    },
                )
            }
        }
        panel(key = "capsule-toast") {
            Column(Modifier.fillMaxWidth()) {
                MochiListSection(header = tr("胶囊提示")) {
                    MochiListRow(
                        if (favorite) tr("取消收藏") else tr("添加到收藏", "Add to favorites", "Añadir a favoritos"),
                        value = tr("海边落日"),
                        onClick = {
                            favorite = !favorite
                            if (favorite) {
                                toast.show(tr("已收藏"))
                            } else {
                                toast.showUndo(tr("已取消收藏"), tr("撤销", "Undo", "Deshacer")) {
                                    favorite = true
                                    toast.show(tr("已收藏"))
                                }
                            }
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leading = {
                            AppIcon(
                                DemoIcons.STAR,
                                Tone.Neutral.tile(),
                                MochiListDefaults.LeadingSize,
                                corner = MochiListDefaults.LeadingCorner,
                            )
                        },
                    )
                    MochiListRow(
                        tr("拷贝链接"),
                        onClick = {
                            scope.launch {
                                toast.enqueue(tr("已拷贝"), icon = { Glyph(DemoIcons.COPY, it, size = 22) })
                            }
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leading = {
                            AppIcon(
                                DemoIcons.LINK,
                                Tone.Neutral.tile(),
                                MochiListDefaults.LeadingSize,
                                corner = MochiListDefaults.LeadingCorner,
                            )
                        },
                    )
                    MochiListRow(
                        tr("连接耳机"),
                        onClick = {
                            toast.show("AirPods Pro", subtitle = tr("已连接，电量 82%"), icon = {
                                Glyph(DemoIcons.VOLUME_HIGH, it, size = 24, filled = true)
                            })
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leading = {
                            AppIcon(
                                DemoIcons.VOLUME_HIGH,
                                Tone.Neutral.tile(),
                                MochiListDefaults.LeadingSize,
                                corner = MochiListDefaults.LeadingCorner,
                            )
                        },
                    )
                    MochiListRow(
                        tr("静音模式"),
                        value = if (muted) tr("开") else tr("关"),
                        onClick = {
                            val next = !muted
                            muted = next
                            toast.show(
                                if (next) tr("静音模式 开") else tr("静音模式 关"),
                                icon = { Glyph(DemoIcons.BELL, it, size = 22, filled = !next) },
                            )
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leading = {
                            AppIcon(
                                DemoIcons.BELL,
                                Tone.Neutral.tile(),
                                MochiListDefaults.LeadingSize,
                                corner = MochiListDefaults.LeadingCorner,
                            )
                        },
                    )
                    MochiListRow(
                        tr("下载完成"),
                        onClick = {
                            scope.launch {
                                toast.enqueue(
                                    tr("「设计心理学.pdf」已下载"),
                                    subtitle = tr("打开文件"),
                                    icon = { Glyph(DemoIcons.NOTE, it, size = 22, filled = true) },
                                    durationMillis = 3500,
                                    onClick = { last = tr("从提示打开了文件") },
                                )
                            }
                        },
                        leadingStyle = MochiListLeadingStyle.Tile,
                        leading = {
                            AppIcon(
                                DemoIcons.NOTE,
                                Tone.Neutral.tile(),
                                MochiListDefaults.LeadingSize,
                                corner = MochiListDefaults.LeadingCorner,
                            )
                        },
                    )
                }
                DemoFooterSlot(last ?: tr("点一行弹出提示，按住暂停，往上甩收起。"))
            }
        }
    }
    MochiNotificationHost(notification)
    MochiToastHost(toast)
}

/** 深色超椭圆指南针图标。 */
@Composable
private fun SafariAppIcon(size: Dp, modifier: Modifier = Modifier, shape: Shape = CatalogIconShape) {
    val northNeedle = remember { Path() }
    val southNeedle = remember { Path() }
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF18191C), shape),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val dialRadius = this.size.minDimension * 0.425f
            drawCircle(
                brush = Brush.verticalGradient(
                    0.0f to Color(0xFF23C4FF),
                    1.0f to Color(0xFF006BFF),
                    startY = c.y - dialRadius,
                    endY = c.y + dialRadius,
                ),
                radius = dialRadius,
                center = c,
            )

            val tickOuter = dialRadius * 0.91f
            val tickLong = dialRadius * 0.76f
            val tickShort = dialRadius * 0.82f
            val tickStroke = (this.size.minDimension * 0.022f).coerceAtLeast(1f)
            for (i in 0 until 36) {
                val rad = (i * 10.0) * PI / 180.0
                val cosA = cos(rad).toFloat()
                val sinA = sin(rad).toFloat()
                val inner = if (i % 2 == 0) tickLong else tickShort
                drawLine(
                    color = Color.White.copy(alpha = 0.86f),
                    start = Offset(c.x + cosA * inner, c.y + sinA * inner),
                    end = Offset(c.x + cosA * tickOuter, c.y + sinA * tickOuter),
                    strokeWidth = tickStroke,
                    cap = StrokeCap.Round,
                )
            }

            rotate(degrees = 45f, pivot = c) {
                val halfW = dialRadius * 0.145f
                val tipLen = dialRadius * 0.78f
                northNeedle.rewind()
                northNeedle.moveTo(c.x, c.y - tipLen)
                northNeedle.lineTo(c.x + halfW, c.y)
                northNeedle.lineTo(c.x - halfW, c.y)
                northNeedle.close()
                drawPath(northNeedle, Color(0xFFFF3B30))

                southNeedle.rewind()
                southNeedle.moveTo(c.x, c.y + tipLen)
                southNeedle.lineTo(c.x + halfW, c.y)
                southNeedle.lineTo(c.x - halfW, c.y)
                southNeedle.close()
                drawPath(southNeedle, Color.White)
            }
        }
    }
}
