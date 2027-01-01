package com.fieldix.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

/** Unlabelled decorative geology motifs, not actual geological map data. */
internal enum class GeologyMotif { STRATA, CONTOURS, FAULT, VEINS, CRYSTAL, FOLDS }

internal fun motifForTheme(key: String): GeologyMotif = when (key) {
    "earth", "desert", "summer" -> GeologyMotif.STRATA
    "dark", "slate", "s_slate" -> GeologyMotif.FAULT
    "hybrid", "forest", "spring", "telegram" -> GeologyMotif.CONTOURS
    "amber", "s_amber", "autumn" -> GeologyMotif.VEINS
    "light", "mist", "winter", "s_mist" -> GeologyMotif.CRYSTAL
    "s_desert", "s_forest" -> GeologyMotif.FOLDS
    else -> GeologyMotif.CONTOURS
}

/** Cached, static linework. Normal screens use two quiet corner motifs; swatches show one. */
internal fun Modifier.geologyPattern(
    motif: GeologyMotif,
    tint: Color,
    compact: Boolean = false
): Modifier = drawWithCache {
    val w = size.width
    val h = size.height
    val paths = if (compact) {
        listOf(motifPath(motif, w * 0.06f, h * 0.06f, w * 0.88f, h * 0.88f))
    } else {
        val patternW = minOf(w * 0.76f, 260.dp.toPx())
        val patternH = minOf(h * 0.42f, 210.dp.toPx())
        listOf(
            motifPath(motif, w - patternW, 0f, patternW, patternH),
            motifPath(motif, 0f, h - patternH, patternW, patternH)
        )
    }
    val stroke = Stroke(width = if (compact) 0.9.dp.toPx() else 1.dp.toPx())
    onDrawBehind {
        paths.forEach { drawPath(it, tint, style = stroke) }
    }
}

/** Paths are laid out in a local 0..1 panel, with no random or animated drawing. */
private fun motifPath(motif: GeologyMotif, left: Float, top: Float, w: Float, h: Float): Path {
    val path = Path()
    fun x(v: Float) = left + v * w
    fun y(v: Float) = top + v * h
    fun move(a: Float, b: Float) = path.moveTo(x(a), y(b))
    fun line(a: Float, b: Float) = path.lineTo(x(a), y(b))
    fun curve(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) =
        path.cubicTo(x(a), y(b), x(c), y(d), x(e), y(f))

    when (motif) {
        GeologyMotif.STRATA -> {
            for (i in 0..4) {
                val base = 0.15f + i * 0.15f
                move(0.02f, base + 0.08f)
                curve(0.32f, base - 0.10f, 0.64f, base + 0.09f, 0.98f, base - 0.05f)
            }
        }
        GeologyMotif.CONTOURS -> {
            for (i in 0..4) {
                val r = 0.12f + i * 0.085f
                val cx = 0.53f
                val cy = 0.49f
                move(cx - r, cy)
                curve(cx - r * 1.10f, cy - r * 0.65f, cx - r * 0.25f, cy - r * 1.05f, cx + r * 0.09f, cy - r)
                curve(cx + r * 0.82f, cy - r * 0.92f, cx + r * 1.05f, cy - r * 0.15f, cx + r * 0.91f, cy + r * 0.18f)
                curve(cx + r * 0.72f, cy + r * 0.74f, cx + r * 0.08f, cy + r * 0.96f, cx - r * 0.32f, cy + r * 0.64f)
                curve(cx - r * 0.72f, cy + r * 0.54f, cx - r * 0.90f, cy + r * 0.33f, cx - r, cy)
                path.close()
            }
        }
        GeologyMotif.FAULT -> {
            // Offset beds on either side of a diagonal fault trace.
            for (i in 0..3) {
                val base = 0.12f + i * 0.18f
                val cut = 0.70f - base * 0.43f
                move(0.04f, base + 0.11f)
                line(cut - 0.04f, base)
                move(cut + 0.09f, base + 0.15f)
                line(0.97f, base + 0.07f)
            }
            move(0.79f, 0.03f)
            line(0.31f, 0.97f)
        }
        GeologyMotif.VEINS -> {
            move(0.06f, 0.93f)
            line(0.26f, 0.66f); line(0.36f, 0.72f); line(0.58f, 0.38f)
            line(0.76f, 0.28f); line(0.92f, 0.05f)
            move(0.26f, 0.66f); line(0.12f, 0.40f); line(0.05f, 0.31f)
            move(0.58f, 0.38f); line(0.46f, 0.19f); line(0.50f, 0.05f)
            move(0.76f, 0.28f); line(0.87f, 0.54f); line(0.96f, 0.61f)
            move(0.36f, 0.72f); line(0.64f, 0.85f); line(0.72f, 0.96f)
            move(0.42f, 0.63f); line(0.61f, 0.56f); line(0.70f, 0.39f)
        }
        GeologyMotif.CRYSTAL -> {
            move(0.32f, 0.89f); line(0.32f, 0.30f); line(0.51f, 0.04f)
            line(0.70f, 0.30f); line(0.70f, 0.89f); line(0.51f, 0.97f); path.close()
            move(0.51f, 0.04f); line(0.51f, 0.97f)
            move(0.32f, 0.30f); line(0.51f, 0.43f); line(0.70f, 0.30f)
            move(0.32f, 0.87f); line(0.12f, 0.76f); line(0.09f, 0.44f)
            line(0.21f, 0.24f); line(0.32f, 0.37f)
            move(0.70f, 0.88f); line(0.91f, 0.73f); line(0.94f, 0.46f)
            line(0.81f, 0.31f); line(0.70f, 0.48f)
        }
        GeologyMotif.FOLDS -> {
            for (i in 0..4) {
                val base = 0.16f + i * 0.14f
                move(0.02f, base)
                curve(0.24f, base + 0.09f, 0.27f, base - 0.14f, 0.49f, base - 0.14f)
                curve(0.65f, base - 0.14f, 0.72f, base + 0.16f, 0.98f, base + 0.10f)
            }
        }
    }
    return path
}

