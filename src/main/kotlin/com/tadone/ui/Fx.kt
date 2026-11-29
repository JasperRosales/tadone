package com.tadone.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

/** Raised "clay" surface: warm layered shadow, light from the top and a soft rim. For primary actions and hero moments. */
fun Modifier.clay(color: Color, radius: Dp = 22.dp, elevation: Dp = 14.dp): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    val rim = if (Tone.dark) Color.White.copy(.10f) else Color.White.copy(.55f)
    this.softShadow(radius, elevation)
        .background(Brush.verticalGradient(listOf(color.lighten(if (Tone.dark) .06f else .12f), color, mix(color, Tone.shadow, .07f))), shape)
        .border(1.dp, Brush.verticalGradient(listOf(rim, Color.Transparent, Tone.shadow.copy(.10f))), shape)
}

/**
 * Warm blurred shadow drawn behind a rounded shape: a wide ambient layer plus a tight contact layer.
 * Hand-drawn instead of Modifier.shadow, whose spot-shadow cut-out pokes out beside large cards.
 */
fun Modifier.softShadow(radius: Dp, elevation: Dp, strength: Float = 1f): Modifier = composed {
    if (elevation <= 0.dp) return@composed this
    val base = if (Tone.dark) Color.Black.copy(.55f * strength) else Palette.Bark.copy(.20f * strength)
    this.drawBehind {
        val e = elevation.toPx(); val r = radius.toPx()
        drawIntoCanvas { c ->
            val p = Paint()
            listOf(Triple(.45f, .9f, .55f), Triple(.12f, .25f, .6f)).forEach { (dy, blur, a) ->
                p.color = base.copy(alpha = base.alpha * a)
                p.asFrameworkPaint().maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, (e * blur).coerceAtLeast(.6f))
                c.drawRoundRect(0f, e * dy, size.width, size.height + e * dy, r, r, p)
            }
        }
    }
}

/** Quiet surface for content: flat fill, hairline edge and a low warm shadow. */
fun Modifier.sheet(radius: Dp = 22.dp, color: Color? = null, elevation: Dp = 2.dp, edge: Color? = null): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    this.softShadow(radius, elevation, .7f)
        .background(color ?: Tone.sheet, shape)
        .border(1.dp, edge ?: Tone.line, shape)
}

/** Inset well for inputs and tracks. */
fun Modifier.well(radius: Dp = 14.dp, edge: Color? = null): Modifier = composed {
    val shape = RoundedCornerShape(radius)
    this.background(Tone.sunk, shape).border(1.dp, edge ?: Tone.line, shape)
}

/** Squishy press feedback plus a hand cursor for any clickable. */
fun Modifier.pressable(onClick: () -> Unit): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val s by animateFloatAsState(if (pressed) .95f else 1f, spring(.45f, 700f))
    this.graphicsLayer { scaleX = s; scaleY = s }.pointerHoverIcon(PointerIcon.Hand).clickable(src, null, onClick = onClick)
}

/** Background tint while hovered (rows, list items). */
fun Modifier.hoverTint(radius: Dp = 14.dp, tint: Color? = null): Modifier = composed {
    val src = remember { MutableInteractionSource() }
    val hovered by src.collectIsHoveredAsState()
    val a by animateFloatAsState(if (hovered) 1f else 0f, tween(140))
    val c = tint ?: Tone.hover
    this.hoverable(src).background(c.copy(c.alpha * a), RoundedCornerShape(radius))
}

@Composable
fun rememberHover(): Pair<MutableInteractionSource, State<Boolean>> {
    val src = remember { MutableInteractionSource() }
    return src to src.collectIsHoveredAsState()
}

