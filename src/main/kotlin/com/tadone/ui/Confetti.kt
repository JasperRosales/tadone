package com.tadone.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** The one celebration in the app: finishing a task throws a handful of palette-coloured confetti from its checkbox. */
object Confetti {
    data class Burst(val id: Long, val at: Offset, val seed: Int)
    val bursts = mutableStateListOf<Burst>()
    private var seq = 0L
    fun burst(at: Offset) { if (at != Offset.Zero && bursts.size < 6) bursts += Burst(++seq, at, Random.nextInt()) }
}

private class Bit(val angle: Float, val speed: Float, val spin: Float, val color: Color, val w: Float, val h: Float, val round: Boolean)

/** Full-window layer (placed at the root so checkbox positions line up). */
@Composable
fun ConfettiLayer(modifier: Modifier = Modifier) {
    Box(modifier) { Confetti.bursts.toList().forEach { b -> key(b.id) { BurstView(b) } } }
}

@Composable
private fun BurstView(b: Confetti.Burst) {
    val t = remember { Animatable(0f) }
    LaunchedEffect(b.id) { t.animateTo(1f, tween(1250, easing = LinearEasing)); Confetti.bursts.remove(b) }
    val colors = listOf(Palette.Amber, Palette.Olive, Palette.Cream, Palette.Amber.lighten(.4f), Palette.Olive.lighten(.35f), Palette.Bark.lighten(.25f))
    val bits = remember(b.id) {
        val r = Random(b.seed)
        List(36) {
            Bit(
                angle = (-PI / 2 + (r.nextFloat() - .5f) * PI * 1.35).toFloat(),
                speed = 380f + r.nextFloat() * 560f,
                spin = (r.nextFloat() - .5f) * 900f,
                color = colors[r.nextInt(colors.size)],
                w = 5f + r.nextFloat() * 6f, h = 3f + r.nextFloat() * 4f, round = r.nextFloat() < .35f,
            )
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val sec = t.value * 1.25f
        val fade = (1f - t.value * t.value).coerceIn(0f, 1f)
        val travel = (1f - exp(-3.2f * sec)) / 3.2f
        bits.forEach { p ->
            val x = b.at.x + cos(p.angle) * p.speed * travel * density / 1.5f
            val y = b.at.y + sin(p.angle) * p.speed * travel * density / 1.5f + 520f * sec * sec * density / 1.5f
            val c = p.color.copy(alpha = fade)
            rotate(p.spin * sec, Offset(x, y)) {
                if (p.round) drawCircle(c, p.w * .45f * density, Offset(x, y))
                else drawRoundRect(c, Offset(x - p.w * density / 2, y - p.h * density / 2), Size(p.w * density, p.h * density), CornerRadius(1.5f * density))
            }
        }
    }
}
