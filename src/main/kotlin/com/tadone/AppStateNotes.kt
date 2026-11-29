package com.tadone

import com.tadone.data.*
import kotlinx.coroutines.*
import java.io.File

// Notes: editing, file import, local / Gemini structuring and quizzes.

fun AppState.newNote() { selectedNoteId = Db.upsertNote(Note(title = "Untitled note")); notes = Db.notes(); noteTab = 0 }
fun AppState.saveNote(n: Note) { Db.upsertNote(n); notes = Db.notes() }
fun AppState.deleteNote(n: Note) { Db.deleteNote(n.id); if (selectedNoteId == n.id) selectedNoteId = null; notes = Db.notes() }

/** "Smart quiz": Gemini writes the questions from the note's Markdown. One request per click. */
fun AppState.generateQuiz(n: Note, count: Int) {
    if (n.id in quizzing) return
    if (n.body.isBlank()) { toast = "Write or import some notes first, then make a quiz."; return }
    quizzing = quizzing + n.id
    scope.launch {
        runCatching { withContext(Dispatchers.IO) { ai().quiz(n.title, n.course, n.body, count) } }
            .onSuccess { q ->
                Db.upsertNote(Db.notes().firstOrNull { it.id == n.id }?.copy(quiz = q) ?: n.copy(quiz = q)); notes = Db.notes()
                notify("Done", "Practice quiz ready: ${n.title.ifBlank { "note" }}", target = "quiz:${n.id}", background = true)
            }
            .onFailure { notify("Quiz failed", it.message ?: it.toString(), kind = "error", target = "note:${n.id}", system = false) }
        quizzing = quizzing - n.id
    }
}

/** "Quick quiz": built locally from the note's headings, bullets and definitions. No Gemini call. */
fun AppState.quickQuiz(n: Note, count: Int) {
    if (n.body.isBlank()) { toast = "Write or import some notes first, then make a quiz."; return }
    scope.launch {
        val qs = withContext(Dispatchers.Default) { com.tadone.ai.OfflineQuiz.generate(n.body, count) }
        if (qs.size < 3) { toast = "These notes need more structure (headings, bullets, \"Term: meaning\") for a quick quiz. Try Smart quiz."; return@launch }
        Db.upsertNote(n.copy(quiz = com.tadone.ai.Quiz.toJson(qs))); notes = Db.notes()
        toast = if (qs.size < count) "Made ${qs.size} questions from these notes" else "Quick quiz ready"
    }
}

/** Imports each file as its own structured study note (text extraction + structuring both run locally). */
fun AppState.importFiles(files: List<File>) {
    supported(files).forEach { f ->
        job("import:${f.absolutePath}", "Reading ${f.name}…", done = "Notes ready from ${f.name}", target = null) {
            importGate.withPermit {
                val r = MarkdownImport.convert(f)
                progress("import:${f.absolutePath}", "Structuring ${f.name}…")
                val body = StudyNotes.structure(r.markdown, r.title, f.name)
                val noteId = Db.upsertNote(Note(title = r.title, body = body, source = r.markdown, sourceFiles = f.name))
                withContext(Dispatchers.Main) { selectedNoteId = noteId; noteTab = 0 }
            }
        }
    }
}

/**
 * "Add from file" on an existing note: extracts all text from the files, keeps it as the note's source,
 * and rebuilds the note as structured study content (overview, key terms, sections) ready for a quiz.
 */
fun AppState.addFilesToNote(n: Note, files: List<File>) {
    val ok = supported(files)
    if (ok.isEmpty()) return
    val names = ok.joinToString { it.name }
    job("note-files:${n.id}", "Reading $names…", done = "Structured notes ready: ${n.title.ifBlank { names }}", target = "note:${n.id}") {
        val parts = ok.map { f -> importGate.withPermit { f.name to MarkdownImport.convert(f).markdown } }
        progress("note-files:${n.id}", "Structuring notes…")
        val current = Db.notes().firstOrNull { it.id == n.id } ?: n
        val added = parts.joinToString("\n\n") { (name, md) -> "<!-- from $name -->\n$md" }
        val source = listOf(current.source, added).filter { it.isNotBlank() }.joinToString("\n\n")
        val names2 = (current.sourceFiles.lines() + parts.map { it.first }).filter { it.isNotBlank() }.distinct()
        val title = current.title.takeUnless { it.isBlank() || it == "Untitled note" } ?: ok.first().nameWithoutExtension.replace('_', ' ')
        val structured = StudyNotes.structure(source, title, names2.joinToString(", "))
        // keep anything the student typed that didn't come from a file
        val typed = current.body.takeIf { it.isNotBlank() && current.source.isBlank() }
        val body = if (typed != null) "$structured\n## My notes\n\n$typed\n" else structured
        Db.upsertNote(current.copy(title = title, body = body, source = source, sourceFiles = names2.joinToString("\n")))
        withContext(Dispatchers.Main) { bumpNote(n.id); noteTab = 0 }
    }
}

/** Rebuilds a note's structure from its saved source text (no file picking, no network). */
fun AppState.restructureNote(n: Note) {
    val current = Db.notes().firstOrNull { it.id == n.id } ?: n
    val raw = current.source.ifBlank { current.body }
    if (raw.isBlank()) { toast = "Nothing to structure yet. Add a file or write some notes."; return }
    Db.upsertNote(current.copy(body = StudyNotes.structure(raw, current.title, current.sourceFiles.lines().filter { it.isNotBlank() }.joinToString(", ").ifBlank { null }),
        source = current.source.ifBlank { current.body }))
    notes = Db.notes(); bumpNote(n.id); toast = "Notes restructured"
}

/** Optional: asks Gemini (one request) to write the structured note from the source text, in the same layout. */
fun AppState.structureWithAi(n: Note) {
    val current = Db.notes().firstOrNull { it.id == n.id } ?: n
    val raw = current.source.ifBlank { current.body }
    if (raw.isBlank()) { toast = "Nothing to structure yet. Add a file or write some notes."; return }
    job("ai-structure:${n.id}", "Gemini is organising your notes…", done = "Gemini finished organising ${current.title}", target = "note:${n.id}") {
        val md = ai().structureNotes(current.title, raw)
        Db.upsertNote(current.copy(body = md, source = current.source.ifBlank { current.body }))
        withContext(Dispatchers.Main) { bumpNote(n.id) }
    }
}

private fun AppState.supported(files: List<File>): List<File> {
    val ok = files.filter { it.extension.lowercase() in MarkdownImport.extensions }
    if (ok.size < files.size) toast = "Skipped ${files.size - ok.size} unsupported file(s). Use PDF, PowerPoint, Word, Markdown or text."
    return ok
}

private val importGate = kotlinx.coroutines.sync.Semaphore(3)
private suspend fun <T> kotlinx.coroutines.sync.Semaphore.withPermit(block: suspend () -> T): T { acquire(); try { return block() } finally { release() } }
