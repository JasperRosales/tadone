package com.tadone.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tadone.*

private data class Cmd(val title: String, val hint: String, val icon: ImageVector, val group: String, val run: () -> Unit)

/** Ctrl+K: one box to jump to any task, note, class or screen, or run an action. Arrow keys + Enter. */
@Composable
fun CommandPalette(s: AppState) {
    AnimatedVisibility(s.paletteOpen, enter = fadeIn(tween(120)), exit = fadeOut(tween(100))) {
        var q by remember { mutableStateOf("") }
        var sel by remember { mutableStateOf(0) }
        val focus = remember { FocusRequester() }
        LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
        val results = remember(q, s.tasks, s.notes, s.courses) { commands(s, q) }
        LaunchedEffect(q) { sel = 0 }
        val list = rememberLazyListState()
        LaunchedEffect(sel) { if (results.isNotEmpty()) list.animateScrollToItem((sel - 3).coerceAtLeast(0)) }
        fun close() { s.paletteOpen = false }
        fun run(c: Cmd) { close(); c.run() }

        Box(Modifier.fillMaxSize().background(Tone.scrim).clickable(remember { MutableInteractionSource() }, null) { close() }, contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.padding(top = 90.dp).width(600.dp).heightIn(max = 520.dp).clay(Tone.sheet, 24.dp, 28.dp)
                    .clickable(remember { MutableInteractionSource() }, null) {}.padding(12.dp)
                    .onPreviewKeyEvent {
                        if (it.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (it.key) {
                            Key.DirectionDown -> { sel = (sel + 1).coerceAtMost(results.lastIndex.coerceAtLeast(0)); true }
                            Key.DirectionUp -> { sel = (sel - 1).coerceAtLeast(0); true }
                            Key.Enter -> { results.getOrNull(sel)?.let(::run); true }
                            Key.Escape -> { close(); true }
                            else -> false
                        }
                    },
            ) {
                ClayField(q, { q = it }, "Search tasks, notes and classes, or type a command…", Modifier.fillMaxWidth(), focus = focus,
                    leading = { Icon(Icons.Rounded.Search, null, tint = Tone.now, modifier = Modifier.size(20.dp)) },
                    trailing = { KeyCap("Esc") }, textStyle = MaterialTheme.typography.bodyLarge, radius = 16)
                Spacer(Modifier.height(8.dp))
                if (results.isEmpty()) Text(if (q.isBlank()) "" else "Nothing matches “$q”. Press Ctrl+N to add it as a task.", color = Tone.inkFaint,
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
                LazyColumn(state = list, contentPadding = PaddingValues(vertical = 4.dp)) {
                    itemsIndexed(results, key = { i, c -> "$i-${c.group}-${c.title}" }) { i, c ->
                        if (i == 0 || results[i - 1].group != c.group)
                            Text(c.group, color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 12.dp, top = 10.dp, bottom = 4.dp))
                        val on = i == sel
                        Row(
                            Modifier.fillMaxWidth().background(if (on) Tone.nowTint else Tone.sheet.copy(0f), RoundedCornerShape(12.dp))
                                .hoverTint(12.dp).pressable { run(c) }.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(c.icon, null, tint = if (on) Tone.nowDeep else Tone.inkSoft, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(c.title, color = Tone.ink, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            if (c.hint.isNotBlank()) Text(c.hint, color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                            if (on) { Spacer(Modifier.width(10.dp)); KeyCap("Enter", Tone.nowDeep) }
                        }
                    }
                }
            }
        }
    }
}

private fun matches(q: String, vararg fields: String): Boolean {
    if (q.isBlank()) return true
    val hay = fields.joinToString(" ").lowercase()
    return q.lowercase().split(' ').filter { it.isNotBlank() }.all { it in hay }
}

private fun commands(s: AppState, q: String): List<Cmd> {
    val actions = listOf(
        Cmd("New task", "Ctrl N", Icons.Rounded.AddTask, "Actions") { s.screen = Screen.Tasks; s.focusComposer = true },
        Cmd("Start a focus session", "${s.focus.focusMinutes()} min", Icons.Rounded.Timer, "Actions") { s.focus.start(s.selected) },
        Cmd(if (Tone.dark) "Switch to Day" else "Switch to Night", "Ctrl Shift L", if (Tone.dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, "Actions") { s.toggleTheme() },
        Cmd("Ask Tadone", "Ctrl J", Icons.Rounded.AutoAwesome, "Actions") { s.assistantOpen = true; s.assistantUnread = false },
        Cmd("Sync Google Classroom", "", Icons.Rounded.Sync, "Actions") { s.syncClassroom() },
        Cmd("New note", "", Icons.Rounded.NoteAdd, "Actions") { s.newNote(); s.screen = Screen.Notes },
    ).filter { matches(q, it.title, "action command") }
    val screens = Screen.entries.mapIndexed { i, scr ->
        Cmd("Go to ${scr.label}", "Ctrl ${i + 1}", Icons.Rounded.ArrowOutward, "Go to") { s.screen = scr }
    }.filter { matches(q, it.title) }
    if (q.isBlank()) return actions + screens
    val tasks = s.tasks.filter { matches(q, it.title, it.course, it.notes) }.sortedBy { it.done }.take(8).map { t ->
        Cmd(t.title, dueLabel(t.dueAt)?.first ?: if (t.done) "done" else t.course, if (t.done) Icons.Rounded.TaskAlt else Icons.AutoMirrored.Rounded.Assignment, "Tasks") {
            s.filter = Filter.All; s.selectedId = t.id; s.screen = Screen.Tasks
        }
    }
    val notes = s.notes.filter { matches(q, it.title, it.course, it.body.take(4000)) }.take(6).map { n ->
        Cmd(n.title.ifBlank { "Untitled note" }, n.course, Icons.Rounded.EditNote, "Notes") { s.selectedNoteId = n.id; s.noteTab = 0; s.screen = Screen.Notes }
    }
    val classes = s.courses.filter { matches(q, it.name, it.section) }.take(5).map { c ->
        Cmd(c.name, c.section, Icons.Rounded.School, "Classes") { s.screen = Screen.Classes; s.openCourse(c.id) }
    }
    return tasks + notes + classes + actions + screens
}
