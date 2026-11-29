package com.tadone

import androidx.compose.runtime.*
import com.tadone.data.Db
import com.tadone.data.Keys
import com.tadone.data.Task
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate

enum class FocusPhase { Idle, Focus, Break }

/** Pomodoro-style focus timer: a focus block, then a short break. Focused minutes are logged per day. */
class FocusTimer(private val scope: CoroutineScope, private val onFinish: (FocusPhase, String) -> Unit) {
    var phase by mutableStateOf(FocusPhase.Idle)
    var taskId by mutableStateOf<Long?>(null)
    var title by mutableStateOf("")
    var totalMs by mutableStateOf(0L)
    var leftMs by mutableStateOf(0L)
    var paused by mutableStateOf(false)
    private var ticker: Job? = null

    val active get() = phase != FocusPhase.Idle
    val progress get() = if (totalMs == 0L) 0f else 1f - leftMs.toFloat() / totalMs
    val clock: String get() { val s = (leftMs + 999) / 1000; return "%d:%02d".format(s / 60, s % 60) }

    fun focusMinutes() = Db.get(Keys.FOCUS_MIN, "25").toIntOrNull()?.coerceIn(5, 120) ?: 25
    fun breakMinutes() = Db.get(Keys.BREAK_MIN, "5").toIntOrNull()?.coerceIn(1, 30) ?: 5

    fun start(task: Task?, minutes: Int = focusMinutes()) {
        if (phase == FocusPhase.Focus) logElapsed()
        phase = FocusPhase.Focus; taskId = task?.id; title = task?.title.orEmpty()
        begin(minutes)
    }

    fun togglePause() { paused = !paused }

    /** Ends the session early; a focus block still counts the minutes already spent. */
    fun stop() {
        if (phase == FocusPhase.Focus) logElapsed()
        ticker?.cancel(); phase = FocusPhase.Idle; paused = false; totalMs = 0; leftMs = 0
    }

    private fun begin(minutes: Int) {
        totalMs = minutes * 60_000L; leftMs = totalMs; paused = false
        ticker?.cancel()
        if (Env.preview) return
        ticker = scope.launch {
            var last = System.currentTimeMillis()
            while (isActive && leftMs > 0) {
                delay(250)
                val now = System.currentTimeMillis()
                if (!paused) leftMs = (leftMs - (now - last)).coerceAtLeast(0)
                last = now
            }
            if (leftMs <= 0L) finish()
        }
    }

    private fun finish() {
        val was = phase
        if (was == FocusPhase.Focus) {
            log(totalMs / 60_000)
            onFinish(FocusPhase.Focus, title)
            phase = FocusPhase.Break; begin(breakMinutes())
        } else {
            phase = FocusPhase.Idle; totalMs = 0
            onFinish(FocusPhase.Break, title)
        }
    }

    private fun logElapsed() = log((totalMs - leftMs) / 60_000)

    private fun log(minutes: Long) {
        if (minutes <= 0) return
        val key = Keys.focusDay(LocalDate.now().toEpochDay())
        Db.set(key, ((Db.get(key, "0").toIntOrNull() ?: 0) + minutes).toString())
    }
}

/** What the Today panel shows. Computed from local data only. */
data class Stats(
    val doneToday: Int = 0,
    val openToday: Int = 0,
    val overdue: Int = 0,
    /** Completions Monday..Sunday of this week. */
    val week: List<Int> = List(7) { 0 },
    val focusToday: Int = 0,
    val streak: Int = 0,
) {
    companion object {
        fun compute(tasks: List<Task>, today: LocalDate = LocalDate.now()): Stats {
            val zone = java.time.ZoneId.systemDefault()
            fun day(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
            val doneDays = tasks.mapNotNull { t -> t.doneAt?.takeIf { t.done }?.let(::day) }
            val endOfToday = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            val now = System.currentTimeMillis()
            val monday = today.with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
            fun focusOn(d: LocalDate) = Db.get(Keys.focusDay(d.toEpochDay()), "0").toIntOrNull() ?: 0
            val active = doneDays.toSet()
            var streak = 0
            var d = if (today in active || focusOn(today) > 0) today else today.minusDays(1)
            while (streak < 365 && (d in active || focusOn(d) > 0)) { streak++; d = d.minusDays(1) }
            return Stats(
                doneToday = doneDays.count { it == today },
                openToday = tasks.count { !it.done && it.dueAt != null && it.dueAt < endOfToday },
                overdue = tasks.count { !it.done && it.dueAt != null && it.dueAt < now },
                week = (0..6).map { i -> doneDays.count { it == monday.plusDays(i.toLong()) } },
                focusToday = focusOn(today),
                streak = streak,
            )
        }
    }
}
