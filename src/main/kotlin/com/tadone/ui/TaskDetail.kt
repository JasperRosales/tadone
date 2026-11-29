package com.tadone.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.tadone.AppState
import com.tadone.data.Step
import com.tadone.data.Task
import kotlinx.coroutines.delay
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date

private val dueFmt = SimpleDateFormat("yyyy-MM-dd HH:mm")
private fun parseDue(text: String): Long? = text.takeIf { it.isNotBlank() }?.let { runCatching { dueFmt.parse(it.trim()).time }.getOrNull() }

/** Right-hand panel for one task. Edits save on their own half a second after you stop typing. */
@Composable
fun TaskDetail(s: AppState, t: Task, modifier: Modifier) {
    var title by remember(t.id) { mutableStateOf(t.title) }
    var course by remember(t.id) { mutableStateOf(t.course) }
    var notes by remember(t.id) { mutableStateOf(t.notes) }
    var due by remember(t.id) { mutableStateOf(t.dueAt?.let { dueFmt.format(Date(it)) } ?: "") }
    var prio by remember(t.id) { mutableStateOf(t.priority) }
    var tab by remember(t.id) { mutableStateOf(0) }
    LaunchedEffect(t.id) { s.loadChat(t.id) }

    // always apply edits to the newest copy, so a step ticked meanwhile isn't overwritten
    fun edited(base: Task) = base.copy(title = title.ifBlank { base.title }, course = course, notes = notes, priority = prio,
        dueAt = if (due.isBlank()) null else parseDue(due) ?: base.dueAt)
    LaunchedEffect(t.id, title, course, notes, due, prio) {
        val e = edited(t)
        if (e.title != t.title || e.course != t.course || e.notes != t.notes || e.dueAt != t.dueAt || e.priority != t.priority) {
            delay(450)
            s.tasks.firstOrNull { it.id == t.id }?.let { s.save(edited(it)) }
        }
    }

    Column(modifier.sheet(28.dp, Tone.sheet, 18.dp).padding(20.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Box(Modifier.padding(top = 3.dp)) { MagicCheck(t.done, { s.toggle(t) }) }
            Spacer(Modifier.width(12.dp))
            BasicTextField(title, { title = it.replace("\n", " ") }, Modifier.weight(1f), maxLines = 3,
                textStyle = MaterialTheme.typography.headlineSmall.copy(color = Tone.ink, textDecoration = if (t.done) TextDecoration.LineThrough else null),
                cursorBrush = SolidColor(Tone.now))
            IconAction(Icons.Rounded.Close, "Close (Esc)") { s.selectedId = null }
        }
        Row(Modifier.padding(start = 40.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (t.isClassroom) Tag(t.submissionState?.replace('_', ' ')?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Classroom", Tone.leaf, Tone.leaf, Icons.Rounded.School)
            t.dueAt?.let { dueLabel(it) }?.let { (txt, c) -> if (!t.done) Tag(txt, c, c, Icons.Rounded.Schedule) }
            if (t.done && t.doneAt != null) Tag("Done ${agoLabel(t.doneAt)}", Tone.leaf, Tone.leaf, Icons.Rounded.TaskAlt)
        }
        Spacer(Modifier.height(14.dp))
        Segmented(listOf("Details", "Ask Tadone"), tab, { tab = it }, Modifier.fillMaxWidth())
        Spacer(Modifier.height(14.dp))
        AnimatedContent(tab, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(100)) }) { which ->
            if (which == 1) {
                ChatPanel(
                    s.chatFor(t.id), s.isThinking(t.id), { s.ask(t.id, it) },
                    listOf("Break it down", "Explain simply", "Plan my time", "Check my notes"),
                    Modifier.fillMaxSize(),
                    empty = "I know this task. Ask me to break it down, explain the topic, or plan your time until it's due.",
                )
            } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                DueEditor(due, { due = it })
                Spacer(Modifier.height(16.dp))
                SectionLabel("Priority")
                Segmented(listOf("Low", "Normal", "High"), prio, { prio = it }, Modifier.fillMaxWidth(),
                    thumb = if (prio == 2) Tone.now else Tone.raised, thumbInk = if (prio == 2) Tone.onNow else Tone.ink)
                Spacer(Modifier.height(16.dp))
                SectionLabel("Subject"); ClayField(course, { course = it }, "e.g. Biology", Modifier.fillMaxWidth())
                Spacer(Modifier.height(18.dp))
                StepsEditor(s, t)
                Spacer(Modifier.height(18.dp))
                SectionLabel("Notes")
                ClayField(notes, { notes = it }, "Instructions, links, anything to remember…", Modifier.fillMaxWidth(), singleLine = false, minLines = 4)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    ClayButton("Focus ${s.focus.focusMinutes()} min", Icons.Rounded.Timer) { s.focus.start(t) }
                    SoftButton("Delete", Icons.Rounded.DeleteOutline, tint = Tone.danger) { s.delete(t) }
                }
                if (t.isClassroom) ClassroomBox(s, t) { edited(s.tasks.firstOrNull { it.id == t.id } ?: t) }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DueEditor(due: String, set: (String) -> Unit) {
    val parsed = parseDue(due)
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionLabel("Due", modifier = Modifier.weight(1f))
        Text(
            when { due.isBlank() -> "No due date"; parsed == null -> "Use yyyy-MM-dd HH:mm"; else -> dueSentence(parsed) },
            color = if (due.isNotBlank() && parsed == null) Tone.danger else Tone.inkSoft, style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(bottom = 6.dp),
        )
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        duePicks().forEach { (label, ms) -> Pill(label, parsed != null && parsed == ms) { set(dueFmt.format(Date(ms))) } }
        if (due.isNotBlank()) Pill("Clear", false, icon = Icons.Rounded.Close) { set("") }
    }
    Spacer(Modifier.height(8.dp))
    ClayField(due, set, "2026-12-01 17:00", Modifier.fillMaxWidth(), leading = { Icon(Icons.Rounded.Event, null, tint = Tone.inkFaint, modifier = Modifier.size(18.dp)) })
}

@Composable
private fun StepsEditor(s: AppState, t: Task) {
    val steps = t.stepList
    var draft by remember(t.id) { mutableStateOf("") }
    fun add() { if (draft.isNotBlank()) { s.setSteps(t, steps + Step(draft.trim())); draft = "" } }
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionLabel("Steps", modifier = Modifier.weight(1f))
        if (steps.isNotEmpty()) Box(Modifier.padding(bottom = 6.dp, end = 8.dp)) { StepMeter(steps.count { it.done }, steps.size, 60) }
        if (s.hasAi) Box(Modifier.padding(bottom = 4.dp)) {
            if (s.running("steps:${t.id}")) ThinkingDots() else QuietButton("Suggest", Icons.Rounded.AutoAwesome, Tone.nowDeep) { s.suggestSteps(t) }
        }
    }
    Column(Modifier.fillMaxWidth().well(16.dp).padding(6.dp)) {
        steps.forEachIndexed { i, st ->
            Row(Modifier.fillMaxWidth().hoverTint(10.dp).padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                MagicCheck(st.done, { s.setSteps(t, steps.mapIndexed { j, x -> if (j == i) x.copy(done = !x.done) else x }) }, dim = 20.dp, celebrate = false)
                Spacer(Modifier.width(10.dp))
                Text(st.text, color = if (st.done) Tone.inkFaint else Tone.ink, style = MaterialTheme.typography.bodyMedium,
                    textDecoration = if (st.done) TextDecoration.LineThrough else null, modifier = Modifier.weight(1f))
                IconAction(Icons.Rounded.Close, "Remove step", Tone.inkFaint, size = 26) { s.setSteps(t, steps.filterIndexed { j, _ -> j != i }) }
            }
        }
        BasicStepField(draft, { draft = it }, ::add)
    }
}

