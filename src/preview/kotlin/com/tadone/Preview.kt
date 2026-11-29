package com.tadone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.use
import com.tadone.data.*
import com.tadone.ui.*
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

private const val D = 86_400_000L

private fun seed() {
    val now = System.currentTimeMillis()
    if (Db.tasks().isEmpty()) {
        Db.upsert(Task(title = "Physics lab report", course = "Physics 2", dueAt = now + D / 3, priority = 2,
            steps = "[x] Finish the data table\n[x] Plot velocity vs time\n[ ] Write the conclusion\n[ ] Proofread and export PDF"))
        Db.upsert(Task(title = "Read chapter 5: Cell respiration", course = "Biology", dueAt = now + 3 * D, notes = "Pages 112 to 140"))
        Db.upsert(Task(title = "Essay: The role of memory", course = "English 101", dueAt = now - D, priority = 2, source = "classroom", courseId = "1", workId = "2", submissionId = "3", submissionState = "CREATED"))
        Db.upsert(Task(title = "Group project slides", course = "IT Elective", dueAt = now + 9 * D, priority = 0))
        Db.upsert(Task(title = "Calculus problem set 6", course = "Calculus", dueAt = now + D + 3_600_000))
        Db.upsert(Task(title = "Email Ms. Reyes about the field trip form"))
        Db.upsert(Task(title = "Math worksheet 4", course = "Calculus", done = true, doneAt = now - 600_000))
        Db.upsert(Task(title = "Print reviewer", done = true, doneAt = now - 1_800_000))
        listOf(1, 1, 2, 3, 3, 3).forEachIndexed { i, back -> Db.upsert(Task(title = "Earlier task $i", done = true, doneAt = now - back * D)) }
        Db.set(Keys.focusDay(java.time.LocalDate.now().toEpochDay()), "50")
    }
    if (Db.events().isEmpty()) {
        Db.upsertEvent(ScheduleEvent(title = "Biology lecture", location = "Room 204", days = 0b0010101, startMin = 9 * 60, endMin = 10 * 60 + 30, color = 1))
        Db.upsertEvent(ScheduleEvent(title = "Calculus", location = "Hall B", days = 0b0001010, startMin = 13 * 60, endMin = 14 * 60 + 30, color = 2))
        Db.upsertEvent(ScheduleEvent(title = "English 101", days = 0b0010101, startMin = 15 * 60, endMin = 16 * 60, color = 0))
        Db.upsertEvent(ScheduleEvent(title = "PE", location = "Gym", days = 0b0100000, startMin = 8 * 60, endMin = 10 * 60, color = 5))
        Db.upsertEvent(ScheduleEvent(title = "Study group", date = java.time.LocalDate.now().toEpochDay(), startMin = 18 * 60, endMin = 19 * 60 + 30, color = 4))
        Db.upsertEvent(ScheduleEvent(title = "IT Elective lab", days = 0b0000101, startMin = 10 * 60 + 30, endMin = 12 * 60, color = 3))
    }
    if (Db.notes().isEmpty()) {
        val quiz = com.tadone.ai.Quiz.toJson(listOf(
            com.tadone.ai.QuizQuestion("Where does glycolysis take place?", listOf("Mitochondrial matrix", "Cytoplasm", "Inner mitochondrial membrane", "Nucleus"), 1, "Glycolysis happens in the cytoplasm and does not need oxygen."),
            com.tadone.ai.QuizQuestion("Which stage produces the most ATP?", listOf("Glycolysis", "Krebs cycle", "Electron transport chain", "Fermentation"), 2, "Oxidative phosphorylation in the ETC yields about 34 ATP."),
        ))
        Db.upsertNote(Note(title = "Cell respiration", course = "Biology", quiz = quiz,
            body = "## Overview\n\nCellular respiration turns **glucose** into ATP.\n\n## Stages\n\n1. Glycolysis (cytoplasm): glucose to 2 pyruvate, net 2 ATP\n2. Krebs cycle (matrix): makes NADH, FADH2\n3. Electron transport chain: about 34 ATP\n\n> Oxygen is the final electron acceptor.\n\n## Key terms\n\n- **ATP**: the cell's energy currency\n- **NADH**: electron carrier"))
        Db.upsertNote(Note(title = "Limits and continuity", course = "Calculus", body = "A function is continuous at a if the limit equals f(a)."))
    }
    if (Db.courses().isEmpty()) {
        Db.saveCourses(listOf(Course("c1", "Biology 2", "Section B", "Room 204", "https://classroom.google.com"), Course("c2", "Calculus", "BSIT 2-1"), Course("c3", "English 101")))
        Db.saveModules("c1", listOf(Topic("c1", "t1", "Module 1: Cells"), Topic("c1", "t2", "Module 2: Energy")), listOf(
            CourseItem("c1", "i1", "material", "t1", "Lecture slides: Cell structure", "Read before Monday.", "https://classroom.google.com",
                materials = listOf(Attachment("Cell structure.pdf", "https://drive.google.com", "drive"), Attachment("Cell tour", "https://youtube.com", "video")), createdAt = "2026-11-02"),
            CourseItem("c1", "i2", "assignment", "t1", "Lab 1: Microscope drawing", "Draw and label an onion cell.", "https://classroom.google.com", System.currentTimeMillis() + 2 * D, createdAt = "2026-11-03"),
            CourseItem("c1", "i3", "question", "t2", "Where does glycolysis happen?", createdAt = "2026-11-10"),
            CourseItem("c1", "i4", "material", "t2", "Reading: Cellular respiration", materials = listOf(Attachment("Chapter 5", "https://drive.google.com", "drive")), createdAt = "2026-11-11"),
            CourseItem("c1", "i5", "material", null, "Course syllabus", createdAt = "2026-10-01"),
        ))
    }
    if (Db.inbox().isEmpty()) {
        Db.addInbox(InboxItem(kind = "activity", title = "Done", body = "Classroom sync finished", createdAt = now - 3 * D))
        Db.markInboxRead(null)
        Db.addInbox(InboxItem(kind = "error", title = "Something went wrong", body = "scan.pdf has no readable text (it may be scanned images).", createdAt = now - D))
        Db.addInbox(InboxItem(kind = "class", title = "Class soon", body = "Biology lecture at 9:00 AM in Room 204", target = "screen:Schedule", createdAt = now - 3_600_000L))
        Db.addInbox(InboxItem(kind = "activity", title = "Done", body = "Structured notes ready: Cellular respiration", target = "note:1", createdAt = now - 1_200_000L))
        Db.addInbox(InboxItem(kind = "deadline", title = "Deadline", body = "Due in 7h: Physics lab report", target = "task:1"))
    }
}