/** Foreground navigation glyphs, drawn at icon size rather than used as wallpaper. */
internal enum class FieldGlyph {
    WAYPOINT, LITHOLOGY, MINERAL, STRUCTURE, FAULT, SAMPLE, DRILL, PROJECT, EXPORT
}

internal fun glyphForSection(section: Int): FieldGlyph = when (section) {
    1 -> FieldGlyph.WAYPOINT
    2 -> FieldGlyph.LITHOLOGY
    3 -> FieldGlyph.MINERAL
    4 -> FieldGlyph.STRUCTURE
    5 -> FieldGlyph.FAULT
    6 -> FieldGlyph.SAMPLE
    7 -> FieldGlyph.DRILL
    else -> FieldGlyph.WAYPOINT
}

@Composable
internal fun GeologyGlyph(glyph: FieldGlyph, tint: Color, modifier: Modifier = Modifier.size(24.dp)) {
    Canvas(modifier) {
        val side = minOf(size.width, size.height)
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        fun x(v: Float) = left + v * side
        fun y(v: Float) = top + v * side
        val path = Path()
        fun move(a: Float, b: Float) = path.moveTo(x(a), y(b))
        fun line(a: Float, b: Float) = path.lineTo(x(a), y(b))
        fun curve(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) =
            path.cubicTo(x(a), y(b), x(c), y(d), x(e), y(f))
        val stroke = Stroke(width = 1.65.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (glyph) {
            FieldGlyph.WAYPOINT -> {
                move(0.50f, 0.94f)
                curve(0.43f, 0.83f, 0.19f, 0.55f, 0.19f, 0.39f)
                curve(0.19f, 0.20f, 0.32f, 0.09f, 0.50f, 0.09f)
                curve(0.68f, 0.09f, 0.81f, 0.20f, 0.81f, 0.39f)
                curve(0.81f, 0.55f, 0.57f, 0.83f, 0.50f, 0.94f)
                path.close()
                drawCircle(tint, side * 0.105f, Offset(x(0.50f), y(0.39f)), style = stroke)
            }
            FieldGlyph.LITHOLOGY -> {
                move(0.10f, 0.26f); line(0.37f, 0.11f); line(0.90f, 0.25f)
                line(0.64f, 0.42f); path.close()
                move(0.10f, 0.49f); line(0.64f, 0.65f); line(0.90f, 0.48f)
                move(0.10f, 0.73f); line(0.64f, 0.89f); line(0.90f, 0.72f)
                move(0.10f, 0.26f); line(0.10f, 0.73f)
                move(0.64f, 0.42f); line(0.64f, 0.89f)
                move(0.90f, 0.25f); line(0.90f, 0.72f)
            }
            FieldGlyph.MINERAL -> {
                move(0.51f, 0.07f); line(0.80f, 0.35f); line(0.72f, 0.86f)
                line(0.47f, 0.95f); line(0.20f, 0.78f); line(0.20f, 0.31f); path.close()
                move(0.51f, 0.07f); line(0.47f, 0.95f)
                move(0.20f, 0.31f); line(0.49f, 0.45f); line(0.80f, 0.35f)
            }
            FieldGlyph.STRUCTURE -> {
                // A conventional strike line with a perpendicular dip tick.
                move(0.14f, 0.23f); line(0.85f, 0.77f)
                move(0.48f, 0.49f); line(0.65f, 0.27f)
                drawCircle(tint.copy(alpha = 0.64f), side * 0.41f, Offset(x(0.5f), y(0.5f)), style = Stroke(width = 0.85.dp.toPx()))
            }
            FieldGlyph.FAULT -> {
                move(0.71f, 0.06f); line(0.31f, 0.94f)
                move(0.08f, 0.28f); line(0.57f, 0.28f)
                move(0.08f, 0.51f); line(0.46f, 0.51f)
                move(0.08f, 0.74f); line(0.36f, 0.74f)
                move(0.71f, 0.43f); line(0.92f, 0.43f)
                move(0.61f, 0.66f); line(0.92f, 0.66f)
                move(0.51f, 0.89f); line(0.92f, 0.89f)
            }
            FieldGlyph.SAMPLE -> {
                move(0.11f, 0.40f); line(0.36f, 0.12f); line(0.67f, 0.19f)
                line(0.88f, 0.48f); line(0.77f, 0.79f); line(0.38f, 0.91f)
                line(0.12f, 0.71f); path.close()
                move(0.11f, 0.40f); line(0.47f, 0.55f); line(0.67f, 0.19f)
                move(0.47f, 0.55f); line(0.38f, 0.91f)
            }
            FieldGlyph.DRILL -> {
                // Inclined borehole trace and the three intersected beds.
                move(0.10f, 0.31f); line(0.90f, 0.31f)
                move(0.10f, 0.57f); line(0.90f, 0.57f)
                move(0.10f, 0.83f); line(0.90f, 0.83f)
                move(0.31f, 0.08f); line(0.72f, 0.91f)
                move(0.22f, 0.13f); line(0.40f, 0.04f)
                move(0.59f, 0.85f); line(0.72f, 0.91f); line(0.75f, 0.76f)
            }
            FieldGlyph.PROJECT -> {
                // Folded field map with a contact trace.
                move(0.09f, 0.22f); line(0.36f, 0.09f); line(0.64f, 0.22f)
                line(0.91f, 0.09f); line(0.91f, 0.78f); line(0.64f, 0.91f)
                line(0.36f, 0.78f); line(0.09f, 0.91f); path.close()
                move(0.36f, 0.09f); line(0.36f, 0.78f)
                move(0.64f, 0.22f); line(0.64f, 0.91f)
                move(0.12f, 0.51f); curve(0.30f, 0.40f, 0.51f, 0.66f, 0.88f, 0.43f)
            }
            FieldGlyph.EXPORT -> {
                // A striped core log with an outward export arrow.
                move(0.11f, 0.09f); line(0.62f, 0.09f); line(0.62f, 0.91f)
                line(0.11f, 0.91f); path.close()
                move(0.11f, 0.28f); line(0.62f, 0.28f)
                move(0.11f, 0.50f); line(0.45f, 0.50f)
                move(0.11f, 0.72f); line(0.62f, 0.72f)
                move(0.49f, 0.50f); line(0.94f, 0.50f)
                move(0.78f, 0.34f); line(0.94f, 0.50f); line(0.78f, 0.66f)
            }
        }
        drawPath(path, tint, style = stroke)
    }
}

/** Tinted icon tile used as a visible component inside cards and section headings. */
@Composable
internal fun GeologyGlyphBadge(glyph: FieldGlyph, tint: Color, diameter: Dp = 34.dp) {
    Box(
        Modifier.size(diameter).clip(RoundedCornerShape(10.dp)).background(tint.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        GeologyGlyph(glyph, tint, Modifier.size(diameter * 0.64f))
    }
}

/** Higher-contrast foreground mark that changes with the selected theme. */
@Composable
internal fun ThemeGeologyIcon(motif: GeologyMotif, tint: Color, modifier: Modifier = Modifier.size(28.dp)) {
    Canvas(modifier) {
        val side = minOf(size.width, size.height) * 0.88f
        drawPath(
            motifPath(motif, (size.width - side) / 2f, (size.height - side) / 2f, side, side),
            tint,
            style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
