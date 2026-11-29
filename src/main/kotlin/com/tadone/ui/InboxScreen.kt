package com.tadone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tadone.AppState
import com.tadone.data.InboxItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private data class Kind(val icon: ImageVector, val tint: Color, val label: String)

private fun kindStyle(kind: String): Kind = when (kind) {
    "deadline" -> Kind(Icons.AutoMirrored.Rounded.Assignment, Tone.now, "Deadline")
    "class" -> Kind(Icons.Rounded.CalendarMonth, mix(Palette.Amber, Palette.Bark, .5f), "Class")
    "error" -> Kind(Icons.Rounded.ErrorOutline, Tone.danger, "Problem")
    else -> Kind(Icons.Rounded.TaskAlt, Tone.leaf, "Activity")
}

/** Notifications: everything Tadone has told you, plus what's coming up next. */
@Composable
fun InboxScreen(s: AppState) {
    var filter by remember { mutableStateOf("All") }
    val filters = listOf("All", "Unread", "Deadlines", "Classes", "Activity", "Problems")
    val shown = s.inbox.filter {
        when (filter) {
            "Unread" -> !it.read; "Deadlines" -> it.kind == "deadline"; "Classes" -> it.kind == "class"
            "Activity" -> it.kind == "activity"; "Problems" -> it.kind == "error"; else -> true
        }
    }
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    fun day(i: InboxItem) = Instant.ofEpochMilli(i.createdAt).atZone(zone).toLocalDate()
    val groups = shown.groupBy { when (day(it)) { today -> "Today"; today.minusDays(1) -> "Yesterday"; else -> "Earlier" } }

    Row(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).fillMaxHeight().padding(start = 28.dp, end = 28.dp, top = 24.dp)) {
            ScreenTitle("Alerts", if (s.unread == 0) "You're all caught up" else "${s.unread} unread") {
                SoftButton("Mark all read", Icons.Rounded.DoneAll, enabled = s.unread > 0) { s.markRead(null) }
                SoftButton("Clear all", Icons.Rounded.DeleteSweep, enabled = s.inbox.isNotEmpty()) { s.clearInbox() }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                filters.forEach { f -> Pill(f, f == filter, if (f == "Unread" && s.unread > 0) s.unread else null) { filter = f } }
            }
            Spacer(Modifier.height(12.dp))
            if (shown.isEmpty()) EmptyState(Icons.Rounded.NotificationsNone, "Nothing here",
                "Reminders, finished imports and syncs, and problems show up here.", Modifier.fillMaxWidth().padding(top = 40.dp), tint = Tone.leaf)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(2.dp, 2.dp, 2.dp, 110.dp)) {
                listOf("Today", "Yesterday", "Earlier").forEach { g ->
                    val rows = groups[g].orEmpty()
                    if (rows.isNotEmpty()) {
                        item(key = "h-$g") { SectionLabel(g, rows.size, Modifier.padding(top = 10.dp, start = 4.dp)) }
                        items(rows, key = { it.id }) { i -> InboxRow(s, i) }
                    }
                }
            }
        }
        UpcomingPanel(s, Modifier.width(330.dp).fillMaxHeight().padding(top = 18.dp, end = 18.dp, bottom = 18.dp))
    }
}

@Composable
private fun InboxRow(s: AppState, i: InboxItem) {
    val k = kindStyle(i.kind)
    Row(Modifier.fillMaxWidth().sheet(16.dp, if (i.read) Tone.sheet else Tone.raised, if (i.read) 0.dp else 3.dp)
        .hoverTint(16.dp).pressable { s.markRead(i); s.openTarget(i.target) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(k.tint.copy(.16f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            Icon(k.icon, k.label, tint = if (k.tint == Tone.now) Tone.nowDeep else k.tint, modifier = Modifier.size(19.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(i.title, color = Tone.ink, style = MaterialTheme.typography.titleSmall)
                Text(agoLabel(i.createdAt), color = Tone.inkFaint, style = MaterialTheme.typography.labelSmall)
            }
            Text(i.body, color = if (i.read) Tone.inkSoft else Tone.ink, style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (!i.read) Box(Modifier.padding(horizontal = 8.dp).size(8.dp).background(Tone.now, CircleShape))
        IconAction(Icons.Rounded.Close, "Dismiss", Tone.inkFaint, 30) { s.clearInbox(i) }
    }
}

/** What will notify you next: open deadlines in the coming week and today's remaining classes. Local data only. */
@Composable
private fun UpcomingPanel(s: AppState, modifier: Modifier) {
    val now = System.currentTimeMillis()
    val week = now + 7 * 86_400_000L
    val due = s.tasks.filter { !it.done && it.dueAt != null && it.dueAt in now..week }.sortedBy { it.dueAt }
    val overdue = s.stats.overdue
    val nowMin = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
    val classes = s.events.filter { it.occursOn(LocalDate.now()) && it.endMin > nowMin }.sortedBy { it.startMin }

    Column(modifier.sheet(28.dp, elevation = 6.dp).padding(20.dp)) {
        Text("Coming up", style = MaterialTheme.typography.headlineSmall, color = Tone.ink)
        Text("You'll get a reminder for each of these", color = Tone.inkSoft, style = MaterialTheme.typography.labelMedium)
        if (overdue > 0) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().background(Tone.dangerTint, RoundedCornerShape(12.dp)).pressable { s.filter = com.tadone.Filter.Open; s.screen = com.tadone.Screen.Tasks }
                .padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Warning, null, tint = Tone.danger, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(8.dp))
                Text("$overdue overdue task${if (overdue > 1) "s" else ""}", color = Tone.danger, style = MaterialTheme.typography.labelLarge)
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionLabel("Classes today", classes.size)
        if (classes.isEmpty()) Text("No more classes today", color = Tone.inkFaint, style = MaterialTheme.typography.bodySmall)
        classes.take(4).forEach { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(EventColors[e.color.mod(EventColors.size)])
                Spacer(Modifier.width(10.dp))
                Text(e.title, color = Tone.ink, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(minutesLabel(e.startMin), color = Tone.inkSoft, style = MaterialTheme.typography.labelMedium)
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionLabel("Due this week", due.size)
        if (due.isEmpty()) Text("Nothing due in the next 7 days", color = Tone.inkFaint, style = MaterialTheme.typography.bodySmall)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(due, key = { it.id }) { t ->
                Row(Modifier.fillMaxWidth().well(12.dp).hoverTint(12.dp).pressable { s.openTarget("task:${t.id}") }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t.title, color = Tone.ink, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(10.dp))
                    dueLabel(t.dueAt)?.let { (txt, col) -> Text(txt, color = col, style = MaterialTheme.typography.labelMedium, maxLines = 1) }
                }
            }
        }
    }
}
