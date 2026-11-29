package com.tadone.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tadone.AppState
import com.tadone.Screen

private val ITEM_H = 58.dp

private fun iconFor(s: Screen): ImageVector = when (s) {
    Screen.Tasks -> Icons.Rounded.WbSunny
    Screen.Classes -> Icons.Rounded.School
    Screen.Schedule -> Icons.Rounded.CalendarMonth
    Screen.Notes -> Icons.Rounded.EditNote
    Screen.Apps -> Icons.Rounded.Apps
    Screen.Inbox -> Icons.Rounded.Notifications
    Screen.Settings -> Icons.Rounded.Settings
}

/** Bark navigation rail: the app's wooden spine. An amber thumb slides to the open screen. */
@Composable
fun Rail(s: AppState) {
    Column(
        Modifier.width(84.dp).fillMaxHeight().background(Tone.bark).padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Logo(s)
        Spacer(Modifier.height(20.dp))
        val items = Screen.entries.filter { it != Screen.Settings }
        val idx = items.indexOf(s.screen)
        val y by animateDpAsState(ITEM_H * idx.coerceAtLeast(0), spring(.75f, 380f))
        val thumb by animateFloatAsState(if (idx >= 0) 1f else 0f)
        Box(Modifier.width(68.dp)) {
            Box(Modifier.offset(y = y).fillMaxWidth().height(ITEM_H).padding(vertical = 2.dp)
                .graphicsLayer { alpha = thumb; scaleX = .8f + .2f * thumb; scaleY = scaleX }.clay(Tone.now, 18.dp, 8.dp))
            Column { items.forEach { scr -> NavItem(scr, s.screen == scr, if (scr == Screen.Inbox) s.unread else 0) { s.screen = scr } } }
        }
        Spacer(Modifier.weight(1f))
        IconAction(if (Tone.dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            if (Tone.dark) "Switch to Day (Ctrl+Shift+L)" else "Switch to Night (Ctrl+Shift+L)", tint = Palette.Cream.copy(.7f), size = 40) { s.toggleTheme() }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.width(68.dp)) {
            val on = s.screen == Screen.Settings
            Box(Modifier.matchParentSize().padding(vertical = 2.dp).background(if (on) Palette.Cream.copy(.14f) else Color.Transparent, RoundedCornerShape(18.dp)))
            NavItem(Screen.Settings, false, 0, dim = !on) { s.screen = Screen.Settings }
        }
    }
}

@Composable
private fun Logo(s: AppState) {
    val (src, hovered) = rememberHover()
    val tilt by animateFloatAsState(if (hovered.value) 1f else 0f, spring(.4f, 200f))
    Box(
        Modifier.size(46.dp).hoverable(src)
            .graphicsLayer { rotationY = -16f * tilt; rotationX = 8f * tilt; cameraDistance = 8f * density }
            .softShadow(14.dp, 8.dp).pressable { s.screen = Screen.Tasks },
        contentAlignment = Alignment.Center,
    ) {
        TadoneLogo(46.dp)
    }
}

@Composable
private fun NavItem(screen: Screen, selected: Boolean, badge: Int, dim: Boolean = true, onClick: () -> Unit) {
    val (src, hovered) = rememberHover()
    val fg by animateColorAsState(
        when { selected -> Tone.onNow; hovered.value -> Palette.Cream; dim -> Palette.Cream.copy(.62f); else -> Palette.Cream }
    )
    Column(
        Modifier.fillMaxWidth().height(ITEM_H).hoverable(src).pressable(onClick),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Box {
            Icon(iconFor(screen), screen.label, tint = fg, modifier = Modifier.size(22.dp))
            if (badge > 0) Text(if (badge > 9) "9+" else "$badge", color = Color.White, fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = 11.dp, y = (-7).dp)
                    .background(Palette.Rust, RoundedCornerShape(50)).padding(horizontal = 5.dp, vertical = 1.dp))
        }
        Spacer(Modifier.height(3.dp))
        Text(screen.label, color = fg, style = MaterialTheme.typography.labelSmall, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
    }
}
