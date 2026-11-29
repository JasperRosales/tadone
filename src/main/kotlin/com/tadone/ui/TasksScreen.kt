package com.tadone.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tadone.AppState
import com.tadone.Filter
import com.tadone.data.Db
import com.tadone.data.Keys
import com.tadone.data.QuickParse
import com.tadone.data.Task
import java.time.LocalTime

@Composable
fun TasksScreen(s: AppState) {
    val list = rememberLazyListState()
    LaunchedEffect(s.focusComposer) { if (s.focusComposer) list.animateScrollToItem(0) }
    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight().padding(top = 24.dp)) {
            val h = LocalTime.now().hour
            ScreenTitle(when { h < 12 -> "Good morning"; h < 18 -> "Good afternoon"; else -> "Good evening" }, longDate(), Modifier.padding(horizontal = 28.dp)) {
                SearchTrigger(s)
                if (Db.get(Keys.COMPOSIO_KEY).isNotBlank())
                    ClayButton(if (s.running("sync")) "Syncing…" else "Sync Classroom", Icons.Rounded.Sync, Tone.leaf, Tone.onLeaf, enabled = !s.running("sync")) { s.syncClassroom() }
            }
            Spacer(Modifier.height(14.dp))
            val groups = groupsFor(s)
            LazyColumn(state = list, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(top = 8.dp, bottom = 120.dp, start = 28.dp, end = 28.dp)) {
                item(key = "hero") { TodayHero(s, Modifier.padding(bottom = 10.dp)) }
                item(key = "composer") { Composer(s) }
                item(key = "filters") { FilterBar(s) }
                if (groups.isEmpty()) item(key = "empty") {
                    EmptyState(
                        if (s.filter == Filter.Done) Icons.Rounded.TaskAlt else Icons.Rounded.WbSunny,
                        if (s.filter == Filter.Done) "Nothing finished yet" else "A clear list",
                        if (s.filter == Filter.Done) "Tick a task and it lands here." else "Type a task above, like “essay draft fri 5pm #English”, or sync Google Classroom.",
                        Modifier.fillMaxWidth(), tint = Tone.leaf,
                    )
                }
                groups.forEach { (label, rows) ->
                    item(key = "h-$label") { SectionLabel(label, rows.size, Modifier.padding(top = 12.dp, start = 4.dp).animateItem()) }
                    items(rows, key = { it.id }) { t ->
                        TaskRow(t, t.id == s.selectedId, Modifier.animateItem(), onToggle = { s.toggle(t) }) {
                            s.selectedId = if (s.selectedId == t.id) null else t.id
                        }
                    }
                }
            }
        }
        AnimatedContent(
            s.selected,
            transitionSpec = { (slideInHorizontally { it / 3 } + fadeIn()) togetherWith (slideOutHorizontally { it / 3 } + fadeOut()) },
            contentKey = { it?.id },
        ) { t ->
            if (t != null) TaskDetail(s, t, Modifier.width(440.dp).fillMaxHeight().padding(top = 18.dp, end = 18.dp, bottom = 18.dp))
        }
    }
}

/** Open tasks grouped by when they're due, with today's finished ones at the end. */
private fun groupsFor(s: AppState): List<Pair<String, List<Task>>> {
    val shown = s.visible
    if (s.filter == Filter.Done) return listOf("Finished" to shown.sortedByDescending { it.doneAt ?: it.updatedAt }).filter { it.second.isNotEmpty() }
    val open = shown.filter { !it.done }
    val byBucket = DueBucket.entries.map { b ->
        b.label to open.filter { bucketOf(it.dueAt) == b }.sortedWith(compareBy<Task>({ it.dueAt ?: Long.MAX_VALUE }, { -it.priority }))
    }
    val done = when (s.filter) {
        Filter.Open, Filter.Today -> "Done today" to s.tasks.filter { it.done && (it.doneAt ?: 0) >= startOfDay() }
        else -> "Done" to shown.filter { it.done }
    }
    return (byBucket + done).filter { it.second.isNotEmpty() }
}

