package com.tadone.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tadone.*
import com.tadone.data.Note
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun NotesScreen(s: AppState) {
    var query by remember { mutableStateOf("") }
    val shown = s.notes.filter { query.isBlank() || it.title.contains(query, true) || it.course.contains(query, true) || it.body.contains(query, true) }
    val selected = s.notes.firstOrNull { it.id == s.selectedNoteId }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.width(320.dp).fillMaxHeight().padding(start = 28.dp, top = 24.dp, bottom = 24.dp)) {
            ScreenTitle("Notes", "${s.notes.size} saved") {
                IconAction(Icons.Rounded.UploadFile, "Import PDF, PowerPoint, Word or Markdown") { pickFiles().takeIf { it.isNotEmpty() }?.let(s::importFiles) }
                ClayButton("New", Icons.Rounded.Add) { s.newNote() }
            }
            Spacer(Modifier.height(14.dp))
            ClayField(query, { query = it }, "Search notes", Modifier.fillMaxWidth(), leading = { Icon(Icons.Rounded.Search, null, tint = Tone.inkFaint, modifier = Modifier.size(18.dp)) })
            Spacer(Modifier.height(12.dp))
            if (s.notes.isEmpty()) EmptyState(Icons.Rounded.EditNote, "No notes yet",
                "Import a PDF, PowerPoint or Word file and Tadone turns it into a study note on this computer, no AI needed.", tint = Tone.leaf) {
                ClayButton("Import files", Icons.Rounded.UploadFile, Tone.leaf, Tone.onLeaf) { pickFiles().takeIf { it.isNotEmpty() }?.let(s::importFiles) }
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(2.dp, 2.dp, 2.dp, 30.dp)) {
                items(shown, key = { it.id }) { n -> NoteRow(n, n.id == s.selectedNoteId, Modifier.animateItem()) { s.selectedNoteId = n.id; s.noteTab = 0 } }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight().padding(18.dp)) {
            if (selected == null) EmptyState(Icons.Rounded.EditNote, "Pick a note", "Or start a new one. Notes can become practice quizzes.", Modifier.align(Alignment.Center))
            else NoteEditor(s, selected, Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun NoteRow(n: Note, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.fillMaxWidth().sheet(16.dp, if (selected) Tone.raised else Tone.sheet, if (selected) 6.dp else 1.dp, if (selected) Tone.now.copy(.75f) else Tone.line)
        .hoverTint(16.dp).pressable(onClick).padding(14.dp)) {
        Text(n.title.ifBlank { "Untitled note" }, color = Tone.ink, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(Modifier.padding(top = 3.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (n.course.isNotBlank()) Tag(n.course, Tone.leaf, Tone.leaf)
            Text(SimpleDateFormat("MMM d").format(Date(n.updatedAt)), color = Tone.inkFaint, style = MaterialTheme.typography.labelSmall)
            if (n.quiz.isNotBlank()) Icon(Icons.Rounded.Quiz, "Has a quiz", tint = Tone.nowDeep, modifier = Modifier.size(14.dp))
        }
        val preview = n.body.lines().map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith(">") && !it.startsWith("<!--") && !it.startsWith("- Covers:") && !Regex("^- \\d+ sections?").containsMatchIn(it) }
            .joinToString(" ") { it.removePrefix("- ").replace("**", "") }.take(140)
        if (preview.isNotBlank()) Text(preview, color = Tone.inkSoft, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun NoteEditor(s: AppState, n: Note, modifier: Modifier) {
    // re-read when a background job (file import, restructure) rewrites this note
    val rev = s.noteRevisions[n.id] ?: 0
    var title by remember(n.id, rev) { mutableStateOf(n.title) }
    var course by remember(n.id, rev) { mutableStateOf(n.course) }
    var body by remember(n.id, rev) { mutableStateOf(n.body) }
    var reading by remember(n.id) { mutableStateOf(false) }
    var count by remember { mutableStateOf(5) }
    val current = n.copy(title = title, course = course, body = body)

    // autosave shortly after typing stops
    LaunchedEffect(n.id, rev, title, course, body) {
        if (title != n.title || course != n.course || body != n.body) { delay(600); s.saveNote(current) }
    }

    Column(modifier.sheet(28.dp, elevation = 6.dp).padding(22.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Segmented(listOf("Note", "Source", "Practice quiz"), s.noteTab, { s.noteTab = it }, Modifier.width(400.dp))
            Spacer(Modifier.weight(1f))
            val words = remember(body) { body.split(Regex("\\s+")).count { it.isNotBlank() } }
            Text("$words words, ${(words / 200).coerceAtLeast(1)} min read", color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.width(6.dp))
            IconAction(Icons.Rounded.DeleteOutline, "Delete note") { s.deleteNote(n) }
        }
        Spacer(Modifier.height(16.dp))
        AnimatedContent(s.noteTab, transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(100)) }) { which ->
            when (which) {
                0 -> Column(Modifier.fillMaxSize()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(title, { title = it.replace("\n", " ") }, Modifier.weight(1f), singleLine = true,
                            textStyle = MaterialTheme.typography.headlineMedium.copy(color = Tone.ink), cursorBrush = SolidColor(Tone.now))
                        Spacer(Modifier.width(12.dp))
                        ClayField(course, { course = it }, "Subject", Modifier.width(180.dp),
                            leading = { Icon(Icons.Rounded.School, null, tint = Tone.inkFaint, modifier = Modifier.size(16.dp)) })
                    }
                    Spacer(Modifier.height(12.dp))
                    NoteTools(s, current, reading) { reading = it }
                    Spacer(Modifier.height(10.dp))
                    if (reading) Box(Modifier.fillMaxWidth().weight(1f).well(16.dp).padding(18.dp)) {
                        SelectionContainer { MarkdownText(body.ifBlank { "Nothing written yet." }, Modifier.verticalScroll(rememberScrollState()).widthIn(max = 720.dp), base = MaterialTheme.typography.bodyLarge) }
                    } else ClayField(body, { body = it }, "Type or paste your notes here, or use Add from file to build them from a PDF or slides…",
                        Modifier.fillMaxWidth().weight(1f), singleLine = false, minLines = 12, textStyle = MaterialTheme.typography.bodyLarge, radius = 16)
                    Spacer(Modifier.height(14.dp))
                    QuizBar(s, n.id, count, { count = it },
                        onQuick = { s.saveNote(current); s.quickQuiz(current, count); s.noteTab = 2 },
                        onSmart = { s.saveNote(current); s.generateQuiz(current, count); s.noteTab = 2 })
                }
                1 -> SourcePanel(s, n)
                else -> QuizPanel(s, n, count, { count = it },
                    onQuick = { s.saveNote(current); s.quickQuiz(current, count) },
                    onSmart = { s.saveNote(current); s.generateQuiz(current, count) })
            }
        }
    }
}

/** Per-note actions: read view, pull text from files, rebuild the structure locally, or let Gemini organise it. */
@Composable
private fun NoteTools(s: AppState, n: Note, reading: Boolean, setReading: (Boolean) -> Unit) {
    val busyFiles = s.running("note-files:${n.id}")
    val aiBusy = s.running("ai-structure:${n.id}")
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Segmented(listOf("Edit", "Read"), if (reading) 1 else 0, { setReading(it == 1) }, Modifier.width(150.dp))
        SoftButton(if (busyFiles) "Reading…" else "Add from file", Icons.Rounded.UploadFile, enabled = !busyFiles) {
            pickFiles().takeIf { it.isNotEmpty() }?.let { s.saveNote(n); s.addFilesToNote(n, it) }
        }
        SoftButton("Restructure", Icons.Rounded.AccountTree, enabled = !busyFiles && !aiBusy) { s.saveNote(n); s.restructureNote(n) }
        SoftButton(if (aiBusy) "Organising…" else "Organise with Gemini", Icons.Rounded.AutoAwesome, enabled = !busyFiles && !aiBusy, tint = Tone.nowDeep) {
            s.saveNote(n); s.structureWithAi(n)
        }
    }
}

/** Read-only view of all text extracted from the note's files. */
@Composable
private fun SourcePanel(s: AppState, n: Note) {
    Column(Modifier.fillMaxSize()) {
        val files = n.sourceFiles.lines().filter { it.isNotBlank() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(if (files.isEmpty()) "No files yet" else files.joinToString(", "), color = Tone.ink, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("Everything extracted from your files, kept so the note can be restructured without reading them again.",
                    color = Tone.inkFaint, style = MaterialTheme.typography.labelMedium)
            }
            SoftButton("Add from file", Icons.Rounded.UploadFile, enabled = !s.running("note-files:${n.id}")) {
                pickFiles().takeIf { it.isNotEmpty() }?.let { s.addFilesToNote(n, it) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxSize().well(16.dp).padding(16.dp)) {
            if (n.source.isBlank()) Text("Use Add from file to pull all the text out of a PDF, PowerPoint or Word file.", color = Tone.inkFaint)
            else SelectionContainer {
                Text(n.source, color = Tone.ink, style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace), modifier = Modifier.verticalScroll(rememberScrollState()))
            }
        }
    }
}

/** Multi-select file dialog for study files. */
internal fun pickFiles(): List<java.io.File> {
    val d = java.awt.FileDialog(null as java.awt.Frame?, "Import PDF, PowerPoint, Word or Markdown", java.awt.FileDialog.LOAD)
    d.isMultipleMode = true
    d.setFilenameFilter { _, name -> name.substringAfterLast('.', "").lowercase() in com.tadone.data.MarkdownImport.extensions }
    d.isVisible = true
    return d.files.orEmpty().toList()
}
