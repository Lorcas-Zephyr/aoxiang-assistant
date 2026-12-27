// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.parts.MochiGlyphs
import ui.feice.mochi.basic.parts.lucideScaledPath
import ui.feice.mochi.shape.addG2RoundRect
import ui.feice.mochi.theme.MochiIcon

/**
 * 面板浏览器专用的语义符号原语：优先解析 [ui.feice.mochi.theme.LocalMochiIconProvider] 中的同名 Lucide 图标，
 * 未挂载外部图标模块时回退为按 Lucide `24×24` 几何与 `1.5dp` 基准线宽绘制的原生矢量，确保 `mochi-compose` 零外部图标依赖下仍具备一致视觉。
 */
internal object BrowserGlyphs {
    /** 关闭或停止加载（✕） */
    @Composable
    fun Close(tint: Color, modifier: Modifier = Modifier, size: Dp = 14.dp) {
        MochiGlyphs.Close(tint = tint, modifier = modifier, size = size)
    }

    /** HTTPS 加密锁图标（Lucide `lock` 实心锁体 + 圆弧锁梁） */
    @Composable
    fun Lock(tint: Color, modifier: Modifier = Modifier, size: Dp = 13.dp) {
        MochiIcon("lock", modifier.size(size), tint = tint, filled = true) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val strokeW = (w * (2f / 24f)).coerceAtLeast(1.25.dp.toPx())
                    val shackle = lucideScaledPath("M7 11V7a5 5 0 0 1 10 0v4", w, h)
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val bodyTopLeft = Offset(w * (3f / 24f), h * (11f / 24f))
                    val bodySize = Size(w * (18f / 24f), h * (11f / 24f))
                    val body = Path().apply {
                        addG2RoundRect(Rect(bodyTopLeft, bodySize), w * (2.4f / 24f), smoothing = 1f)
                    }
                    onDrawBehind {
                        drawPath(shackle, tint, style = stroke)
                        drawPath(body, tint)
                    }
                },
            )
        }
    }

    /** 明文或证书异常三角警告图标（Lucide `triangle-exclamation-point`） */
    @Composable
    fun Warning(tint: Color, modifier: Modifier = Modifier, size: Dp = 14.dp) {
        MochiIcon("triangle-exclamation-point", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val strokeW = (w * (1.75f / 24f)).coerceAtLeast(1.3.dp.toPx())
                    val tri = lucideScaledPath(
                        "m21.73 18-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3Z",
                        w,
                        h,
                    )
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind {
                        drawPath(tri, tint, style = stroke)
                        drawLine(
                            color = tint,
                            start = Offset(w * 0.5f, h * (9f / 24f)),
                            end = Offset(w * 0.5f, h * (13f / 24f)),
                            strokeWidth = strokeW,
                            cap = StrokeCap.Round,
                        )
                        drawCircle(tint, radius = strokeW * 0.58f, center = Offset(w * 0.5f, h * (17f / 24f)))
                    }
                },
            )
        }
    }

    /** 内联或内部页面地球图标（Lucide `globe`） */
    @Composable
    fun Globe(tint: Color, modifier: Modifier = Modifier, size: Dp = 13.dp) {
        MochiIcon("globe", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val strokeW = (w * (1.75f / 24f)).coerceAtLeast(1.25.dp.toPx())
                    val meridian = lucideScaledPath("M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20M2 12h20", w, h)
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind {
                        drawCircle(tint, radius = minOf(w, h) * (10f / 24f), center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                        drawPath(meridian, tint, style = stroke)
                    }
                },
            )
        }
    }

    /** 刷新（Lucide `rotate-cw` 顺时针圆弧加箭头） */
    @Composable
    fun Reload(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
        MochiIcon("rotate-cw", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val strokeW = (w * (1.65f / 24f)).coerceAtLeast(1.5.dp.toPx())
                    val path = lucideScaledPath("M21 12a9 9 0 1 1-9-9c2.52 0 4.93 1 6.74 2.74L21 8M21 3v5h-5", w, h)
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind { drawPath(path, tint, style = stroke) }
                },
            )
        }
    }

    /** 后退左箭头（Lucide `chevron-left`） */
    @Composable
    fun ChevronBack(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
        MochiIcon("chevron-left", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val stroke = Stroke((w * (1.8f / 24f)).coerceAtLeast(1.6.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val path = lucideScaledPath("m15 18-6-6 6-6", w, h)
                    onDrawBehind { drawPath(path, tint, style = stroke) }
                },
            )
        }
    }

    /** 前进右箭头（Lucide `chevron-right`） */
    @Composable
    fun ChevronForward(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
        MochiIcon("chevron-right", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val stroke = Stroke((w * (1.8f / 24f)).coerceAtLeast(1.6.dp.toPx()), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val path = lucideScaledPath("m9 18 6-6-6-6", w, h)
                    onDrawBehind { drawPath(path, tint, style = stroke) }
                },
            )
        }
    }

    /** 分享图标（Lucide `share`：上箭头与圆角开口托盘） */
    @Composable
    fun Share(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
        MochiIcon("share", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val strokeW = (w * (1.65f / 24f)).coerceAtLeast(1.5.dp.toPx())
                    val path = lucideScaledPath("M12 2v13m4-9-4-4-4 4M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8", w, h)
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind { drawPath(path, tint, style = stroke) }
                },
            )
        }
    }

    /** 指南针图标（Lucide `compass`：在默认浏览器中打开） */
    @Composable
    fun Compass(tint: Color, modifier: Modifier = Modifier, size: Dp = 19.dp) {
        MochiIcon("compass", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val strokeW = (w * (1.6f / 24f)).coerceAtLeast(1.45.dp.toPx())
                    val needle = lucideScaledPath(
                        "m16.24 7.76-1.804 5.411a2 2 0 0 1-1.265 1.265L7.76 16.24l1.804-5.411a2 2 0 0 1 1.265-1.265z",
                        w,
                        h,
                    )
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind {
                        drawCircle(tint, radius = minOf(w, h) * (10f / 24f), center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                        drawPath(needle, tint, style = stroke)
                    }
                },
            )
        }
    }

    /** 更多操作省略号（Lucide `ellipsis`） */
    @Composable
    fun Ellipsis(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
        MochiIcon("ellipsis", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val cy = this.size.height * 0.5f
                    val r = (w * (1.6f / 24f)).coerceAtLeast(1.4.dp.toPx())
                    onDrawBehind {
                        drawCircle(tint, radius = r, center = Offset(w * (5f / 24f), cy))
                        drawCircle(tint, radius = r, center = Offset(w * 0.5f, cy))
                        drawCircle(tint, radius = r, center = Offset(w * (19f / 24f), cy))
                    }
                },
            )
        }
    }

    /** 复制链接双页图标（Lucide `copy`） */
    @Composable
    fun Copy(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
        MochiIcon("copy", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val strokeW = (w * (1.65f / 24f)).coerceAtLeast(1.45.dp.toPx())
                    val path = lucideScaledPath(
                        "M10 8h10a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H10a2 2 0 0 1-2-2V10a2 2 0 0 1 2-2z" +
                            "M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2",
                        w,
                        h,
                    )
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind { drawPath(path, tint, style = stroke) }
                },
            )
        }
    }

    /** 桌面网站显示器图标（Lucide `monitor`） */
    @Composable
    fun Desktop(tint: Color, modifier: Modifier = Modifier, size: Dp = 18.dp) {
        MochiIcon("monitor", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val strokeW = (w * (1.65f / 24f)).coerceAtLeast(1.45.dp.toPx())
                    val path =
                        lucideScaledPath("M4 3h16a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM8 21h8M12 17v4", w, h)
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind { drawPath(path, tint, style = stroke) }
                },
            )
        }
    }

    /** 无法打开页面离线图标（Lucide `cloud-off`） */
    @Composable
    fun Offline(tint: Color, modifier: Modifier = Modifier, size: Dp = 48.dp) {
        MochiIcon("cloud-off", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = this.size.width
                    val h = this.size.height
                    val strokeW = (w * (1.5f / 24f)).coerceAtLeast(2.dp.toPx())
                    val path = lucideScaledPath(
                        "M10.94 5.274A7 7 0 0 1 15.71 10h1.79a4.5 4.5 0 0 1 4.222 6.057" +
                            "M18.796 18.81A4.5 4.5 0 0 1 17.5 19H9A7 7 0 0 1 5.79 5.78" +
                            "M2 2l20 20",
                        w,
                        h,
                    )
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind { drawPath(path, tint, style = stroke) }
                },
            )
        }
    }

    /** 按连接安全状态渲染对应顶栏指示图标 */
    @Composable
    fun SecurityBadge(security: MochiBrowserSecurity, colors: MochiBrowserColors) {
        when (security) {
            MochiBrowserSecurity.Https -> Lock(tint = colors.securityIcon, size = 13.dp)
            MochiBrowserSecurity.Cleartext, MochiBrowserSecurity.Untrusted -> Warning(tint = colors.warningIcon, size = 14.dp)
            MochiBrowserSecurity.Internal -> Globe(tint = colors.securityIcon, size = 13.dp)
        }
    }

    /** 构建底部更多下拉菜单项 */
    fun moreMenuItems(isLoading: Boolean, desktopMode: Boolean): ImmutableList<MochiItem> = persistentListOf(
        MochiItem(
            label = if (isLoading) "停止加载" else "刷新",
            icon = { tint -> if (isLoading) Close(tint, size = 16.dp) else Reload(tint, size = 18.dp) },
        ),
        MochiItem(label = "复制链接", icon = { tint -> Copy(tint, size = 18.dp) }),
        MochiItem(
            label = "请求桌面网站",
            divider = true,
            checked = desktopMode,
            icon = { tint -> Desktop(tint, size = 18.dp) },
        ),
        MochiItem(
            label = "在默认浏览器中打开",
            divider = true,
            icon = { tint -> Compass(tint, size = 18.dp) },
        ),
    )
}
