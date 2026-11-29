package com.tadone.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Set by jpackage launchers (the installed app); null when run from Gradle. */
val appVersion: String? get() = System.getProperty("jpackage.app-version")

/**
 * Launch screen: the tile settles in, the mark writes itself (stem, check, crossbar), the wordmark follows.
 * One sequence, then stillness while a thin amber line tracks loading.
 */
@Composable
fun Splash(progress: Float, status: String) {
    val appear = remember { Animatable(0f) }
    val write = remember { Animatable(0f) }
    val word = remember { Animatable(0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(.75f, 160f)) }
    LaunchedEffect(Unit) { write.animateTo(1f, tween(950, delayMillis = 180, easing = FastOutSlowInEasing)) }
    LaunchedEffect(Unit) { word.animateTo(1f, tween(520, delayMillis = 760, easing = EaseOutCubic)) }
    val bar by animateFloatAsState(progress, tween(500, easing = FastOutSlowInEasing))
    val cream = Palette.Cream
    val bg = Palette.Bark.darken(.42f)

    Box(Modifier.fillMaxSize().padding(16.dp).softShadow(26.dp, 20.dp).clip(RoundedCornerShape(26.dp)).background(bg)) {
        // a low amber glow behind the logo, like light at the end of the day
        Canvas(Modifier.matchParentSize()) {
            val c = Offset(size.width / 2, size.height * .40f); val r = size.width * .55f
            drawCircle(Brush.radialGradient(listOf(Palette.Amber.copy(.20f * appear.value), Color.Transparent), c, r), r, c)
        }
        Column(Modifier.align(Alignment.Center).padding(bottom = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TadoneLogo(92.dp, Modifier.graphicsLayer {
                val k = appear.value
                alpha = k.coerceIn(0f, 1f); scaleX = .88f + .12f * k; scaleY = scaleX; translationY = (1 - k) * 14.dp.toPx()
            }, draw = write.value)
            Spacer(Modifier.height(22.dp))
            Text("tadone", color = cream, style = MaterialTheme.typography.displayLarge.copy(fontSize = 42.sp, letterSpacing = (-1.3).sp),
                modifier = Modifier.graphicsLayer { alpha = word.value; translationY = (1 - word.value) * 10.dp.toPx() })
            Text("Your magic task helper", color = cream.copy(.55f), style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.graphicsLayer { alpha = word.value })
        }
        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(status, color = cream.copy(.5f), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            appVersion?.let { Text("v$it", color = cream.copy(.35f), style = MaterialTheme.typography.labelMedium) }
        }
        Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(3.dp).background(cream.copy(.07f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(bar.coerceIn(0f, 1f)).background(Brush.horizontalGradient(listOf(Palette.Amber.darken(.1f), Palette.Amber.lighten(.15f)))))
        }
    }
}
