package com.fieldix.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

internal enum class ReliefMark { HAMMER, COMPASS, MAP, FAULT, CRYSTAL, WAYPOINT }

/**
 * Small, original fieldwork illustrations with shallow raised-relief edges.
 * The surface and accent follow the selected theme; no bitmap, wallpaper, or
 * network dependency. Use only in overview/branding areas, never in point forms.
 * These are decorative and adjacent to an existing accessible text label.
 */
@Composable
internal fun FieldworkReliefIcon(
    mark: ReliefMark,
    modifier: Modifier = Modifier.size(32.dp),
    surface: Color = pal().card,
    accent: Color = pal().accent
) {
    Canvas(modifier) {
        val unit = minOf(size.width, size.height) / 100f
        if (unit <= 0f) return@Canvas
        val left = (size.width - 100f * unit) / 2f
        val top = (size.height - 100f * unit) / 2f
        fun x(v: Float) = left + v * unit
        fun y(v: Float) = top + v * unit
        val dark = (surface.red * 0.2126f + surface.green * 0.7152f + surface.blue * 0.0722f) < 0.45f
        val body = lerp(surface, accent, if (dark) 0.62f else 0.48f)
        val highlight = lerp(body, Color.White, if (dark) 0.30f else 0.64f)
        val shadow = lerp(surface, Color.Black, if (dark) 0.72f else 0.40f)
        fun path(block: Path.() -> Unit): Path = Path().apply(block)
        fun raised(p: Path, tone: Color = body, width: Float = 4.5f) {
            val style = Stroke(width = unit * width, cap = StrokeCap.Round, join = StrokeJoin.Round)
            val halo = Stroke(width = unit * (width + 1.5f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            translate(unit * 1.8f, unit * 2.2f) { drawPath(p, shadow.copy(alpha = 0.30f), style = halo) }
            translate(-unit * 1.0f, -unit * 1.2f) { drawPath(p, highlight.copy(alpha = 0.85f), style = style) }
            drawPath(p, tone, style = style)
        }
        fun relief(p: Path, tone: Color = body) {
            translate(unit * 1.9f, unit * 2.3f) { drawPath(p, shadow.copy(alpha = 0.38f)) }
            translate(-unit * 1.0f, -unit * 1.2f) { drawPath(p, highlight.copy(alpha = 0.82f)) }
            drawPath(p, tone)
            drawPath(p, lerp(tone, highlight, 0.28f), style = Stroke(width = unit * 0.9f, join = StrokeJoin.Round))
        }
        fun line(ax: Float, ay: Float, bx: Float, by: Float): Path = path {
            moveTo(x(ax), y(ay)); lineTo(x(bx), y(by))
        }
        fun oval(cx: Float, cy: Float, rx: Float, ry: Float): Path = path {
            addOval(Rect(x(cx-rx), y(cy-ry), x(cx+rx), y(cy+ry)))
        }
        fun polygon(vararg coordinates: Float): Path = path {
            moveTo(x(coordinates[0]), y(coordinates[1]))
            var i = 2
            while (i < coordinates.size) {
                lineTo(x(coordinates[i]), y(coordinates[i+1])); i += 2
            }
            close()
        }
        when (mark) {
            ReliefMark.HAMMER -> {
                raised(line(26f, 76f, 52f, 36f), accent, 10f)
                relief(path {
                    moveTo(x(17f), y(32f))
                    quadraticBezierTo(x(35f), y(12f), x(58f), y(22f))
                    lineTo(x(81f), y(34f)); lineTo(x(73f), y(44f))
                    lineTo(x(56f), y(35f))
                    quadraticBezierTo(x(34f), y(25f), x(17f), y(32f)); close()
                }, lerp(body, highlight, 0.28f))
                relief(polygon(58f, 77f, 67f, 59f, 83f, 63f, 88f, 78f, 75f, 84f))
            }
            ReliefMark.COMPASS -> {
                raised(oval(50f, 50f, 35f, 35f), body, 5f)
                listOf(line(50f, 20f, 50f, 27f), line(50f, 73f, 50f, 80f),
                    line(20f, 50f, 27f, 50f), line(73f, 50f, 80f, 50f)).forEach { raised(it, body, 3.5f) }
                relief(polygon(68f, 31f, 55f, 55f, 32f, 69f, 45f, 45f), body)
                relief(polygon(68f, 31f, 55f, 55f, 45f, 45f), accent)
                relief(oval(50f, 50f, 4f, 4f), highlight)
            }
            ReliefMark.MAP -> {
                raised(path {
                    moveTo(x(14f), y(27f)); lineTo(x(38f), y(17f)); lineTo(x(62f), y(27f))
                    lineTo(x(86f), y(17f)); lineTo(x(86f), y(73f)); lineTo(x(62f), y(83f))
                    lineTo(x(38f), y(73f)); lineTo(x(14f), y(83f)); close()
                }, accent)
                for (offset in listOf(0f, 13f, 26f)) {
                    raised(path {
                        moveTo(x(21f), y(36f+offset))
                        cubicTo(x(36f), y(28f+offset), x(44f), y(49f+offset), x(60f), y(44f+offset))
                        quadraticBezierTo(x(72f), y(38f+offset), x(79f), y(32f+offset))
                    }, body, 3.5f)
                }
            }
            ReliefMark.FAULT -> {
                for (offset in listOf(0f, 19f, 38f)) {
                    raised(line(15f, 37f+offset, 45f, 29f+offset), body, 7f)
                    raised(line(59f, 24f+offset, 85f, 17f+offset), body, 7f)
                }
                raised(line(42f, 86f, 67f, 13f), accent, 4f)
            }
            ReliefMark.CRYSTAL -> {
                relief(polygon(48f, 11f, 76f, 38f, 74f, 74f, 48f, 89f, 25f, 71f, 25f, 38f), body)
                relief(polygon(48f, 11f, 48f, 48f, 25f, 71f, 25f, 38f), lerp(body, highlight, 0.36f))
                relief(polygon(48f, 48f, 76f, 38f, 74f, 74f, 48f, 89f), lerp(body, accent, 0.45f))
                raised(line(48f, 18f, 48f, 84f), highlight, 2.2f)
            }
            ReliefMark.WAYPOINT -> {
                raised(oval(50f, 76f, 35f, 13f), body, 3.5f)
                raised(oval(50f, 76f, 20f, 7f), body, 3f)
                relief(path {
                    moveTo(x(50f), y(71f))
                    cubicTo(x(44f),y(60f),x(28f),y(46f),x(28f),y(34f))
                    cubicTo(x(28f),y(7f),x(72f),y(7f),x(72f),y(34f))
                    cubicTo(x(72f),y(46f),x(56f),y(60f),x(50f),y(71f)); close()
                }, accent)
                drawPath(oval(50f, 33f, 8f, 8f), surface)
            }
        }
    }
}
