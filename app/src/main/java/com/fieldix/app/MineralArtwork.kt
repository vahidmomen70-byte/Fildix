package com.fieldix.app

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp

/**
 * An original editorial illustration for a dedicated card, never wallpaper.
 * Muted flat-color shapes, mineral cross-sections and crystal facets.
 */
@Composable
internal fun MineralArtwork(motif: GeologyMotif, palette: ThemePalette, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val side = minOf(size.width, size.height)
        val left = (size.width - side) / 2f
        val top = (size.height - side) / 2f
        fun x(v: Float) = left + v * side
        fun y(v: Float) = top + v * side
        fun shade(f: Float): Color = lerp(palette.card, palette.accent, f)
        fun deep(f: Float): Color = lerp(palette.accent, palette.text, f)

        // Draw an angular filled facet in normalized coordinates.
        fun facet(color: Color, vararg p: Float) {
            val path = Path()
            path.moveTo(x(p[0]), y(p[1]))
            var i = 2
            while (i < p.size) {
                path.lineTo(x(p[i]), y(p[i + 1]))
                i += 2
            }
            path.close()
            drawPath(path, color)
        }

        when (motif) {
            GeologyMotif.CONTOURS -> {
                // Asymmetric polished agate / malachite cross-section, broad solid bands.
                val colors = listOf(deep(0.20f), shade(0.78f), shade(0.38f), deep(0.09f), shade(0.56f), shade(0.13f))
                colors.forEachIndexed { i, color ->
                    val r = 0.40f - i * 0.061f
                    val cx = 0.49f + i * 0.012f
                    val cy = 0.51f - i * 0.008f
                    val path = Path().apply {
                        moveTo(x(cx - r), y(cy))
                        cubicTo(x(cx-r*1.1f),y(cy-r*0.50f),x(cx-r*0.48f),y(cy-r*1.04f),x(cx+r*0.19f),y(cy-r*0.96f))
                        cubicTo(x(cx+r*0.82f),y(cy-r*0.87f),x(cx+r*1.06f),y(cy-r*0.22f),x(cx+r*0.88f),y(cy+r*0.29f))
                        cubicTo(x(cx+r*0.61f),y(cy+r*0.86f),x(cx-r*0.09f),y(cy+r*1.06f),x(cx-r*0.56f),y(cy+r*0.71f))
                        cubicTo(x(cx-r*0.88f),y(cy+r*0.46f),x(cx-r*0.98f),y(cy+r*0.17f),x(cx-r),y(cy))
                        close()
                    }
                    drawPath(path,color)
                }
            }
            GeologyMotif.STRATA, GeologyMotif.FOLDS -> {
                // A sculptural circular cutaway with broad folded sediment bands.
                val boundary = Path().apply { addOval(Rect(x(0.10f),y(0.10f),x(0.90f),y(0.90f))) }
                drawPath(boundary, shade(0.20f))
                val colors = listOf(shade(0.38f),shade(0.66f),deep(0.06f),shade(0.45f),deep(0.28f))
                clipPath(boundary) {
                    colors.forEachIndexed { i, color ->
                        val b = 0.17f + i * 0.15f
                        val amplitude = if (motif == GeologyMotif.FOLDS) 0.31f else 0.13f
                        val path = Path().apply {
                            moveTo(x(0.0f), y(b+0.04f))
                            cubicTo(x(0.28f),y(b-amplitude),x(0.46f),y(b-amplitude),x(0.61f),y(b+0.03f))
                            cubicTo(x(0.76f),y(b+0.15f),x(0.89f),y(b+0.06f),x(1f),y(b-0.03f))
                            lineTo(x(1f),y(1.1f)); lineTo(x(0f),y(1.1f)); close()
                        }
                        drawPath(path,color)
                    }
                }
            }
            GeologyMotif.CRYSTAL -> {
                // Three angular crystal prisms in a compact museum-poster composition.
                facet(shade(0.36f), 0.13f,0.70f,0.18f,0.38f,0.35f,0.25f,0.45f,0.48f,0.38f,0.82f,0.23f,0.86f)
                facet(shade(0.62f), 0.18f,0.38f,0.35f,0.25f,0.31f,0.53f,0.23f,0.86f,0.13f,0.70f)
                facet(deep(0.08f), 0.35f,0.25f,0.45f,0.48f,0.38f,0.82f,0.23f,0.86f,0.31f,0.53f)
                facet(shade(0.55f), 0.41f,0.82f,0.40f,0.30f,0.57f,0.08f,0.73f,0.29f,0.73f,0.80f,0.57f,0.91f)
                facet(shade(0.20f), 0.40f,0.30f,0.57f,0.08f,0.57f,0.38f,0.41f,0.82f)
                facet(deep(0.14f), 0.57f,0.08f,0.73f,0.29f,0.73f,0.80f,0.57f,0.91f,0.57f,0.38f)
                facet(shade(0.35f), 0.70f,0.78f,0.76f,0.43f,0.86f,0.30f,0.91f,0.48f,0.86f,0.83f)
                facet(deep(0.05f), 0.86f,0.30f,0.91f,0.48f,0.86f,0.83f,0.79f,0.87f,0.82f,0.53f)
            }
            GeologyMotif.FAULT -> {
                // Graphic cut section, with displaced beds and a clearly separated fault plane.
                val tones=listOf(shade(0.26f),shade(0.53f),deep(0.04f),shade(0.74f))
                tones.forEachIndexed { i,color ->
                    val y0=0.12f+i*0.17f
                    facet(color,0.12f,y0+0.13f,0.55f-i*0.045f,y0,0.50f-i*0.045f,y0+0.16f,0.12f,y0+0.29f)
                    facet(color,0.66f-i*0.045f,y0+0.13f,0.88f,y0+0.06f,0.88f,y0+0.22f,0.61f-i*0.045f,y0+0.29f)
                }
            }
            GeologyMotif.VEINS -> {
                // Modular, faceted pyrite-like geometry with restrained metallic hues.
                fun cube(cx: Float, cy: Float, r: Float) {
                    facet(shade(0.44f),cx,cy-r,cx+r,cy-r*0.43f,cx,cy+r*0.12f,cx-r,cy-r*0.43f)
                    facet(deep(0.12f),cx-r,cy-r*0.43f,cx,cy+r*0.12f,cx,cy+r,cx-r,cy+r*0.44f)
                    facet(shade(0.83f),cx,cy+r*0.12f,cx+r,cy-r*0.43f,cx+r,cy+r*0.44f,cx,cy+r)
                }
                cube(0.34f,0.54f,0.23f)
                cube(0.65f,0.36f,0.20f)
                cube(0.65f,0.70f,0.19f)
                drawCircle(shade(0.72f),side*0.024f,Offset(x(0.23f),y(0.26f)))
            }
        }
    }
}
