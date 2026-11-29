package com.tadone.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin

/**
 * The Tadone mark: a lowercase "t" whose stem sweeps up into a check. One continuous stroke plus a crossbar.
 * All coordinates are in a unit square; the same numbers drive the in-app logo, the PNG/ICO icons and the SVG.
 */
object LogoGeometry {
    /** Drawn in a raw unit square, then centred in the tile at [SCALE] so the mark has room to breathe. */
    private const val SCALE = .80f
    private const val DX = -.033f
    private const val DY = .055f
    private fun fit(x: Float, y: Float) = Offset(.5f + (x + DX - .5f) * SCALE, .5f + (y + DY - .5f) * SCALE)

    const val STROKE = .132f * SCALE
    val stemTop = fit(.392f, .125f)
    val vertex = fit(.458f, .775f)
    val tickTip = fit(.808f, .345f)
    val barStart = fit(.258f, .418f)
    val barEnd = fit(.548f, .418f)
    /** How far before/after the vertex the stroke starts rounding: a soft foot, so it reads as a "t" first. */
    val CORNER = .185f * SCALE

    private fun towards(a: Offset, b: Offset, d: Float): Offset { val v = b - a; return a + v * (d / v.getDistance()) }
    val cornerIn get() = towards(vertex, stemTop, CORNER)
    val cornerOut get() = towards(vertex, tickTip, CORNER)

    /** Superellipse tile (n = 5) as polygon points, like a continuous-corner app icon. */
    fun tile(steps: Int = 120, n: Double = 5.0): List<Offset> = (0 until steps).map { i ->
        val t = 2 * Math.PI * i / steps
        val c = cos(t); val s = sin(t)
        Offset((.5 + .5 * sign(c) * abs(c).pow(2 / n)).toFloat(), (.5 + .5 * sign(s) * abs(s).pow(2 / n)).toFloat())
    }

    /** The mark as SVG path data in a [size] box. */
    fun svgPaths(size: Float, x0: Float = 0f, y0: Float = 0f): Pair<String, String> {
        fun f(o: Offset) = "%.2f %.2f".format(x0 + o.x * size, y0 + o.y * size)
        val stroke = "M ${f(stemTop)} L ${f(cornerIn)} Q ${f(vertex)} ${f(cornerOut)} L ${f(tickTip)}"
        val bar = "M ${f(barStart)} L ${f(barEnd)}"
        return stroke to bar
    }
}

private fun DrawScope.scaled(o: Offset, inset: Float, side: Float) = Offset(inset + o.x * side, inset + o.y * side)

/** Draws the mark. [draw] runs 0 → 1 to write it: stem and check first, then the crossbar. */
fun DrawScope.drawMark(ink: Color, draw: Float = 1f, inset: Float = 0f) {
    val side = size.minDimension - inset * 2
    val g = LogoGeometry
    val stroke = Stroke(g.STROKE * side, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val main = Path().apply {
        scaled(g.stemTop, inset, side).let { moveTo(it.x, it.y) }
        scaled(g.cornerIn, inset, side).let { lineTo(it.x, it.y) }
        val v = scaled(g.vertex, inset, side); val o = scaled(g.cornerOut, inset, side)
        quadraticTo(v.x, v.y, o.x, o.y)
        scaled(g.tickTip, inset, side).let { lineTo(it.x, it.y) }
    }
    val a = (draw / .72f).coerceIn(0f, 1f)
    val b = ((draw - .62f) / .38f).coerceIn(0f, 1f)
    if (a >= 1f) drawPath(main, ink, style = stroke)
    else if (a > 0f) {
        val pm = PathMeasure().apply { setPath(main, false) }
        val seg = Path(); pm.getSegment(0f, pm.length * a, seg, true)
        drawPath(seg, ink, style = stroke)
    }
    if (b > 0f) {
        val s = scaled(g.barStart, inset, side); val e = scaled(g.barEnd, inset, side)
        drawLine(ink, s, s + (e - s) * b, g.STROKE * side, StrokeCap.Round)
    }
}

/** Draws the tile with the mark on it. */
fun DrawScope.drawLogoTile(tile: Color, ink: Color, draw: Float = 1f) {
    val pts = LogoGeometry.tile()
    val shape = Path().apply {
        pts.forEachIndexed { i, p -> val x = p.x * size.width; val y = p.y * size.height; if (i == 0) moveTo(x, y) else lineTo(x, y) }
        close()
    }
    drawPath(shape, Brush.verticalGradient(listOf(tile.lighten(.07f), mix(tile, Palette.Bark, .1f))))
    // a hairline of light along the top edge, nothing glossy
    drawPath(shape, Brush.verticalGradient(0f to Color.White.copy(.22f), .12f to Color.Transparent), style = Stroke(size.minDimension * .012f))
    drawMark(ink, draw)
}

/** App logo: amber tile, cream mark. */
@Composable
fun TadoneLogo(size: Dp, modifier: Modifier = Modifier, tile: Color = Palette.Amber, ink: Color = Palette.Cream, draw: Float = 1f) {
    Canvas(modifier.size(size)) { drawLogoTile(tile, ink, draw) }
}

/** The mark on its own, for places that already have a background. */
@Composable
fun TadoneMark(size: Dp, color: Color, modifier: Modifier = Modifier, draw: Float = 1f) {
    Canvas(modifier.size(size)) { drawMark(color, draw) }
}

/** Logo + lowercase wordmark. */
@Composable
fun TadoneLockup(logo: Dp, text: TextUnit = 34.sp, color: Color = Tone.ink, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        TadoneLogo(logo)
        Spacer(Modifier.width(logo * .28f))
        Text("tadone", color = color, style = MaterialTheme.typography.displayLarge.copy(fontSize = text, letterSpacing = (-0.03f * text.value).sp))
    }
}
