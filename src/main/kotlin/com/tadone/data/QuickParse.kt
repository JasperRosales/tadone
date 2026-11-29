package com.tadone.data

import java.time.*
import java.time.temporal.TemporalAdjusters

/**
 * Offline quick-add parser: pulls a due date, `#subject` and `!priority` out of a sentence like
 * "physics lab report due fri 5pm #Physics !". Used as you type (for the preview) and whenever Gemini isn't set up.
 */
object QuickParse {
    data class Result(val title: String, val course: String, val dueAt: Long?, val priority: Int) {
        fun toTask() = Task(title = title, course = course, dueAt = dueAt, priority = priority)
        val found get() = course.isNotBlank() || dueAt != null || priority != 1
    }

    private const val O = "(?i)"
    private const val END = "(?=\\s)"
    private val weekdays = mapOf(
        "monday" to DayOfWeek.MONDAY, "mon" to DayOfWeek.MONDAY, "tuesday" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY,
        "tue" to DayOfWeek.TUESDAY, "wednesday" to DayOfWeek.WEDNESDAY, "wed" to DayOfWeek.WEDNESDAY,
        "thursday" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY, "thur" to DayOfWeek.THURSDAY, "thu" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "fri" to DayOfWeek.FRIDAY, "saturday" to DayOfWeek.SATURDAY, "sat" to DayOfWeek.SATURDAY,
        "sunday" to DayOfWeek.SUNDAY, "sun" to DayOfWeek.SUNDAY,
    )
    private val months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val monthRe = "(jan|feb|mar|apr|may|jun|jul|aug|sept?|oct|nov|dec)[a-z]*\\.?"
    private val dayAlt = weekdays.keys.sortedByDescending { it.length }.joinToString("|")
    private val numbers = mapOf("a" to 1, "an" to 1, "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5)

    fun parse(input: String, now: LocalDateTime = LocalDateTime.now()): Result {
        var s = " ${input.trim()} "
        var priority = 1
        var course = ""
        var date: LocalDate? = null
        var time: LocalTime? = null
        var exact: LocalDateTime? = null
        val today = now.toLocalDate()

        fun take(pattern: String, use: (MatchResult) -> Unit) {
            val m = Regex(O + pattern + END).find(s) ?: return
            use(m)
            s = s.substring(0, m.range.first) + " " + s.substring(m.range.last + 1)
        }

        take("\\s(!high|!{1,3}|urgent|asap)") { priority = 2 }
        take("\\s(!low|someday)") { priority = 0 }
        take("\\s#([\\p{L}\\d_\\-]+)") { course = it.groupValues[1].replace('_', ' ') }

        take("\\sin\\s(\\d+|an?|one|two|three|four|five)\\s(minutes?|mins?|hours?|hrs?|days?|weeks?)") { m ->
            val n = m.groupValues[1].toLongOrNull() ?: numbers[m.groupValues[1].lowercase()]?.toLong() ?: 1
            val unit = m.groupValues[2].lowercase()
            when {
                unit.startsWith("m") -> exact = now.plusMinutes(n)
                unit.startsWith("h") -> exact = now.plusHours(n)
                unit.startsWith("d") -> date = today.plusDays(n)
                else -> date = today.plusWeeks(n)
            }
        }
        take("\\s(\\d{4})-(\\d{1,2})-(\\d{1,2})") { m ->
            date = runCatching { LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt()) }.getOrNull()
        }
        take("\\stonight") { date = today; if (time == null) time = LocalTime.of(21, 0) }
        take("\\s(today|tdy)") { date = today }
        take("\\s(tomorrow|tmrw?|tmr)") { date = today.plusDays(1) }
        take("\\snext\\sweek") { date = today.plusWeeks(1) }
        take("\\s(next\\s)?($dayAlt)") { m ->
            val dow = weekdays.getValue(m.groupValues[2].lowercase())
            date = if (m.groupValues[1].isNotBlank()) today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).with(TemporalAdjusters.nextOrSame(dow))
            else today.with(TemporalAdjusters.nextOrSame(dow))
        }
        fun monthDay(mon: String, day: String) {
            val mi = months.indexOf(mon.lowercase().take(3)).takeIf { it >= 0 } ?: return
            val d = runCatching { LocalDate.of(today.year, mi + 1, day.toInt()) }.getOrNull() ?: return
            date = if (d.isBefore(today)) d.plusYears(1) else d
        }
        take("\\s$monthRe\\s(\\d{1,2})(st|nd|rd|th)?") { monthDay(it.groupValues[1], it.groupValues[2]) }
        take("\\s(\\d{1,2})(st|nd|rd|th)?\\s(of\\s)?$monthRe") { monthDay(it.groupValues[4], it.groupValues[1]) }

        take("\\s(?:at\\s)?(noon|midnight)") { time = if (it.groupValues[1].lowercase() == "noon") LocalTime.NOON else LocalTime.of(23, 59) }
        take("\\s(?:at\\s)?(\\d{1,2})(?::(\\d{2}))?\\s?(am|pm)") { m ->
            var h = m.groupValues[1].toInt() % 12
            if (m.groupValues[3].lowercase() == "pm") h += 12
            time = runCatching { LocalTime.of(h, m.groupValues[2].ifEmpty { "0" }.toInt()) }.getOrNull()
        }
        take("\\s(?:at\\s)?([01]?\\d|2[0-3]):([0-5]\\d)") { m -> time = LocalTime.of(m.groupValues[1].toInt(), m.groupValues[2].toInt()) }

        val due: LocalDateTime? = exact ?: when {
            date != null -> LocalDateTime.of(date!!, time ?: LocalTime.of(23, 59))
            time != null -> LocalDateTime.of(if (time!!.isBefore(now.toLocalTime())) today.plusDays(1) else today, time)
            else -> null
        }

        var title = s.replace(Regex("\\s+"), " ").trim()
        val connector = Regex("(?i)(^|\\s)(due|by|on|at|before|for)\\s*$")
        if (due != null) {
            repeat(3) { title = title.replace(connector, "").trim() }
            title = title.replace(Regex("(?i)^(due|by)\\s+"), "")
        }
        title = title.trim(' ', ',', ':', '-', '–').replaceFirstChar { it.uppercase() }
        return Result(title.ifBlank { input.trim() }, course, due?.atZone(ZoneId.systemDefault())?.toInstant()?.toEpochMilli(), priority)
    }
}
