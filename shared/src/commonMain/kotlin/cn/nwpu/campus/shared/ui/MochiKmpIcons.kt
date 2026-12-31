package cn.nwpu.campus.shared.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Pure Compose Multiplatform Lucide-style vector icon set (zero Android resource dependency).
 */
@Composable
fun MochiKmpIcon(
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = MochiKmpTheme.colors.onSurfaceVariant,
    filled: Boolean = false,
    contentDescription: String? = null,
) {
    val semMod = if (contentDescription != null) {
        modifier.semantics { this.contentDescription = contentDescription }
    } else modifier

    Canvas(modifier = semMod.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = (w * 0.085f).coerceAtLeast(1.4.dp.toPx())
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun p(x: Float, y: Float) = Offset(w * x / 24f, h * y / 24f)

        when (name) {
            "house" -> {
                val path = Path().apply {
                    moveTo(w * 3f / 24f, h * 10.5f / 24f)
                    lineTo(w * 12f / 24f, h * 3f / 24f)
                    lineTo(w * 21f / 24f, h * 10.5f / 24f)
                    lineTo(w * 21f / 24f, h * 20f / 24f)
                    lineTo(w * 15f / 24f, h * 20f / 24f)
                    lineTo(w * 15f / 24f, h * 14f / 24f)
                    lineTo(w * 9f / 24f, h * 14f / 24f)
                    lineTo(w * 9f / 24f, h * 20f / 24f)
                    lineTo(w * 3f / 24f, h * 20f / 24f)
                    close()
                }
                if (filled) drawPath(path, tint.copy(alpha = 0.22f))
                drawPath(path, tint, style = stroke)
            }

            "calendar", "calendar-days" -> {
                drawRoundRect(
                    color = if (filled) tint.copy(alpha = 0.18f) else Color.Transparent,
                    topLeft = p(3f, 5f),
                    size = Size(w * 18f / 24f, h * 16f / 24f),
                    cornerRadius = CornerRadius(w * 3f / 24f),
                )
                drawRoundRect(
                    color = tint,
                    topLeft = p(3f, 5f),
                    size = Size(w * 18f / 24f, h * 16f / 24f),
                    cornerRadius = CornerRadius(w * 3f / 24f),
                    style = stroke,
                )
                drawLine(tint, p(8f, 2.5f), p(8f, 6.5f), sw, StrokeCap.Round)
                drawLine(tint, p(16f, 2.5f), p(16f, 6.5f), sw, StrokeCap.Round)
                drawLine(tint, p(3f, 10f), p(21f, 10f), sw, StrokeCap.Round)
                if (name == "calendar-days") {
                    for (gx in listOf(8f, 12f, 16f)) {
                        drawCircle(tint, w * 0.9f / 24f, p(gx, 14f))
                        drawCircle(tint, w * 0.9f / 24f, p(gx, 17.5f))
                    }
                }
            }

            "chart-bar" -> {
                val bars = listOf(Triple(4f, 13f, 7f), Triple(10f, 5f, 15f), Triple(16f, 9f, 11f))
                for ((x, top, bh) in bars) {
                    if (filled) {
                        drawRoundRect(tint.copy(alpha = 0.25f), p(x, top), Size(w * 4f / 24f, h * bh / 24f), CornerRadius(w * 1.2f / 24f))
                    }
                    drawRoundRect(tint, p(x, top), Size(w * 4f / 24f, h * bh / 24f), CornerRadius(w * 1.2f / 24f), style = stroke)
                }
            }

            "list-todo" -> {
                drawRoundRect(tint, p(3f, 4f), Size(w * 5f / 24f, h * 5f / 24f), CornerRadius(w * 1.2f / 24f), style = stroke)
                drawLine(tint, p(11f, 6.5f), p(21f, 6.5f), sw, StrokeCap.Round)
                drawLine(tint, p(3f, 14.5f), p(5f, 16.5f), sw, StrokeCap.Round)
                drawLine(tint, p(5f, 16.5f), p(8.5f, 13f), sw, StrokeCap.Round)
                drawLine(tint, p(11f, 15f), p(21f, 15f), sw, StrokeCap.Round)
                drawLine(tint, p(11f, 20f), p(21f, 20f), sw, StrokeCap.Round)
            }

            "layout-grid" -> {
                val coords = listOf(3.5f to 3.5f, 13.5f to 3.5f, 3.5f to 13.5f, 13.5f to 13.5f)
                for ((x, y) in coords) {
                    if (filled) drawRoundRect(tint.copy(alpha = 0.2f), p(x, y), Size(w * 7f / 24f, h * 7f / 24f), CornerRadius(w * 1.8f / 24f))
                    drawRoundRect(tint, p(x, y), Size(w * 7f / 24f, h * 7f / 24f), CornerRadius(w * 1.8f / 24f), style = stroke)
                }
            }

            "settings" -> {
                drawCircle(if (filled) tint.copy(alpha = 0.2f) else Color.Transparent, w * 7.2f / 24f, p(12f, 12f))
                drawCircle(tint, w * 7.2f / 24f, p(12f, 12f), style = stroke)
                drawCircle(tint, w * 2.8f / 24f, p(12f, 12f), style = stroke)
                val ticks = listOf(
                    p(12f, 2f) to p(12f, 4.5f),
                    p(12f, 19.5f) to p(12f, 22f),
                    p(2f, 12f) to p(4.5f, 12f),
                    p(19.5f, 12f) to p(22f, 12f),
                    p(4.9f, 4.9f) to p(6.7f, 6.7f),
                    p(17.3f, 17.3f) to p(19.1f, 19.1f),
                    p(19.1f, 4.9f) to p(17.3f, 6.7f),
                    p(6.7f, 17.3f) to p(4.9f, 19.1f),
                )
                ticks.forEach { (a, b) -> drawLine(tint, a, b, sw, StrokeCap.Round) }
            }

            "refresh-cw" -> {
                drawArc(
                    color = tint,
                    startAngle = -55f,
                    sweepAngle = 290f,
                    useCenter = false,
                    topLeft = p(4f, 4f),
                    size = Size(w * 16f / 24f, h * 16f / 24f),
                    style = stroke,
                )
                drawLine(tint, p(16f, 4.5f), p(20f, 4.5f), sw, StrokeCap.Round)
                drawLine(tint, p(20f, 4.5f), p(20f, 8.5f), sw, StrokeCap.Round)
            }

            "chevron-left", "arrow-left" -> {
                val path = Path().apply {
                    moveTo(w * 14.5f / 24f, h * 6f / 24f)
                    lineTo(w * 8.5f / 24f, h * 12f / 24f)
                    lineTo(w * 14.5f / 24f, h * 18f / 24f)
                }
                drawPath(path, tint, style = stroke)
            }

            "chevron-right" -> {
                val path = Path().apply {
                    moveTo(w * 9.5f / 24f, h * 6f / 24f)
                    lineTo(w * 15.5f / 24f, h * 12f / 24f)
                    lineTo(w * 9.5f / 24f, h * 18f / 24f)
                }
                drawPath(path, tint, style = stroke)
            }

            "chevron-down" -> {
                val path = Path().apply {
                    moveTo(w * 6f / 24f, h * 9.5f / 24f)
                    lineTo(w * 12f / 24f, h * 15.5f / 24f)
                    lineTo(w * 18f / 24f, h * 9.5f / 24f)
                }
                drawPath(path, tint, style = stroke)
            }

            "chevrons-up-down" -> {
                val up = Path().apply {
                    moveTo(w * 7.5f / 24f, h * 9.5f / 24f)
                    lineTo(w * 12f / 24f, h * 5f / 24f)
                    lineTo(w * 16.5f / 24f, h * 9.5f / 24f)
                }
                val down = Path().apply {
                    moveTo(w * 7.5f / 24f, h * 14.5f / 24f)
                    lineTo(w * 12f / 24f, h * 19f / 24f)
                    lineTo(w * 16.5f / 24f, h * 14.5f / 24f)
                }
                drawPath(up, tint, style = stroke)
                drawPath(down, tint, style = stroke)
            }

            "plus" -> {
                drawLine(tint, p(12f, 5f), p(12f, 19f), sw, StrokeCap.Round)
                drawLine(tint, p(5f, 12f), p(19f, 12f), sw, StrokeCap.Round)
            }

            "x" -> {
                drawLine(tint, p(6f, 6f), p(18f, 18f), sw, StrokeCap.Round)
                drawLine(tint, p(18f, 6f), p(6f, 18f), sw, StrokeCap.Round)
            }

            "check" -> {
                val path = Path().apply {
                    moveTo(w * 5f / 24f, h * 12.5f / 24f)
                    lineTo(w * 10f / 24f, h * 17.5f / 24f)
                    lineTo(w * 19.5f / 24f, h * 7f / 24f)
                }
                drawPath(path, tint, style = stroke)
            }

            "search" -> {
                drawCircle(tint, w * 6.5f / 24f, p(10.5f, 10.5f), style = stroke)
                drawLine(tint, p(15.5f, 15.5f), p(20.5f, 20.5f), sw, StrokeCap.Round)
            }

            "zap" -> {
                val path = Path().apply {
                    moveTo(w * 13f / 24f, h * 2.5f / 24f)
                    lineTo(w * 5f / 24f, h * 13.5f / 24f)
                    lineTo(w * 11.5f / 24f, h * 13.5f / 24f)
                    lineTo(w * 10.5f / 24f, h * 21.5f / 24f)
                    lineTo(w * 19f / 24f, h * 10.5f / 24f)
                    lineTo(w * 12.5f / 24f, h * 10.5f / 24f)
                    close()
                }
                drawPath(path, tint, style = stroke)
            }

            "wifi" -> {
                drawArc(tint, -135f, 90f, false, p(3f, 6f), Size(w * 18f / 24f, h * 18f / 24f), style = stroke)
                drawArc(tint, -135f, 90f, false, p(6.5f, 10f), Size(w * 11f / 24f, h * 11f / 24f), style = stroke)
                drawCircle(tint, w * 1.4f / 24f, p(12f, 19f))
            }

            "bus" -> {
                drawRoundRect(tint, p(4f, 3.5f), Size(w * 16f / 24f, h * 15f / 24f), CornerRadius(w * 3f / 24f), style = stroke)
                drawLine(tint, p(4f, 11.5f), p(20f, 11.5f), sw, StrokeCap.Round)
                drawCircle(tint, w * 1.2f / 24f, p(8f, 15.2f))
                drawCircle(tint, w * 1.2f / 24f, p(16f, 15.2f))
                drawLine(tint, p(7f, 18.5f), p(7f, 21f), sw, StrokeCap.Round)
                drawLine(tint, p(17f, 18.5f), p(17f, 21f), sw, StrokeCap.Round)
            }

            "graduation-cap" -> {
                val cap = Path().apply {
                    moveTo(w * 12f / 24f, h * 4f / 24f)
                    lineTo(w * 22f / 24f, h * 9.5f / 24f)
                    lineTo(w * 12f / 24f, h * 15f / 24f)
                    lineTo(w * 2f / 24f, h * 9.5f / 24f)
                    close()
                }
                drawPath(cap, tint, style = stroke)
                val base = Path().apply {
                    moveTo(w * 6f / 24f, h * 12f / 24f)
                    lineTo(w * 6f / 24f, h * 17.5f / 24f)
                    quadraticBezierTo(w * 12f / 24f, h * 21f / 24f, w * 18f / 24f, h * 17.5f / 24f)
                    lineTo(w * 18f / 24f, h * 12f / 24f)
                }
                drawPath(base, tint, style = stroke)
            }

            "book-open" -> {
                val left = Path().apply {
                    moveTo(w * 12f / 24f, h * 6.5f / 24f)
                    quadraticBezierTo(w * 8f / 24f, h * 4.5f / 24f, w * 3f / 24f, h * 5.5f / 24f)
                    lineTo(w * 3f / 24f, h * 18.5f / 24f)
                    quadraticBezierTo(w * 8f / 24f, h * 17.5f / 24f, w * 12f / 24f, h * 19.5f / 24f)
                }
                val right = Path().apply {
                    moveTo(w * 12f / 24f, h * 6.5f / 24f)
                    quadraticBezierTo(w * 16f / 24f, h * 4.5f / 24f, w * 21f / 24f, h * 5.5f / 24f)
                    lineTo(w * 21f / 24f, h * 18.5f / 24f)
                    quadraticBezierTo(w * 16f / 24f, h * 17.5f / 24f, w * 12f / 24f, h * 19.5f / 24f)
                }
                drawPath(left, tint, style = stroke)
                drawPath(right, tint, style = stroke)
                drawLine(tint, p(12f, 6.5f), p(12f, 19.5f), sw, StrokeCap.Round)
            }

            "bell" -> {
                val path = Path().apply {
                    moveTo(w * 6f / 24f, h * 15f / 24f)
                    lineTo(w * 6f / 24f, h * 10f / 24f)
                    quadraticBezierTo(w * 6f / 24f, h * 4f / 24f, w * 12f / 24f, h * 4f / 24f)
                    quadraticBezierTo(w * 18f / 24f, h * 4f / 24f, w * 18f / 24f, h * 10f / 24f)
                    lineTo(w * 18f / 24f, h * 15f / 24f)
                    lineTo(w * 20f / 24f, h * 17.5f / 24f)
                    lineTo(w * 4f / 24f, h * 17.5f / 24f)
                    close()
                }
                drawPath(path, tint, style = stroke)
                drawArc(tint, 0f, 180f, false, p(9.5f, 17.5f), Size(w * 5f / 24f, h * 4f / 24f), style = stroke)
            }

            "palette" -> {
                drawCircle(tint, w * 8.5f / 24f, p(12f, 12f), style = stroke)
                drawCircle(tint, w * 1.4f / 24f, p(9f, 9f))
                drawCircle(tint, w * 1.4f / 24f, p(14.5f, 8.5f))
                drawCircle(tint, w * 1.4f / 24f, p(8.5f, 14f))
                drawCircle(tint, w * 1.7f / 24f, p(15f, 14.5f))
            }

            "moon" -> {
                drawArc(tint, 55f, 250f, false, p(4f, 4f), Size(w * 16f / 24f, h * 16f / 24f), style = stroke)
                drawArc(tint, 125f, 110f, false, p(8f, 5f), Size(w * 12f / 24f, h * 12f / 24f), style = stroke)
            }

            "shield" -> {
                val path = Path().apply {
                    moveTo(w * 12f / 24f, h * 3f / 24f)
                    lineTo(w * 20f / 24f, h * 6.5f / 24f)
                    lineTo(w * 20f / 24f, h * 12f / 24f)
                    quadraticBezierTo(w * 20f / 24f, h * 18.5f / 24f, w * 12f / 24f, h * 21.5f / 24f)
                    quadraticBezierTo(w * 4f / 24f, h * 18.5f / 24f, w * 4f / 24f, h * 12f / 24f)
                    lineTo(w * 4f / 24f, h * 6.5f / 24f)
                    close()
                }
                drawPath(path, tint, style = stroke)
            }

            "clock" -> {
                drawCircle(tint, w * 8.5f / 24f, p(12f, 12f), style = stroke)
                drawLine(tint, p(12f, 7f), p(12f, 12f), sw, StrokeCap.Round)
                drawLine(tint, p(12f, 12f), p(16f, 14f), sw, StrokeCap.Round)
            }

            "power" -> {
                drawLine(tint, p(12f, 3f), p(12f, 11f), sw, StrokeCap.Round)
                drawArc(tint, -50f, 280f, false, p(4.5f, 5.5f), Size(w * 15f / 24f, h * 15f / 24f), style = stroke)
            }

            "download", "upload" -> {
                val isDown = name == "download"
                drawLine(tint, p(12f, 4f), p(12f, 15.5f), sw, StrokeCap.Round)
                if (isDown) {
                    drawLine(tint, p(7.5f, 11.5f), p(12f, 16f), sw, StrokeCap.Round)
                    drawLine(tint, p(16.5f, 11.5f), p(12f, 16f), sw, StrokeCap.Round)
                } else {
                    drawLine(tint, p(7.5f, 8.5f), p(12f, 4f), sw, StrokeCap.Round)
                    drawLine(tint, p(16.5f, 8.5f), p(12f, 4f), sw, StrokeCap.Round)
                }
                drawLine(tint, p(4f, 20f), p(20f, 20f), sw, StrokeCap.Round)
            }

            "sparkles" -> {
                drawStar4(tint, p(12f, 12f), w * 7.5f / 24f, stroke)
                drawCircle(tint, w * 1.2f / 24f, p(18.5f, 6f))
            }

            "send" -> {
                val plane = Path().apply {
                    moveTo(w * 21f / 24f, h * 3f / 24f)
                    lineTo(w * 10.5f / 24f, h * 13.5f / 24f)
                    moveTo(w * 21f / 24f, h * 3f / 24f)
                    lineTo(w * 14.5f / 24f, h * 21f / 24f)
                    lineTo(w * 10.5f / 24f, h * 13.5f / 24f)
                    lineTo(w * 3f / 24f, h * 9.5f / 24f)
                    close()
                }
                drawPath(plane, tint, style = stroke)
            }

            "pencil" -> {
                drawLine(tint, p(5f, 19f), p(17.5f, 6.5f), sw, StrokeCap.Round)
                drawLine(tint, p(14.5f, 4.5f), p(19.5f, 9.5f), sw, StrokeCap.Round)
                drawLine(tint, p(4f, 20f), p(8.5f, 19f), sw, StrokeCap.Round)
            }

            "trash" -> {
                drawLine(tint, p(4f, 6f), p(20f, 6f), sw, StrokeCap.Round)
                drawLine(tint, p(9f, 3.5f), p(15f, 3.5f), sw, StrokeCap.Round)
                drawRoundRect(tint, p(6f, 6f), Size(w * 12f / 24f, h * 14.5f / 24f), CornerRadius(w * 2f / 24f), style = stroke)
            }

            "qr-code" -> {
                drawRoundRect(tint, p(3.5f, 3.5f), Size(w * 6.5f / 24f, h * 6.5f / 24f), CornerRadius(w * 1f / 24f), style = stroke)
                drawRoundRect(tint, p(14f, 3.5f), Size(w * 6.5f / 24f, h * 6.5f / 24f), CornerRadius(w * 1f / 24f), style = stroke)
                drawRoundRect(tint, p(3.5f, 14f), Size(w * 6.5f / 24f, h * 6.5f / 24f), CornerRadius(w * 1f / 24f), style = stroke)
                drawRect(tint, p(14f, 14f), Size(w * 2.5f / 24f, h * 2.5f / 24f))
                drawRect(tint, p(18f, 18f), Size(w * 2.5f / 24f, h * 2.5f / 24f))
            }

            "file-text" -> {
                drawRoundRect(tint, p(5f, 3f), Size(w * 14f / 24f, h * 18f / 24f), CornerRadius(w * 2.2f / 24f), style = stroke)
                drawLine(tint, p(8.5f, 9f), p(15.5f, 9f), sw, StrokeCap.Round)
                drawLine(tint, p(8.5f, 13f), p(15.5f, 13f), sw, StrokeCap.Round)
                drawLine(tint, p(8.5f, 17f), p(12.5f, 17f), sw, StrokeCap.Round)
            }

            "external-link" -> {
                drawLine(tint, p(14f, 4f), p(20f, 4f), sw, StrokeCap.Round)
                drawLine(tint, p(20f, 4f), p(20f, 10f), sw, StrokeCap.Round)
                drawLine(tint, p(11f, 13f), p(20f, 4f), sw, StrokeCap.Round)
                drawArc(tint, 0f, 270f, false, p(4f, 7f), Size(w * 13f / 24f, h * 13f / 24f), style = stroke)
            }

            "users" -> {
                drawCircle(tint, w * 3.5f / 24f, p(10f, 8.5f), style = stroke)
                drawArc(tint, 180f, 180f, false, p(4f, 14f), Size(w * 12f / 24f, h * 9f / 24f), style = stroke)
                drawCircle(tint, w * 2.5f / 24f, p(17.5f, 9.5f), style = stroke)
            }

            "heart" -> {
                val path = Path().apply {
                    moveTo(w * 12f / 24f, h * 20f / 24f)
                    cubicTo(w * 3.5f / 24f, h * 14f / 24f, w * 3.5f / 24f, h * 7f / 24f, w * 7.8f / 24f, h * 5.2f / 24f)
                    cubicTo(w * 10f / 24f, h * 4.2f / 24f, w * 11.4f / 24f, h * 6f / 24f, w * 12f / 24f, h * 7.5f / 24f)
                    cubicTo(w * 12.6f / 24f, h * 6f / 24f, w * 14f / 24f, h * 4.2f / 24f, w * 16.2f / 24f, h * 5.2f / 24f)
                    cubicTo(w * 20.5f / 24f, h * 7f / 24f, w * 20.5f / 24f, h * 14f / 24f, w * 12f / 24f, h * 20f / 24f)
                    close()
                }
                drawPath(path, tint, style = stroke)
            }

            else -> { // "info"
                drawCircle(tint, w * 8.5f / 24f, p(12f, 12f), style = stroke)
                drawLine(tint, p(12f, 11f), p(12f, 16.5f), sw, StrokeCap.Round)
                drawCircle(tint, w * 1.1f / 24f, p(12f, 7.8f))
            }
        }
    }
}

private fun DrawScope.drawStar4(color: Color, center: Offset, radius: Float, stroke: Stroke) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        quadraticBezierTo(center.x, center.y, center.x + radius, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y + radius)
        quadraticBezierTo(center.x, center.y, center.x - radius, center.y)
        quadraticBezierTo(center.x, center.y, center.x, center.y - radius)
        close()
    }
    drawPath(path, color, style = stroke)
}
