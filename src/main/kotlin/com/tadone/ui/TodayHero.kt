package com.tadone.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.tadone.AppState
import com.tadone.Filter
import java.time.LocalDate
import java.time.LocalTime

private val cream = Palette.Cream

/** The Today panel: how much of today is done, what's next, and how the week is going. */
@Composable
fun TodayHero(s: AppState, modifier: Modifier = Modifier) {
    val st = s.stats
    val total = st.doneToday + st.openToday
    val progress = if (total == 0) (if (st.doneToday > 0) 1f else 0f) else st.doneToday.toFloat() / total
    val headline = when {
        st.overdue > 0 -> "${st.overdue} overdue. Start there."
        st.openToday > 0 -> "${st.openToday} left for today"
        st.doneToday > 0 -> "Today's list is done"
        else -> "Nothing due today"
    }
    val now = System.currentTimeMillis()
    val weekAhead = s.tasks.count { !it.done && it.dueAt != null && it.dueAt > startOfDay(LocalDate.now().plusDays(1)) && it.dueAt < now + 7 * 86_400_000L }
    val sub = when {
        st.doneToday > 0 && st.openToday > 0 -> "You've finished ${st.doneToday} already."
        st.doneToday > 0 -> "${st.doneToday} finished. Take the win, or get ahead on the week."
        weekAhead > 0 -> "$weekAhead more due in the next 7 days."
        else -> "Add a task below or sync Google Classroom."
    }
    val nowMin = LocalTime.now().let { it.hour * 60 + it.minute }
    val nextClass = s.events.filter { it.occursOn(LocalDate.now()) && it.endMin > nowMin }.minByOrNull { it.startMin }
    val nextTask = s.tasks.filter { !it.done && it.dueAt != null }.minByOrNull { it.dueAt!! }

    Tilt3D(modifier.fillMaxWidth(), maxDeg = 1.6f) {
        BoxWithConstraints(Modifier.fillMaxWidth().clay(Tone.grove, 28.dp, 14.dp)) {
            val wide = maxWidth > 760.dp
            Row(Modifier.fillMaxWidth().padding(22.dp), verticalAlignment = Alignment.CenterVertically) {
                ProgressRing(progress, 108.dp, 10.dp, Palette.Amber, cream.copy(.13f)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (total == 0) "${st.doneToday}" else "${st.doneToday}/$total", color = cream, style = MaterialTheme.typography.headlineMedium)
                        Text("done today", color = cream.copy(.62f), style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.width(24.dp))
                Column(Modifier.weight(1f)) {
                    Text(headline, color = cream, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = if (st.overdue > 0) Modifier.pressable { s.filter = Filter.Open } else Modifier)
                    Text(sub, color = cream.copy(.72f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NextUp(Icons.Rounded.CalendarMonth, "Next class",
                            nextClass?.let { "${it.title}, ${minutesLabel(it.startMin)}" } ?: "None left today", Modifier.weight(1f)) {
                            s.screen = com.tadone.Screen.Schedule
                        }
                        NextUp(Icons.AutoMirrored.Rounded.Assignment, "Due next",
                            nextTask?.let { "${it.title}, ${dueLabel(it.dueAt)?.first}" } ?: "Nothing scheduled", Modifier.weight(1f)) {
                            nextTask?.let { s.selectedId = it.id }
                        }
                    }
                }
                if (wide) {
                    Spacer(Modifier.width(26.dp))
                    Box(Modifier.width(1.dp).height(110.dp).background(cream.copy(.12f)))
                    Spacer(Modifier.width(22.dp))
                    WeekColumn(s)
                }
            }
        }
    }
}

@Composable
private fun NextUp(icon: ImageVector, label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.background(cream.copy(.08f), RoundedCornerShape(14.dp)).hoverTint(14.dp, cream.copy(.08f)).pressable(onClick)
        .padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Palette.Amber, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, color = cream.copy(.58f), style = MaterialTheme.typography.labelSmall)
            Text(value, color = cream, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Completions per day this week (today in amber), plus streak and focus time. */
@Composable
private fun WeekColumn(s: AppState) {
    val st = s.stats
    val todayIdx = LocalDate.now().dayOfWeek.value - 1
    val max = (st.week.maxOrNull() ?: 0).coerceAtLeast(3)
    Column(Modifier.width(210.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("This week", color = cream.copy(.6f), style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
            Text("${st.week.sum()} done", color = cream, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().height(48.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            st.week.forEachIndexed { i, n ->
                val h by animateFloatAsState(n.toFloat() / max, spring(.7f, 120f))
                val c = when { i == todayIdx -> Palette.Amber; i > todayIdx -> cream.copy(.10f); else -> Palette.Olive.lighten(.45f) }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(18.dp).height((6 + 40 * h).dp).background(c, RoundedCornerShape(6.dp)))
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d ->
                Text(d, color = if (i == todayIdx) Palette.Amber else cream.copy(.45f), style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.width(18.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Stat(Icons.Rounded.LocalFireDepartment, if (st.streak == 1) "1 day" else "${st.streak} days", Palette.Amber)
            Stat(Icons.Rounded.Timer, "${st.focusToday} min focus", Palette.Olive.lighten(.5f))
        }
    }
}

@Composable
private fun Stat(icon: ImageVector, text: String, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(5.dp))
        Text(text, color = cream.copy(.82f), style = MaterialTheme.typography.labelMedium)
    }
}
