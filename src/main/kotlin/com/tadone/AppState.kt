package com.tadone

import androidx.compose.runtime.*
import com.tadone.ai.Assistant
import com.tadone.ai.DEFAULT_MODEL
import com.tadone.data.*
import com.tadone.ui.ThemeMode
import com.tadone.ui.Tone
import kotlinx.coroutines.*
import java.io.File

enum class Screen(val label: String) { Tasks("Today"), Classes("Classes"), Schedule("Schedule"), Notes("Notes"), Apps("Apps"), Inbox("Alerts"), Settings("Settings") }
enum class Filter { Open, Today, Classroom, Done, All }

/** Set by the headless preview so nothing waits on timers or the network. */
object Env { var preview = false }

class AppState(internal val scope: CoroutineScope) {
    var screen by mutableStateOf(Screen.Tasks)
    var filter by mutableStateOf(Filter.Open)
    var tasks by mutableStateOf(listOf<Task>())
    var selectedId by mutableStateOf<Long?>(null)
    /** Running background jobs (key → label). Different keys run side by side; the same key never runs twice. */
    val jobs = mutableStateMapOf<String, String>()
    fun running(key: String) = key in jobs

    /** Queued messages, shown one after another so parallel jobs don't overwrite each other. */
    val toasts = mutableStateListOf<Pair<Long, String>>()
    private var toastSeq = 0L
    var toast: String?
        get() = toasts.firstOrNull()?.second
        set(v) { if (v == null) toasts.removeFirstOrNull() else if (toasts.none { it.second == v }) toasts.add(++toastSeq to v) }

    /** True while the main window has focus; background results also go to system notifications when it doesn't. */
    var windowFocused by mutableStateOf(true)

    /** Messages per chat: null = the floating assistant, otherwise a task's own chat. Each can be waiting on Gemini at once. */
    var chats by mutableStateOf(mapOf<Long?, List<ChatMsg>>())
    var thinkingIn by mutableStateOf(setOf<Long?>())
    fun chatFor(taskId: Long?) = chats[taskId].orEmpty()
    fun isThinking(taskId: Long?) = taskId in thinkingIn

    var assistantOpen by mutableStateOf(false)
    var assistantUnread by mutableStateOf(false)
    /** Ctrl+K command palette. */
    var paletteOpen by mutableStateOf(false)
    /** Set to move keyboard focus into the quick-add field (Ctrl+N); the field clears it once focused. */
    var focusComposer by mutableStateOf(false)

    /** False until the user signs in (or chooses offline) — shows the sign-in page. */
    var signedIn by mutableStateOf(Db.get(Keys.COMPOSIO_KEY).isNotBlank() || Db.get(Keys.OFFLINE) == "1")
    var account by mutableStateOf(Db.get(Keys.COMPOSIO_ACCOUNT))
    var signingIn by mutableStateOf(false)
    internal var signInJob: Job? = null

    /** toolkit slug → connected account id; null until first loaded. */
    var connections by mutableStateOf<Map<String, String>?>(null)
    var connecting by mutableStateOf(setOf<String>())
    internal val connectJobs = mutableMapOf<String, Job>()
    var gettingGeminiKey by mutableStateOf(false)
    internal var geminiJob: Job? = null

    val selected get() = tasks.firstOrNull { it.id == selectedId }
    val hasAi get() = Db.get(Keys.GEMINI_KEY).isNotBlank() || System.getenv("GEMINI_API_KEY") != null

    val visible: List<Task>
        get() {
            val endOfDay = com.tadone.ui.startOfDay(java.time.LocalDate.now().plusDays(1))
            return when (filter) {
                Filter.Open -> tasks.filter { !it.done }
                Filter.Today -> tasks.filter { !it.done && it.dueAt != null && it.dueAt < endOfDay }
                Filter.Classroom -> tasks.filter { it.isClassroom }
                Filter.Done -> tasks.filter { it.done }
                Filter.All -> tasks
            }
        }

