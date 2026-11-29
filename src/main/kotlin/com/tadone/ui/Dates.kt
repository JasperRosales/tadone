package com.tadone.ui

import androidx.compose.ui.graphics.Color
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

private val zone get() = ZoneId.systemDefault()
private val timeFmt = DateTimeFormatter.ofPattern("h:mm a")
private val dayFmt = DateTimeFormatter.ofPattern("EEE")
private val dateFmt = DateTimeFormatter.ofPattern("MMM d")
private val longFmt = DateTimeFormatter.ofPattern("EEEE, MMMM d")

fun Long.toLocal(): LocalDateTime = Instant.ofEpochMilli(this).atZone(zone).toLocalDateTime()
fun LocalDateTime.toMillis(): Long = atZone(zone).toInstant().toEpochMilli()
fun startOfDay(d: LocalDate = LocalDate.now()): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()

fun minutesLabel(m: Int): String = LocalTime.of((m / 60).coerceIn(0, 23), m % 60).format(timeFmt)
fun timeLabel(t: LocalTime): String = if (t.hour == 23 && t.minute == 59) "end of day" else t.format(timeFmt)
fun longDate(d: LocalDate = LocalDate.now()): String = d.format(longFmt)

/** Parses "9", "9:30", "14:00", "2pm", "2:15 PM" into minutes after midnight. */
fun parseTime(text: String): Int? {
    val t = text.trim().lowercase().replace(" ", "")
    val m = Regex("^(\\d{1,2})(?::(\\d{2}))?(am|pm)?$").find(t) ?: return null
    var h = m.groupValues[1].toInt(); val min = m.groupValues[2].ifEmpty { "0" }.toInt()
    when (m.groupValues[3]) { "pm" -> if (h < 12) h += 12; "am" -> if (h == 12) h = 0 }
    return if (h in 0..23 && min in 0..59) h * 60 + min else null
}

fun agoLabel(t: Long?): String {
    t ?: return "never"
    val m = (System.currentTimeMillis() - t) / 60_000
    return when {
        m < 1 -> "just now"; m < 60 -> "${m}m ago"; m < 60 * 24 -> "${m / 60}h ago"; else -> "${m / (60 * 24)}d ago"
    }
}

/** Human due date for a detail view: "Friday, Dec 4 at 5:00 PM". */
fun dueSentence(due: Long): String {
    val at = due.toLocal()
    val d = at.toLocalDate(); val today = LocalDate.now()
    val day = when (d) { today -> "Today"; today.plusDays(1) -> "Tomorrow"; today.minusDays(1) -> "Yesterday"; else -> at.format(DateTimeFormatter.ofPattern("EEEE, MMM d")) }
    return "$day at ${timeLabel(at.toLocalTime())}"
}

/** Compact due label and its colour: overdue is rust, due within a day is amber, later is quiet. */
fun dueLabel(due: Long?): Pair<String, Color>? {
    due ?: return null
    val now = LocalDateTime.now(); val at = due.toLocal()
    val mins = ChronoUnit.MINUTES.between(now, at)
    val days = ChronoUnit.DAYS.between(now.toLocalDate(), at.toLocalDate())
    val time = timeLabel(at.toLocalTime())
    return when {
        mins < 0 -> {
            val late = -mins
            (if (late < 60) "${late}m late" else if (late < 24 * 60) "${late / 60}h late" else "${late / (24 * 60)}d late") to Tone.danger
        }
        mins < 60 -> "in ${mins}m" to Tone.nowDeep
        mins < 12 * 60 && days == 0L -> "in ${mins / 60}h ${mins % 60}m" to Tone.nowDeep
        days == 0L -> "today, $time" to Tone.nowDeep
        days == 1L -> "tomorrow, $time" to Tone.inkSoft
        days < 7 -> "${at.format(dayFmt)}, $time" to Tone.inkSoft
        else -> at.format(dateFmt) to Tone.inkFaint
    }
}

/** Which bucket a task's due date falls into on the task list. */
enum class DueBucket(val label: String) { Overdue("Overdue"), Today("Today"), Tomorrow("Tomorrow"), Week("This week"), Later("Later"), Someday("No date") }

fun bucketOf(due: Long?): DueBucket {
    due ?: return DueBucket.Someday
    val now = System.currentTimeMillis()
    val d = due.toLocal().toLocalDate(); val today = LocalDate.now()
    return when {
        due < now -> DueBucket.Overdue
        d == today -> DueBucket.Today
        d == today.plusDays(1) -> DueBucket.Tomorrow
        d.isBefore(today.plusDays(7)) -> DueBucket.Week
        else -> DueBucket.Later
    }
}

/** Quick picks for a due date. */
fun duePicks(now: LocalDateTime = LocalDateTime.now()): List<Pair<String, Long>> {
    val today = now.toLocalDate()
    val picks = mutableListOf<Pair<String, LocalDateTime>>()
    if (now.hour < 16) picks += "Today 5 PM" to today.atTime(17, 0)
    if (now.hour < 20) picks += "Tonight" to today.atTime(21, 0)
    picks += "Tomorrow" to today.plusDays(1).atTime(23, 59)
    val fri = today.with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.FRIDAY))
    if (fri != today.plusDays(1)) picks += "Friday" to fri.atTime(23, 59)
    picks += "Next week" to today.with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(23, 59)
    return picks.map { it.first to it.second.toMillis() }
}