/** Card that tilts toward the cursor in 3D and lifts slightly on hover. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Tilt3D(modifier: Modifier = Modifier, maxDeg: Float = 5f, content: @Composable BoxScope.() -> Unit) {
    var size by remember { mutableStateOf(IntSize.Zero) }
    var tgt by remember { mutableStateOf(Offset.Zero) }
    var hover by remember { mutableStateOf(false) }
    val spec = spring<Float>(dampingRatio = .6f, stiffness = 160f)
    val rx by animateFloatAsState(-tgt.y * maxDeg, spec)
    val ry by animateFloatAsState(tgt.x * maxDeg, spec)
    val lift by animateFloatAsState(if (hover) 1.012f else 1f, spec)
    Box(
        modifier
            .onSizeChanged { size = it }
            .onPointerEvent(PointerEventType.Enter) { hover = true }
            .onPointerEvent(PointerEventType.Exit) { hover = false; tgt = Offset.Zero }
            .onPointerEvent(PointerEventType.Move) {
                val p = it.changes.first().position
                if (size.width > 0) tgt = Offset((p.x / size.width - .5f) * 2f, (p.y / size.height - .5f) * 2f)
            }
            .graphicsLayer { rotationX = rx; rotationY = ry; scaleX = lift; scaleY = lift; cameraDistance = 16f * density },
        content = content,
    )
}

/** Static golden-hour light behind everything: an amber glow top-right, olive low-left. No motion, so it costs nothing. */
@Composable
fun Backdrop(modifier: Modifier = Modifier) {
    val dark = Tone.dark
    Canvas(modifier) {
        drawRect(Tone.canvas)
        val r = size.maxDimension * .62f
        drawCircle(Brush.radialGradient(listOf(Palette.Amber.copy(if (dark) .16f else .20f), Color.Transparent), Offset(size.width * .92f, -size.height * .08f), r), r, Offset(size.width * .92f, -size.height * .08f))
        val r2 = size.maxDimension * .5f
        drawCircle(Brush.radialGradient(listOf(Palette.Olive.copy(if (dark) .14f else .13f), Color.Transparent), Offset(size.width * .05f, size.height * 1.05f), r2), r2, Offset(size.width * .05f, size.height * 1.05f))
    }
}

/** 3D sphere checkbox that pops, draws its tick and bursts confetti when a task is finished. */
@Composable
fun MagicCheck(checked: Boolean, onToggle: () -> Unit, dim: Dp = 28.dp, celebrate: Boolean = true) {
    val p by animateFloatAsState(if (checked) 1f else 0f, spring(.5f, 300f))
    val pop by animateFloatAsState(if (checked) 1f else .94f, spring(.3f, 500f))
    var rootCenter by remember { mutableStateOf(Offset.Zero) }
    val (src, hovered) = rememberHover()
    val base0 = if (Tone.dark) Palette.Bark.lighten(.12f) else Tone.sunk; val leaf = Tone.leaf; val shade = Tone.shadow; val ringC = Tone.inkFaint; val tick = Palette.Cream
    Box(
        Modifier.size(dim).onGloballyPositioned { rootCenter = it.boundsInRoot().center }
            .hoverable(src).graphicsLayer { scaleX = pop; scaleY = pop }
            .pressable { if (!checked && celebrate) Confetti.burst(rootCenter); onToggle() },
    ) {
        Canvas(Modifier.matchParentSize()) {
            val k = p.coerceIn(0f, 1f)
            val base = lerp(base0, leaf, k)
            val rad = size.minDimension / 2
            drawCircle(shade.copy(.22f), rad, center + Offset(0f, 2f))
            drawCircle(Brush.radialGradient(listOf(base.lighten(.42f), base, base.darken(.14f)), center - Offset(size.width * .18f, size.height * .2f), size.minDimension * .7f), rad)
            if (k < .5f) drawCircle(ringC.copy(if (hovered.value) .9f else .5f), rad - 1f, style = Stroke(1.5f))
            val path = Path().apply {
                moveTo(size.width * .29f, size.height * .52f)
                lineTo(size.width * .44f, size.height * .67f)
                lineTo(size.width * .73f, size.height * .37f)
            }
            val show = if (k > .01f) k else if (hovered.value) .999f else 0f
            if (show > 0f) {
                val m = PathMeasure().apply { setPath(path, false) }
                val seg = Path(); m.getSegment(0f, m.length * show, seg, true)
                drawPath(seg, if (k > .01f) tick else ringC.copy(.6f), style = Stroke(size.minDimension * .11f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/** Circular progress with a round cap; [content] sits in the middle. */
@Composable
fun ProgressRing(progress: Float, size: Dp, stroke: Dp, color: Color, track: Color, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), spring(.8f, 60f))
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = stroke.toPx()
            val inset = Offset(w / 2, w / 2)
            val arc = androidx.compose.ui.geometry.Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, inset, arc, style = Stroke(w))
            if (p > 0f) drawArc(color, -90f, 360f * p, false, inset, arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        content()
    }
}

/** Shimmering dots while the AI is thinking. */
@Composable
fun ThinkingDots(color: Color = Tone.now) {
    val t by rememberInfiniteTransition().animateFloat(0f, 1f, infiniteRepeatable(tween(1100, easing = LinearEasing)))
    Canvas(Modifier.size(40.dp, 14.dp)) {
        repeat(3) { i ->
            val ph = ((t - i * .18f) % 1f + 1f) % 1f
            val k = sin(ph * PI.toFloat()).coerceAtLeast(0f)
            drawCircle(color.copy(.35f + .65f * k), 3.6.dp.toPx() * (.7f + .4f * k), Offset(size.width * (.18f + i * .32f), size.height / 2 - 3f * k))
        }
    }
}