    internal fun composio() = Composio(Db.get(Keys.COMPOSIO_KEY), Db.get(Keys.COMPOSIO_USER, "default"), Db.get(Keys.COMPOSIO_PROJECT))
    internal fun ai() = Assistant(Db.get(Keys.GEMINI_KEY), Db.get(Keys.MODEL, DEFAULT_MODEL))

    var events by mutableStateOf(listOf<ScheduleEvent>())
    var notes by mutableStateOf(listOf<Note>())
    var selectedNoteId by mutableStateOf<Long?>(null)
    var quizzing by mutableStateOf(setOf<Long>())
    var noteTab by mutableStateOf(0)

    // Classroom browser: everything comes from the SQLite cache; the network is only hit on first open or Refresh.
    var courses by mutableStateOf(listOf<Course>())
    var selectedCourseId by mutableStateOf<String?>(null)
    var courseTopics by mutableStateOf(listOf<Topic>())
    var courseItems by mutableStateOf(listOf<CourseItem>())
    val loadingCourses get() = running("courses")
    val loadingModules get() = jobs.keys.filter { it.startsWith("modules:") }.map { it.removePrefix("modules:") }.toSet()

    /** Bumped when a background job rewrites a note, so an open editor picks up the new text. */
    var noteRevisions by mutableStateOf(mapOf<Long, Int>())
    internal fun bumpNote(id: Long) { noteRevisions = noteRevisions + (id to (noteRevisions[id] ?: 0) + 1) }

    var inbox by mutableStateOf(listOf<InboxItem>())
    val unread get() = inbox.count { !it.read }

    /** Completions, streak and focus time for the Today panel; recomputed on every reload. */
    var stats by mutableStateOf(Stats())
    val focus = FocusTimer(scope) { phase, title ->
        if (phase == FocusPhase.Focus) notify("Focus done", "Nice work on ${title.ifBlank { "your session" }}. Take a short break.", kind = "activity")
        else notify("Break's over", "Ready for another round?", kind = "class")
        stats = Stats.compute(tasks)
    }

    fun reload() {
        tasks = Db.tasks(); events = Db.events(); notes = Db.notes(); courses = Db.courses(); inbox = Db.inbox()
        stats = Stats.compute(tasks)
    }

    // ---- theme ----
    var themeMode by mutableStateOf(runCatching { ThemeMode.valueOf(Db.get(Keys.THEME, "Day")) }.getOrDefault(ThemeMode.Day))
    fun setTheme(m: ThemeMode) { themeMode = m; Db.set(Keys.THEME, m.name); applyTheme() }
    fun toggleTheme() = setTheme(if (Tone.dark) ThemeMode.Day else ThemeMode.Night)
    /** Auto follows the sun: Night from 6 PM to 6 AM. */
    fun applyTheme() {
        Tone.dark = when (themeMode) {
            ThemeMode.Day -> false; ThemeMode.Night -> true
            ThemeMode.Auto -> java.time.LocalTime.now().hour.let { it >= 18 || it < 6 }
        }
    }