@Composable
private fun BasicStepField(value: String, set: (String) -> Unit, add: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Add, null, tint = Tone.now, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) Text("Add a step", color = Tone.inkFaint, style = MaterialTheme.typography.bodyMedium)
            BasicTextField(value, set, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium.copy(color = Tone.ink), cursorBrush = SolidColor(Tone.now),
                modifier = Modifier.fillMaxWidth().onEnter(add))
        }
    }
}

@Composable
private fun ClassroomBox(s: AppState, t: Task, current: () -> Task) {
    var link by remember(t.id) { mutableStateOf("") }
    Spacer(Modifier.height(20.dp))
    HorizontalDivider(color = Tone.line)
    Spacer(Modifier.height(16.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        SectionLabel("Google Classroom", modifier = Modifier.weight(1f))
        t.link?.let { l -> QuietButton("Open", Icons.AutoMirrored.Rounded.OpenInNew, Tone.leaf) { runCatching { java.awt.Desktop.getDesktop().browse(java.net.URI(l)) } } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SoftButton("Upload file", Icons.Rounded.UploadFile) { pickFile()?.let { s.uploadFile(t, it) } }
        ClayButton(if (t.done) "Unsubmit" else "Turn in", Icons.Rounded.TaskAlt, Tone.leaf, Tone.onLeaf, enabled = !s.running("submit:${t.id}")) { s.toggle(t) }
    }
    Spacer(Modifier.height(10.dp))
    ClayField(link, { link = it }, "Attach a link (https://…)", Modifier.fillMaxWidth(),
        onDone = { if (link.isNotBlank()) { s.attachLink(t, link); link = "" } },
        trailing = { IconAction(Icons.Rounded.Link, "Attach link", Tone.now, 28) { if (link.isNotBlank()) { s.attachLink(t, link); link = "" } } })
    Spacer(Modifier.height(6.dp))
    QuietButton("Push title and notes to Classroom (teachers)", Icons.Rounded.CloudUpload) { val e = current(); s.save(e); s.pushEdits(e) }
}

private fun pickFile(): File? {
    val d = FileDialog(null as Frame?, "Choose a file to submit", FileDialog.LOAD)
    d.isVisible = true
    return d.file?.let { File(d.directory, it) }
}