@Composable
private fun Composer(s: AppState) {
    var text by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(s.focusComposer) { if (s.focusComposer) { runCatching { focus.requestFocus() }; s.focusComposer = false } }
    val parsed = remember(text) { if (text.isBlank()) null else QuickParse.parse(text) }
    Column {
        ClayField(
            text, { text = it }, "Add a task, e.g. “lab report fri 5pm #Physics !”", Modifier.fillMaxWidth(),
            onDone = { s.quickAdd(text); text = "" }, focus = focus, radius = 18, textStyle = MaterialTheme.typography.bodyLarge,
            leading = { Icon(Icons.Rounded.AddTask, null, tint = Tone.now, modifier = Modifier.size(20.dp)) },
            trailing = { if (text.isNotBlank()) KeyCap("Enter", Tone.nowDeep) else KeyCap("Ctrl N") },
        )
        AnimatedVisibility(parsed?.found == true) {
            val p = parsed ?: return@AnimatedVisibility
            Row(Modifier.padding(top = 8.dp, start = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.title, color = Tone.inkSoft, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                p.dueAt?.let { Tag(dueSentence(it), Tone.now, Tone.nowDeep, Icons.Rounded.Event) }
                if (p.course.isNotBlank()) Tag(p.course, Tone.leaf, Tone.leaf, Icons.Rounded.School)
                if (p.priority == 2) Tag("High priority", Tone.danger, Tone.danger, Icons.Rounded.Flag)
                if (p.priority == 0) Tag("Low priority", Tone.inkFaint, Tone.inkSoft)
            }
        }
    }
}

@Composable
private fun FilterBar(s: AppState) {
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Filter.entries.forEach { f ->
            val count = when (f) {
                Filter.Open -> s.tasks.count { !it.done }
                Filter.Today -> s.stats.openToday
                Filter.Classroom -> s.tasks.count { it.isClassroom }
                Filter.Done -> s.tasks.count { it.done }
                Filter.All -> s.tasks.size
            }
            Pill(f.name, f == s.filter, count) { s.filter = f }
        }
    }
}

@Composable
private fun TaskRow(t: Task, selected: Boolean, modifier: Modifier, onToggle: () -> Unit, onClick: () -> Unit) {
    val steps = t.stepList
    Row(
        modifier.fillMaxWidth()
            .sheet(16.dp, if (selected) Tone.raised else Tone.sheet, if (selected) 8.dp else 1.dp, if (selected) Tone.now.copy(.75f) else Tone.line)
            .hoverTint(16.dp).pressable(onClick).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MagicCheck(t.done, onToggle)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f).alpha(if (t.done) .6f else 1f)) {
            Text(t.title, style = MaterialTheme.typography.titleMedium, color = Tone.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                textDecoration = if (t.done) TextDecoration.LineThrough else null)
            val meta = t.isClassroom || t.course.isNotBlank() || steps.isNotEmpty() || t.notes.isNotBlank()
            if (meta) Row(Modifier.padding(top = 3.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (t.isClassroom) Tag("Classroom", Tone.leaf, Tone.leaf, Icons.Rounded.School)
                if (t.course.isNotBlank()) Text(t.course, color = Tone.inkSoft, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (steps.isNotEmpty()) StepMeter(steps.count { it.done }, steps.size)
                if (t.notes.isNotBlank()) Icon(Icons.AutoMirrored.Rounded.Notes, "Has notes", tint = Tone.inkFaint, modifier = Modifier.size(14.dp))
            }
        }
        if (t.priority == 2 && !t.done) { Icon(Icons.Rounded.Flag, "High priority", tint = Tone.danger, modifier = Modifier.size(17.dp)); Spacer(Modifier.width(10.dp)) }
        if (!t.done) dueLabel(t.dueAt)?.let { (txt, c) -> Text(txt, color = c, style = MaterialTheme.typography.labelLarge, maxLines = 1) }
    }
}

/** "2/5" with a tiny olive bar. */
@Composable
fun StepMeter(done: Int, total: Int, width: Int = 34) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(width.dp).height(5.dp).background(Tone.sunk, RoundedCornerShape(50))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(if (total == 0) 0f else done.toFloat() / total).background(Tone.leaf, RoundedCornerShape(50)))
        }
        Spacer(Modifier.width(5.dp))
        Text("$done/$total", color = Tone.inkSoft, style = MaterialTheme.typography.labelSmall)
    }
}