    /**
     * Runs [block] on the IO pool as job [key]. Returns false (and does nothing) if that job is already running.
     * [label] is shown in the activity pill; null keeps it silent. [done] becomes a notification when the window is in the background.
     */
    internal fun job(key: String, label: String?, done: String? = null, target: String? = null, block: suspend CoroutineScope.() -> Unit): Boolean {
        if (key in jobs) return false
        jobs[key] = label ?: ""
        scope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
                if (done != null) notify("Done", done, kind = "activity", target = target, background = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notify("Something went wrong", e.message ?: e.toString(), kind = "error", target = target, system = false)
            } finally { jobs.remove(key); reload() }
        }
        return true
    }
    internal fun progress(key: String, label: String) { if (key in jobs) jobs[key] = label }

    /**
     * Records a notification in the Notifications tab and shows a toast. A system notification is also sent
     * when [system] is set, except for [background] results while the window is focused (the toast is enough then).
     */
    fun notify(title: String, body: String, kind: String = "activity", target: String? = null, background: Boolean = false, system: Boolean = true) {
        toast = body
        Db.addInbox(InboxItem(kind = kind, title = title, body = body, target = target))
        inbox = Db.inbox()
        val wantSystem = system && (!background || (!windowFocused && Db.get(Keys.NOTIFY_JOBS, "1") == "1"))
        if (wantSystem) Notifier.send(title, body, kind)
    }

    fun testNotification() = scope.launch { toast = withContext(Dispatchers.IO) { Notifier.test() } }
    fun markRead(i: InboxItem?) { Db.markInboxRead(i?.id); inbox = Db.inbox() }
    fun clearInbox(i: InboxItem? = null) { Db.deleteInbox(i?.id); inbox = Db.inbox() }

    /** Goes wherever a notification points: a task, note, class or screen. */
    fun openTarget(target: String?) {
        val (kind, id) = target?.split(":", limit = 2)?.let { it[0] to it.getOrElse(1) { "" } } ?: return
        when (kind) {
            "task" -> { selectedId = id.toLongOrNull(); filter = Filter.All; screen = Screen.Tasks }
            "note" -> { selectedNoteId = id.toLongOrNull(); noteTab = 0; screen = Screen.Notes }
            "quiz" -> { selectedNoteId = id.toLongOrNull(); noteTab = 2; screen = Screen.Notes }
            "course" -> { screen = Screen.Classes; openCourse(id) }
            "screen" -> runCatching { Screen.valueOf(id) }.getOrNull()?.let { screen = it }
        }
    }

    // ---- tasks ----
    fun save(t: Task) { val id = Db.upsert(t); if (t.id == 0L) selectedId = id; reload() }
    fun toggle(t: Task) {
        if (t.isClassroom && t.submissionId != null) {
            job("submit:${t.id}", if (t.done) "Reclaiming submission…" else "Turning in…") {
                if (t.done) composio().reclaim(t) else composio().turnIn(t)
                Db.upsert(t.copy(done = !t.done, submissionState = if (t.done) "RECLAIMED_BY_STUDENT" else "TURNED_IN"))
                toast = if (t.done) "Unsubmitted" else "Turned in"
            }
        } else save(t.copy(done = !t.done))
    }
    fun delete(t: Task) { Db.delete(t.id); if (selectedId == t.id) selectedId = null; reload() }
    fun setSteps(t: Task, steps: List<Step>) = save((tasks.firstOrNull { it.id == t.id } ?: t).copy(steps = Step.join(steps)))

    /** Dates, #subject and !priority are read on this computer instantly; Gemini only shapes plain sentences. */
    fun quickAdd(text: String) {
        if (text.isBlank()) return
        val local = QuickParse.parse(text)
        if (local.found || !hasAi) { save(local.toTask()); toast = "Added “${local.title}”"; return }
        job("quickadd:${text.hashCode()}", "Tadone is shaping your task…") {
            val t = runCatching { ai().quickAdd(text) }.getOrElse { local.toTask() }
            selectedId = Db.upsert(t)
        }
    }

    /** Asks Gemini for a short checklist and appends it to the task's steps. */
    fun suggestSteps(t: Task) {
        if (!hasAi) { toast = "Add a Gemini key in Settings to get suggested steps."; return }
        job("steps:${t.id}", "Breaking “${t.title}” into steps…") {
            val list = ai().steps(t)
            val cur = Db.tasks().firstOrNull { it.id == t.id } ?: return@job
            Db.upsert(cur.copy(steps = Step.join(cur.stepList + list.map { Step(it) })))
        }
    }

    // ---- classroom ----
    /** Refreshes coursework + submission state for the task list (2 calls per course + 1 for the course list). */
    fun syncClassroom() {
        job("sync", "Syncing Google Classroom…", done = "Classroom sync finished", target = "screen:Tasks") {
            val c = composio()
            val list = c.courses().also(Db::saveCourses)
            courses = Db.courses()
            val items = c.fetchTasks(list) { progress("sync", it) }
            items.forEach(Db::mergeClassroom)
            Db.set(Keys.LAST_SYNC, System.currentTimeMillis().toString())
            toast = "Synced ${items.size} classroom tasks"
        }
    }

    /** Course list: cache first; 1 call only if nothing is cached yet or [force] is set. */
    fun loadCourses(force: Boolean = false) {
        if (!force && courses.isNotEmpty()) return
        if (Db.get(Keys.COMPOSIO_KEY).isBlank() || Env.preview) return
        job("courses", "Loading your classes…") { Db.saveCourses(composio().courses()) }
    }

    /** Opens a course: shows cached modules instantly; fetches (3 calls) only the first time or when [force]d. */
    fun openCourse(id: String, force: Boolean = false) {
        selectedCourseId = id
        courseTopics = Db.topics(id); courseItems = Db.courseItems(id)
        val cached = courses.firstOrNull { it.id == id }?.modulesFetchedAt != null
        if ((cached && !force) || Env.preview) return
        val name = courses.firstOrNull { it.id == id }?.name ?: "class"
        job("modules:$id", null, done = "Modules for $name are ready", target = "course:$id") {
            val (topics, items) = composio().courseModules(id)
            Db.saveModules(id, topics, items)
            withContext(Dispatchers.Main) {
                if (selectedCourseId == id) { courseTopics = Db.topics(id); courseItems = Db.courseItems(id) }
            }
        }
    }

    /** Copies a Classroom item into Notes so it can be studied / quizzed. No network. */
    fun itemToNote(i: CourseItem) {
        val course = courses.firstOrNull { it.id == i.courseId }?.name.orEmpty()
        val body = buildString {
            if (i.description.isNotBlank()) appendLine(i.description)
            if (i.materials.isNotEmpty()) { appendLine(); appendLine("Materials:"); i.materials.forEach { appendLine("- ${it.title}: ${it.url}") } }
        }.trim()
        selectedNoteId = Db.upsertNote(Note(title = i.title, course = course, body = body))
        notes = Db.notes(); noteTab = 0; screen = Screen.Notes
    }

    fun uploadFile(t: Task, f: File) = job("upload:${t.id}:${f.path}", "Uploading ${f.name}…", done = "Attached ${f.name}") {
        composio().uploadAndAttach(t, f); toast = "Attached ${f.name}"
    }
    fun attachLink(t: Task, url: String) = job("link:${t.id}:$url", "Attaching link…") { composio().attachLink(t, url); toast = "Link attached" }
    fun pushEdits(t: Task) = job("patch:${t.id}", "Updating Classroom…") { composio().patchCourseWork(t); toast = "Classroom updated" }

    // ---- schedule ----
    fun saveEvent(e: ScheduleEvent) { Db.upsertEvent(e); events = Db.events() }
    fun deleteEvent(e: ScheduleEvent) { Db.deleteEvent(e.id); events = Db.events() }

    // ---- AI chat ----
    fun loadChat(taskId: Long?) { chats = chats + (taskId to Db.chat(taskId)) }

    /** Each chat (global or per task) can be waiting on Gemini at the same time. */
    fun ask(taskId: Long?, text: String) {
        if (text.isBlank() || taskId in thinkingIn) return
        Db.addChat(ChatMsg(taskId = taskId, role = "user", content = text))
        loadChat(taskId)
        thinkingIn = thinkingIn + taskId
        scope.launch {
            val reply = withContext(Dispatchers.IO) {
                runCatching { ai().chat(Db.chat(taskId), tasks, tasks.firstOrNull { it.id == taskId }) }
                    .getOrElse { "Error: ${it.message ?: it}\n\nCheck your Gemini API key in Settings." }
            }
            Db.addChat(ChatMsg(taskId = taskId, role = "assistant", content = reply))
            thinkingIn = thinkingIn - taskId
            loadChat(taskId)
            if (taskId == null && !assistantOpen) assistantUnread = true
        }
    }

    fun clearChat(taskId: Long?) { Db.clearChat(taskId); loadChat(taskId) }
}