fun main(args: Array<String>) {
    val only = args.flatMap { it.split(",") }.filter { it.isNotBlank() }.toSet()
    Env.preview = true
    Db.init()
    seed()
    fun shot(name: String, w: Int = 1280, h: Int = 820, ms: Long = 1500, scale: Float = 1f, content: @Composable () -> Unit) {
        if (only.isNotEmpty() && name !in only) return
        ImageComposeScene((w * scale).toInt(), (h * scale).toInt(), androidx.compose.ui.unit.Density(scale), content = { TadoneTheme { content() } }).use { sc ->
            var t = 0L; while (t <= ms) { sc.render(t * 1_000_000); t += 16 }
            File("/tmp/tadone-shots/$name.png").apply { parentFile.mkdirs() }.writeBytes(sc.render(ms * 1_000_000).encodeToData(EncodedImageFormat.PNG)!!.bytes)
        }
        println("shot $name")
    }
    /** Full app shell with a prepared state. */
    fun app(name: String, h: Int = 820, setup: AppState.() -> Unit = {}) = shot(name, h = h) {
        val scope = rememberCoroutineScope()
        val s = remember { AppState(scope).apply { reload(); signedIn = true; setup() } }
        App(state = s)
    }

    Tone.dark = false
    shot("splash", 520, 360, 2200) { Splash(.7f, "Getting today ready…") }
    shot("splash-writing", 520, 360, 640) { Splash(.3f, "Opening your library…") }
    shot("splash-2x", 520, 360, 2200, scale = 2f) { Splash(.7f, "Getting today ready…") }
    shot("signin") { val scope = rememberCoroutineScope(); App(state = remember { AppState(scope).apply { reload(); signedIn = false } }) }
    app("tasks")
    app("tasks-short", h = 660) { toast = "Added “Calculus problem set 6”" }
    app("detail") { selectedId = tasks.first { it.title.startsWith("Physics") }.id }
    app("detail-classroom") { selectedId = tasks.first { it.isClassroom }.id }
    app("palette") { paletteOpen = true }
    app("focus") { focus.start(tasks.first()); focus.leftMs = focus.totalMs * 2 / 3 }
    app("schedule") { screen = Screen.Schedule }
    app("notes") { screen = Screen.Notes; selectedNoteId = notes.first { it.quiz.isNotBlank() }.id }
    app("quiz") { screen = Screen.Notes; selectedNoteId = notes.first { it.quiz.isNotBlank() }.id; noteTab = 2 }
    Db.set(Keys.COMPOSIO_KEY, "preview")
    app("classes") { screen = Screen.Classes; openCourse("c1") }
    app("apps") { screen = Screen.Apps; connections = mapOf("google_classroom" to "x", "googledocs" to "y"); connecting = setOf("googlesheets") }
    Db.set(Keys.COMPOSIO_KEY, "")
    app("inbox") { screen = Screen.Inbox }
    app("settings") { screen = Screen.Settings; account = "student@example.com" }
    app("assistant") {
        assistantOpen = true
        if (Db.chat(null).isEmpty()) {
            Db.addChat(ChatMsg(taskId = null, role = "user", content = "What should I do first?"))
            Db.addChat(ChatMsg(taskId = null, role = "assistant", content = "Start with the **Physics lab report**: it's due in about 8 hours and you're halfway through.\n\n1. Write the conclusion\n2. Proofread and export the PDF\n3. Turn it in on Classroom\n\nThen read chapter 5 for Biology before Wednesday."))
        }
    }
    shot("confetti", ms = 380) {
        val scope = rememberCoroutineScope()
        val s = remember { AppState(scope).apply { reload(); signedIn = true } }
        LaunchedEffect(Unit) { Confetti.burst(Offset(560f, 560f)) }
        Box(Modifier.fillMaxSize()) { TasksScreen(s); ConfettiLayer(Modifier.fillMaxSize()) }
    }

    Tone.dark = true
    app("night-tasks")
    app("night-detail") { selectedId = tasks.first { it.title.startsWith("Physics") }.id }
    app("night-schedule") { screen = Screen.Schedule }
    app("night-notes") { screen = Screen.Notes; selectedNoteId = notes.first { it.quiz.isNotBlank() }.id }
    app("night-settings") { screen = Screen.Settings }
    app("night-palette") { paletteOpen = true }
    System.exit(0)
}
