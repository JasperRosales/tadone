package com.tadone.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.tadone.*
import com.tadone.ai.DEFAULT_MODEL
import com.tadone.data.Db
import com.tadone.data.Keys

@Composable
fun SettingsScreen(s: AppState) {
    var aKey by remember { mutableStateOf(Db.get(Keys.GEMINI_KEY)) }
    var model by remember { mutableStateOf(Db.get(Keys.MODEL, DEFAULT_MODEL)) }
    var cKey by remember { mutableStateOf(Db.get(Keys.COMPOSIO_KEY)) }
    var cUser by remember { mutableStateOf(Db.get(Keys.COMPOSIO_USER, "default")) }
    var advanced by remember { mutableStateOf(false) }

    fun persist() {
        Db.set(Keys.GEMINI_KEY, aKey.trim()); Db.set(Keys.MODEL, model.trim().ifBlank { DEFAULT_MODEL })
        Db.set(Keys.COMPOSIO_KEY, cKey.trim()); Db.set(Keys.COMPOSIO_USER, cUser.trim().ifBlank { "default" })
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 28.dp, end = 28.dp, top = 24.dp, bottom = 110.dp).widthIn(max = 820.dp)) {
        ScreenTitle("Settings", "Everything stays on this computer in a local SQLite database.")
        Spacer(Modifier.height(20.dp))

        Card("Appearance", Icons.Rounded.Palette) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ThemeMode.entries.forEach { m ->
                    val on = s.themeMode == m
                    Column(Modifier.weight(1f).sheet(18.dp, if (on) Tone.raised else Tone.sheet, if (on) 6.dp else 0.dp, if (on) Tone.now else Tone.line)
                        .hoverTint(18.dp).pressable { s.setTheme(m) }.padding(10.dp)) {
                        Canvas(Modifier.fillMaxWidth().height(74.dp)) { themeThumb(m) }
                        Spacer(Modifier.height(8.dp))
                        Text(m.name, color = Tone.ink, style = MaterialTheme.typography.titleSmall)
                        Text(when (m) { ThemeMode.Day -> "Cream paper, bark ink"; ThemeMode.Night -> "Bark dark, amber glow"; ThemeMode.Auto -> "Night from 6 PM to 6 AM" },
                            color = Tone.inkFaint, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Card("Focus timer", Icons.Rounded.Timer) {
            var focusMin by remember { mutableStateOf(s.focus.focusMinutes()) }
            var breakMin by remember { mutableStateOf(s.focus.breakMinutes()) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Focus block", color = Tone.ink, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(110.dp))
                val opts = listOf(15, 25, 45, 50)
                Segmented(opts.map { "$it min" }, opts.indexOf(focusMin).coerceAtLeast(0), { focusMin = opts[it]; Db.set(Keys.FOCUS_MIN, "${opts[it]}") }, Modifier.width(340.dp))
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Break", color = Tone.ink, style = MaterialTheme.typography.titleSmall, modifier = Modifier.width(110.dp))
                val opts = listOf(5, 10, 15)
                Segmented(opts.map { "$it min" }, opts.indexOf(breakMin).coerceAtLeast(0), { breakMin = opts[it]; Db.set(Keys.BREAK_MIN, "${opts[it]}") }, Modifier.width(255.dp))
            }
            Spacer(Modifier.height(10.dp))
            Text("Start one from any task, or from the command palette. Focused minutes count toward your streak.", color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.height(16.dp))
        Card("Account", Icons.Rounded.AccountCircle) {
            if (cKey.isNotBlank()) Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.account.ifBlank { "Signed in with an API key" }, color = Tone.ink, style = MaterialTheme.typography.titleSmall)
                    Text("Connected apps: ${s.connections?.size ?: "…"}", color = Tone.inkSoft, style = MaterialTheme.typography.labelMedium)
                }
                SoftButton("Manage apps", Icons.Rounded.Apps) { s.screen = Screen.Apps }
                Spacer(Modifier.width(8.dp))
                SoftButton("Sign out", Icons.AutoMirrored.Rounded.Logout) { s.signOut() }
            } else {
                Text("You're using Tadone offline. Sign in to sync Classroom and connect apps.", color = Tone.inkSoft)
                Spacer(Modifier.height(10.dp))
                ClayButton("Sign in", Icons.AutoMirrored.Rounded.Login) { s.signOut() }
            }
        }
        Spacer(Modifier.height(16.dp))
        Card("AI (Gemini)", Icons.Rounded.AutoAwesome) {
            SectionLabel("Gemini API key")
            Row(verticalAlignment = Alignment.CenterVertically) {
                ClayField(aKey, { aKey = it }, "From aistudio.google.com/apikey", Modifier.weight(1f), secret = true)
                Spacer(Modifier.width(10.dp))
                if (!s.gettingGeminiKey) ClayButton(if (aKey.isBlank()) "Get a key" else "Get a new key", Icons.Rounded.Key) { s.getGeminiKey { k, m -> aKey = k; model = m } }
            }
            if (s.gettingGeminiKey) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth().well(16.dp).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    ThinkingDots(); Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("In AI Studio, click “Create API key”, then Copy.", color = Tone.ink, style = MaterialTheme.typography.titleSmall)
                        Text("Tadone picks the key up from your clipboard.", color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium)
                    }
                    QuietButton("Cancel", color = Tone.nowDeep) { s.cancelGeminiKey() }
                }
            }
            Spacer(Modifier.height(12.dp))
            SectionLabel("Model"); ClayField(model, { model = it }, DEFAULT_MODEL, Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(16.dp))
        Card("Notifications", Icons.Rounded.Notifications) {
            var deadlines by remember { mutableStateOf(Db.get(Keys.NOTIFY_DEADLINES, "1") == "1") }
            var classes by remember { mutableStateOf(Db.get(Keys.NOTIFY_CLASSES, "1") == "1") }
            var jobsDone by remember { mutableStateOf(Db.get(Keys.NOTIFY_JOBS, "1") == "1") }
            var sound by remember { mutableStateOf(Db.get(Keys.NOTIFY_SOUND, "1") == "1") }
            @Composable fun toggle(label: String, hint: String, on: Boolean, key: String, set: (Boolean) -> Unit) {
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(label, color = Tone.ink, style = MaterialTheme.typography.titleSmall)
                        Text(hint, color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium)
                    }
                    Switch(on, { set(it); Db.set(key, if (it) "1" else "0") }, colors = SwitchDefaults.colors(
                        checkedTrackColor = Tone.leaf, checkedThumbColor = Palette.Cream, uncheckedTrackColor = Tone.sunk, uncheckedThumbColor = Tone.inkFaint, uncheckedBorderColor = Tone.line))
                }
            }
            toggle("Deadlines", "24 hours and 1 hour before a task is due", deadlines, Keys.NOTIFY_DEADLINES) { deadlines = it }
            toggle("Classes", "10 minutes before a class on your Schedule", classes, Keys.NOTIFY_CLASSES) { classes = it }
            toggle("Background work", "When a sync, import or quiz finishes while Tadone is in the background", jobsDone, Keys.NOTIFY_JOBS) { jobsDone = it }
            toggle("Sound", "A different sound for deadlines, classes, finished work and problems", sound, Keys.NOTIFY_SOUND) { sound = it }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                SoftButton("Send a test notification", Icons.Rounded.NotificationsActive) { s.testNotification() }
                Spacer(Modifier.width(12.dp))
                Text("Preview sounds", color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium)
                listOf("Deadline" to "deadline", "Class" to "class", "Done" to "activity", "Problem" to "error").forEach { (label, kind) ->
                    QuietButton(label, color = Tone.nowDeep) { Thread { Sounds.play(kind, force = true) }.start() }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Card("Keyboard", Icons.Rounded.Keyboard) {
            listOf("Ctrl K" to "Search tasks, notes and classes, or run a command", "Ctrl N" to "New task", "Ctrl J" to "Ask Tadone",
                "Ctrl 1 to 7" to "Jump to a screen", "Ctrl Shift L" to "Switch Day and Night", "Esc" to "Close the panel on top").forEach { (k, v) ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(120.dp)) { KeyCap(k, Tone.inkSoft) }
                    Text(v, color = Tone.ink, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        QuietButton(if (advanced) "Hide advanced" else "Show advanced", if (advanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, Tone.leaf) { advanced = !advanced }
        if (advanced) Card("Composio (manual)", Icons.Rounded.Key) {
            SectionLabel("Composio API key"); ClayField(cKey, { cKey = it }, "Filled in by sign-in, or a project key from dashboard.composio.dev", Modifier.fillMaxWidth(), secret = true)
            Spacer(Modifier.height(10.dp))
            SectionLabel("Composio user id"); ClayField(cUser, { cUser = it }, "default", Modifier.fillMaxWidth())
        }
        Spacer(Modifier.height(20.dp))
        ClayButton("Save settings", Icons.Rounded.Check) { persist(); s.toast = "Settings saved"; s.refreshConnections() }
        Spacer(Modifier.height(12.dp))
        Text("Data folder: ${Db.dir.absolutePath}", color = Tone.inkFaint, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
internal fun Card(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().sheet(24.dp, elevation = 3.dp).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Tone.now, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, color = Tone.ink)
        }
        Spacer(Modifier.height(14.dp))
        content()
    }
}

/** Tiny picture of the app in each theme: rail, canvas, the olive Today card with its amber ring, and two rows. */
private fun DrawScope.themeThumb(m: ThemeMode) {
    fun paint(night: Boolean) {
        val canvas = if (night) mix(Palette.Bark, Color.Black, .52f) else mix(Palette.Cream, Color.White, .32f)
        val sheet = if (night) mix(Palette.Bark, Color.Black, .36f) else mix(Palette.Cream, Color.White, .72f)
        val rail = if (night) mix(Palette.Bark, Color.Black, .2f) else Palette.Bark
        val grove = Palette.Olive.darken(if (night) .55f else .38f)
        val r = CornerRadius(8.dp.toPx())
        drawRoundRect(canvas, cornerRadius = r)
        drawRoundRect(rail, size = Size(size.width * .14f, size.height), cornerRadius = r)
        val x0 = size.width * .2f; val w = size.width * .74f
        drawRoundRect(grove, Offset(x0, size.height * .1f), Size(w, size.height * .36f), CornerRadius(6.dp.toPx()))
        drawCircle(Palette.Amber, size.height * .1f, Offset(x0 + size.height * .2f, size.height * .28f), style = androidx.compose.ui.graphics.drawscope.Stroke(3.dp.toPx()))
        listOf(.56f, .76f).forEach { y -> drawRoundRect(sheet, Offset(x0, size.height * y), Size(w, size.height * .14f), CornerRadius(4.dp.toPx())) }
        drawCircle(Palette.Amber, 3.dp.toPx(), Offset(x0 + w - 8.dp.toPx(), size.height * .63f))
    }
    when (m) {
        ThemeMode.Day -> paint(false)
        ThemeMode.Night -> paint(true)
        ThemeMode.Auto -> {
            paint(false)
            clipPath(Path().apply { moveTo(size.width, 0f); lineTo(size.width, size.height); lineTo(0f, size.height); close() }) { paint(true) }
        }
    }
}
