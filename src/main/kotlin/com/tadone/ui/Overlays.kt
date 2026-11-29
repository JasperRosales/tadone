package com.tadone.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tadone.AppState
import com.tadone.FocusPhase

/** One pill per running job (up to 3), so parallel work stays visible. */
@Composable
fun ActivityPills(labels: List<String>, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.take(3).forEach { text ->
            key(text) {
                val shown = remember { MutableTransitionState(false).apply { targetState = true } }
                AnimatedVisibility(shown, enter = slideInVertically { -it } + fadeIn()) {
                    Row(Modifier.clay(Tone.bark, 50.dp, 12.dp).padding(horizontal = 16.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        ThinkingDots(Palette.Amber); Spacer(Modifier.width(8.dp))
                        Text(text, color = Palette.Cream, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
        if (labels.size > 3) Text("${labels.size - 3} more running", color = Tone.inkSoft, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.sheet(50.dp).padding(horizontal = 12.dp, vertical = 5.dp))
    }
}

/** Toasts queue up; each shows a thin amber line that runs out with its time. */
@Composable
fun Toast(s: AppState, modifier: Modifier) {
    val current = s.toasts.firstOrNull()
    val life = remember { Animatable(0f) }
    LaunchedEffect(current?.first) {
        if (current != null) {
            life.snapTo(0f)
            life.animateTo(1f, tween(if (s.toasts.size > 1) 2400 else 3400, easing = LinearEasing))
            s.toast = null
        }
    }
    AnimatedVisibility(current != null, modifier, enter = slideInVertically { it } + fadeIn() + scaleIn(initialScale = .85f), exit = fadeOut() + slideOutVertically { it }) {
        Column(Modifier.widthIn(max = 560.dp).width(IntrinsicSize.Max).clay(Tone.bark, 18.dp, 14.dp).clip(RoundedCornerShape(18.dp))) {
            Row(Modifier.padding(start = 14.dp, end = 8.dp, top = 10.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = Palette.Amber, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(10.dp))
                Text(s.toast ?: "", color = Palette.Cream, style = MaterialTheme.typography.labelLarge, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                Spacer(Modifier.width(6.dp))
                Box(Modifier.size(26.dp).hoverTint(50.dp, Palette.Cream.copy(.12f)).pressable { s.toast = null }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Close, "Dismiss", tint = Palette.Cream.copy(.6f), modifier = Modifier.size(15.dp))
                }
            }
            Box(Modifier.fillMaxWidth(1f - life.value).height(2.dp).background(Palette.Amber.copy(.8f)))
        }
    }
}

/** Floating focus timer: a ring that empties as the block runs, with pause and stop. */
@Composable
fun FocusDock(s: AppState, modifier: Modifier) {
    val f = s.focus
    AnimatedVisibility(f.active, modifier, enter = slideInVertically { it } + fadeIn(), exit = slideOutVertically { it } + fadeOut()) {
        val brk = f.phase == FocusPhase.Break
        val ring = if (brk) Palette.Olive.lighten(.3f) else Palette.Amber
        Row(Modifier.clay(Tone.bark, 26.dp, 16.dp).padding(start = 10.dp, end = 10.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(1f - f.progress, 46.dp, 5.dp, ring, Palette.Cream.copy(.14f)) {
                Box(Modifier.size(34.dp).pressable { f.togglePause() }, contentAlignment = Alignment.Center) {
                    Icon(if (f.paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, if (f.paused) "Resume" else "Pause", tint = Palette.Cream, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.widthIn(min = 110.dp, max = 220.dp)) {
                Text(if (brk) "Break" else if (f.paused) "Paused" else "Focusing", color = ring, style = MaterialTheme.typography.labelMedium)
                Text(f.clock, color = Palette.Cream, style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"))
                if (f.title.isNotBlank()) Text(f.title, color = Palette.Cream.copy(.6f), style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(6.dp))
            IconAction(Icons.Rounded.Stop, if (brk) "Skip break" else "End session", tint = Palette.Cream.copy(.75f), size = 34) { f.stop(); s.reload() }
        }
    }
}

/** A small "Ctrl K" style search trigger for screen headers. */
@Composable
fun SearchTrigger(s: AppState, modifier: Modifier = Modifier) {
    Row(modifier.well(50.dp).hoverTint(50.dp).pressable { s.paletteOpen = true }.padding(start = 12.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Search, null, tint = Tone.inkFaint, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text("Search or jump to…", color = Tone.inkFaint, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(14.dp))
        KeyCap("Ctrl K")
    }
}
