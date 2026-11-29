package com.tadone.data

data class Task(
    val id: Long = 0,
    val title: String,
    val notes: String = "",
    val course: String = "",
    val dueAt: Long? = null,
    val done: Boolean = false,
    val priority: Int = 1,               // 0 low, 1 normal, 2 high
    val source: String = "local",        // local | classroom
    val courseId: String? = null,
    val workId: String? = null,
    val submissionId: String? = null,
    val submissionState: String? = null,
    val link: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    /** Checklist, one step per line: "[x] text" or "[ ] text". */
    val steps: String = "",
    /** When the task was last marked done (null while open). */
    val doneAt: Long? = null,
) {
    val isClassroom get() = source == "classroom"
    val stepList: List<Step> get() = Step.parse(steps)
}

/** One checklist item inside a task. */
data class Step(val text: String, val done: Boolean = false) {
    companion object {
        fun parse(raw: String): List<Step> = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }.map { l ->
            when {
                l.startsWith("[x]", true) -> Step(l.drop(3).trim(), true)
                l.startsWith("[ ]") -> Step(l.drop(3).trim(), false)
                else -> Step(l, false)
            }
        }
        fun join(list: List<Step>): String = list.joinToString("\n") { (if (it.done) "[x] " else "[ ] ") + it.text.replace('\n', ' ') }
    }
}

/** A class or event on the Schedule. Weekly when [days] is set (bit 0 = Monday), otherwise a one-off on [date] (epoch day). */
data class ScheduleEvent(
    val id: Long = 0,
    val title: String,
    val location: String = "",
    val days: Int = 0,
    val date: Long? = null,
    val startMin: Int = 9 * 60,
    val endMin: Int = 10 * 60,
    val color: Int = 0,
) {
    fun occursOn(d: java.time.LocalDate): Boolean =
        if (days != 0) days and (1 shl (d.dayOfWeek.value - 1)) != 0 else date == d.toEpochDay()
}

data class Note(
    val id: Long = 0,
    val title: String = "",
    val course: String = "",
    val body: String = "",
    val quiz: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
    /** All text extracted from the files added to this note, kept so the note can be re-structured later. */
    val source: String = "",
    /** File names that [source] came from, one per line. */
    val sourceFiles: String = "",
)

/** One entry in the Notifications tab. [target] is where clicking it goes, e.g. "task:12", "note:3", "course:abc", "screen:Apps". */
data class InboxItem(val id: Long = 0, val kind: String, val title: String, val body: String, val target: String? = null,
                     val createdAt: Long = System.currentTimeMillis(), val read: Boolean = false)

data class Course(val id: String, val name: String, val section: String = "", val room: String = "", val link: String? = null, val modulesFetchedAt: Long? = null)
data class Topic(val courseId: String, val id: String, val name: String)
data class Attachment(val title: String, val url: String, val kind: String)
/** A coursework item (assignment / question) or material inside a course, optionally under a topic (module). */
data class CourseItem(
    val courseId: String, val id: String, val kind: String, val topicId: String?, val title: String,
    val description: String = "", val link: String? = null, val dueAt: Long? = null,
    val materials: List<Attachment> = emptyList(), val createdAt: String = "",
)

data class ChatMsg(val id: Long = 0, val taskId: Long?, val role: String, val content: String, val ts: Long = System.currentTimeMillis())

