package com.tadone

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.*
import com.tadone.data.Db
import com.tadone.ui.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Window-level keyboard shortcuts; App() installs the handler for its state. */
object Shortcuts { var handler: ((KeyEvent) -> Boolean)? = null }

fun main() = application {
    var ready by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf(.1f) }
    val icon = painterResource("tadone.png")
    // Windows / macOS notifications go through a tray icon; Linux uses notify-send (see Notifier).
    val useTray = remember { !System.getProperty("os.name").lowercase().contains("linux") && java.awt.SystemTray.isSupported() }
    if (useTray) {
        val trayState = rememberTrayState()
        Tray(icon, state = trayState, tooltip = "Tadone")
        LaunchedEffect(trayState) { Notifier.tray = { t, b -> trayState.sendNotification(Notification(t, b, Notification.Type.Info)) } }
    }

    if (!ready) {
        Window(
            onCloseRequest = ::exitApplication, title = "Tadone", icon = icon,
            undecorated = true, transparent = true, resizable = false, alwaysOnTop = true,
            state = rememberWindowState(position = WindowPosition(Alignment.Center), size = DpSize(520.dp, 360.dp)),
        ) {
            TadoneTheme { Splash(progress, when { progress < .5f -> "Opening your library…"; progress < 1f -> "Getting today ready…"; else -> "Ready" }) }
            LaunchedEffect(Unit) {
                withContext(Dispatchers.IO) { Db.init() }; progress = .55f
                delay(900); progress = .85f
                delay(900); progress = 1f
                delay(450); ready = true
            }
        }
    } else {
        Window(
            onCloseRequest = ::exitApplication, title = "Tadone", icon = icon,
            state = rememberWindowState(position = WindowPosition(Alignment.Center), size = DpSize(1280.dp, 820.dp)),
            onPreviewKeyEvent = { Shortcuts.handler?.invoke(it) ?: false },
        ) {
            window.minimumSize = java.awt.Dimension(1000, 660)
            var focused by remember { mutableStateOf(true) }
            DisposableEffect(window) {
                val l = object : java.awt.event.WindowAdapter() {
                    override fun windowGainedFocus(e: java.awt.event.WindowEvent?) { focused = true }
                    override fun windowLostFocus(e: java.awt.event.WindowEvent?) { focused = false }
                }
                window.addWindowFocusListener(l)
                onDispose { window.removeWindowFocusListener(l) }
            }
            TadoneTheme { App(focused) }
        }
    }
}

@Composable
fun App(focused: Boolean = true, state: AppState? = null) {
    val scope = rememberCoroutineScope()
    val s = state ?: remember { AppState(scope).apply { reload(); applyTheme() } }
    LaunchedEffect(focused) { s.windowFocused = focused }
    LaunchedEffect(Unit) { s.startReminders() }
    LaunchedEffect(s.signedIn) { if (s.signedIn) s.refreshConnections() }
    DisposableEffect(s) {
        Shortcuts.handler = { handleKey(s, it) }
        onDispose { Shortcuts.handler = null }
    }
    val enter = remember { Animatable(0f) }
    LaunchedEffect(Unit) { enter.animateTo(1f, spring(.8f, 120f)) }

    Box(Modifier.fillMaxSize()) {
        Backdrop(Modifier.matchParentSize())
        if (!s.signedIn) SignInScreen(s) else Row(Modifier.fillMaxSize().graphicsLayer { alpha = enter.value; scaleX = .97f + .03f * enter.value; scaleY = scaleX }) {
            Rail(s)
            Box(Modifier.weight(1f).fillMaxHeight()) {
                AnimatedContent(s.screen, transitionSpec = {
                    (fadeIn(tween(240)) + slideInVertically(tween(300, easing = FastOutSlowInEasing)) { 28 }) togetherWith fadeOut(tween(120))
                }) { scr ->
                    when (scr) {
                        Screen.Tasks -> TasksScreen(s)
                        Screen.Classes -> ClassesScreen(s)
                        Screen.Schedule -> ScheduleScreen(s)
                        Screen.Notes -> NotesScreen(s)
                        Screen.Apps -> AppsScreen(s)
                        Screen.Inbox -> InboxScreen(s)
                        Screen.Settings -> SettingsScreen(s)
                    }
                }
            }
        }
        if (s.signedIn) {
            FocusDock(s, Modifier.align(Alignment.BottomStart).padding(start = 108.dp, bottom = 24.dp))
            AssistantBubble(s, Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 24.dp))
        }
        ActivityPills(s.jobs.values.filter { it.isNotBlank() }, Modifier.align(Alignment.TopCenter).padding(top = 14.dp))
        Toast(s, Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp))
        if (s.signedIn) CommandPalette(s)
        ConfettiLayer(Modifier.matchParentSize())
    }
}

/** Ctrl+K palette, Ctrl+N new task, Ctrl+J assistant, Ctrl+Shift+L theme, Ctrl+1…7 screens, Esc closes the top layer. */
private fun handleKey(s: AppState, e: KeyEvent): Boolean {
    if (e.type != KeyEventType.KeyDown || !s.signedIn) return false
    val ctrl = e.isCtrlPressed || e.isMetaPressed
    val digits = listOf(Key.One, Key.Two, Key.Three, Key.Four, Key.Five, Key.Six, Key.Seven)
    return when {
        ctrl && e.key == Key.K -> { s.paletteOpen = !s.paletteOpen; true }
        ctrl && e.key == Key.N -> { s.paletteOpen = false; s.screen = Screen.Tasks; s.focusComposer = true; true }
        ctrl && e.key == Key.J -> { s.assistantOpen = !s.assistantOpen; if (s.assistantOpen) s.assistantUnread = false; true }
        ctrl && e.isShiftPressed && e.key == Key.L -> { s.toggleTheme(); true }
        ctrl && e.key in digits -> { s.paletteOpen = false; s.screen = Screen.entries[digits.indexOf(e.key)]; true }
        e.key == Key.Escape -> when {
            s.paletteOpen -> { s.paletteOpen = false; true }
            s.assistantOpen -> { s.assistantOpen = false; true }
            s.screen == Screen.Tasks && s.selectedId != null -> { s.selectedId = null; true }
            else -> false
        }
        else -> false
    }
}
