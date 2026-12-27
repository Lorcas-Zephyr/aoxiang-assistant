// Copyright 2026, mochi-compose contributors
// SPDX-License-Identifier: Apache-2.0

package ui.feice.mochi.basic.parts

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.theme.MochiIcon

/**
 * 将 Lucide `24×24` 视口路径缩放到当前绘制尺寸，供核心库零外部依赖兜底字形在 `drawWithCache` 中一次性构建。
 */
internal fun lucideScaledPath(d: String, width: Float, height: Float): Path {
    val path = Path()
    PathParser().parsePathString(d).toPath(path)
    if (width != 24f || height != 24f) {
        val matrix = Matrix().apply { scale(width / 24f, height / 24f) }
        path.transform(matrix)
    }
    return path
}

/**
 * 新组件共用的几个小符号。都先找 [ui.feice.mochi.theme.LocalMochiIconProvider] 里的同名 Lucide 图标（接了图标库就用图标库的），
 * 没有才用这里按 Lucide 几何比例手画的圆角描边兜底（约 1.5–1.8dp 线宽）。
 */
internal object MochiGlyphs {
    /** › 箭头（Lucide `chevron-right` 90° 对称折角）。[rotation]：0 = 朝右，90 = 朝下，180 = 朝左，-90 = 朝上 */
    @Composable
    fun Chevron(
        tint: Color,
        modifier: Modifier = Modifier,
        size: Dp = 14.dp,
        rotation: () -> Float = { 0f },
        key: String = "chevron-right",
    ) {
        MochiIcon(key, modifier.size(size).graphicsLayer { rotationZ = rotation() }, tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val strokeW = (1.75f * size.value / 16f).coerceIn(1.5f, 2f).dp.toPx()
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    val cx = this.size.width * 0.52f
                    val cy = this.size.height * 0.5f
                    val arm = minOf(this.size.width, this.size.height) * 0.28f
                    val path = Path().apply {
                        moveTo(cx - arm * 0.5f, cy - arm)
                        lineTo(cx + arm * 0.5f, cy)
                        lineTo(cx - arm * 0.5f, cy + arm)
                    }
                    onDrawBehind {
                        drawPath(path, color = tint, style = stroke)
                    }
                },
            )
        }
    }

    /** 上下双箭头（Lucide `chevrons-up-down`） */
    @Composable
    fun UpDown(tint: Color, modifier: Modifier = Modifier, size: Dp = 14.dp) {
        MochiIcon("chevrons-up-down", modifier.size(width = size * 0.7f, height = size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val w = 1.6.dp.toPx()
                    val cx = this.size.width * 0.5f
                    val hw = (this.size.width * 0.5f - w * 0.55f).coerceAtLeast(1f)
                    val h = this.size.height
                    val path = Path().apply {
                        moveTo(cx - hw, h * 0.36f)
                        lineTo(cx, h * 0.15f)
                        lineTo(cx + hw, h * 0.36f)
                        moveTo(cx - hw, h * 0.64f)
                        lineTo(cx, h * 0.85f)
                        lineTo(cx + hw, h * 0.64f)
                    }
                    val stroke = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind {
                        drawPath(path, color = tint, style = stroke)
                    }
                },
            )
        }
    }

    /** ✓（Lucide `check`：`M20 6 9 17l-5-5` 45° 对勾） */
    @Composable
    fun Check(tint: Color, modifier: Modifier = Modifier, size: Dp = 20.dp) {
        MochiIcon("check", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawWithCache {
                    val path = lucideScaledPath("M20 6 9 17l-5-5", this.size.width, this.size.height)
                    val strokeW = (1.75f * size.value / 20f).coerceAtLeast(1.5f).dp.toPx()
                    val stroke = Stroke(strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    onDrawBehind {
                        drawPath(path, color = tint, style = stroke)
                    }
                },
            )
        }
    }

    /** ✕（Lucide `x` 对角交叉线） */
    @Composable
    fun Close(tint: Color, modifier: Modifier = Modifier, size: Dp = 12.dp) {
        MochiIcon("x", modifier.size(size), tint = tint) { slot ->
            Spacer(
                slot.drawBehind {
                    val w = (1.75f * size.value / 12f).coerceIn(1.45f, 2f).dp.toPx()
                    val a = w / 2f + this.size.width * 0.06f
                    val b = this.size.width - a
                    drawLine(tint, Offset(a, a), Offset(b, b), w, StrokeCap.Round)
                    drawLine(tint, Offset(b, a), Offset(a, b), w, StrokeCap.Round)
                },
            )
        }
    }
}
