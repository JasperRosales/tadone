package com.tadone

import com.tadone.data.*
import kotlinx.coroutines.*

/** Checks deadlines and classes once a minute (local data only, no network) and sends system notifications. */
fun AppState.startReminders() {
    if (Env.preview) return
    scope.launch {
        delay(5_000)
        while (isActive) {
            runCatching { withContext(Dispatchers.IO) { checkReminders() } }
            if (themeMode == com.tadone.ui.ThemeMode.Auto) applyTheme()
            delay(60_000)
        }
    }
}

private fun AppState.checkReminders() {
    val now = System.currentTimeMillis()
    val out = mutableListOf<Triple<String, String, String>>() // title, body, kind
    if (Db.get(Keys.NOTIFY_DEADLINES, "1") == "1") Db.tasks().filter { !it.done && it.dueAt != null && it.dueAt > now }.forEach { t ->
        val left = t.dueAt!! - now
        val (key, msg) = when {
            left <= 3_600_000 -> "t:${t.id}:1h:${t.dueAt}" to "Due within the hour: ${t.title}"
            left <= 86_400_000 -> "t:${t.id}:24h:${t.dueAt}" to "Due in ${left / 3_600_000}h: ${t.title}"
            else -> return@forEach
        }
        if (Db.markNotified(key)) { out += Triple("Deadline", msg, "deadline"); Db.addInbox(InboxItem(kind = "deadline", title = "Deadline", body = msg, target = "task:${t.id}")) }
    }
    if (Db.get(Keys.NOTIFY_CLASSES, "1") == "1") {
        val today = java.time.LocalDate.now()
        val nowMin = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
        Db.events().filter { it.occursOn(today) && it.startMin - nowMin in 0..10 }.forEach { e ->
            if (Db.markNotified("e:${e.id}:${today.toEpochDay()}")) {
                val msg = "${e.title} at ${com.tadone.ui.minutesLabel(e.startMin)}${if (e.location.isNotBlank()) " in ${e.location}" else ""}"
                out += Triple("Class soon", msg, "class")
                Db.addInbox(InboxItem(kind = "class", title = "Class soon", body = msg, target = "screen:Schedule"))
            }
        }
    }
    // never flood: at most 3 separate notifications, the rest are summarised
    out.take(3).forEachIndexed { i, (title, body, kind) -> Notifier.send(title, body, if (i == 0) kind else "silent") }
    if (out.size > 3) Notifier.send("Tadone", "${out.size - 3} more reminders, open Tadone to see them", "silent")
    if (out.isNotEmpty()) { toast = out.first().second; inbox = Db.inbox() }
}
